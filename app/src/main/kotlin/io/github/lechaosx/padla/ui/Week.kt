package io.github.lechaosx.padla.ui

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.HourRule
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.MINUTES_PER_DAY
import io.github.lechaosx.padla.NINE_TO_FIVE
import io.github.lechaosx.padla.TEN_TO_THREE
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Stretch
import io.github.lechaosx.padla.Weekly
import io.github.lechaosx.padla.comingPlan
import io.github.lechaosx.padla.dutyName
import io.github.lechaosx.padla.moment
import io.github.lechaosx.padla.overlapping
import io.github.lechaosx.padla.timeFormat
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun rememberTimeFormat(): DateTimeFormatter {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val locale = LocalLocale.current.platformLocale
    return remember(is24Hour, locale) { timeFormat(locale, is24Hour) }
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

/** Each group of days with its intervals. */
@Composable
fun weekLabel(week: List<Weekly>): String =
    week.filter { it.days.isNotEmpty() && it.intervals.isNotEmpty() }
        .map { "${daysLabel(it.days)} ${intervalsLabel(it.intervals)}" }
        .joinToString("\n")
        .ifEmpty { stringResource(R.string.hours_never) }

@Composable
fun moment(time: LocalDateTime, now: LocalDateTime) = LocalContext.current.moment(time, now)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    closes: Boolean = false,
    snackbarHost: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    // The large title collapses only while the content can scroll, as Material 3 does. Content that fits only below the
    // collapsed title can no longer scroll once it collapsed, so a collapsed title counts too, or it could never expand.
    val bar = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        bar,
        canScroll = { state.canScrollForward || state.canScrollBackward || bar.collapsedFraction > 0f },
    )
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = snackbarHost,
        bottomBar = bottomBar,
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
            modifier.padding(top = padding.calculateTopPadding()),
            state = state,
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/**
 * One day from 0:00 to 24:00 with its [stretches]: work by the plan in the [worked] color, and a break or overtime that
 * exceptions make hatched in its state's colors. An optional [now] marker in the minutes of the day, in the [marker]
 * color, stands out from its surroundings by a [gap] of their color, and hour labels are in the [axis] color. Work
 * [carried] from the day before shows lighter. A stretch reaching midnight, or meeting another, has a square end there,
 * continuing into it.
 */
