package io.github.lechaosx.padla.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import io.github.lechaosx.padla.ScreenedCall
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.JOURNAL
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TUESDAY_EVENING
import io.github.lechaosx.padla.withCalls
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class CallsScreenTest {
    @get:org.junit.Rule
    val compose = createComposeRule()

    private var journal by mutableStateOf(JOURNAL)

    /** The rejected calls, whose deletions offer Undo in their snackbar until it is tapped. */
    @Composable
    private fun Calls() {
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        fun delete(calls: List<ScreenedCall>) {
            journal = journal.copy(calls = journal.calls - calls.toSet())
            scope.launch { if (snackbar.showSnackbar("Deleted", "Undo") == SnackbarResult.ActionPerformed) journal = journal.withCalls(calls) }
        }
        CallsScreen(journal, TUESDAY_EVENING, { "SIM" }, snackbar, onDelete = { delete(listOf(it)) }, onClear = { delete(journal.calls) }, onBack = {})
    }

    private fun swipeAwayAndUndo(swipe: TouchInjectionScope.() -> Unit) {
        compose.setContent { PadlaTheme { Calls() } }
        compose.onAllNodesWithText("Telemarketing")[0].performTouchInput(swipe)
        compose.waitForIdle()
        assertEquals(JOURNAL.calls - JOURNAL.calls[1], journal.calls)

        compose.onNodeWithText("Undo").performClick()
        compose.waitForIdle()
        assertEquals(JOURNAL.calls, journal.calls)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `TalkBack's Delete action deletes a call`() {
        compose.setContent { PadlaTheme { Calls() } }
        compose.onAllNodesWithText("Telemarketing")[0].performCustomAccessibilityActionWithLabel("Delete")
        compose.waitForIdle()

        assertEquals(JOURNAL.calls - JOURNAL.calls[1], journal.calls)
    }

    @Test
    fun `one tap on Undo puts back a call swiped left`() = swipeAwayAndUndo { swipeLeft() }

    @Test
    fun `one tap on Undo puts back a call swiped right`() = swipeAwayAndUndo { swipeRight() }

    @Test
    fun `without rejected calls, also once they are cleared, the screen says so and how long Padla keeps them`() {
        journal = JOURNAL.copy(calls = emptyList())
        compose.setContent { PadlaTheme { Calls() } }

        compose.onNodeWithText("No rejected calls. Padla keeps them for 30 days.").assertExists()
    }
}
