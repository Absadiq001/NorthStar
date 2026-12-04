package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TaskPriority(val label: String, val weight: Int) {
    CRITICAL("Critical", 4),
    HIGH("High", 3),
    MEDIUM("Medium", 2),
    LOW("Low", 1);

    companion object {
        fun fromRaw(raw: String): TaskPriority =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class TaskStatus(val label: String) {
    TODO("To Do"),
    IN_PROGRESS("In Progress"),
    BLOCKED("Blocked"),
    DONE("Done");

    companion object {
        fun fromRaw(raw: String): TaskStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TODO
    }
}

enum class TaskRecurrence(val label: String) {
    NONE("One-time"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly");

    companion object {
        fun fromRaw(raw: String): TaskRecurrence =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class ProjectStatus(val label: String) {
    ACTIVE("Active"),
    ON_HOLD("On Hold"),
    COMPLETED("Completed"),
    ARCHIVED("Archived");

    companion object {
        fun fromRaw(raw: String): ProjectStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class GoalHorizon(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    QUARTERLY("Quarterly"),
    YEARLY("Yearly");

    companion object {
        fun fromRaw(raw: String): GoalHorizon =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: QUARTERLY
    }
}

enum class GoalStatus(val label: String) {
    ACTIVE("Active"),
    ACHIEVED("Achieved"),
    PAUSED("Paused");

    companion object {
        fun fromRaw(raw: String): GoalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class BlockType(val label: String) {
    DEEP_WORK("Deep Work"),
    RESEARCH("Research"),
    ADMIN("Admin"),
    MEETING("Meeting"),
    HABIT("Routine"),
    RECOVERY("Recovery");

    companion object {
        fun fromRaw(raw: String): BlockType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEEP_WORK
    }
}

enum class CaptureType(val label: String) {
    IDEA("Idea"),
    NOTE("Note"),
    VOICE_TRANSCRIPT("Voice Transcript");

    companion object {
        fun fromRaw(raw: String): CaptureType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NOTE
    }
}

object NorthstarDomains {
    val defaults = listOf(
        "General",
        "Research",
        "Career",
        "Scholarships",
        "Business",
        "Finance",
        "Personal",
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val northStarStatement: String = "",
    val primaryRole: String = "",
    val focusDomains: List<String> = emptyList(),
    val dailyFocusHours: Int = 6,
    val onboardingCompleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val status: String = TaskStatus.TODO.name,
    val category: String = "General",
    val dueDate: String = "",
    val recurrence: String = TaskRecurrence.NONE.name,
    val projectId: String = "",
    val goalId: String = "",
    val estimatedMinutes: Int = 30,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val priorityEnum: TaskPriority get() = TaskPriority.fromRaw(priority)
    val statusEnum: TaskStatus get() = TaskStatus.fromRaw(status)
    val recurrenceEnum: TaskRecurrence get() = TaskRecurrence.fromRaw(recurrence)
}

@Keep
@IgnoreExtraProperties
data class ProjectItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val summary: String = "",
    val domain: String = "General",
    val status: String = ProjectStatus.ACTIVE.name,
    val targetDate: String = "",
    val progressPercent: Int = 0,
    val nextAction: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: ProjectStatus get() = ProjectStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class GoalItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val domain: String = "General",
    val horizon: String = GoalHorizon.QUARTERLY.name,
    val status: String = GoalStatus.ACTIVE.name,
    val targetDate: String = "",
    val targetValue: Int = 100,
    val currentValue: Int = 0,
    val unit: String = "%",
    val milestones: List<String> = emptyList(),
    val completedMilestones: List<String> = emptyList(),
    val habitStreakDays: Int = 0,
    val lastCheckInDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val horizonEnum: GoalHorizon get() = GoalHorizon.fromRaw(horizon)
    val statusEnum: GoalStatus get() = GoalStatus.fromRaw(status)
    val progressFraction: Float
        get() = if (targetValue <= 0) 0f else (currentValue.toFloat() / targetValue.toFloat()).coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class PlannerBlock(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val startMinutes: Int = 540,
    val durationMinutes: Int = 60,
    val title: String = "",
    val blockType: String = BlockType.DEEP_WORK.name,
    val linkedTaskId: String = "",
    val notes: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val blockTypeEnum: BlockType get() = BlockType.fromRaw(blockType)
    val endMinutes: Int get() = (startMinutes + durationMinutes).coerceAtMost(1439)
}

@Keep
@IgnoreExtraProperties
data class CaptureItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val captureType: String = CaptureType.NOTE.name,
    val tags: List<String> = emptyList(),
    val processed: Boolean = false,
    val linkedTaskId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val captureTypeEnum: CaptureType get() = CaptureType.fromRaw(captureType)
}

@Keep
@IgnoreExtraProperties
data class ChiefOfStaffMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val content: String = "",
    val contextSnapshot: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class NorthstarWorkspaceSnapshot(
    val profile: UserProfile? = null,
    val tasks: List<TaskItem> = emptyList(),
    val projects: List<ProjectItem> = emptyList(),
    val goals: List<GoalItem> = emptyList(),
    val plannerBlocks: List<PlannerBlock> = emptyList(),
    val captures: List<CaptureItem> = emptyList(),
    val aiMessages: List<ChiefOfStaffMessage> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
    val focusRules: List<AppRestrictionRule> = emptyList(),
    val focusSchedules: List<FocusSchedule> = emptyList(),
)

enum class AlertSeverity { URGENT, UPCOMING, INFO }

data class NorthstarAlert(
    val id: String,
    val title: String,
    val subtitle: String,
    val severity: AlertSeverity,
    val targetRoute: String,
)

data class GlobalSearchResult(
    val id: String,
    val title: String,
    val subtitle: String,
    val moduleLabel: String,
    val targetRoute: String,
)
