package io.github.lechaosx.padla.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.clock
import io.github.lechaosx.padla.closingDay
import io.github.lechaosx.padla.day
import io.github.lechaosx.padla.timeSpan
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** From [from] until [until] as it reads at [now] on a line of its own, or as a running span by its end while [byEnd]. */
@Composable
fun spanLine(from: LocalDateTime, until: LocalDateTime?, now: LocalDateTime, byEnd: Boolean = true): String =
    LocalContext.current.timeSpan(from, until, now, byEnd).replaceFirstChar { it.titlecase(LocalLocale.current.platformLocale) }

/** A span that one tap chooses, named [label]: from [from], or from now if null, until [until]. */
data class SpanPreset(val label: Int, val from: LocalDateTime?, val until: LocalDateTime)

/** The spans that suit a rule as of [now]: from now for a while or the rest of the day, and tomorrow. */
fun rulePresets(now: LocalDateTime): List<SpanPreset> {
    val minute = now.truncatedTo(ChronoUnit.MINUTES)
    val tomorrow = minute.toLocalDate().plusDays(1).atStartOfDay()
    return listOf(
        SpanPreset(R.string.preset_hour, null, minute.plusHours(1)),
        SpanPreset(R.string.preset_two_hours, null, minute.plusHours(2)),
        SpanPreset(R.string.preset_day, null, tomorrow),
        SpanPreset(R.string.preset_tomorrow, tomorrow, tomorrow.plusDays(1)),
    ).byLength(minute)
}

/** The presets from the shortest to the longest as of [now], so the order follows what each one does at the moment. */
fun List<SpanPreset>.byLength(now: LocalDateTime) = sortedBy { Duration.between(it.from ?: now, it.until) }

/** Whether a span from [from], or [now] if null, until [until], open if null, ends after it starts and after [now]. */
fun validSpan(from: LocalDateTime?, until: LocalDateTime?, now: LocalDateTime) = until == null || until > maxOf(from ?: now, now)

/** What of a span is being picked: the date or the time of its start or of its end, or its date and then its time. */
private enum class SpanPick { START, START_DATE, START_TIME, END, END_DATE, END_TIME }

/**
 * When something applies: from [from], or from now while null or past, until [until], by one of the [presets] or by
 * its start and end. Each is a row of a date and a time chip that open one picker each, and a tap elsewhere on the row
 * picks its date and then its time. A start at now, and a missing end, which reads as [openEnd], are one chip that picks
 * as its row does. An × makes a start now, and with [open], it clears an end. With [open], the span may also be no span
 * at all, which applies always; without [open], it can only be given one.
 */
