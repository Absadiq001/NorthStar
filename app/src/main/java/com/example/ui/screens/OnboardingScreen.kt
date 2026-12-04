package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.NorthstarDomains
import com.example.data.model.UserProfile
import com.example.ui.components.NorthstarCard
import com.example.ui.components.NorthstarEmblemBadge
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialDisplayName: String,
    initialProfile: UserProfile?,
    isSaving: Boolean,
    onCompleteOnboarding: (
        displayName: String,
        primaryRole: String,
        northStarStatement: String,
        focusDomains: List<String>,
        dailyFocusHours: Int,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    var displayName by remember(initialProfile, initialDisplayName) {
        mutableStateOf(initialProfile?.displayName?.ifBlank { initialDisplayName } ?: initialDisplayName)
    }
    var primaryRole by remember(initialProfile) {
        mutableStateOf(initialProfile?.primaryRole.orEmpty())
    }
    var northStarStatement by remember(initialProfile) {
        mutableStateOf(initialProfile?.northStarStatement.orEmpty())
    }
    val selectedDomains = remember(initialProfile) {
        mutableStateListOf<String>().apply {
            val saved = initialProfile?.focusDomains.orEmpty()
            if (saved.isNotEmpty()) addAll(saved) else addAll(listOf("Research", "Career", "Personal"))
        }
    }
    var dailyFocusHours by remember(initialProfile) {
        mutableFloatStateOf((initialProfile?.dailyFocusHours ?: 6).toFloat())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NavyVoid)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            NorthstarEmblemBadge()

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "COMMAND CALIBRATION",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldAccent,
                )
                Text(
                    text = "Configure your Northstar",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Establish your personal direction and realistic daily focus budget. Your AI Chief of Staff uses this profile to ground every briefing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            NorthstarCard {
                Text(
                    text = "Identity & Direction",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("Your Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_name_input"),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = primaryRole,
                    onValueChange = { primaryRole = it.take(80) },
                    label = { Text("Primary Role / Focus") },
                    placeholder = { Text("e.g., Graduate Researcher, Engineer & Founder") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_role_input"),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = northStarStatement,
                    onValueChange = { northStarStatement = it.take(280) },
                    label = { Text("North Star Statement") },
                    placeholder = { Text("What is the single guiding direction for this season of your life?") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_statement_input"),
                )
            }

            NorthstarCard {
                Text(
                    text = "Active Life Domains",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Select the arenas you are actively steering.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NorthstarDomains.defaults.forEach { domain ->
                        val isSelected = domain in selectedDomains
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected && selectedDomains.size > 1) {
                                    selectedDomains.remove(domain)
                                } else if (!isSelected) {
                                    selectedDomains.add(domain)
                                }
                            },
                            label = { Text(domain) },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else {
                                null
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SkyContainer,
                                selectedLabelColor = SkyBright,
                                selectedLeadingIconColor = SkyBright,
                            ),
                            modifier = Modifier.testTag("onboarding_domain_${domain.lowercase()}"),
                        )
                    }
                }
            }

            NorthstarCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Realistic Daily Deep-Focus Budget",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Used by Daily Planner & AI Chief of Staff to prevent over-scheduling.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "${dailyFocusHours.roundToInt()}h / day",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldAccent,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Slider(
                    value = dailyFocusHours,
                    onValueChange = { dailyFocusHours = it },
                    valueRange = 2f..12f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = SkyBright,
                        activeTrackColor = SkyBright,
                    ),
                    modifier = Modifier.testTag("onboarding_hours_slider"),
                )
            }

            Button(
                onClick = {
                    onCompleteOnboarding(
                        displayName,
                        primaryRole,
                        northStarStatement,
                        selectedDomains.toList(),
                        dailyFocusHours.roundToInt(),
                    )
                },
                enabled = displayName.isNotBlank() && !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("complete_onboarding_button"),
                shape = MaterialTheme.shapes.medium,
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Saving profile...")
                } else {
                    Text(
                        text = "Enter Command Centre",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
