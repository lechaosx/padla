package io.github.lechaosx.padla.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.R

private val BigShoulders = FontFamily(
    Font(R.font.big_shoulders_bold, FontWeight.Bold),
    Font(R.font.big_shoulders_extrabold, FontWeight.ExtraBold),
)

/** The colors of a state's panel, warm while work calls ring and cool while they are rejected. */
@Immutable
data class StateColors(val container: Color, val content: Color)

@Immutable
data class PadlaColors(
    val work: StateColors,
    val pause: StateColors,
    val off: StateColors,
    val overtime: StateColors,
    val inactive: StateColors,
    /** Worked time in charts; dark enough on the light background to read as a shape. */
    val worked: Color,
    /** The mark of personal callers, in a hue no state has, so that it never reads as a state. */
    val personalCaller: StateColors,
) {
    fun of(duty: Duty) = when (duty) {
        Duty.INACTIVE -> inactive
        Duty.WORK -> work
        Duty.BREAK -> pause
        Duty.OFF -> off
        Duty.OVERTIME -> overtime
    }
}

private val work = StateColors(Color(0xFFF2B33A), Color(0xFF241A02))
private val pause = StateColors(Color(0xFF7CC6BC), Color(0xFF072B27))
private val off = StateColors(Color(0xFF233158), Color(0xFFF3EEDF))
private val overtime = StateColors(Color(0xFFF07C69), Color(0xFF2E0A05))

private val lightPadla = PadlaColors(
    work,
    pause,
    off,
    overtime,
    StateColors(Color(0xFFDDE0E6), Color(0xFF1A1D24)),
    Color(0xFFB37400),
    StateColors(Color(0xFFEADCF4), Color(0xFF3B1D50)),
)
private val darkPadla = PadlaColors(
    work,
    pause,
    off.copy(container = Color(0xFF2A3A69)),
    overtime,
    StateColors(Color(0xFF2A2F3A), Color(0xFFE3E6EC)),
    Color(0xFFF2B33A),
    StateColors(Color(0xFF4A2E5E), Color(0xFFEEDDF8)),
)

val LocalPadlaColors = staticCompositionLocalOf { lightPadla }

private val primaryFixed = Color(0xFFDCE2F9)
private val primaryFixedDim = Color(0xFFB7C5F5)
private val onPrimaryFixed = Color(0xFF14204A)
private val onPrimaryFixedVariant = Color(0xFF2E3C6B)
private val secondaryFixed = Color(0xFFFFE2B0)
private val secondaryFixedDim = Color(0xFFF2C063)
private val onSecondaryFixed = Color(0xFF2A1A00)
private val onSecondaryFixedVariant = Color(0xFF5C4100)
private val tertiaryFixed = Color(0xFFDDE3F0)
private val tertiaryFixedDim = Color(0xFFB9C4DC)
private val onTertiaryFixed = Color(0xFF1B2436)
private val onTertiaryFixedVariant = Color(0xFF36405A)

private val lightColors = lightColorScheme(
    primary = Color(0xFF2B3A67),
    onPrimary = Color.White,
    primaryContainer = primaryFixed,
    onPrimaryContainer = onPrimaryFixed,
    inversePrimary = primaryFixedDim,
    secondary = Color(0xFF7A5200),
    onSecondary = Color.White,
    secondaryContainer = secondaryFixed,
    onSecondaryContainer = onSecondaryFixed,
    tertiary = Color(0xFF4A5878),
    onTertiary = Color.White,
    tertiaryContainer = tertiaryFixed,
    onTertiaryContainer = onTertiaryFixed,
    background = Color(0xFFF4F5F7),
    onBackground = Color(0xFF1A1D24),
    surface = Color(0xFFF4F5F7),
    onSurface = Color(0xFF1A1D24),
    surfaceVariant = Color(0xFFE3E5EA),
    onSurfaceVariant = Color(0xFF515865),
    inverseSurface = Color(0xFF2B2F37),
    inverseOnSurface = Color(0xFFEEF0F3),
    error = Color(0xFFB42335),
    onError = Color.White,
    errorContainer = Color(0xFFFADADD),
    onErrorContainer = Color(0xFF410A12),
    outline = Color(0xFF858B97),
    outlineVariant = Color(0xFFD2D6DD),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFD9DCE2),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEDEFF2),
    surfaceContainerHigh = Color(0xFFE7E9ED),
    surfaceContainerHighest = Color(0xFFE1E4E9),
    primaryFixed = primaryFixed,
    primaryFixedDim = primaryFixedDim,
    onPrimaryFixed = onPrimaryFixed,
    onPrimaryFixedVariant = onPrimaryFixedVariant,
    secondaryFixed = secondaryFixed,
    secondaryFixedDim = secondaryFixedDim,
    onSecondaryFixed = onSecondaryFixed,
    onSecondaryFixedVariant = onSecondaryFixedVariant,
    tertiaryFixed = tertiaryFixed,
    tertiaryFixedDim = tertiaryFixedDim,
    onTertiaryFixed = onTertiaryFixed,
    onTertiaryFixedVariant = onTertiaryFixedVariant,
)