@Composable
fun WhenSection(
    from: LocalDateTime?,
    until: LocalDateTime?,
    now: LocalDateTime,
    presets: List<SpanPreset>,
    open: Boolean,
    openEnd: Int = R.string.span_open,
    onChange: (from: LocalDateTime?, until: LocalDateTime?) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val minute = now.truncatedTo(ChronoUnit.MINUTES)
    // A preset from now no longer matches once a minute passes, so the chosen one is remembered with the end it gave.
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    var chosenUntil by rememberSaveable { mutableStateOf<LocalDateTime?>(null) }
    val selected = presets.find { (it.from ?: minute) == (from ?: minute) && it.until == until }?.label
        ?: chosen?.takeIf { label -> until == chosenUntil && presets.any { it.label == label } }
    var picking by rememberSaveable { mutableStateOf<SpanPick?>(null) }
    // What the date picker gave while a row is picked in full, which only the time dial after it stores.
    var picked by rememberSaveable { mutableStateOf<LocalDateTime?>(null) }
    fun custom(start: LocalDateTime?, end: LocalDateTime?) {
        chosen = null
        picking = null
        picked = null
        onChange(start, end)
    }
    val start = from?.takeIf { it > now }
    val begin = start ?: minute
    // A start that is not after now is now, and the end moves as far as the start shown does, so the span keeps its length.
    fun startAt(moved: LocalDateTime?) {
        val later = moved?.takeIf { it > now }
        custom(later, until?.plus(Duration.between(begin, later ?: minute)))
    }
    // The dial's 0:00 is midnight at the end of the day.
    fun endOf(day: LocalDate, time: LocalTime) = if (time == LocalTime.MIDNIGHT) day.plusDays(1).atStartOfDay() else day.atTime(time)
    fun alone(text: String) = text.replaceFirstChar { it.titlecase(locale) }
    val problem = stringResource(R.string.span_invalid).takeIf { !validSpan(from, until, now) }
    Column(Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) {
        Text(stringResource(R.string.when_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            if (open) FilterChip(from == null && until == null, onClick = { custom(null, null) }, label = { Text(stringResource(R.string.span_always)) })
            presets.forEach { preset ->
                FilterChip(
                    selected == preset.label,
                    onClick = {
                        chosen = preset.label
                        chosenUntil = preset.until
                        onChange(preset.from, preset.until)
                    },
                    label = { Text(stringResource(preset.label)) },
                )
            }
        }
        SpanEnd(
            stringResource(R.string.span_start),
            start?.let { listOf(alone(context.day(it.toLocalDate(), now)) to SpanPick.START_DATE, context.clock(it.toLocalTime()) to SpanPick.START_TIME) }
                ?: listOf(stringResource(R.string.span_now) to SpanPick.START),
            SpanPick.START,
            null,
            null,
            stringResource(R.string.span_start_now),
            start?.let { { startAt(null) } },
        ) { picking = it }
        SpanEnd(
            stringResource(R.string.span_end),
            until?.let { listOf(alone(context.day(closingDay(it), now)) to SpanPick.END_DATE, alone(context.clock(it.toLocalTime(), end = true, alone = true)) to SpanPick.END_TIME) }
                ?: listOf(stringResource(openEnd) to SpanPick.END),
            SpanPick.END,
            until?.let { context.spanLength(begin, it) },
            problem,
            stringResource(R.string.span_remove_end),
            until?.takeIf { open }?.let { { custom(from, null) } },
        ) { picking = it }
    }
    val today = now.toLocalDate()
    val dismiss = {
        picking = null
        picked = null
    }
    when (val pick = picking ?: return) {
        // From now, a picked day starts at its beginning.
        SpanPick.START, SpanPick.START_DATE -> DateDialog(stringResource(R.string.span_start), begin.toLocalDate(), today, dismiss) { day ->
            val moved = day.atTime(start?.toLocalTime() ?: LocalTime.MIDNIGHT)
            if (pick == SpanPick.START_DATE) {
                startAt(moved)
            } else {
                // The dial starts where the start would now be, which is now for a day that has begun.
                picked = moved.takeIf { it > now } ?: minute
                picking = SpanPick.START_TIME
            }
        }
        SpanPick.START_TIME -> {
            val shown = picked ?: begin
            TimeDialog(stringResource(R.string.span_start), shown.toLocalTime(), dismiss) { time -> startAt(shown.toLocalDate().atTime(time)) }
        }
        // Without an end, a picked day ends at its end.
        SpanPick.END, SpanPick.END_DATE -> DateDialog(stringResource(R.string.span_end), until?.let(::closingDay) ?: begin.toLocalDate(), maxOf(today, begin.toLocalDate()), dismiss) { day ->
            val moved = endOf(day, until?.toLocalTime() ?: LocalTime.MIDNIGHT)
            if (pick == SpanPick.END_DATE) {
                custom(from, moved)
            } else {
                picked = moved
                picking = SpanPick.END_TIME
            }
        }
        SpanPick.END_TIME -> {
            val shown = picked ?: until ?: begin
            TimeDialog(stringResource(R.string.span_end), shown.toLocalTime(), dismiss) { time -> custom(from, endOf(closingDay(shown), time)) }
        }
    }
}

/**
 * One end of a span named [label] as a row of [chips], each a text and what a tap on it picks, and the [length] of the
 * span. A tap elsewhere picks [whole], as does a row's only chip, which TalkBack then reads as part of the row. An ×
 * that TalkBack reads as [clear] calls [onClear] where it is not null. A [problem] tints the chips in the error color.
 */
@Composable
private fun SpanEnd(
    label: String,
    chips: List<Pair<String, SpanPick>>,
    whole: SpanPick,
    length: Length?,
    problem: String?,
    clear: String,
    onClear: (() -> Unit)?,
    onPick: (SpanPick) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (problem != null) scheme.error else scheme.onSurface
    val changeDate = stringResource(R.string.span_change_date)
    val changeTime = stringResource(R.string.span_change_time)
    val changeBoth = stringResource(R.string.span_change_both)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClickLabel = changeBoth, role = Role.Button) { onPick(whole) }
            .semantics {
                contentDescription = (listOf(label) + chips.map { it.first }).joinToString(", ")
                if (problem != null) error(problem)
            },
    ) {
        // TalkBack reads the label with the row and with each chip instead.
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(min = 64.dp).padding(end = 8.dp).clearAndSetSemantics {})
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
        ) {
            val only = chips.singleOrNull()
            if (only != null) {
                Pill(only.first, ink, Modifier.clearAndSetSemantics {}) { onPick(whole) }
            } else {
                chips.forEach { (text, pick) ->
                    Pill(
                        text,
                        ink,
                        Modifier.semantics {
                            contentDescription = "$label, $text"
                            onClick(if (pick == SpanPick.START_TIME || pick == SpanPick.END_TIME) changeTime else changeDate) { onPick(pick); true }
                            if (problem != null) error(problem)
                        },
                    ) { onPick(pick) }
                }
            }
            length?.let {
                Text(
                    it.shown,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 4.dp).semantics { contentDescription = it.spoken },
                )
            }
        }
        if (onClear != null) IconButton(onClear) { Icon(painterResource(R.drawable.ic_close), clear, tint = scheme.onSurfaceVariant) }
    }
}

private fun dayMillis(day: LocalDate) = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

private fun dayOf(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** The days from [first] on. */
@OptIn(ExperimentalMaterial3Api::class)
private fun from(first: LocalDate) = object : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= dayMillis(first)

    override fun isSelectableYear(year: Int) = year >= first.year
}

/** Picks a date from [first] on, starting at [initial]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(
    title: String,
    initial: LocalDate,
    first: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    // The date pickers count days in UTC milliseconds.
    val state = rememberDatePickerState(initialSelectedDateMillis = dayMillis(maxOf(initial, first)), selectableDates = from(first))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({ state.selectedDateMillis?.let { onConfirm(dayOf(it)) } }, enabled = state.selectedDateMillis != null) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    ) {
        DatePicker(state, title = { Text(title, modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) })
    }
}
