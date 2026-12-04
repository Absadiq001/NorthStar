package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.core.NorthstarDestination
import com.example.data.model.AlertSeverity
import com.example.data.model.GlobalSearchResult
import com.example.data.model.NorthstarAlert
import com.example.data.model.NorthstarDomains
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NorthstarCard
import com.example.ui.components.StatusPill
import com.example.ui.state.NorthstarUiState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: NorthstarUiState,
    authEmail: String,
    exportJsonProvider: () -> String,
    onSaveProfile: (
        displayName: String,
        primaryRole: String,
        northStarStatement: String,
        focusDomains: List<String>,
        dailyFocusHours: Int,
    ) -> Unit,
    onExportStatus: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profile = uiState.profile

    var displayName by remember(profile) { mutableStateOf(profile?.displayName.orEmpty()) }
    var primaryRole by remember(profile) { mutableStateOf(profile?.primaryRole.orEmpty()) }
    var statement by remember(profile) { mutableStateOf(profile?.northStarStatement.orEmpty()) }
    var dailyHours by remember(profile) { mutableFloatStateOf((profile?.dailyFocusHours ?: 6).toFloat()) }
    val selectedDomains = remember(profile) {
        mutableStateListOf<String>().apply {
            addAll(profile?.focusDomains.orEmpty().ifEmpty { listOf("General") })
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            try {
                val payload = exportJsonProvider()
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.toByteArray(Charsets.UTF_8))
                }
                onExportStatus("Exported Northstar backup JSON successfully.")
            } catch (e: Exception) {
                onExportStatus(e.localizedMessage ?: "Failed to export data.")
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            NorthstarCard {
                Text(
                    text = "PROFILE & NORTH STAR DIRECTION",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldAccent,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("Display Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_name_input"),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = primaryRole,
                    onValueChange = { primaryRole = it.take(80) },
                    label = { Text("Primary Role") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = statement,
                    onValueChange = { statement = it.take(280) },
                    label = { Text("North Star Statement") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Daily Focus Capacity", style = MaterialTheme.typography.titleSmall)
                    Text("${dailyHours.roundToInt()}h / day", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
                }
                Slider(
                    value = dailyHours,
                    onValueChange = { dailyHours = it },
                    valueRange = 2f..12f,
                    steps = 9,
                )
                Spacer(Modifier.height(8.dp))
                Text("Focus Domains", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NorthstarDomains.defaults.forEach { domain ->
                        val selected = domain in selectedDomains
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (selected && selectedDomains.size > 1) {
                                    selectedDomains.remove(domain)
                                } else if (!selected) {
                                    selectedDomains.add(domain)
                                }
                            },
                            label = { Text(domain) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else {
                                null
                            },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        onSaveProfile(
                            displayName,
                            primaryRole,
                            statement,
                            selectedDomains.toList(),
                            dailyHours.roundToInt(),
                        )
                    },
                    enabled = displayName.isNotBlank() && !uiState.isSavingProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_save_profile_button"),
                ) {
                    Text(if (uiState.isSavingProfile) "Saving..." else "Save Profile Changes")
                }
            }
        }

        item {
            NorthstarCard {
                Text(
                    text = "DATA OWNERSHIP & EXPORT",
                    style = MaterialTheme.typography.labelMedium,
                    color = SkyBright,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Export all saved tasks (${uiState.tasks.size}), projects (${uiState.projects.size}), goals (${uiState.goals.size}), planner blocks (${uiState.plannerBlocks.size}), captures (${uiState.captures.size}), and AI messages (${uiState.aiMessages.size}) as a portable JSON file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        exportLauncher.launch("northstar_export_${DateUtils.todayIso()}.json")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_data_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export All Data (JSON)")
                }
            }
        }

        item {
            NorthstarCard(accentBorder = CoralAlert.copy(alpha = 0.35f)) {
                Text(
                    text = "ACCOUNT & SECURITY",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = authEmail.ifBlank { "Signed in with Google" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "All records are isolated strictly to your Firebase UID under zero-trust security rules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralContainer,
                        contentColor = CoralAlert,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
fun GlobalSearchDialog(
    onSearch: (String) -> List<GlobalSearchResult>,
    onSelectDestination: (NorthstarDestination) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val results = remember(query) { onSearch(query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Global Search") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search tasks, projects, goals, blocks, captures...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_search_input"),
                )
                if (query.isBlank()) {
                    Text(
                        text = "Type a keyword to search across your entire saved Northstar workspace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (results.isEmpty()) {
                    Text(
                        text = "No saved records match \"$query\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        items(results, key = { it.id }) { item ->
                            NorthstarCard(
                                contentPadding = PaddingValues(12.dp),
                                onClick = {
                                    val dest = NorthstarDestination.entries.firstOrNull { it.route == item.targetRoute }
                                        ?: NorthstarDestination.DASHBOARD
                                    onSelectDestination(dest)
                                    onDismiss()
                                },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill(item.moduleLabel, SkyContainer, SkyBright)
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun NotificationCentreDialog(
    alerts: List<NorthstarAlert>,
    onSelectDestination: (NorthstarDestination) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Notification Centre") },
        text = {
            if (alerts.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Rounded.NotificationsNone,
                    title = "All clear",
                    description = "No overdue deadlines, blocked tasks, or urgent alerts detected in your saved records.",
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(alerts, key = { it.id }) { alert ->
                        val (bg, fg) = when (alert.severity) {
                            AlertSeverity.URGENT -> CoralContainer to CoralAlert
                            AlertSeverity.UPCOMING -> AmberContainer to AmberWarn
                            AlertSeverity.INFO -> SkyContainer to SkyBright
                        }
                        NorthstarCard(
                            accentBorder = fg.copy(alpha = 0.4f),
                            contentPadding = PaddingValues(12.dp),
                            onClick = {
                                val dest = NorthstarDestination.entries.firstOrNull { it.route == alert.targetRoute }
                                    ?: NorthstarDestination.DASHBOARD
                                onSelectDestination(dest)
                                onDismiss()
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = alert.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(6.dp))
                                StatusPill(alert.severity.name, bg, fg)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = alert.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
