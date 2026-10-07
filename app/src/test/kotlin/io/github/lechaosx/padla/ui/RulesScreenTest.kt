package io.github.lechaosx.padla.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.espresso.Espresso
import io.github.lechaosx.padla.Block
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.Schedule
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CHECK
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CONFIG
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CONTACT_OF
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.LABELS
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TOMAS
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek.SATURDAY
import java.time.LocalTime
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class RulesScreenTest {
    @get:org.junit.Rule
    val compose = createComposeRule()

    private var config by mutableStateOf(CONFIG)

    /** The rules screen, whose deletions offer Undo in its snackbar until it is tapped. */
    @Composable
    private fun Rules() {
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        RulesScreen(
            config, ScreenRenders.TUESDAY_EVENING, LABELS, 0, CHECK, { change -> config = change(config) }, CONTACT_OF, snackbar, {}, {},
            onDelete = { id ->
                val (without, deleted) = config.withoutRule(id)
                config = without
                scope.launch {
                    if (snackbar.showSnackbar("Deleted", "Undo") == SnackbarResult.ActionPerformed) config = config.withRestoredRule(deleted!!)
                }
            },
            {}, {},
        )
    }

    private fun swipeAwayAndUndo(swipe: androidx.compose.ui.test.TouchInjectionScope.() -> Unit) {
        compose.setContent { PadlaTheme { Rules() } }
        compose.onNodeWithText("+420 800 100 200").performTouchInput(swipe)
        compose.waitForIdle()
        assertEquals(CONFIG.rules.filterIndexed { i, _ -> i != 3 }, config.rules)

        compose.onNodeWithText("Undo").performClick()
        compose.waitForIdle()
        assertEquals(CONFIG.rules, config.rules)
    }

    @Test
    fun `one tap on Undo puts back a rule swiped left`() = swipeAwayAndUndo { swipeLeft() }

    @Test
    fun `one tap on Undo puts back a rule swiped right`() = swipeAwayAndUndo { swipeRight() }

    private var closed = false

    private fun editing(start: RuleDraft) {
        var draft by mutableStateOf(start)
        compose.setContent { PadlaTheme { RuleScreen(config, draft, ScreenRenders.TUESDAY_EVENING, 0, CHECK, CONTACT_OF, { draft = draft.copy(rule = it) }, {}, {}, {}, { closed = true }) } }
    }

    private val saturday = Schedule(listOf(Block(setOf(SATURDAY), listOf(Interval(LocalTime.of(10, 0), LocalTime.of(12, 0))))))

    private fun closesAtOnce(start: RuleDraft, close: () -> Unit) {
        editing(start)
        compose.onNodeWithText("Rings during working hours. Break and Overtime apply.").performClick()
        compose.waitForIdle()
        close()
        compose.waitForIdle()
        compose.onNodeWithText("Discard changes?").assertDoesNotExist()
    }

    private fun asksBeforeLosingHours(start: RuleDraft, close: () -> Unit) {
        editing(start.copy(rule = start.rule.copy(kind = CallerKind.WORK_OWN_HOURS, hours = saturday)))
        close()
        compose.waitForIdle()
        assertFalse(closed)
        compose.onNodeWithText("Discard changes?").assertIsDisplayed()

        compose.onNodeWithText("Discard").performClick()
        assertTrue(closed)
    }

    private val closeButton = { compose.onNodeWithContentDescription("Close").performClick(); Unit }
    private val backGesture = { Espresso.pressBackUnconditionally() }

    @Test
    fun `closing a rule without edited own hours discards its changes at once`() {
        val rule = CONFIG.rules[3]
        closesAtOnce(RuleDraft(rule, rule), closeButton)
        assertTrue(closed)
    }

    @Test
    fun `going back from a new rule without edited own hours discards it at once`() = closesAtOnce(RuleDraft(TOMAS, TOMAS), backGesture)

    @Test
    fun `closing a rule with edited own hours asks first`() {
        val rule = CONFIG.rules[3]
        asksBeforeLosingHours(RuleDraft(rule, rule), closeButton)
    }

    @Test
    fun `going back from a new rule with edited own hours asks first`() = asksBeforeLosingHours(RuleDraft(TOMAS, TOMAS), backGesture)

    @Test
    fun `Save is enabled only once the rule differs from the stored one`() {
        val rule = CONFIG.rules[3]
        editing(RuleDraft(rule, rule))
        compose.onNodeWithText("Save").assertIsNotEnabled()

        compose.onNodeWithText("Personal").performClick()
        compose.onNodeWithText("Save").assertIsEnabled()
    }

    @Test
    fun `Add is enabled for a new rule from the start`() {
        editing(RuleDraft(TOMAS, TOMAS))
        compose.onNodeWithText("Add").assertIsEnabled()
    }
}