@Composable
fun DayBar(
    stretches: List<Stretch>,
    track: Color,
    modifier: Modifier = Modifier,
    worked: Color = LocalPadlaColors.current.worked,
    height: Dp = 8.dp,
    now: Int? = null,
    carried: List<Pair<Int, Int>> = emptyList(),
    marker: Color = MaterialTheme.colorScheme.onSurface,
    gap: Color = MaterialTheme.colorScheme.background,
    axis: Color? = null,
    description: String,
) {
    val padla = LocalPadlaColors.current
    Column(modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val radius = minOf(size.height / 2, 4.dp.toPx())
            fun x(minute: Int) = size.width * minute / MINUTES_PER_DAY
            drawRoundRect(track, cornerRadius = CornerRadius(radius))
            listOf(6, 12, 18).forEach { hour ->
                drawLine(worked.copy(alpha = 0.25f), Offset(x(hour * 60), 0f), Offset(x(hour * 60), size.height), 1.dp.toPx())
            }
            carried.forEach { (start, end) ->
                // Square at midnight, where it continues from the day before.
                val shape = Path().apply {
                    addRoundRect(RoundRect(x(start), 0f, x(end), size.height, topRightCornerRadius = CornerRadius(radius), bottomRightCornerRadius = CornerRadius(radius)))
                }
                drawPath(shape, worked.copy(alpha = 0.4f))
            }
            stretches.forEachIndexed { index, (start, end, duty) ->
                val left = x(start)
                val right = x(end)
                val open = if (start == 0 || stretches.getOrNull(index - 1)?.end == start) 0f else radius
                val close = if (end == MINUTES_PER_DAY || stretches.getOrNull(index + 1)?.start == end) 0f else radius
                val shape = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left, 0f, right, size.height,
                            topLeftCornerRadius = CornerRadius(open), bottomLeftCornerRadius = CornerRadius(open),
                            topRightCornerRadius = CornerRadius(close), bottomRightCornerRadius = CornerRadius(close),
                        ),
                    )
                }
                when (duty) {
                    Duty.BREAK, Duty.OVERTIME -> {
                        // The hatch marks an exception, and the color names the state it brings.
                        val colors = padla.of(duty)
                        drawPath(shape, colors.container)
                        clipPath(shape) {
                            val step = 5.dp.toPx()
                            var offset = left - size.height
                            while (offset < right) {
                                drawLine(colors.content.copy(alpha = 0.6f), Offset(offset, size.height), Offset(offset + size.height, 0f), 1.5.dp.toPx())
                                offset += step
                            }
                        }
                        // On a panel of the same state's color, the outline keeps the stretch apart from it.
                        drawPath(shape, colors.content.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
                    }
                    else -> drawPath(shape, worked)
                }
            }
            if (now != null) {
                val top = Offset(x(now), -3.dp.toPx())
                val bottom = Offset(x(now), size.height + 3.dp.toPx())
                drawLine(gap, top, bottom, 6.dp.toPx(), StrokeCap.Round)
                drawLine(marker, top, bottom, 2.dp.toPx(), StrokeCap.Round)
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

/** What happens to work calls on a day by its [stretches], as TalkBack reads a row of the week. */
@Composable
fun planLabel(stretches: List<Stretch>): String {
    val format = rememberTimeFormat()
    val resources = LocalResources.current
    fun time(minute: Int) = format.format(LocalTime.ofSecondOfDay(minute % MINUTES_PER_DAY * 60L))
    return stretches.joinToString { (start, end, duty) -> "${resources.getString(dutyName(duty))} ${resources.getString(R.string.shift_range, time(start), time(end))}" }
        .ifEmpty { resources.getString(R.string.day_free) }
}

/**
 * The coming week of the [hours] over an hour axis, from [now] on: each moment of a weekday's row is that weekday and
 * time's next occurrence, with the exceptions that change it.
 */
@Composable
fun WeekChart(hours: List<HourRule>, now: LocalDateTime, modifier: Modifier = Modifier) {
    val today = now.toLocalDate()
    val start = today.with(TemporalAdjusters.previousOrSame(weekDays().first()))
    val config = Config(hours = hours)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (0L..6L).map(start::plusDays).forEachIndexed { index, weekday ->
            val date = if (weekday < today) weekday.plusWeeks(1) else weekday
            val stretches = config.comingPlan(date, now)
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    dayName(date.dayOfWeek, TextStyle.SHORT),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.width(36.dp),
                )
                DayBar(
                    stretches,
                    track = MaterialTheme.colorScheme.surfaceVariant,
                    axis = MaterialTheme.colorScheme.onSurfaceVariant.takeIf { index == 6 },
                    description = "${dayName(date.dayOfWeek, TextStyle.FULL)}: ${planLabel(stretches)}",
                    modifier = Modifier.weight(1f).padding(top = 5.dp),
                )
            }
        }
    }
}

/**
 * The days and hours that one tap sets up: weekdays ten to three, nine to five, eight to half past four with a lunch
 * pause, and hours for other days.
 */
val WEEK_PRESETS = listOf(
    TEN_TO_THREE,
    NINE_TO_FIVE,
    NINE_TO_FIVE.copy(intervals = listOf(Interval(LocalTime.of(8, 0), LocalTime.of(12, 0)), Interval(LocalTime.of(12, 30), LocalTime.of(16, 30)))),
    NINE_TO_FIVE.copy(days = emptySet()),
)

/** The presets of new working days, from the least working time a week, then the shortest span of a day. */
fun workingDaysPresets(): List<Weekly> {
    fun Interval.minutes() = (end.toSecondOfDay() - start.toSecondOfDay()).let { if (it > 0) it else it + MINUTES_PER_DAY * 60 } / 60
    return WEEK_PRESETS.filter { it.days.isNotEmpty() }.sortedWith(
        compareBy<Weekly> { week -> week.days.size * week.intervals.sumOf { it.minutes() } }
            .thenBy { week -> Interval(week.intervals.first().start, week.intervals.last().end).minutes() },
    )
}

