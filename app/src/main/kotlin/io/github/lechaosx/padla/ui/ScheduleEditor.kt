package io.github.lechaosx.padla.ui

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Block
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.MINUTES_PER_DAY
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Schedule
import io.github.lechaosx.padla.moment
import io.github.lechaosx.padla.timeFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun rememberTimeFormat(date: String = ""): DateTimeFormatter {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val locale = LocalLocale.current.platformLocale
    return remember(date, is24Hour, locale) { timeFormat(locale, is24Hour, date) }
}

fun weekDays(): List<DayOfWeek> {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    return (0L..6L).map(first::plus)
}

fun dayName(day: DayOfWeek, style: TextStyle): String =
    day.getDisplayName(style, Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }

/** [days] in week order, with runs of three or more days joined into a range. */
fun daysLabel(days: Set<DayOfWeek>): String {
    val runs = mutableListOf<MutableList<DayOfWeek>>()
    var previous: DayOfWeek? = null
    weekDays().filter { it in days }.forEach { day ->
        if (previous != null && previous.plus(1) == day) runs.last() += day else runs += mutableListOf(day)
        previous = day
    }
    return runs.joinToString { run ->
        if (run.size >= 3) "${dayName(run.first(), TextStyle.SHORT)}–${dayName(run.last(), TextStyle.SHORT)}"
        else run.joinToString { dayName(it, TextStyle.SHORT) }
    }
}

@Composable
fun intervalsLabel(intervals: List<Interval>): String {
    val format = rememberTimeFormat()
    val resources = LocalResources.current
    return intervals.joinToString {
        resources.getString(if (it.end > it.start) R.string.shift_range else R.string.shift_overnight, format.format(it.start), format.format(it.end))
    }
}

/** The intervals that start on [day], or that the day is free. */
@Composable
fun dayLabel(schedule: Schedule, day: DayOfWeek): String =
    intervalsLabel(schedule.blocks.filter { day in it.days }.flatMap { it.intervals }.distinct().sortedBy { it.start })
        .ifEmpty { stringResource(R.string.day_free) }

/** Each block's days and intervals. */
@Composable
fun scheduleLabel(schedule: Schedule): String =
    schedule.blocks.filter { it.days.isNotEmpty() && it.intervals.isNotEmpty() }
        .map { "${daysLabel(it.days)} ${intervalsLabel(it.intervals)}" }
        .joinToString("\n")
        .ifEmpty { stringResource(R.string.hours_never) }

@Composable
fun moment(time: LocalDateTime) = LocalContext.current.moment(time)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    closes: Boolean = false,
    snackbarHost: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = snackbarHost,
        topBar = {
            LargeTopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onBack) {
                        if (closes) Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) else Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
                actions = actions,
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            // Below the bar rather than scrolling under it, so that sticky headers stick below it.
            Modifier.padding(top = padding.calculateTopPadding()),
            state = state,
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/**
 * One day from 0:00 to 24:00 with its worked [spans] in minutes, an optional [now] marker, a striped [override]
 * span, and hour labels in the [axis] color. A span reaching midnight has a square end, continuing into the neighboring day.
 */
@Composable
fun DayBar(
    spans: List<Pair<Int, Int>>,
    color: Color,
    track: Color,
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    now: Int? = null,
    gap: Color = Color.Transparent,
    override: Pair<Int, Int>? = null,
    axis: Color? = null,
    description: String,
) {
    Column(modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val radius = CornerRadius(minOf(size.height / 2, 4.dp.toPx()))
            fun x(minute: Int) = size.width * minute / MINUTES_PER_DAY
            drawRoundRect(track, cornerRadius = radius)
            listOf(6, 12, 18).forEach { hour ->
                drawLine(color.copy(alpha = 0.25f), Offset(x(hour * 60), 0f), Offset(x(hour * 60), size.height), 1.dp.toPx())
            }
            val worked = {
                spans.forEach { (start, end) ->
                    drawRoundRect(color, Offset(x(start), 0f), Size(x(end) - x(start), size.height), radius)
                    val square = radius.x.coerceAtMost((x(end) - x(start)) / 2)
                    if (start == 0) drawRect(color, Offset(0f, 0f), Size(square, size.height))
                    if (end == MINUTES_PER_DAY) drawRect(color, Offset(size.width - square, 0f), Size(square, size.height))
                }
            }
            if (override == null) {
                worked()
            } else {
                val (from, to) = override
                clipRect(x(from), 0f, x(to), size.height, ClipOp.Difference) { worked() }
                clipRect(x(from), 0f, x(to), size.height) {
                    val step = 7.dp.toPx()
                    var offset = x(from) - size.height
                    while (offset < x(to)) {
                        drawLine(color.copy(alpha = 0.75f), Offset(offset, size.height), Offset(offset + size.height, 0f), 2.dp.toPx())
                        offset += step
                    }
                }
            }
            if (now != null) {
                val top = Offset(x(now), -7.dp.toPx())
                val bottom = Offset(x(now), size.height + 7.dp.toPx())
                drawLine(gap, top, bottom, 7.dp.toPx(), StrokeCap.Round)
                drawCircle(gap, 7.dp.toPx(), top)
                drawLine(color, top, bottom, 3.dp.toPx(), StrokeCap.Round)
                drawCircle(color, 5.dp.toPx(), top)
            }
        }
        if (axis != null) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                listOf(0, 6, 12, 18, 24).forEach { hour ->
                    Text(
                        "$hour",
                        style = MaterialTheme.typography.labelMedium,
                        color = axis,
                        modifier = Modifier.align(BiasAlignment(hour / 12f - 1, 0f)),
                    )
                }
            }
        }
    }
}

