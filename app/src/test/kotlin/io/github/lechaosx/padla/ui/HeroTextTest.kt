package io.github.lechaosx.padla.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.HourRule
import io.github.lechaosx.padla.Once
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.SimCard
import io.github.lechaosx.padla.SimRole
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CONFIG
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.NEW_SIM
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.SETUP
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.SWITCHED
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TUESDAY_EVENING
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TUESDAY_MORNING
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.journalAt
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.withOnce
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import org.robolectric.annotation.Config as Robolectric

/** Each of the hero's two lines fits one line at the default font size on a typical phone, in every state and step. */
@RunWith(ParameterizedRobolectricTestRunner::class)
// Text has its real size only with native graphics.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class HeroTextTest(private val language: String) {
    @get:org.junit.Rule
    val compose = createComposeRule()

    private class Case(val config: Config, val setup: Setup = SETUP, val setUp: Boolean = true, val now: LocalDateTime = TUESDAY_EVENING)

    private val fresh = Config()
    private val cases = listOf(
        Case(CONFIG, now = TUESDAY_MORNING),
        Case(CONFIG.withOnce(HourRule(Once(TUESDAY_MORNING, TUESDAY_MORNING.with(LocalTime.of(12, 0)), false), id = 30)), now = TUESDAY_MORNING),
        Case(CONFIG),
        Case(CONFIG.withOnce(HourRule(Once(TUESDAY_EVENING, TUESDAY_EVENING.plusDays(1).with(LocalTime.of(8, 0)), true), id = 30))),
        Case(CONFIG.copy(hours = emptyList()), now = TUESDAY_MORNING),
        Case(CONFIG.copy(hours = listOf(SWITCHED)), now = TUESDAY_MORNING),
        // The longest time there is, in either clock format.
        Case(CONFIG.copy(hours = listOf(HourRule(Once(TUESDAY_EVENING.plusDays(1).with(LocalTime.of(22, 58)), TUESDAY_EVENING.plusDays(2), true), id = 30)))),
        Case(CONFIG.copy(enabled = false)),
        Case(fresh, SETUP.copy(screening = false, access = false, sims = emptyList()), setUp = false),
        Case(fresh, SETUP.copy(access = false, sims = emptyList()), setUp = false),
        Case(fresh, SETUP.copy(sims = emptyList()), setUp = false),
        Case(fresh.copy(enabled = true), setUp = false),
        Case(CONFIG, SETUP.copy(screening = false)),
        Case(CONFIG, SETUP.copy(access = false, sims = emptyList())),
        Case(CONFIG, SETUP.copy(sims = emptyList())),
        Case(CONFIG.copy(sims = listOf(SimCard(1, SimRole.PERSONAL))), SETUP.copy(sims = SETUP.sims.take(1) + NEW_SIM)),
        Case(CONFIG.copy(sims = listOf(SimCard(2, SimRole.PERSONAL))), SETUP.copy(sims = SETUP.sims.drop(1))),
        Case(CONFIG.copy(sims = listOf(SimCard(1, SimRole.PERSONAL), SimCard(2, SimRole.PERSONAL)))),
    )

    private fun lines(tag: String): Pair<String, Int> {
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        return layouts.single().layoutInput.text.text to layouts.single().lineCount
    }

    private val locale = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(locale)

    @Test
    fun `each hero line fits one line`() {
        val region = if (language == "cs") "CZ" else "US"
        Locale.setDefault(Locale.forLanguageTag("$language-$region"))
        RuntimeEnvironment.setQualifiers("+$language-r$region")
        var case by mutableStateOf(cases.first())
        compose.setContent {
            PadlaTheme {
                HomeScreen(case.config, journalAt(case.now), case.setup, case.setUp, case.now, false, {}, {}, {}, {}, {}, remember { SnackbarHostState() }, {})
            }
        }
        val wrapped = cases.flatMap {
            case = it
            compose.waitForIdle()
            listOf(lines(HERO_FATE), lines(HERO_CONTEXT))
        }.filter { it.second > 1 }

        assertEquals(emptyList<Pair<String, Int>>(), wrapped)
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun languages() = listOf("en", "cs")
    }
}
