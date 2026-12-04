package com.example.core

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.WallpaperStyle
import com.example.data.model.WallpaperTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

data class WallpaperRenderConfig(
    val style: WallpaperStyle = WallpaperStyle.POLARIS_VOID,
    val mantra: String = "Your Life. Your Ambition. One Direction.",
    val topPriorities: List<String> = emptyList(),
    val showMantra: Boolean = true,
    val showPriorities: Boolean = true,
    val showStarGrid: Boolean = true,
    val customPhotoUri: Uri? = null,
)

object FocusWallpaperEngine {

    suspend fun renderPreviewBitmap(
        context: Context,
        config: WallpaperRenderConfig,
    ): Bitmap = withContext(Dispatchers.Default) {
        renderBitmap(context, config, width = 450, height = 960)
    }

    suspend fun applyWallpaper(
        context: Context,
        config: WallpaperRenderConfig,
        target: WallpaperTarget,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderBitmap(context, config, width = 1080, height = 2340)
            try {
                val wm = WallpaperManager.getInstance(context.applicationContext)
                val flag = when (target) {
                    WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                    WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                    WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                }
                wm.setBitmap(bitmap, null, true, flag)
                Unit
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
    }

    fun renderBitmap(
        context: Context,
        config: WallpaperRenderConfig,
        width: Int,
        height: Int,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = width.toFloat()
        val h = height.toFloat()
        val scale = w / 1080f

        // 1. Background Layer
        when (config.style) {
            WallpaperStyle.CUSTOM_PHOTO -> {
                val photo = config.customPhotoUri?.let { decodeScaledUri(context, it, width, height) }
                if (photo != null) {
                    drawCenterCrop(canvas, photo, width, height)
                    photo.recycle()
                } else {
                    drawNavyGradient(canvas, w, h, 0xFF060B17.toInt(), 0xFF0E1B33.toInt())
                }
                // Calming dark focus veil so icons and typography always pop
                val veilPaint = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, h,
                        intArrayOf(0xAA060B17.toInt(), 0xCC060B17.toInt(), 0xE6050912.toInt()),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w, h, veilPaint)
            }

            WallpaperStyle.POLARIS_VOID -> {
                drawNavyGradient(canvas, w, h, 0xFF040812.toInt(), 0xFF0B162C.toInt())
                drawRadialGlow(canvas, w * 0.5f, h * 0.24f, w * 0.72f, 0x3338BDF8, 0x00040812)
                drawRadialGlow(canvas, w * 0.82f, h * 0.78f, w * 0.55f, 0x22E6B966, 0x00040812)
            }

            WallpaperStyle.DEEP_HORIZON -> {
                drawNavyGradient(canvas, w, h, 0xFF050B16.toInt(), 0xFF102443.toInt())
                drawRadialGlow(canvas, w * 0.5f, h * 0.62f, w * 0.95f, 0x3838BDF8, 0x00050B16)
            }

            WallpaperStyle.GOLD_MERIDIAN -> {
                drawNavyGradient(canvas, w, h, 0xFF050811.toInt(), 0xFF111827.toInt())
                drawRadialGlow(canvas, w * 0.5f, h * 0.28f, w * 0.68f, 0x30E6B966, 0x00050811)
            }

            WallpaperStyle.OBSIDIAN_MINIMAL -> {
                canvas.drawColor(0xFF03060C.toInt())
                drawRadialGlow(canvas, w * 0.5f, h * 0.24f, w * 0.45f, 0x1638BDF8, 0x0003060C)
            }
        }

        // 2. Subtle Celestial Star Grid & Compass Meridian
        if (config.showStarGrid) {
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f * scale
                color = if (config.style == WallpaperStyle.GOLD_MERIDIAN) 0x2AE6B966 else 0x2438BDF8
            }
            val cx = w * 0.5f
            val cy = h * 0.25f
            canvas.drawCircle(cx, cy, w * 0.24f, ringPaint)
            canvas.drawCircle(cx, cy, w * 0.38f, ringPaint)
            ringPaint.color = 0x14FFFFFF
            canvas.drawLine(cx, h * 0.08f, cx, h * 0.42f, ringPaint)
            canvas.drawLine(w * 0.14f, cy, w * 0.86f, cy, ringPaint)

            // 4-point Polaris star emblem
            drawPolarisStar(
                canvas = canvas,
                cx = cx,
                cy = cy,
                outerRadius = 46f * scale,
                innerRadius = 11f * scale,
                color = if (config.style == WallpaperStyle.GOLD_MERIDIAN) 0xFFE6B966.toInt() else 0xFF38BDF8.toInt(),
            )
            // Accent dot center
            val centerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE6B966.toInt()
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, 7f * scale, centerDot)
        }

        // 3. Brand Caption & North Star Mantra
        val horizontalMargin = (88f * scale).toInt()
        val textWidth = (width - horizontalMargin * 2).coerceAtLeast(100)
        var cursorY = h * 0.44f

        val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE6B966.toInt()
            textSize = 26f * scale
            letterSpacing = 0.26f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("NORTHSTAR  •  TOTAL FOCUS", w * 0.5f, cursorY, captionPaint)
        cursorY += 54f * scale

        if (config.showMantra && config.mantra.isNotBlank()) {
            val mantraPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFF1F5F9.toInt()
                textSize = 54f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val layout = StaticLayout.Builder.obtain(
                config.mantra.trim().take(120),
                0,
                config.mantra.trim().take(120).length,
                mantraPaint,
                textWidth,
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(10f * scale, 1.0f)
                .setMaxLines(4)
                .build()

            canvas.save()
            canvas.translate(horizontalMargin.toFloat(), cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + 64f * scale
        }

        // 4. Optional Top 3 Priority Tasks Panel
        val priorities = config.topPriorities.filter { it.isNotBlank() }.take(3)
        if (config.showPriorities && priorities.isNotEmpty()) {
            val cardPadding = 40f * scale
            val rowHeight = 64f * scale
            val cardHeight = cardPadding * 2f + 46f * scale + priorities.size * rowHeight
            val cardRect = RectF(
                horizontalMargin.toFloat(),
                cursorY,
                w - horizontalMargin.toFloat(),
                cursorY + cardHeight,
            )
            val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x880B1528.toInt()
                style = Paint.Style.FILL
            }
            val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x4438BDF8
                style = Paint.Style.STROKE
                strokeWidth = 2f * scale
            }
            canvas.drawRoundRect(cardRect, 34f * scale, 34f * scale, cardBg)
            canvas.drawRoundRect(cardRect, 34f * scale, 34f * scale, cardBorder)

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF38BDF8.toInt()
                textSize = 24f * scale
                letterSpacing = 0.16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            var itemY = cardRect.top + cardPadding + 20f * scale
            canvas.drawText("TODAY'S DIRECTION", cardRect.left + cardPadding, itemY, headerPaint)
            itemY += 54f * scale

            val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE2E8F0.toInt()
                textSize = 33f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE6B966.toInt()
                textSize = 30f * scale
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            priorities.forEachIndexed { idx, taskTitle ->
                val clean = taskTitle.trim().take(36)
                canvas.drawText("0${idx + 1}", cardRect.left + cardPadding, itemY, numPaint)
                canvas.drawText(clean, cardRect.left + cardPadding + 68f * scale, itemY, itemPaint)
                itemY += rowHeight
            }
        }

        // 5. Subtle footer rule
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x6694A3B8
            textSize = 22f * scale
            letterSpacing = 0.18f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("ONE DIRECTION  •  ZERO NOISE", w * 0.5f, h * 0.90f, footerPaint)

        return bitmap
    }

    private fun drawNavyGradient(canvas: Canvas, w: Float, h: Float, topColor: Int, bottomColor: Int) {
        val paint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h, topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private fun drawRadialGlow(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        centerColor: Int,
        edgeColor: Int,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, radius.coerceAtLeast(1f), centerColor, edgeColor, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    private fun drawPolarisStar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        outerRadius: Float,
        innerRadius: Float,
        color: Int,
    ) {
        val path = Path().apply {
            moveTo(cx, cy - outerRadius)
            lineTo(cx + innerRadius, cy - innerRadius)
            lineTo(cx + outerRadius, cy)
            lineTo(cx + innerRadius, cy + innerRadius)
            lineTo(cx, cy + outerRadius)
            lineTo(cx - innerRadius, cy + innerRadius)
            lineTo(cx - outerRadius, cy)
            lineTo(cx - innerRadius, cy - innerRadius)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        canvas.drawPath(path, paint)
    }

    private fun decodeScaledUri(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= reqW && bounds.outHeight / (sample * 2) >= reqH) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun drawCenterCrop(canvas: Canvas, source: Bitmap, targetW: Int, targetH: Int) {
        val scale = maxOf(targetW.toFloat() / source.width, targetH.toFloat() / source.height)
        val scaledW = source.width * scale
        val scaledH = source.height * scale
        val left = (targetW - scaledW) / 2f
        val top = (targetH - scaledH) / 2f
        val dst = RectF(left, top, left + scaledW, top + scaledH)
        val src = Rect(0, 0, source.width, source.height)
        canvas.drawBitmap(source, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
    }
}
