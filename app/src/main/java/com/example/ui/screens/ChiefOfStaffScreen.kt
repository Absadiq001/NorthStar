package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.model.ChiefOfStaffMessage
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.NorthstarCard
import com.example.ui.state.AiStreamState
import com.example.ui.state.NorthstarUiState
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavySurface
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer

private val EXECUTIVE_PROMPTS = listOf(
    "Daily Briefing" to "Give me my daily briefing based strictly on my saved tasks, goals, projects, and today's planner blocks. Separate Known Facts, Assumptions/Gaps, and Top 3 Recommended Actions.",
    "Prioritize Today" to "Review my open tasks and daily focus budget. Recommend the exact order I should execute today and identify what should be deferred.",
    "Goal Alignment Audit" to "Audit my active goals and projects against my current task list. Highlight any active goal that has zero supporting tasks or stalled progress.",
    "Realistic Schedule" to "Propose a realistic time-blocked schedule for today within my daily focus hours using only my actual open tasks and existing planner blocks.",
)

@Composable
fun ChiefOfStaffScreen(
    uiState: NorthstarUiState,
    provenanceSummary: String,
    onSendPrompt: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var inputText by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val isBusy = uiState.aiStreamState is AiStreamState.Thinking ||
        uiState.aiStreamState is AiStreamState.Streaming

    LaunchedEffect(uiState.aiMessages.size, uiState.aiStreamState) {
        val total = uiState.aiMessages.size + if (isBusy) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Live Grounded Context Provenance Strip
        Surface(
            color = NavySurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FACT-GROUNDED CONTEXT",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent,
                    )
                    Text(
                        text = provenanceSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (uiState.aiMessages.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("clear_ai_history_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "Clear AI conversation",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Quick Executive Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EXECUTIVE_PROMPTS.forEach { (label, prompt) ->
                AssistChip(
                    onClick = { if (!isBusy) onSendPrompt(prompt) },
                    enabled = !isBusy,
                    label = { Text(label) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = SkyBright,
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = NavyElevated,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.testTag("chief_prompt_${label.lowercase().replace(" ", "_")}"),
                )
            }
        }

        // Conversation Stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("chief_messages_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (uiState.aiMessages.isEmpty() && !isBusy) {
                item {
                    NorthstarCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        accentBorder = GoldAccent.copy(alpha = 0.35f),
                        contentPadding = PaddingValues(20.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = "AI Chief of Staff Ready",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Ask me to synthesize your day, reprioritize open tasks, audit goal alignment, or design a realistic schedule. Every response cites only your saved Northstar records and explicitly flags missing data instead of guessing.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            items(uiState.aiMessages, key = { it.id }) { msg ->
                MessageBubble(message = msg)
            }

            when (val stream = uiState.aiStreamState) {
                is AiStreamState.Thinking -> {
                    item {
                        Surface(
                            color = NavySurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SkyBright.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = SkyBright,
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = "Analyzing your saved Northstar records...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkyBright,
                                )
                            }
                        }
                    }
                }
                is AiStreamState.Streaming -> {
                    item {
                        MessageBubble(
                            message = ChiefOfStaffMessage(
                                role = "ASSISTANT",
                                content = stream.partialText,
                                contextSnapshot = "Streaming live briefing...",
                            ),
                        )
                    }
                }
                is AiStreamState.Error -> {
                    item {
                        ErrorStateBanner(message = stream.message)
                    }
                }
                is AiStreamState.Idle -> Unit
            }
        }

        // Message Composer Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NavySurface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it.take(2000) },
                placeholder = { Text("Ask Chief of Staff to plan, prioritize, or review...") },
                maxLines = 4,
                modifier = Modifier
                    .weight(1f)
                    .testTag("chief_input_field"),
            )
            Surface(
                color = if (inputText.isNotBlank() && !isBusy) SkyBright else NavyElevated,
                shape = RoundedCornerShape(14.dp),
            ) {
                IconButton(
                    onClick = {
                        val toSend = inputText.trim()
                        if (toSend.isNotEmpty() && !isBusy) {
                            inputText = ""
                            onSendPrompt(toSend)
                        }
                    },
                    enabled = inputText.isNotBlank() && !isBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chief_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send prompt to AI Chief of Staff",
                        tint = if (inputText.isNotBlank() && !isBusy) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }

    if (showClearDialog) {
        ConfirmDeleteDialog(
            title = "Clear Conversation",
            message = "Delete all saved AI Chief of Staff messages? Your tasks, goals, and projects will remain untouched.",
            onConfirm = {
                onClearHistory()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false },
        )
    }
}

@Composable
private fun MessageBubble(message: ChiefOfStaffMessage) {
    val isUser = message.role == "USER"
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Surface(
            color = if (isUser) SkyContainer else NavySurface,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp,
            ),
            border = BorderStroke(
                1.dp,
                if (isUser) SkyBright.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.88f else 0.96f),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!isUser) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = if (isUser) "YOU" else "CHIEF OF STAFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) SkyBright else GoldAccent,
                    )
                }
                Spacer(Modifier.height(6.dp))
                if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    FormattedBriefingContent(rawText = message.content)
                }
                if (!isUser && message.contextSnapshot.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = GoldContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = message.contextSnapshot,
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private val HEADING_REGEX = Regex("^#{1,6}\\s*(.+)$")
private val DIVIDER_REGEX = Regex("^[-*_]{3,}$")
private val BULLET_REGEX = Regex("^(?:[-*•])\\s+(.+)$")
private val NUMBERED_REGEX = Regex("^(\\d+)[.)]\\s+(.+)$")
private val STANDALONE_BOLD_REGEX = Regex("^\\*\\*(.+)\\*\\*:?$")
private val KNOWN_SECTION_TITLES = setOf(
    "known facts",
    "assumptions & data gaps",
    "assumptions and data gaps",
    "assumptions / gaps",
    "assumptions/gaps",
    "recommended actions",
    "top 3 recommended actions",
    "next steps",
    "summary",
    "daily briefing",
)

@Composable
private fun FormattedBriefingContent(rawText: String) {
    val lines = remember(rawText) { rawText.replace("\r\n", "\n").split("\n") }
    val emphasisColor = MaterialTheme.colorScheme.onBackground

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEachIndexed { index, rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (index > 0 && index < lines.lastIndex) {
                    Spacer(Modifier.height(2.dp))
                }
                return@forEachIndexed
            }

            // 1. Horizontal dividers (---, ***, ___)
            if (DIVIDER_REGEX.matches(trimmed)) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
                return@forEachIndexed
            }

            // 2. Markdown headings (#, ##, ###) or standalone bold/plain section headers
            val headingMatch = HEADING_REGEX.matchEntire(trimmed)
            val boldHeaderMatch = STANDALONE_BOLD_REGEX.matchEntire(trimmed)
            val normalizedPlain = trimmed.trimEnd(':').lowercase()
            val isPlainSectionHeader = normalizedPlain in KNOWN_SECTION_TITLES

            if (headingMatch != null || boldHeaderMatch != null || isPlainSectionHeader) {
                val headingText = (headingMatch?.groupValues?.get(1)
                    ?: boldHeaderMatch?.groupValues?.get(1)
                    ?: trimmed.trimEnd(':'))
                    .replace("**", "")
                    .replace("*", "")
                    .replace("#", "")
                    .trim()
                if (headingText.isNotEmpty()) {
                    if (index > 0) Spacer(Modifier.height(4.dp))
                    Text(
                        text = headingText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = GoldAccent,
                    )
                }
                return@forEachIndexed
            }

            // 3. Bullet list items (- , * , • )
            val bulletMatch = BULLET_REGEX.matchEntire(trimmed)
            if (bulletMatch != null) {
                val body = bulletMatch.groupValues[1]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = SkyBright,
                    )
                    Text(
                        text = buildCleanInlineText(body, emphasisColor),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
                return@forEachIndexed
            }

            // 4. Numbered list items (1. , 2) )
            val numberedMatch = NUMBERED_REGEX.matchEntire(trimmed)
            if (numberedMatch != null) {
                val number = numberedMatch.groupValues[1]
                val body = numberedMatch.groupValues[2]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = "$number.",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = GoldAccent,
                    )
                    Text(
                        text = buildCleanInlineText(body, emphasisColor),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
                return@forEachIndexed
            }

            // 5. Standard paragraph with clean inline emphasis
            Text(
                text = buildCleanInlineText(trimmed, emphasisColor),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private fun buildCleanInlineText(
    input: String,
    emphasisColor: androidx.compose.ui.graphics.Color,
): AnnotatedString {
    val cleaned = input
        .replace(Regex("^#+\\s*"), "")
        .replace("`", "")
    return buildAnnotatedString {
        var i = 0
        while (i < cleaned.length) {
            if (i + 1 < cleaned.length && cleaned[i] == '*' && cleaned[i + 1] == '*') {
                val end = cleaned.indexOf("**", startIndex = i + 2)
                if (end != -1) {
                    val boldSegment = cleaned.substring(i + 2, end)
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = emphasisColor)) {
                        append(boldSegment)
                    }
                    i = end + 2
                    continue
                } else {
                    i += 2
                    continue
                }
            }
            if (cleaned[i] == '*') {
                val end = cleaned.indexOf('*', startIndex = i + 1)
                if (end != -1 && end > i + 1) {
                    append(cleaned.substring(i + 1, end))
                    i = end + 1
                    continue
                } else {
                    i += 1
                    continue
                }
            }
            append(cleaned[i])
            i += 1
        }
    }
}

