package io.github.lechaosx.padla.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.day
import io.github.lechaosx.padla.timeSpan
import io.github.lechaosx.padla.wholeDays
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

/** Which end of a span is being picked, and whether as a day. */
private enum class SpanEnd { START, END, FIRST_DAY, LAST_DAY }

/**
 * When something applies: from [from], or from now while null or past, until [until], by one of the [presets] or a
 * custom range of moments or of whole days. With [open], the span may also have no end, or be no span at all, which
 * applies always. A missing end reads as [openEnd]; without [open], it can only be given one.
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
    val minute = now.truncatedTo(ChronoUnit.MINUTES)
    // A preset from now no longer matches once a minute passes, so the chosen one is remembered with the end it gave.
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    var chosenUntil by rememberSaveable { mutableStateOf<LocalDateTime?>(null) }
    val selected = presets.find { (it.from ?: minute) == (from ?: minute) && it.until == until }?.label
        ?: chosen?.takeIf { label -> until == chosenUntil && presets.any { it.label == label } }
    // Whole days until the span is set otherwise, also while its ends fall on midnight.
    var days by rememberSaveable(from, until) { mutableStateOf(from != null && (if (until == null) open else wholeDays(from, until))) }
    var picking by rememberSaveable { mutableStateOf<SpanEnd?>(null) }
    fun custom(start: LocalDateTime?, end: LocalDateTime?) {
        chosen = null
        onChange(start, end)
    }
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(days, role = Role.Switch) { whole ->
                    if (whole) {
                        val start = (from ?: minute).toLocalDate().atStartOfDay()
                        val end = until?.let { if (it.toLocalTime() == LocalTime.MIDNIGHT) it else it.toLocalDate().plusDays(1).atStartOfDay() }
                        custom(start, if (end == null && open) null else end?.takeIf { it > start } ?: start.plusDays(1))
                    }
                    days = whole
                },
        ) {
            Text(stringResource(R.string.span_whole_days), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(days, onCheckedChange = null)
        }

        @Composable
        fun End(label: Int, value: String, pick: SpanEnd, clear: Int?, onClear: () -> Unit = {}) = Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { picking = pick },
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (clear != null) {
                IconButton(onClear) { Icon(painterResource(R.drawable.ic_close), stringResource(clear), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        val start = from?.takeIf { it > now }
        if (days && from != null) {
            End(R.string.span_first_day, context.day(from.toLocalDate(), now), SpanEnd.FIRST_DAY, null)
            End(
                R.string.span_last_day,
                until?.let { context.day(it.toLocalDate().minusDays(1), now) } ?: stringResource(openEnd),
                SpanEnd.LAST_DAY,
                R.string.span_end_clear.takeIf { open && until != null },
            ) { custom(from, null) }
        } else {
            End(R.string.span_start, start?.let { moment(it, now) } ?: stringResource(R.string.span_now), SpanEnd.START, R.string.span_start_clear.takeIf { start != null }) { custom(null, until) }
            End(R.string.span_end, until?.let { moment(it, now) } ?: stringResource(openEnd), SpanEnd.END, R.string.span_end_clear.takeIf { open && until != null }) { custom(from, null) }
        }
    }
    when (val pick = picking) {
        null -> {}
        SpanEnd.START, SpanEnd.END -> MomentDialog(
            title = stringResource(if (pick == SpanEnd.START) R.string.span_start else R.string.span_end),
            initial = (if (pick == SpanEnd.START) from else until)?.takeIf { it > now } ?: (from?.takeIf { it > now } ?: minute).plusHours(1),
            today = now.toLocalDate(),
            onDismiss = { picking = null },
        ) { time ->
            if (pick == SpanEnd.START) custom(time, until) else custom(from, time)
            picking = null
        }
        SpanEnd.FIRST_DAY, SpanEnd.LAST_DAY -> DateDialog(
            title = stringResource(if (pick == SpanEnd.FIRST_DAY) R.string.span_first_day else R.string.span_last_day),
            initial = (if (pick == SpanEnd.FIRST_DAY) from else until?.minusDays(1))?.toLocalDate() ?: now.toLocalDate(),
            first = if (pick == SpanEnd.LAST_DAY) maxOf(from?.toLocalDate() ?: now.toLocalDate(), now.toLocalDate()) else now.toLocalDate(),
            onDismiss = { picking = null },
        ) { date ->
            val begin = date.atStartOfDay()
            if (pick == SpanEnd.FIRST_DAY) custom(begin, until?.takeIf { it > begin } ?: begin.plusDays(1)) else custom(from, date.plusDays(1).atStartOfDay())
            picking = null
        }
    }
}

/** Picks a date from [first] on, starting at [initial]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(title: String, initial: LocalDate, first: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    // The date picker counts days in UTC milliseconds.
    fun millis(day: LocalDate) = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = millis(maxOf(initial, first)),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= millis(first)

            override fun isSelectableYear(year: Int) = year >= first.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                { state.selectedDateMillis?.let { onConfirm(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } },
                enabled = state.selectedDateMillis != null,
            ) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    ) {
        DatePicker(state, title = { Text(title, modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) })
    }
}

/** Picks a date from [today] on and then a time, starting at [initial]. */
@Composable
private fun MomentDialog(title: String, initial: LocalDateTime, today: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDateTime) -> Unit) {
    var date by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val picked = date
    if (picked == null) {
        DateDialog(title, initial.toLocalDate(), today, onDismiss) { date = it }
    } else {
        TimeDialog(title, initial.toLocalTime(), onDismiss) { onConfirm(picked.atTime(it)) }
    }
}