/** The worked time of each day in a week, as the union of all blocks, over an hour axis. */
@Composable
fun WeekChart(schedule: Schedule, modifier: Modifier = Modifier) {
    val start = LocalDate.now().with(TemporalAdjusters.previousOrSame(weekDays().first()))
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (0L..6L).map(start::plusDays).forEachIndexed { index, date ->
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    dayName(date.dayOfWeek, TextStyle.SHORT),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.width(36.dp),
                )
                DayBar(
                    schedule.workedMinutes(date),
                    color = LocalPadlaColors.current.worked,
                    track = MaterialTheme.colorScheme.surfaceVariant,
                    height = 8.dp,
                    axis = MaterialTheme.colorScheme.onSurfaceVariant.takeIf { index == 6 },
                    description = "${dayName(date.dayOfWeek, TextStyle.FULL)}: ${dayLabel(schedule, date.dayOfWeek)}",
                    modifier = Modifier.weight(1f).padding(top = 5.dp),
                )
            }
        }
    }
}

/** Which time of which interval the time picker changes. */
private data class Picking(val block: Int, val interval: Int, val end: Boolean)

/**
 * Edits [schedule]. Each edit reaches [onChange] as a change to apply to the stored schedule, so quick edits made before
 * the previous one is stored all apply.
 */
