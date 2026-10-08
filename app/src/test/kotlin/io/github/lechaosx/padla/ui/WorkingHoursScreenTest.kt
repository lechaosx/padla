package io.github.lechaosx.padla.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import io.github.lechaosx.padla.Once
import io.github.lechaosx.padla.Weekly
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.HOURS
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.ONCE
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TUESDAY_MORNING
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class WorkingHoursScreenTest {
    @get:org.junit.Rule
    val compose = createComposeRule()

    private var config by mutableStateOf(HOURS)
    private val opened = mutableListOf<Long>()
    private val drafted = mutableListOf<HourDraft>()

    /** The working hours, whose deletions offer Undo in its snackbar until it is tapped. */
    @Composable
    private fun WorkingHours() {
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        WorkingHoursScreen(
            config, TUESDAY_MORNING, { change -> config = change(config) }, snackbar, opened::add, drafted::add,
            onDelete = { id ->
                val (without, deleted) = config.withoutHourRule(id)
                config = without
                scope.launch {
                    if (snackbar.showSnackbar("Deleted", "Undo") == SnackbarResult.ActionPerformed) config = config.withRestoredHourRule(deleted!!)
                }
            },
            onBack = {},
        )
    }

    private fun show() {
        compose.setContent { PadlaTheme { WorkingHours() } }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Unavailable: work calls are rejected"))
    }

    @Test
    fun `one tap on Undo puts back a rule swiped away`() {
        show()
        compose.onAllNodesWithText("Unavailable: work calls are rejected")[0].performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(HOURS.hours.drop(1), config.hours)

        compose.onNodeWithText("Undo").performClick()
        compose.waitForIdle()
        assertEquals(HOURS.hours, config.hours)
    }

    @Test
    fun `the handle's menu moves a rule down the list`() {
        show()
        compose.onNodeWithContentDescription("Move rule 1,", substring = true).performClick()
        compose.onNodeWithText("Move down").performClick()
        compose.waitForIdle()

        assertEquals(listOf(ONCE[1], ONCE[0]) + HOURS.hours.drop(2), config.hours)
    }

    @Test
    fun `tapping a rule opens it`() {
        show()
        compose.onAllNodesWithText("Unavailable: work calls are rejected")[0].performClick()

        assertEquals(listOf(ONCE[0].id), opened)
    }

    @Test
    fun `the buttons below the list open new working days and a new exception`() {
        show()
        val list = compose.onNode(hasScrollAction())
        list.performScrollToNode(hasText("Working days"))
        compose.onNodeWithText("Working days").performClick()
        compose.onNodeWithText("Exception").performClick()

        assertEquals(2, drafted.size)
        assertEquals(newWeeklyDraft(), drafted[0])
        assertTrue(drafted[1].new && drafted[1].rule.`when` !is Weekly)
    }

    @Test
    fun `only a Once rule notes where the rules above it decide otherwise, and a weekly rule does not`() {
        // An evening of overtime above a vacation, both above weekdays with a lunch pause.
        config = HOURS.copy(hours = listOf(ONCE[5], ONCE[6], HOURS.hours[7]))
        compose.setContent { PadlaTheme { WorkingHours() } }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Mon–Thu"))

        val notes = compose.onAllNodesWithText("Except ", substring = true).fetchSemanticsNodes()
        assertEquals(1, notes.size)
        compose.onNodeWithText("(rule 1)", substring = true).assertExists()
    }


    @Test
    fun `a rule edited while the list shows keeps its row and its notes`() {
        show()
        val first = ONCE[0]
        val later = first.copy(`when` = (first.`when` as Once).let { it.copy(until = it.until!!.plusHours(1)) })

        config = config.copy(hours = listOf(later) + config.hours.drop(1))
        compose.waitForIdle()

        compose.onNodeWithText("Until 1:00", substring = true).assertExists()
        compose.onAllNodesWithText("Never applies", substring = true)[0].assertExists()
    }
}