/** One tap that sets up [week], named by its days and hours, or as other days without days. */
@Composable
fun WeekPreset(week: Weekly, onClick: () -> Unit) {
    val label = if (week.days.isEmpty()) stringResource(R.string.add_block_custom) else "${daysLabel(week.days)}  ${intervalsLabel(week.intervals)}"
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.padding(bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp).padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
            Icon(painterResource(R.drawable.ic_add), null, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

/**
 * Edits a caller's own [hours] below their week chart, titled [title]. Each edit reaches [onChange] as a change to apply
 * to the stored hours, so quick edits made before the previous one is stored all apply.
 */
@Composable
fun OwnHoursScreen(
    title: String,
    hours: List<Weekly>,
    onChange: ((List<Weekly>) -> List<Weekly>) -> Unit,
    onBack: () -> Unit,
) {
    fun change(index: Int, change: (Weekly) -> Weekly?) = onChange { stored ->
        val week = stored.getOrNull(index) ?: return@onChange stored
        val changed = change(week)
        stored.toMutableList().apply { if (changed == null) removeAt(index) else set(index, changed) }
    }
    val list = rememberLazyListState()
    // The list item to show once the hours have at least this many groups of days.
    var reveal by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(reveal, hours.size) {
        val (item, groups) = reveal ?: return@LaunchedEffect
        if (hours.size >= groups) {
            list.animateScrollToItem(item)
            reveal = null
        }
    }

    val outcome = when {
        hours.any { it.days.isEmpty() } -> Outcome(stringResource(R.string.block_no_days), warning = true)
        hours.any { it.overlapping().isNotEmpty() } -> Outcome(stringResource(R.string.hours_overlap), warning = true)
        hours.none { it.intervals.isNotEmpty() } -> Outcome(stringResource(R.string.own_hours_never), warning = false)
        else -> Outcome(stringResource(R.string.own_hours_outcome, LocalContext.current.ownHoursText(hours)), warning = false)
    }
    ScreenScaffold(title, onBack, state = list, bottomBar = { OutcomeBar(outcome) }) {
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(stringResource(R.string.own_hours), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                WeekChart(hours.map { HourRule(it) }, LocalDateTime.now(), Modifier.padding(top = 4.dp, bottom = 4.dp))
            }
        }
        itemsIndexed(hours) { index, week ->
            OwnHoursCard(
                week = week,
                onChange = { change(index, it) },
                onCopy = {
                    onChange { stored ->
                        val source = stored.getOrNull(index) ?: return@onChange stored
                        stored.toMutableList().apply { add(index + 1, source.copy(days = emptySet())) }
                    }
                    // The header is the first item, so the copy is item index + 2.
                    reveal = index + 2 to hours.size + 1
                },
                onDelete = { change(index) { null } },
            )
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) {
                Text(stringResource(R.string.add_block), style = MaterialTheme.typography.titleLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    WEEK_PRESETS.forEach { preset -> WeekPreset(preset) { onChange { it + preset } } }
                }
            }
        }
    }
}

/** One group of days of a caller's own hours with its hours, which [onCopy] copies to other days and [onDelete] deletes. */
@Composable
private fun OwnHoursCard(week: Weekly, onChange: ((Weekly) -> Weekly) -> Unit, onCopy: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)) {
            DaysPicker(week.days, { day -> onChange { it.copy(days = if (day in it.days) it.days - day else it.days + day) } }, Modifier.padding(end = 8.dp))
            HoursList(week.intervals, week.overlapping(), { change -> onChange { it.copy(intervals = change(it.intervals)) } }, Modifier.padding(top = 4.dp))
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                IconButton(onCopy) { Icon(painterResource(R.drawable.ic_copy), stringResource(R.string.copy_block)) }
                IconButton(onDelete) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_block)) }
            }
        }
    }
}

/** Which time of which interval the time picker changes. */
private data class Picking(val interval: Int, val end: Boolean)

/**
 * The [days] as round single-letter toggles from the locale's first day of the week, as the system's Clock app shows
 * them, with what they add up to below. A tap toggles a day through [onToggle].
 */
@Composable
fun DaysPicker(days: Set<DayOfWeek>, onToggle: (DayOfWeek) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            weekDays().forEach { day ->
                val selected = day in days
                val name = dayName(day, TextStyle.FULL)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (selected) scheme.primary else Color.Transparent)
                        .border(1.dp, if (selected) scheme.primary else scheme.outline, CircleShape)
                        .toggleable(selected, role = Role.Checkbox) { onToggle(day) }
                        .semantics { contentDescription = name },
                ) {
                    Text(
                        dayName(day, TextStyle.NARROW),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
            }
        }
        // Also without days, so that the hours below stay in place.
        Text(LocalContext.current.daysText(days), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    }
}

