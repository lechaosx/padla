package io.github.lechaosx.padla.ui

import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.MINUTES_PER_DAY
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/** A length of time as a range shows it, and as TalkBack reads it. */
data class Length(val shown: String, val spoken: String)

/** A range as its row shows it: its start and end, and its [length] while it has one. */
data class Range(val start: String, val end: String, val length: Length?)

private val Context.locale: Locale get() = resources.configuration.locales[0]

/** A text on its own, which starts with a capital also where the locale writes a weekday in lower case mid-sentence. */
private fun Context.alone(text: String) = text.replaceFirstChar { it.titlecase(locale) }

/** [minutes] in hours and minutes, with days only beyond a whole day, so that an interval reads at most 24 h. */
fun Context.length(minutes: Long): Length {
    val days = if (minutes > MINUTES_PER_DAY) minutes / MINUTES_PER_DAY else 0
    val parts = listOf(
        Triple(days, R.string.length_days, MeasureUnit.DAY),
        Triple((minutes - days * MINUTES_PER_DAY) / 60, R.string.length_hours, MeasureUnit.HOUR),
        Triple(minutes % 60, R.string.length_minutes, MeasureUnit.MINUTE),
    ).filter { it.first > 0 }
    return Length(
        parts.joinToString(" ") { (count, text, _) -> getString(text, count) },
        MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.WIDE).formatMeasures(*parts.map { (count, _, unit) -> Measure(count, unit) }.toTypedArray()),
    )
}

/** An interval of working days by the phone's clock, which continues into the next day when it ends at or before its start. */
fun Context.intervalRange(interval: Interval): Range {
    val minutes = Duration.between(interval.start, interval.end).toMinutes().let { if (it > 0) it else it + MINUTES_PER_DAY }
    return Range(clock(interval.start), alone(clock(interval.end, end = true, alone = true)), length(minutes))
}

/** How long a span from [from] until [until] lasts while it ends after it starts. */
fun Context.spanLength(from: LocalDateTime, until: LocalDateTime): Length? {
    // In the phone's time zone, so a span across a change of daylight saving time shows how long it really lasts.
    val zone = ZoneId.systemDefault()
    val minutes = Duration.between(from.atZone(zone), until.atZone(zone)).toMinutes()
    return if (minutes > 0) length(minutes) else null
}

/** What a tap on a range row picks: its start, its end, or the start and then the end. */
enum class RangePick { START, END, BOTH }

/**
 * A [range] as one row of a start and an end pill, its length, and an × that calls [onRemove] where the range can be
 * removed. A tap on a pill picks that end alone, and a tap elsewhere both in turn, through [onPick]. A [problem] tints the
 * pills in the error color.
 */
@Composable
fun RangeRow(range: Range, problem: String?, onPick: (RangePick) -> Unit, onRemove: (() -> Unit)?, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (problem != null) scheme.error else scheme.onSurface
    val spoken = listOfNotNull(stringResource(R.string.span_spoken, range.start, range.end), range.length?.spoken).joinToString(", ")
    val editBoth = stringResource(R.string.range_edit_both)
    val actions = listOfNotNull(
        CustomAccessibilityAction(stringResource(R.string.range_edit_start)) { onPick(RangePick.START); true },
        CustomAccessibilityAction(stringResource(R.string.range_edit_end)) { onPick(RangePick.END); true },
        onRemove?.let { remove -> CustomAccessibilityAction(stringResource(R.string.range_remove)) { remove(); true } },
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            // One element for TalkBack, with the pills and the × as its actions.
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                onClick(editBoth) { onPick(RangePick.BOTH); true }
                customActions = actions
                if (problem != null) error(problem)
            }
            .clickable { onPick(RangePick.BOTH) },
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
        ) {
            Pill(range.start, ink) { onPick(RangePick.START) }
            Text("–", style = MaterialTheme.typography.bodyLarge, color = ink)
            Pill(range.end, ink) { onPick(RangePick.END) }
            range.length?.let { Text(it.shown, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.padding(start = 4.dp)) }
        }
        if (onRemove != null) IconButton(onRemove) { Icon(painterResource(R.drawable.ic_close), null, tint = scheme.onSurfaceVariant) }
    }
}

/** A time or a date in [ink], in figures of one width so that rows line up. */
@Composable
fun Pill(text: String, ink: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = modifier) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
            color = ink,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
