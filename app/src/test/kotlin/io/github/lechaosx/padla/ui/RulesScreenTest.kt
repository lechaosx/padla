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
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.Weekly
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
    private var saved = false

    private fun editing(start: RuleDraft) {
        var draft by mutableStateOf(start)
        compose.setContent { PadlaTheme { RuleScreen(config, draft, ScreenRenders.TUESDAY_EVENING, 0, CHECK, CONTACT_OF, { draft = draft.copy(rule = it) }, {}, { saved = true }, {}, { closed = true }) } }
    }

    private val blocked = CONFIG.rules[3]
    private val saturday = listOf(Weekly(setOf(SATURDAY), listOf(Interval(LocalTime.of(10, 0), LocalTime.of(12, 0)))))
    private val closeButton = { compose.onNodeWithContentDescription("Close").performClick(); Unit }
    private val backGesture = { Espresso.pressBackUnconditionally() }

    private fun asks(title: String, close: () -> Unit) {
        close()
        compose.waitForIdle()
        assertFalse(closed)
        compose.onNodeWithText(title).assertIsDisplayed()
    }

    private fun closesAtOnce() {
        closeButton()
        compose.waitForIdle()
        assertTrue(closed)
    }

    @Test
    fun `closing a new rule asks first, also untouched`() {
        editing(RuleDraft(TOMAS, TOMAS))
        asks("Discard new rule?", closeButton)
    }

    @Test
    fun `going back from a new rule asks first, also untouched`() {
        editing(RuleDraft(TOMAS, TOMAS))
        asks("Discard new rule?", backGesture)
    }

    @Test
    fun `closing a rule with any change asks first`() {
        editing(RuleDraft(blocked, blocked))
        compose.onNodeWithText("Always rings.").performClick()
        asks("Discard changes?", closeButton)
    }

    @Test
    fun `going back from a rule with edited own hours asks first`() {
        editing(RuleDraft(blocked, blocked.copy(kind = CallerKind.WORK_OWN_HOURS, hours = saturday)))
        asks("Discard changes?", backGesture)
    }

    @Test
    fun `closing an unchanged rule closes at once`() {
        editing(RuleDraft(blocked, blocked))
        closesAtOnce()
    }

    @Test
    fun `closing a rule changed and changed back closes at once`() {
        editing(RuleDraft(blocked, blocked))
        compose.onNodeWithText("Always rings.").performClick()
        compose.onNodeWithText("A work caller you don't want to talk to. Never rings.").performClick()
        compose.waitForIdle()
        closesAtOnce()
    }

    @Test
    fun `Discard closes without storing the rule`() {
        editing(RuleDraft(TOMAS, TOMAS))
        asks("Discard new rule?", closeButton)

        compose.onNodeWithText("Discard").performClick()
        assertTrue(closed)
        assertFalse(saved)
    }

    @Test
    fun `Back after Add does not ask while the editor leaves`() {
        editing(RuleDraft(TOMAS, TOMAS))
        compose.onNodeWithText("Add").performClick()
        compose.waitForIdle()
        assertTrue(saved)

        backGesture()
        compose.waitForIdle()
        compose.onNodeWithText("Discard new rule?").assertDoesNotExist()
    }

    @Test
    fun `Keep editing stays with the changes`() {
        editing(RuleDraft(blocked, blocked))
        compose.onNodeWithText("Always rings.").performClick()
        asks("Discard changes?", closeButton)

        compose.onNodeWithText("Keep editing").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Discard changes?").assertDoesNotExist()
        assertFalse(closed)
        compose.onNodeWithText("Save").assertIsEnabled()
    }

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