/**
 * The [intervals] as rows of their start and end, which a tap on either opens in the time picker, with those that
 * [overlapping] names in the error color. A row can be removed while there are more, and Add hours adds one. Each edit
 * reaches [onChange] as a change to apply.
 */
@Composable
fun HoursList(intervals: List<Interval>, overlapping: Set<Int>, onChange: ((List<Interval>) -> List<Interval>) -> Unit, modifier: Modifier = Modifier) {
    var picking by remember { mutableStateOf<Picking?>(null) }
    val format = rememberTimeFormat()
    Column(modifier) {
        intervals.forEachIndexed { index, interval ->
            val color = if (index in overlapping) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

            @Composable
            fun Time(time: LocalTime, label: Int, end: Boolean) {
                val text = format.format(time)
                val spoken = "${stringResource(label)} $text"
                Text(
                    text,
                    style = MaterialTheme.typography.titleMedium,
                    color = color,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button) { picking = Picking(index, end) }
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                        .semantics { contentDescription = spoken },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Time(interval.start, R.string.interval_start, end = false)
                Text("→", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Time(interval.end, R.string.interval_end, end = true)
                if (interval.end <= interval.start) {
                    Text(
                        stringResource(R.string.next_day),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (intervals.size > 1) {
                    IconButton({ onChange { stored -> if (stored.size > 1) stored.filterIndexed { i, _ -> i != index } else stored } }) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_interval), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        TextButton({ onChange { it + suggestedInterval(it.lastOrNull()) } }) {
            Icon(painterResource(R.drawable.ic_add), null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.add_hours), modifier = Modifier.padding(start = 8.dp))
        }
    }

    picking?.let { pick ->
        val interval = intervals.getOrNull(pick.interval) ?: return@let
        TimeDialog(
            title = stringResource(if (pick.end) R.string.interval_end else R.string.interval_start),
            time = if (pick.end) interval.end else interval.start,
            onDismiss = { picking = null },
        ) { time ->
            onChange { stored -> stored.mapIndexed { i, it -> if (i != pick.interval) it else if (pick.end) it.copy(end = time) else it.copy(start = time) } }
            picking = null
        }
    }
}

/**
 * One day of [week] from 0:00 to 24:00, as the main screen shows today: its working time, with what an interval past
 * midnight carries into the next day lighter at its start, so a pause shows as a gap.
 */
@Composable
fun WeekDayBar(week: Weekly, modifier: Modifier = Modifier) {
    fun minute(time: LocalTime) = time.hour * 60 + time.minute
    val spans = week.intervals.flatMap { interval ->
        val start = minute(interval.start)
        val end = minute(interval.end)
        if (end > start) listOf(start to end) else listOf(start to MINUTES_PER_DAY)
    }
    val carried = week.intervals.filter { it.end <= it.start && minute(it.end) > 0 }.map { 0 to minute(it.end) }
    val stretches = spans.sortedBy { it.first }
        .fold(emptyList<Pair<Int, Int>>()) { merged, span ->
            val last = merged.lastOrNull()
            if (last != null && span.first <= last.second) merged.dropLast(1) + (last.first to maxOf(last.second, span.second)) else merged + span
        }
        .map { (start, end) -> Stretch(start, end, Duty.WORK) }
    DayBar(
        stretches,
        track = MaterialTheme.colorScheme.surfaceVariant,
        height = 16.dp,
        carried = carried,
        axis = MaterialTheme.colorScheme.onSurfaceVariant,
        description = planLabel(stretches),
        modifier = modifier,
    )
}

/** A preset of [week]'s hours named briefly in the phone's clock format: 9–5, or 8–4:30 with lunch for a pause. */
@Composable
fun hoursPresetLabel(week: Weekly): String {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    fun short(time: LocalTime): String {
        val hour = if (is24Hour) time.hour else (time.hour + 11) % 12 + 1
        return if (time.minute == 0) "$hour" else "$hour:%02d".format(time.minute)
    }
    val range = "${short(week.intervals.first().start)}–${short(week.intervals.last().end)}"
    return if (week.intervals.size > 1) stringResource(R.string.preset_with_lunch, range) else range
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
