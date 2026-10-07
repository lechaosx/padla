package io.github.lechaosx.padla.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Cover
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.Override
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Schedule
import io.github.lechaosx.padla.globalState
import io.github.lechaosx.padla.ringing
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit

/** An override's effect as a round mark in the colors of the state it brings, as an override changes the state. */
@Composable
fun OverrideMark(available: Boolean, size: Dp = 40.dp) {
    val colors = LocalPadlaColors.current.of(if (available) Duty.OVERTIME else Duty.BREAK)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size).background(colors.container, CircleShape)) {
        Icon(painterResource(if (available) R.drawable.ic_ringing else R.drawable.ic_rejecting), null, tint = colors.content, modifier = Modifier.size(size * 0.55f))
    }
}

/** From [from] to [until] as briefly as they read at [now], the end without its day when it is on the start's day. */
@Composable
fun spanText(from: LocalDateTime, until: LocalDateTime, now: LocalDateTime): String =
    stringResource(R.string.span, moment(from, now), moment(until, if (until.toLocalDate() == from.toLocalDate()) until else now))

/**
 * An override that has not ended by [now]: its effect, its span, and what the overrides that win over it by [cover]
 * leave of it. A swipe either way deletes it.
 */
@Composable
fun OverrideRow(overrides: List<Override>, index: Int, cover: Cover, now: LocalDateTime, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val override = overrides[index]
    val swipe = rememberSwipe()
    SwipedAway(swipe, onDelete, modifier.swipeable(swipe)) {
        MarkRow(
            leading = { OverrideMark(override.available) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(stringResource(if (override.available) R.string.override_available else R.string.override_unavailable), style = MaterialTheme.typography.bodyLarge)
            Text(
                if (override.from <= now) stringResource(R.string.status_until, moment(override.until, now)) else spanText(override.from, override.until, now),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (cover.whole) {
                val by = cover.by.map { overrides[it] }.map {
                    stringResource(
                        R.string.override_named,
                        stringResource(if (it.available) R.string.override_available_mention else R.string.override_unavailable_mention),
                        spanText(it.from, it.until, now),
                    )
                }.joinToString()
                Warning(LocalResources.current.getQuantityString(R.plurals.override_shadowed, cover.by.size, by))
            } else {
                // Where the winner has the same effect, nothing changes for the user, so only the others are worth a note.
                val except = cover.by.map { overrides[it] }.filter { it.available != override.available }
                if (except.isNotEmpty()) {
                    Text(
                        stringResource(R.string.override_except, except.map { spanText(it.from, it.until, now) }.joinToString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

private const val TIMELINE_DAYS = 14L

/**
 * The overrides that have not ended by [now] over the next two weeks from today, each on the lowest lane free for its
 * span with the longest placed first, so that shorter ones inside them show above them. Those that [covers] leave no
 * moment are faded.
 */
@Composable
fun OverrideTimeline(overrides: List<Override>, covers: List<Cover>, now: LocalDateTime, modifier: Modifier = Modifier) {
    val start = now.toLocalDate().atStartOfDay()
    val end = start.plusDays(TIMELINE_DAYS)
    fun overlap(a: Override, b: Override) = a.from < b.until && b.from < a.until
    val lanes = mutableMapOf<Int, Int>()
    overrides.indices.filter { overrides[it].until > now && overrides[it].from < end }
        .sortedWith(compareByDescending<Int> { overrides[it].length }.thenBy { it })
        .forEach { index ->
            lanes[index] = generateSequence(0) { it + 1 }.first { lane -> lanes.none { (other, taken) -> taken == lane && overlap(overrides[other], overrides[index]) } }
        }
    val count = (lanes.values.maxOrNull() ?: 0) + 1
    val padla = LocalPadlaColors.current
    val track = MaterialTheme.colorScheme.surfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val locale = LocalLocale.current.platformLocale
    // A visual aid to the rows below, which say the same in words.
    Column(modifier.clearAndSetSemantics {}) {
        Canvas(Modifier.fillMaxWidth().height(10.dp * count + 4.dp * (count + 1))) {
            val minutes = Duration.between(start, end).toMinutes().toFloat()
            fun x(time: LocalDateTime) = size.width * Duration.between(start, time.coerceIn(start, end)).toMinutes() / minutes
            val lane = 10.dp.toPx()
            val gap = 4.dp.toPx()
            drawRoundRect(track, cornerRadius = CornerRadius(gap))
            (1 until TIMELINE_DAYS).forEach { day ->
                val at = size.width * day / TIMELINE_DAYS
                drawLine(ink.copy(alpha = 0.12f), Offset(at, 0f), Offset(at, size.height), 1.dp.toPx())
            }
            lanes.forEach { (index, row) ->
                val override = overrides[index]
                val color = padla.of(if (override.available) Duty.OVERTIME else Duty.BREAK).container
                val left = x(override.from)
                // A short override would be thinner than a hairline over two weeks.
                val width = maxOf(x(override.until) - left, 3.dp.toPx())
                val top = size.height - gap - lane - row * (lane + gap)
                drawRoundRect(color, Offset(left, top), Size(width, lane), CornerRadius(lane / 2), alpha = if (covers[index].whole) 0.35f else 1f)
            }
            val nowX = x(now)
            drawLine(ink, Offset(nowX, 0f), Offset(nowX, size.height), 2.dp.toPx())
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            (0 until TIMELINE_DAYS).map { now.toLocalDate().plusDays(it) }.forEach { date ->
                Text(
                    "${date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale)}\n${date.dayOfMonth}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (date == now.toLocalDate()) FontWeight.Bold else null,
                    color = if (date == now.toLocalDate()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** A span from [now] that one tap chooses: its start, null for now, and its end, or null where it does not apply. */
private enum class Preset(val label: Int, val span: (now: LocalDateTime, hours: Schedule) -> Pair<LocalDateTime?, LocalDateTime>?) {
    HALF_HOUR(R.string.preset_half_hour, { now, _ -> null to now.plusMinutes(30) }),
    HOUR(R.string.preset_hour, { now, _ -> null to now.plusHours(1) }),
    SHIFT(R.string.preset_shift, { now, hours -> hours.nextTransitionAfter(now)?.takeIf { hours.isWorkingAt(now) }?.let { null to it } }),
    DAY(R.string.preset_day, { now, _ -> null to now.toLocalDate().plusDays(1).atStartOfDay() }),
    TOMORROW(R.string.preset_tomorrow, { now, _ -> now.toLocalDate().plusDays(1).atStartOfDay() to now.toLocalDate().plusDays(2).atStartOfDay() }),
}

/** Whether a span from [from], or [now] if null, until [until], open if null, ends after it starts and after [now]. */
fun validSpan(from: LocalDateTime?, until: LocalDateTime?, now: LocalDateTime) = until == null || until > maxOf(from ?: now, now)

/**
 * When something applies: from [from], or from now while null, until [until], with presets from [now] by the working
 * [hours] and a custom range. With [open], the span may also have no end, or be no span at all, which applies always.
 */
@Composable
fun WhenSection(
    from: LocalDateTime?,
    until: LocalDateTime?,
    now: LocalDateTime,
    hours: Schedule,
    open: Boolean,
    onChange: (from: LocalDateTime?, until: LocalDateTime?) -> Unit,
) {
    // Stored times fall on whole minutes, as they are shown.
    val minute = now.truncatedTo(ChronoUnit.MINUTES)
    // The presets are relative to the moment they are chosen, so the choice is remembered rather than recognized.
    var chosen by rememberSaveable { mutableStateOf(Preset.entries.find { it.span(minute, hours) == (from to until) }) }
    var picking by rememberSaveable { mutableStateOf<Boolean?>(null) }
    Column(Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) {
        Text(stringResource(R.string.when_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            if (open) {
                FilterChip(from == null && until == null, onClick = { chosen = null; onChange(null, null) }, label = { Text(stringResource(R.string.span_always)) })
            }
            Preset.entries.forEach { preset ->
                val span = preset.span(minute, hours) ?: return@forEach
                FilterChip(chosen == preset, onClick = { chosen = preset; onChange(span.first, span.second) }, label = { Text(stringResource(preset.label)) })
            }
        }
        @Composable
        fun End(label: Int, value: String, start: Boolean, clear: Int?) = Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { picking = start },
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (clear != null) {
                IconButton({
                    chosen = null
                    if (start) onChange(null, until) else onChange(from, null)
                }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(clear), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Column(Modifier.padding(top = 4.dp)) {
            End(R.string.span_start, if (from == null || from <= now) stringResource(R.string.span_now) else moment(from, now), start = true, clear = R.string.span_start_clear.takeIf { from != null })
            End(R.string.span_end, until?.let { moment(it, now) } ?: stringResource(R.string.span_open), start = false, clear = R.string.span_end_clear.takeIf { open && until != null })
        }
        if (!validSpan(from, until, now)) Warning(stringResource(R.string.span_invalid))
    }
    picking?.let { start ->
        MomentDialog(
            title = stringResource(if (start) R.string.span_start else R.string.span_end),
            initial = (if (start) from else until)?.takeIf { it > now } ?: (from?.takeIf { it > now } ?: now).plusHours(1),
            today = now.toLocalDate(),
            onDismiss = { picking = null },
        ) { time ->
            chosen = null
            if (start) onChange(time, until) else onChange(from, time)
            picking = null
        }
    }
}

/** Picks a date from [today] on and then a time, starting at [initial]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MomentDialog(title: String, initial: LocalDateTime, today: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDateTime) -> Unit) {
    var date by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val picked = date
    if (picked != null) {
        TimeDialog(title, initial.toLocalTime(), onDismiss) { onConfirm(picked.atTime(it)) }
        return
    }
    // The date picker counts days in UTC milliseconds.
    fun millis(day: LocalDate) = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = millis(initial.toLocalDate()),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= millis(today)

            override fun isSelectableYear(year: Int) = year >= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                { date = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() } },
                enabled = state.selectedDateMillis != null,
            ) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    ) {
        DatePicker(state, title = { Text(title, modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) })
    }
}

/**
 * Plans an override from [now]: whether the user is available, and when. It starts as the opposite of what work calls
 * do now, for half an hour. Nothing is stored until [onAdd].
 */
@Composable
fun OverrideScreen(config: Config, now: LocalDateTime, onAdd: (Override) -> Unit, onClose: () -> Unit) {
    var available by rememberSaveable { mutableStateOf(!config.globalState(now).duty.ringing) }
    var from by rememberSaveable { mutableStateOf<LocalDateTime?>(null) }
    var until by rememberSaveable { mutableStateOf<LocalDateTime?>(now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(30)) }
    ScreenScaffold(
        stringResource(R.string.override_new),
        onClose,
        closes = true,
        actions = {
            TextButton(
                { until?.let { onAdd(Override(available, from?.takeIf { it > now } ?: now.truncatedTo(ChronoUnit.MINUTES), it)) } },
                enabled = until != null && validSpan(from, until, now),
                modifier = Modifier.padding(start = 4.dp, end = 12.dp),
            ) {
                Text(stringResource(R.string.add))
            }
        },
    ) {
        item {
            Column(Modifier.selectableGroup().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(true, false).forEach { option ->
                    val selected = available == option
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) { available = option },
                    ) {
                        MarkRow(
                            leading = { RadioButton(selected, onClick = null, modifier = Modifier.padding(start = 8.dp)) },
                            trailing = { OverrideMark(option, 32.dp) },
                            modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 13.dp, bottom = 13.dp),
                        ) {
                            Text(stringResource(if (option) R.string.override_available else R.string.override_unavailable), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(if (option) R.string.override_available_summary else R.string.override_unavailable_summary),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        item {
            WhenSection(from, until, now, config.hours, open = false) { start, end ->
                from = start
                until = end
            }
        }
        item {
            Text(
                stringResource(R.string.override_overlap),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}

/** Removes the override with [id], and returns it, which undoing the deletion restores. */
fun Config.withoutOverride(id: Long): Pair<Config, Override?> {
    val override = overrides.find { it.id == id } ?: return this to null
    return copy(overrides = overrides - override) to override
}

/** Puts a deleted override back, unless it is there; its id keeps its age. */
fun Config.withRestoredOverride(deleted: Override): Config =
    if (overrides.any { it.id == deleted.id }) this else copy(overrides = overrides + deleted)