@Composable
fun HoursScreen(title: String, subtitle: String?, schedule: Schedule, onChange: ((Schedule) -> Schedule) -> Unit, onBack: () -> Unit) {
    var picking by remember { mutableStateOf<Picking?>(null) }
    fun change(index: Int, change: (Block) -> Block?) = onChange { stored ->
        val block = stored.blocks.getOrNull(index) ?: return@onChange stored
        val changed = change(block)
        Schedule(stored.blocks.toMutableList().apply { if (changed == null) removeAt(index) else set(index, changed) })
    }

    val list = rememberLazyListState()
    // The list item to show once the schedule has at least this many blocks.
    var reveal by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(reveal, schedule.blocks.size) {
        val (item, blocks) = reveal ?: return@LaunchedEffect
        if (schedule.blocks.size >= blocks) {
            list.animateScrollToItem(item)
            reveal = null
        }
    }

    ScreenScaffold(title, onBack, state = list) {
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                subtitle?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                WeekChart(schedule, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
            }
        }
        itemsIndexed(schedule.blocks) { index, block ->
            BlockCard(
                block = block,
                onChange = { change(index, it) },
                onPick = { interval, end -> picking = Picking(index, interval, end) },
                onCopy = {
                    onChange { stored ->
                        val source = stored.blocks.getOrNull(index) ?: return@onChange stored
                        Schedule(stored.blocks.toMutableList().apply { add(index + 1, source.copy(days = emptySet())) })
                    }
                    // The header is the first item, so the copy is item index + 2.
                    reveal = index + 2 to schedule.blocks.size + 1
                },
                onDelete = { change(index) { null } },
            )
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) {
                Text(stringResource(R.string.add_block), style = MaterialTheme.typography.titleLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    PRESETS.forEach { preset ->
                        val label = if (preset.days.isEmpty()) stringResource(R.string.add_block_custom) else "${daysLabel(preset.days)}  ${intervalsLabel(preset.intervals)}"
                        Surface(
                            onClick = { onChange { Schedule(it.blocks + preset) } },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(48.dp).padding(start = 12.dp, end = 16.dp)) {
                                Icon(painterResource(R.drawable.ic_add), null, modifier = Modifier.size(18.dp))
                                Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    picking?.let { pick ->
        val interval = schedule.blocks.getOrNull(pick.block)?.intervals?.getOrNull(pick.interval) ?: return@let
        TimeDialog(
            title = stringResource(if (pick.end) R.string.interval_end else R.string.interval_start),
            time = if (pick.end) interval.end else interval.start,
            onDismiss = { picking = null },
        ) { time ->
            change(pick.block) { block ->
                block.copy(
                    intervals = block.intervals.mapIndexed { i, it ->
                        if (i != pick.interval) it else if (pick.end) it.copy(end = time) else it.copy(start = time)
                    },
                )
            }
            picking = null
        }
    }
}

private val WEEKDAYS = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
private val PRESETS = listOf(
    Block(WEEKDAYS, listOf(Interval(LocalTime.of(9, 0), LocalTime.of(17, 0)))),
    Block(WEEKDAYS, listOf(Interval(LocalTime.of(8, 0), LocalTime.of(12, 0)), Interval(LocalTime.of(12, 30), LocalTime.of(16, 30)))),
    Block(emptySet(), listOf(Interval(LocalTime.of(9, 0), LocalTime.of(17, 0)))),
)

@Composable
private fun BlockCard(
    block: Block,
    onChange: ((Block) -> Block) -> Unit,
    onPick: (interval: Int, end: Boolean) -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(end = 8.dp)) {
                weekDays().forEach { day ->
                    val selected = day in block.days
                    val name = dayName(day, TextStyle.FULL)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .toggleable(selected, role = Role.Checkbox) { onChange { it.copy(days = if (day in it.days) it.days - day else it.days + day) } }
                            .semantics { contentDescription = name },
                    ) {
                        Text(
                            dayName(day, TextStyle.SHORT),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (block.days.isEmpty()) {
                Text(
                    stringResource(R.string.block_no_days),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            block.intervals.forEachIndexed { index, interval ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                    TimeChip(interval.start, stringResource(R.string.interval_start)) { onPick(index, false) }
                    Text("–", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 8.dp))
                    TimeChip(interval.end, stringResource(R.string.interval_end)) { onPick(index, true) }
                    if (interval.end <= interval.start) {
                        Text(
                            stringResource(R.string.next_day),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (block.intervals.size > 1) {
                        IconButton({ onChange { if (it.intervals.size > 1) it.copy(intervals = it.intervals.filterIndexed { i, _ -> i != index }) else it } }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_interval), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (block.intervals.isEmpty()) {
                Text(
                    stringResource(R.string.block_no_intervals),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                TextButton({ onChange { it.copy(intervals = it.intervals + suggestedInterval(it.intervals.lastOrNull())) } }) {
                    Icon(painterResource(R.drawable.ic_add), null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.add_interval), modifier = Modifier.padding(start = 8.dp))
                }
                Spacer(Modifier.weight(1f))
                IconButton(onCopy) { Icon(painterResource(R.drawable.ic_copy), stringResource(R.string.copy_block)) }
                IconButton(onDelete) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_block)) }
            }
        }
    }
}

/**
 * An interval to add after [last]: an hour later, so 9–12 becomes a day with a lunch pause, and ending by 23:00, so it
 * stays within the day.
 */
private fun suggestedInterval(last: Interval?): Interval {
    val start = last?.takeIf { it.end > it.start && it.end < LocalTime.of(22, 0) }?.end?.plusHours(1)
        ?: return Interval(LocalTime.of(9, 0), LocalTime.of(17, 0))
    return Interval(start, if (start < LocalTime.of(19, 0)) start.plusHours(4) else LocalTime.of(23, 0))
}

@Composable
private fun TimeChip(time: LocalTime, label: String, onClick: () -> Unit) {
    val text = rememberTimeFormat().format(time)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.semantics { contentDescription = "$label $text" },
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp).clearAndSetSemantics {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(title: String, time: LocalTime, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(LocalContext.current))
    var typing by rememberSaveable { mutableStateOf(false) }
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = { TextButton({ onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
        modeToggleButton = {
            IconButton({ typing = !typing }) {
                Icon(
                    painterResource(if (typing) R.drawable.ic_clock else R.drawable.ic_keyboard),
                    stringResource(if (typing) R.string.time_dial else R.string.time_keyboard),
                )
            }
        },
    ) {
        if (typing) TimeInput(state) else TimePicker(state)
    }
}
