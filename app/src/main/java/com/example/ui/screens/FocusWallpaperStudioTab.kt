package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.FocusWallpaperEngine
import com.example.core.WallpaperRenderConfig
import com.example.data.model.WallpaperStyle
import com.example.data.model.WallpaperTarget
import com.example.ui.components.NorthstarCard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.SkyBright
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusWallpaperStudioTab(
    defaultMantra: String,
    topTaskTitles: List<String>,
    onStatusMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedStyle by remember { mutableStateOf(WallpaperStyle.POLARIS_VOID) }
    var mantraText by remember(defaultMantra) {
        mutableStateOf(defaultMantra.ifBlank { "Your Life. Your Ambition. One Direction." })
    }
    var showMantra by remember { mutableStateOf(true) }
    var showPriorities by remember { mutableStateOf(true) }
    var showStarGrid by remember { mutableStateOf(true) }
    var customPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedTarget by remember { mutableStateOf(WallpaperTarget.BOTH) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isApplying by remember { mutableStateOf(false) }

    // Play-compliant zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                customPhotoUri = uri
                selectedStyle = WallpaperStyle.CUSTOM_PHOTO
            }
        },
    )

    val renderConfig = remember(
        selectedStyle,
        mantraText,
        topTaskTitles,
        showMantra,
        showPriorities,
        showStarGrid,
        customPhotoUri,
    ) {
        WallpaperRenderConfig(
            style = selectedStyle,
            mantra = mantraText,
            topPriorities = topTaskTitles.take(3),
            showMantra = showMantra,
            showPriorities = showPriorities,
            showStarGrid = showStarGrid,
            customPhotoUri = customPhotoUri,
        )
    }

    LaunchedEffect(renderConfig) {
        val nextBitmap = FocusWallpaperEngine.renderPreviewBitmap(context, renderConfig)
        previewBitmap = nextBitmap
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Live phone-proportioned wallpaper preview
        NorthstarCard {
            Text(
                text = "Focus Wallpaper Studio",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Turn your Home & Lock screen into a calm, zero-noise intention surface displaying your North Star direction and top priorities.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_wallpaper_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(196.dp)
                            .aspectRatio(9f / 19.5f)
                            .clip(RoundedCornerShape(24.dp))
                            .border(2.dp, SkyBright.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                            .testTag("wallpaper_live_preview"),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .width(196.dp)
                            .aspectRatio(9f / 19.5f)
                            .clip(RoundedCornerShape(24.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = SkyBright)
                    }
                }
            }
        }

        // Theme selector
        NorthstarCard {
            Text("Wallpaper Canvas", style = MaterialTheme.typography.labelLarge, color = GoldAccent)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WallpaperStyle.entries.forEach { style ->
                    FilterChip(
                        selected = selectedStyle == style,
                        onClick = { selectedStyle = style },
                        label = { Text(style.title) },
                        modifier = Modifier.testTag("wallpaper_style_${style.name.lowercase()}"),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = selectedStyle.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallpaper_pick_photo_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(if (customPhotoUri != null) "Change Custom Focus Photo" else "Use Photo with Dark Focus Veil")
            }
        }

        // Dynamic overlay options
        NorthstarCard {
            Text("Intention Overlay", style = MaterialTheme.typography.labelLarge, color = GoldAccent)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = mantraText,
                onValueChange = { mantraText = it.take(120) },
                label = { Text("North Star Mantra") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallpaper_mantra_input"),
            )
            Spacer(Modifier.height(10.dp))
            WallpaperToggleRow("Display North Star Mantra", showMantra) { showMantra = it }
            WallpaperToggleRow(
                title = if (topTaskTitles.isEmpty()) "Display Top 3 Tasks (add tasks first)" else "Display Today's Top ${topTaskTitles.take(3).size} Priorities",
                checked = showPriorities,
            ) { showPriorities = it }
            WallpaperToggleRow("Display Polaris Compass Grid", showStarGrid) { showStarGrid = it }
        }

        // Apply controls
        NorthstarCard {
            Text("Apply Target", style = MaterialTheme.typography.labelLarge, color = GoldAccent)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WallpaperTarget.entries.forEach { target ->
                    FilterChip(
                        selected = selectedTarget == target,
                        onClick = { selectedTarget = target },
                        label = { Text(target.label) },
                        modifier = Modifier.testTag("wallpaper_target_${target.name.lowercase()}"),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (isApplying) return@Button
                    scope.launch {
                        isApplying = true
                        val result = FocusWallpaperEngine.applyWallpaper(context, renderConfig, selectedTarget)
                        isApplying = false
                        result.fold(
                            onSuccess = {
                                onStatusMessage("Northstar focus wallpaper applied to ${selectedTarget.label}.")
                            },
                            onFailure = { err ->
                                onStatusMessage(err.localizedMessage ?: "Unable to apply wallpaper on this device.")
                            },
                        )
                    }
                },
                enabled = !isApplying,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SkyBright,
                    contentColor = Color(0xFF041423),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("apply_focus_wallpaper_button"),
            ) {
                if (isApplying) {
                    CircularProgressIndicator(
                        color = Color(0xFF041423),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Wallpaper,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Apply Focus Wallpaper", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun WallpaperToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
