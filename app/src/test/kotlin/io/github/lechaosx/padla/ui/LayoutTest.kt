package io.github.lechaosx.padla.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Once
import io.github.lechaosx.padla.Weekly
import io.github.lechaosx.padla.withNumber
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CHECK
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CONFIG
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CONTACT_OF
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.HOURS
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.LABELS
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.MANY_RULES
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.NEW_SIM
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.SETUP
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TUESDAY_MORNING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Config as Robolectric

/** Messages never move the controls being used, and the large title collapses only while the content can scroll. */
@RunWith(RobolectricTestRunner::class)
// Native graphics measure text as a phone does, so that messages wrap.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class LayoutTest {
    @get:org.junit.Rule
    val compose = createComposeRule()

    private fun y(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    @Test
    fun `the status line keeps two lines whatever it says, so nothing below it moves`() {
        var outcome by mutableStateOf(Outcome("Work calls ring.", warning = false))
        compose.setContent { PadlaTheme { Column { StatusLine(outcome); Text("Below") } } }
        val before = y("Below")

        outcome = Outcome("Never reached: rule 1, Jana Nováková, matches these callers first, so this one never decides.", warning = true)
        compose.waitForIdle()

        assertEquals(before, y("Below"))
    }

    @Test
    fun `an exception's controls stay in place when its outcome turns into a warning`() {
        var draft by mutableStateOf(CONFIG.newOnceDraft(TUESDAY_MORNING))
        compose.setContent { PadlaTheme { HourRuleScreen(CONFIG, draft, TUESDAY_MORNING, {}, {}, {}, {}) } }
        val before = listOf(y("Effect"), y("When"), y("Whole days"))

        draft = draft.copy(rule = draft.rule.copy(`when` = (draft.rule.`when` as Once).let { it.copy(until = it.from) }))
        compose.waitForIdle()

        compose.onNodeWithText("The end must come after the start and after now.", substring = true).assertExists()
        assertEquals(before, listOf(y("Effect"), y("When"), y("Whole days")))
    }

    @Test
    fun `working days' controls stay in place when their outcome turns into a warning`() {
        var draft by mutableStateOf(HOURS.hourDraft(HOURS.hours[7], TUESDAY_MORNING))
        compose.setContent { PadlaTheme { HourRuleScreen(HOURS, draft, TUESDAY_MORNING, {}, {}, {}, {}) } }
        val before = listOf(y("Days"), y("Hours"), y("Add hours"))

        draft = draft.copy(rule = draft.rule.copy(`when` = (draft.rule.`when` as Weekly).copy(days = emptySet())))
        compose.waitForIdle()

        compose.onNodeWithText("Choose at least one day.", substring = true).assertExists()
        assertEquals(before, listOf(y("Days"), y("Hours"), y("Add hours")))
    }

    @Test
    fun `a new SIM's screen stays in place when it gets a role and a number`() {
        var config by mutableStateOf(CONFIG)
        compose.setContent { PadlaTheme { SimScreen(config, SETUP.sims + NEW_SIM, NEW_SIM.subId, { config = it(config) }, {}) } }
        fun roles() = listOf(y("Personal"), y("Work"), y("Mixed"))
        val before = listOf(y("Enter this SIM's number")) + roles()

        compose.onNodeWithText("Work").performClick()
        compose.waitForIdle()
        assertEquals(before, listOf(y("Enter this SIM's number")) + roles())

        config = config.withNumber(NEW_SIM.subId, "+420 605 333 444", NEW_SIM)
        compose.waitForIdle()
        assertEquals(before, listOf(y("Edit this SIM's number")) + roles())
    }

    private fun dragUp() {
        compose.onRoot().performTouchInput { swipeUp(startY = centerY, endY = centerY - 400f) }
    }

    @Test
    fun `short lists keep the title expanded and stay in place when dragged`() {
        compose.setContent {
            PadlaTheme { WorkingHoursScreen(Config(), TUESDAY_MORNING, {}, remember { SnackbarHostState() }, {}, {}, {}, {}) }
        }
        val before = y("The first rule that covers a moment decides.")

        dragUp()
        compose.waitForIdle()

        assertEquals(before, y("The first rule that covers a moment decides."))
    }

    @Test
    fun `a short list of callers stays in place when dragged`() {
        compose.setContent {
            PadlaTheme { RulesScreen(CONFIG.copy(rules = CONFIG.rules.take(1)), TUESDAY_MORNING, LABELS, 0, CHECK, {}, CONTACT_OF, remember { SnackbarHostState() }, {}, {}, {}, {}, {}) }
        }
        val before = y("The first rule that matches a caller decides.")

        dragUp()
        compose.waitForIdle()

        assertEquals(before, y("The first rule that matches a caller decides."))
    }

    @Test
    fun `content just taller than the screen collapses the title when dragged up and expands it again when dragged down`() {
        // Taller than the screen below the expanded title, shorter than below the collapsed one.
        compose.setContent { PadlaTheme { ScreenScaffold("Title", {}) { item { Text("Top", Modifier.fillMaxWidth().height(780.dp)) } } } }
        val top = y("Top")

        compose.onRoot().performTouchInput { swipeUp(startY = centerY, endY = centerY - 500f) }
        compose.waitForIdle()
        assertTrue(y("Top") < top)

        compose.onRoot().performTouchInput { swipeDown(startY = centerY - 300f, endY = centerY + 500f) }
        compose.waitForIdle()
        assertEquals(top, y("Top"))
    }

    @Test
    fun `long lists scroll and collapse the title when dragged`() {
        compose.setContent {
            PadlaTheme { RulesScreen(CONFIG.copy(rules = MANY_RULES), TUESDAY_MORNING, LABELS, 0, CHECK, {}, CONTACT_OF, remember { SnackbarHostState() }, {}, {}, {}, {}, {}) }
        }
        val before = y("+420 777 000 105")

        dragUp()
        compose.waitForIdle()

        assertTrue(y("+420 777 000 105") < before)
    }
}
