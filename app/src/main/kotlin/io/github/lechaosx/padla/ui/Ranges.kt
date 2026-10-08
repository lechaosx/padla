package io.github.lechaosx.padla.ui

import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.text.format.DateFormat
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
import io.github.lechaosx.padla.day
import io.github.lechaosx.padla.moment
import io.github.lechaosx.padla.timeFormat
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/** A length of time as a range shows it, and as TalkBack reads it. */
data class Length(val shown: String, val spoken: String)

/** A range as its row shows it: its start and end, the end with a +1 on the [nextDay], and its [length] while it has one. */
data class Range(val start: String, val end: String, val nextDay: Boolean, val length: Length?)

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
    val format = timeFormat(locale, DateFormat.is24HourFormat(this))
    val minutes = Duration.between(interval.start, interval.end).toMinutes().let { if (it > 0) it else it + MINUTES_PER_DAY }
    return Range(format.format(interval.start), format.format(interval.end), nextDay = interval.end <= interval.start, length(minutes))
}

/**
 * From [from], or now while null or past, until [until], or [openEnd] while null, as of [now]. An end on the start's day
 * or the next names only its time, and one further on its day too.
 */
fun Context.momentRange(from: LocalDateTime?, until: LocalDateTime?, now: LocalDateTime, openEnd: String): Range {
    val start = from?.takeIf { it > now }
    val begin = start ?: now.truncatedTo(ChronoUnit.MINUTES)
    val startText = alone(start?.let { moment(it, now) } ?: getString(R.string.span_now))
    if (until == null) return Range(startText, openEnd, nextDay = false, null)
    val days = ChronoUnit.DAYS.between(begin.toLocalDate(), until.toLocalDate())
    val end = if (days == 0L || days == 1L) timeFormat(locale, DateFormat.is24HourFormat(this)).format(until) else moment(until, now)
    // In the phone's time zone, so a span across a change of daylight saving time shows how long it really lasts.
    val zone = ZoneId.systemDefault()
    val minutes = Duration.between(begin.atZone(zone), until.atZone(zone)).toMinutes()
    return Range(startText, alone(end), nextDay = days == 1L, if (minutes > 0) length(minutes) else null)
}

/** Whole days from [from] until [until], or [openEnd] while null, as of [now], by their first and last day. */
fun Context.dayRange(from: LocalDateTime, until: LocalDateTime?, now: LocalDateTime, openEnd: String): Range {
    val first = alone(day(from.toLocalDate(), now))
    if (until == null) return Range(first, openEnd, nextDay = false, null)
    val count = ChronoUnit.DAYS.between(from.toLocalDate(), until.toLocalDate()).toInt()
    val days = resources.getQuantityString(R.plurals.length_whole_days, count, count)
    return Range(first, alone(day(until.toLocalDate().minusDays(1), now)), nextDay = false, if (count > 0) Length(days, days) else null)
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
    val end = if (range.nextDay) "${range.end} ${stringResource(R.string.next_day)}" else range.end
    val spoken = listOfNotNull(stringResource(R.string.span_spoken, range.start, end), range.length?.spoken).joinToString(", ")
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
            Pill(range.start, nextDay = false, ink) { onPick(RangePick.START) }
            Text("–", style = MaterialTheme.typography.bodyLarge, color = ink)
            Pill(range.end, range.nextDay, ink) { onPick(RangePick.END) }
            range.length?.let { Text(it.shown, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.padding(start = 4.dp)) }
        }
        if (onRemove != null) IconButton(onRemove) { Icon(painterResource(R.drawable.ic_close), null, tint = scheme.onSurfaceVariant) }
    }
}

/** One end of a range in [ink], in figures of one width so that rows line up, with a +1 when it is on the [nextDay]. */
@Composable
private fun Pill(text: String, nextDay: Boolean, ink: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"), color = ink, maxLines = 1)
            if (nextDay) {
                Text(stringResource(R.string.next_day_mark), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}