private val darkColors = darkColorScheme(
    primary = primaryFixedDim,
    onPrimary = Color(0xFF172350),
    primaryContainer = onPrimaryFixedVariant,
    onPrimaryContainer = primaryFixed,
    inversePrimary = Color(0xFF2B3A67),
    secondary = secondaryFixedDim,
    onSecondary = Color(0xFF402B00),
    secondaryContainer = onSecondaryFixedVariant,
    onSecondaryContainer = secondaryFixed,
    tertiary = tertiaryFixedDim,
    onTertiary = Color(0xFF253049),
    tertiaryContainer = onTertiaryFixedVariant,
    onTertiaryContainer = tertiaryFixed,
    background = Color(0xFF12151C),
    onBackground = Color(0xFFE3E6EC),
    surface = Color(0xFF12151C),
    onSurface = Color(0xFFE3E6EC),
    surfaceVariant = Color(0xFF2C313C),
    onSurfaceVariant = Color(0xFFA9B0BD),
    inverseSurface = Color(0xFFE3E6EC),
    inverseOnSurface = Color(0xFF2B2F37),
    error = Color(0xFFF4B4BC),
    onError = Color(0xFF65111F),
    errorContainer = Color(0xFF8E1A2B),
    onErrorContainer = Color(0xFFFADADD),
    outline = Color(0xFF7A8190),
    outlineVariant = Color(0xFF3A404C),
    surfaceBright = Color(0xFF353B48),
    surfaceDim = Color(0xFF12151C),
    surfaceContainerLowest = Color(0xFF0D1016),
    surfaceContainerLow = Color(0xFF171B23),
    surfaceContainer = Color(0xFF1B1F28),
    surfaceContainerHigh = Color(0xFF232834),
    surfaceContainerHighest = Color(0xFF2C3240),
    primaryFixed = primaryFixed,
    primaryFixedDim = primaryFixedDim,
    onPrimaryFixed = onPrimaryFixed,
    onPrimaryFixedVariant = onPrimaryFixedVariant,
    secondaryFixed = secondaryFixed,
    secondaryFixedDim = secondaryFixedDim,
    onSecondaryFixed = onSecondaryFixed,
    onSecondaryFixedVariant = onSecondaryFixedVariant,
    tertiaryFixed = tertiaryFixed,
    tertiaryFixedDim = tertiaryFixedDim,
    onTertiaryFixed = onTertiaryFixed,
    onTertiaryFixedVariant = onTertiaryFixedVariant,
)

private val typography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = BigShoulders, fontWeight = FontWeight.ExtraBold),
        headlineMedium = headlineMedium.copy(fontFamily = BigShoulders, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp),
        titleLarge = titleLarge.copy(fontFamily = BigShoulders, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp),
    )
}

/** The current state's name, the one oversized element of the main screen. */
val StateNameStyle = TextStyle(fontFamily = BigShoulders, fontWeight = FontWeight.ExtraBold, fontSize = 84.sp, lineHeight = 80.sp)

@Composable
fun PadlaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(colorScheme = if (dark) darkColors else lightColors, typography = typography) {
        CompositionLocalProvider(LocalPadlaColors provides if (dark) darkPadla else lightPadla, content = content)
    }
}
