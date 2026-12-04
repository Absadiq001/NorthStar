package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.DataExporter
import com.example.data.model.GoalItem
import com.example.data.model.NorthstarWorkspaceSnapshot
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app metadata and firebase database resource are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Northstar", context.getString(R.string.app_name))
        assertEquals("Your Life. Your Ambition. One Direction.", context.getString(R.string.app_tagline))
        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue("Expected named Firestore database ID", dbId.isNotBlank() && dbId != "(default)")
    }

    @Test
    fun `data exporter serializes actual saved workspace records to valid json`() {
        val snapshot = NorthstarWorkspaceSnapshot(
            profile = UserProfile(
                userId = "u1",
                displayName = "Abubakar",
                northStarStatement = "Build high-impact research and ventures.",
                dailyFocusHours = 6,
                onboardingCompleted = true,
            ),
            tasks = listOf(
                TaskItem(
                    id = "t1",
                    userId = "u1",
                    title = "Submit fellowship draft",
                    priority = "CRITICAL",
                    status = "TODO",
                    category = "Scholarships",
                    dueDate = "2026-12-15",
                ),
            ),
            goals = listOf(
                GoalItem(
                    id = "g1",
                    userId = "u1",
                    title = "Finish thesis chapter 3",
                    targetValue = 4,
                    currentValue = 2,
                    unit = "sections",
                ),
            ),
        )

        val jsonText = DataExporter.buildExportJson(snapshot)
        val parsed = JSONObject(jsonText)
        assertEquals("northstar.phase1.export.v1", parsed.getString("schema"))
        assertEquals("Abubakar", parsed.getJSONObject("profile").getString("displayName"))
        assertEquals(1, parsed.getJSONArray("tasks").length())
        assertEquals("Submit fellowship draft", parsed.getJSONArray("tasks").getJSONObject(0).getString("title"))
        assertEquals(0, parsed.getJSONArray("projects").length())
        assertEquals(1, parsed.getJSONArray("goals").length())
    }
}
