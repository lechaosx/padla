package io.github.lechaosx.padla.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import io.github.lechaosx.padla.once
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CONFIG
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.HOURS
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TUESDAY_MORNING
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class HourRuleScreenTest {
    @get:org.junit.Rule
    val compose = createComposeRule()

    private var closed = false
    private var saved = false

    private fun editing(start: HourDraft) {
        var draft by mutableStateOf(start)
        compose.setContent { PadlaTheme { HourRuleScreen(HOURS, draft, TUESDAY_MORNING, { draft = it }, { saved = true }, {}, { closed = true }) } }
    }

    private val exception = HOURS.hourDraft(HOURS.hours[3], TUESDAY_MORNING)
    private val workingDays = HOURS.hourDraft(HOURS.hours[7], TUESDAY_MORNING)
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

    /** Chooses the effect [exception] does not have. */
    private fun switchEffect() {
        compose.onNodeWithText(if (exception.rule.once!!.available) "Unavailable" else "Available").performClick()
        compose.waitForIdle()
    }

    @Test
    fun `closing new working days asks first, also untouched`() {
        editing(newWeeklyDraft())
        asks("Discard new working days?", closeButton)
    }

    @Test
    fun `going back from a new exception asks first, also untouched`() {
        editing(CONFIG.newOnceDraft(TUESDAY_MORNING))
        asks("Discard new exception?", backGesture)
    }

    @Test
    fun `closing an exception with only its effect changed asks first`() {
        editing(exception)
        switchEffect()
        asks("Discard changes?", closeButton)
    }

    @Test
    fun `going back from an exception with only its effect changed asks first`() {
        editing(exception)
        switchEffect()
        asks("Discard changes?", backGesture)
    }

    @Test
    fun `closing unchanged working days closes at once`() {
        editing(workingDays)
        closesAtOnce()
    }

    @Test
    fun `closing working days with a day toggled and toggled back closes at once`() {
        editing(workingDays)
        compose.onNodeWithContentDescription("Saturday").performClick()
        compose.onNodeWithContentDescription("Saturday").performClick()
        compose.waitForIdle()
        closesAtOnce()
    }

    @Test
    fun `Discard closes without storing the rule`() {
        editing(newWeeklyDraft())
        asks("Discard new working days?", closeButton)

        compose.onNodeWithText("Discard").performClick()
        assertTrue(closed)
        assertFalse(saved)
    }

    @Test
    fun `Back after Discard does not ask again while the editor leaves`() {
        editing(newWeeklyDraft())
        asks("Discard new working days?", closeButton)
        compose.onNodeWithText("Discard").performClick()
        compose.waitForIdle()

        backGesture()
        compose.waitForIdle()
        compose.onNodeWithText("Discard new working days?").assertDoesNotExist()
    }

    @Test
    fun `Keep editing stays with the changes`() {
        editing(exception)
        switchEffect()
        asks("Discard changes?", closeButton)

        compose.onNodeWithText("Keep editing").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Discard changes?").assertDoesNotExist()
        assertFalse(closed)
        compose.onNodeWithText("Save").assertIsEnabled()
    }
}
