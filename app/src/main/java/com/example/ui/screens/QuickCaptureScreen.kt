package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CaptureItem
import com.example.data.model.CaptureType
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.NorthstarCard
import com.example.ui.components.StatusPill
import com.example.ui.state.DataLoadState
import com.example.ui.state.NorthstarUiState
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer
import java.util.Locale

@Composable
fun QuickCaptureScreen(
    uiState: NorthstarUiState,
    onSaveCapture: (title: String, content: String, type: CaptureType, tags: String, existingId: String, onSaved: () -> Unit) -> Unit,
    onPromoteToTask: (CaptureItem) -> Unit,
    onToggleProcessed: (CaptureItem) -> Unit,
    onDeleteCapture: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var captureType by remember { mutableStateOf(CaptureType.IDEA) }
    var tagsRaw by remember { mutableStateOf("") }
    var showOnlyUnprocessed by remember { mutableStateOf(true) }
    var voiceNotice by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<CaptureItem?>(null) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                captureType = CaptureType.VOICE_TRANSCRIPT
                content = if (content.isBlank()) spoken else "$content\n$spoken"
                voiceNotice = null
            }
        }
    }

    val displayedCaptures = remember(uiState.captures, showOnlyUnprocessed) {
        if (showOnlyUnprocessed) uiState.captures.filter { !it.processed } else uiState.captures
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("capture_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Fast Capture Composer
        item {
            NorthstarCard(accentBorder = SkyBright.copy(alpha = 0.35f)) {
                Text(
                    text = "RAPID CAPTURE INBOX",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldAccent,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CaptureType.entries.forEach { type ->
                        FilterChip(
                            selected = captureType == type,
                            onClick = { captureType = type },
                            label = { Text(type.label) },
                            modifier = Modifier.testTag("capture_type_${type.name.lowercase()}"),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Headline (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("capture_title_input"),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(4000) },
                    label = { Text("Idea, note, or voice transcript *") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("capture_content_input"),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = tagsRaw,
                    onValueChange = { tagsRaw = it.take(120) },
                    label = { Text("Tags (comma separated)") },
                    placeholder = { Text("research, thesis, funding") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                voiceNotice?.let { note ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = GoldAccent,
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your Northstar capture")
                            }
                            if (intent.resolveActivity(context.packageManager) != null) {
                                voiceNotice = null
                                speechLauncher.launch(intent)
                            } else {
                                captureType = CaptureType.VOICE_TRANSCRIPT
                                voiceNotice = "No on-device speech service found on this device. You can paste or type your transcript directly above."
                            }
                        },
                        modifier = Modifier.testTag("capture_voice_button"),
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Dictate")
                    }

                    Button(
                        onClick = {
                            onSaveCapture(title, content, captureType, tagsRaw, "") {
                                title = ""
                                content = ""
                                tagsRaw = ""
                                voiceNotice = null
                            }
                        },
                        enabled = content.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_capture_button"),
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Capture")
                    }
                }
            }
        }

        // Inbox Filter Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = showOnlyUnprocessed,
                    onClick = { showOnlyUnprocessed = true },
                    label = { Text("Inbox (${uiState.captures.count { !it.processed }})") },
                )
                FilterChip(
                    selected = !showOnlyUnprocessed,
                    onClick = { showOnlyUnprocessed = false },
                    label = { Text("All (${uiState.captures.size})") },
                )
            }
        }

        when (val load = uiState.capturesLoad) {
            is DataLoadState.Loading -> item { LoadingStatePanel("Loading captures...") }
            is DataLoadState.Error -> item { ErrorStateBanner(message = load.message) }
            is DataLoadState.Success -> {
                if (displayedCaptures.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Bolt,
                            title = if (showOnlyUnprocessed) "Inbox zero achieved" else "No captures saved yet",
                            description = "Drop fleeting ideas, meeting notes, or dictated thoughts above, then promote actionable items straight into Tasks.",
                        )
                    }
                } else {
                    items(displayedCaptures, key = { it.id }) { capture ->
                        CaptureCard(
                            capture = capture,
                            onPromoteToTask = { onPromoteToTask(capture) },
                            onToggleProcessed = { onToggleProcessed(capture) },
                            onDelete = { pendingDelete = capture },
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    pendingDelete?.let { item ->
        ConfirmDeleteDialog(
            title = "Delete Capture",
            message = "Delete \"${item.title}\" permanently?",
            onConfirm = {
                onDeleteCapture(item.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun CaptureCard(
    capture: CaptureItem,
    onPromoteToTask: () -> Unit,
    onToggleProcessed: () -> Unit,
    onDelete: () -> Unit,
) {
    val icon = when (capture.captureTypeEnum) {
        CaptureType.IDEA -> Icons.Rounded.Lightbulb
        CaptureType.NOTE -> Icons.Rounded.NoteAlt
        CaptureType.VOICE_TRANSCRIPT -> Icons.Rounded.Mic
    }
    val (bg, fg) = when (capture.captureTypeEnum) {
        CaptureType.IDEA -> GoldContainer to GoldAccent
        CaptureType.NOTE -> SkyContainer to SkyBright
        CaptureType.VOICE_TRANSCRIPT -> EmeraldContainer to EmeraldOk
    }

    NorthstarCard(modifier = Modifier.testTag("capture_card_${capture.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                StatusPill(capture.captureTypeEnum.label, bg, fg)
                if (capture.processed) {
                    StatusPill("Processed", EmeraldContainer, EmeraldOk)
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Delete capture",
                    tint = CoralAlert,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = capture.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = capture.content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (capture.tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                capture.tags.forEach { tag ->
                    StatusPill("#$tag", NavyElevated, MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!capture.processed) {
                Button(
                    onClick = onPromoteToTask,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("promote_capture_${capture.id}"),
                ) {
                    Text("Promote to Task")
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            OutlinedButton(
                onClick = onToggleProcessed,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (capture.processed) "Move to Inbox" else "Mark Processed")
            }
        }
    }
}
