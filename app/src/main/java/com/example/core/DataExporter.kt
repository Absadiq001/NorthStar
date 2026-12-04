package com.example.core

import com.example.data.model.NorthstarWorkspaceSnapshot
import org.json.JSONArray
import org.json.JSONObject

object DataExporter {
    fun buildExportJson(snapshot: NorthstarWorkspaceSnapshot): String {
        val root = JSONObject()
        root.put("schema", "northstar.phase1.export.v1")
        root.put("exportedAtDate", DateUtils.todayIso())

        snapshot.profile?.let { profile ->
            root.put(
                "profile",
                JSONObject().apply {
                    put("displayName", profile.displayName)
                    put("email", profile.email)
                    put("primaryRole", profile.primaryRole)
                    put("northStarStatement", profile.northStarStatement)
                    put("dailyFocusHours", profile.dailyFocusHours)
                    put("focusDomains", JSONArray(profile.focusDomains))
                    put("onboardingCompleted", profile.onboardingCompleted)
                },
            )
        }

        root.put(
            "tasks",
            JSONArray().apply {
                snapshot.tasks.forEach { t ->
                    put(
                        JSONObject().apply {
                            put("id", t.id)
                            put("title", t.title)
                            put("description", t.description)
                            put("priority", t.priority)
                            put("status", t.status)
                            put("category", t.category)
                            put("dueDate", t.dueDate)
                            put("recurrence", t.recurrence)
                            put("projectId", t.projectId)
                            put("goalId", t.goalId)
                            put("estimatedMinutes", t.estimatedMinutes)
                        },
                    )
                }
            },
        )

        root.put(
            "projects",
            JSONArray().apply {
                snapshot.projects.forEach { p ->
                    put(
                        JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("summary", p.summary)
                            put("domain", p.domain)
                            put("status", p.status)
                            put("targetDate", p.targetDate)
                            put("progressPercent", p.progressPercent)
                            put("nextAction", p.nextAction)
                        },
                    )
                }
            },
        )

        root.put(
            "goals",
            JSONArray().apply {
                snapshot.goals.forEach { g ->
                    put(
                        JSONObject().apply {
                            put("id", g.id)
                            put("title", g.title)
                            put("description", g.description)
                            put("domain", g.domain)
                            put("horizon", g.horizon)
                            put("status", g.status)
                            put("targetDate", g.targetDate)
                            put("currentValue", g.currentValue)
                            put("targetValue", g.targetValue)
                            put("unit", g.unit)
                            put("milestones", JSONArray(g.milestones))
                            put("completedMilestones", JSONArray(g.completedMilestones))
                            put("habitStreakDays", g.habitStreakDays)
                            put("lastCheckInDate", g.lastCheckInDate)
                        },
                    )
                }
            },
        )

        root.put(
            "plannerBlocks",
            JSONArray().apply {
                snapshot.plannerBlocks.forEach { b ->
                    put(
                        JSONObject().apply {
                            put("id", b.id)
                            put("date", b.date)
                            put("startMinutes", b.startMinutes)
                            put("durationMinutes", b.durationMinutes)
                            put("title", b.title)
                            put("blockType", b.blockType)
                            put("linkedTaskId", b.linkedTaskId)
                            put("notes", b.notes)
                            put("completed", b.completed)
                        },
                    )
                }
            },
        )

        root.put(
            "captures",
            JSONArray().apply {
                snapshot.captures.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("title", c.title)
                            put("content", c.content)
                            put("captureType", c.captureType)
                            put("tags", JSONArray(c.tags))
                            put("processed", c.processed)
                            put("linkedTaskId", c.linkedTaskId)
                        },
                    )
                }
            },
        )

        root.put(
            "aiMessages",
            JSONArray().apply {
                snapshot.aiMessages.forEach { m ->
                    put(
                        JSONObject().apply {
                            put("id", m.id)
                            put("role", m.role)
                            put("content", m.content)
                            put("contextSnapshot", m.contextSnapshot)
                        },
                    )
                }
            },
        )

        root.put(
            "focusSessions",
            JSONArray().apply {
                snapshot.focusSessions.forEach { s ->
                    put(
                        JSONObject().apply {
                            put("id", s.id)
                            put("title", s.title)
                            put("preset", s.preset)
                            put("focusMinutes", s.focusMinutes)
                            put("actualSeconds", s.actualSeconds)
                            put("date", s.date)
                            put("linkedTaskId", s.linkedTaskId)
                            put("completed", s.completed)
                            put("notes", s.notes)
                        },
                    )
                }
            },
        )

        root.put(
            "focusRules",
            JSONArray().apply {
                snapshot.focusRules.forEach { r ->
                    put(
                        JSONObject().apply {
                            put("id", r.id)
                            put("packageName", r.packageName)
                            put("appLabel", r.appLabel)
                            put("category", r.category)
                            put("dailyLimitMinutes", r.dailyLimitMinutes)
                            put("blockDuringFocus", r.blockDuringFocus)
                            put("requireIntentionPause", r.requireIntentionPause)
                            put("pauseSeconds", r.pauseSeconds)
                            put("hiddenFromHome", r.hiddenFromHome)
                            put("pinnedEssential", r.pinnedEssential)
                            put("blockedAttempts", r.blockedAttempts)
                        },
                    )
                }
            },
        )

        root.put(
            "focusSchedules",
            JSONArray().apply {
                snapshot.focusSchedules.forEach { sc ->
                    put(
                        JSONObject().apply {
                            put("id", sc.id)
                            put("name", sc.name)
                            put("startMinutes", sc.startMinutes)
                            put("endMinutes", sc.endMinutes)
                            put("daysOfWeek", JSONArray(sc.daysOfWeek))
                            put("strictMode", sc.strictMode)
                            put("autoDnd", sc.autoDnd)
                            put("enabled", sc.enabled)
                        },
                    )
                }
            },
        )

        return root.toString(2)
    }
}
