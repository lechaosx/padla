package io.github.lechaosx.padla.ui

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.HourCheck
import io.github.lechaosx.padla.HourRule
import io.github.lechaosx.padla.TEN_TO_THREE
import io.github.lechaosx.padla.Once
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Weekly
import io.github.lechaosx.padla.available
import io.github.lechaosx.padla.availableAt
import io.github.lechaosx.padla.dayPlan
import io.github.lechaosx.padla.edges
import io.github.lechaosx.padla.globalState
import io.github.lechaosx.padla.hourChecks
import io.github.lechaosx.padla.nextChangeAfter
import io.github.lechaosx.padla.once
import io.github.lechaosx.padla.overlapping
import io.github.lechaosx.padla.plan
import io.github.lechaosx.padla.ringing
import io.github.lechaosx.padla.timeSpan
import io.github.lechaosx.padla.withNewHourRule
import io.github.lechaosx.padla.withoutPast
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * A rule's effect, [available] or not, as a round mark with the time card in or out: filled in the colors of the state
 * an exception ([once]) brings, as an exception changes the state, and outlined in ink otherwise, as working days only
 * plan it.
 */
@Composable
fun HourMark(available: Boolean, once: Boolean, size: Dp = 40.dp) {
    val icon = if (available) R.drawable.ic_ringing else R.drawable.ic_rejecting
    val modifier = Modifier.size(size)
    if (once) {
        val colors = LocalPadlaColors.current.of(if (available) Duty.OVERTIME else Duty.BREAK)
        Box(contentAlignment = Alignment.Center, modifier = modifier.background(colors.container, CircleShape)) {
            Icon(painterResource(icon), null, tint = colors.content, modifier = Modifier.size(size * 0.55f))
        }
    } else {
        val scheme = MaterialTheme.colorScheme
        Box(contentAlignment = Alignment.Center, modifier = modifier.background(scheme.background, CircleShape).border(1.5.dp, scheme.outline, CircleShape)) {
            Icon(painterResource(icon), null, tint = scheme.onSurface, modifier = Modifier.size(size * 0.55f))
        }
    }
}

@Composable
private fun effectName(available: Boolean) = stringResource(if (available) R.string.available else R.string.unavailable)

/** What work calls do while a rule that makes the user [available] or not decides. */
@Composable
private fun effectLine(available: Boolean) =
    stringResource(R.string.rule_effect, effectName(available), stringResource(if (available) R.string.effect_ring else R.string.effect_reject))

/** When [rule] applies, as of [now]: the days of working days, or an exception's span. */
@Composable
private fun whenTitle(rule: HourRule, now: LocalDateTime): String = when (val time = rule.`when`) {
    is Weekly -> daysLabel(time.days).ifEmpty { stringResource(R.string.hours_never) }
    is Once -> spanLine(time.from, time.until, now)
}

private fun whenGlyph(rule: HourRule) = if (rule.`when` is Once) R.drawable.ic_calendar else R.drawable.ic_repeat

/** The glyph of when [rule] applies and [text], centered on its first line, as a long text wraps. */
@Composable
private fun TitleLine(rule: HourRule, text: String) {
    Row {
        val line = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }
        Box(Modifier.padding(end = 6.dp).height(line), contentAlignment = Alignment.Center) {
            Icon(painterResource(whenGlyph(rule)), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** What the [check] of the rule at [index] among [hours] says about it at [now]: a warning, or a quiet note. */
@Composable
private fun HourNotes(hours: List<HourRule>, index: Int, check: HourCheck, now: LocalDateTime) {
    val context = LocalContext.current
    context.hourWarning(hours, index, check, now)?.let { Warning(it) } ?: context.exceptNote(hours, index, check, now)?.let { Note(it) }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
}

/** The rail's center from the start of a row; the numbers sit on it and it ends in the final row's glyph. */
private val RAIL = 36.dp

/** Draws the rail behind a row from its top, or with [first] from its number, to its bottom. */
private fun Modifier.rail(color: Color, first: Boolean): Modifier = drawBehind {
    // Rows are 12dp apart, so the rail reaches up across the gap to meet the row above.
    val top = if (first) 30.dp.toPx() else -12.dp.toPx()
    drawLine(color, Offset(RAIL.toPx(), top), Offset(RAIL.toPx(), size.height), 2.dp.toPx())
}

/**
 * The rule at [index] among [hours], numbered in the order that decides, with when it applies as of [now], its
 * intervals, its effect, and what its [check] says. It is dimmed while it decides nothing, and its outline lights up by
 * [emphasis] from 0 to 1, read while drawing. A tap opens it, the handle reorders it by dragging or by a menu that moves
 * it, and a [swipe] either way slides it away beside its number and calls [onSwiped].
 */
@Composable
private fun HourRow(
    hours: List<HourRule>,
    index: Int,
    checked: Pair<List<HourRule>, HourCheck>?,
    now: LocalDateTime,
    lifted: Boolean,
    emphasis: () -> Float,
    swipe: Swipe,
    onSwiped: () -> Unit,
    onClick: () -> Unit,
    onMove: ((Int) -> Unit)?,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier,
) {
    val rule = hours[index]
    val title = whenTitle(rule, now)
    val dim = if (checked?.second?.never == true || checked?.second?.changesNothing == true) 0.55f else 1f
    val accent = LocalPadlaColors.current.work.container
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (lifted) {
                    Modifier
                        .padding(horizontal = 4.dp)
                        .shadow(8.dp, RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(20.dp))
                } else {
                    Modifier
                },
            )
            .drawBehind {
                val lit = emphasis()
                if (lit > 0f) {
                    val width = 3.dp.toPx()
                    val inset = 4.dp.toPx() + width / 2
                    drawRoundRect(
                        accent.copy(alpha = lit),
                        topLeft = Offset(inset, width / 2),
                        size = Size(size.width - 2 * inset, size.height - width),
                        cornerRadius = CornerRadius(20.dp.toPx()),
                        style = Stroke(width),
                    )
                }
            }
            .swipeable(swipe, enabled = !lifted)
            .clickable(onClick = onClick)
            .padding(start = 16.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 12.dp)
                .width(40.dp)
                .alpha(dim)
                .background(if (lifted) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.background),
        ) {
            Text(
                "${index + 1}",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, lineHeight = 32.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        // The whole row takes the swipe, but only what follows the number slides, so the number stays on the rail.
        SwipedAway(swipe, onSwiped, Modifier.weight(1f)) {
            Row(Modifier.padding(top = 8.dp, bottom = 8.dp, end = if (onMove == null) 20.dp else 0.dp)) {
                Box(Modifier.padding(start = 8.dp).alpha(dim)) { HourMark(rule.available, rule.`when` is Once) }
                Column(Modifier.weight(1f).padding(start = 14.dp, top = 2.dp)) {
                    Column(Modifier.alpha(dim)) {
                        TitleLine(rule, title)
                        when (val time = rule.`when`) {
                            is Weekly -> Text(intervalsLabel(time.intervals), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            is Once -> Text(
                                effectLine(time.available),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    // By its id, as the snapshot may hold the rule as it was before an edit.
                    checked?.let { (rules, check) -> rules.indexOfFirst { it.id == rule.id }.takeIf { it >= 0 }?.let { HourNotes(rules, it, check, now) } }
                }
                if (onMove != null) {
                    var menu by remember { mutableStateOf(false) }
                    val description = stringResource(R.string.reorder, index + 1, title)
                    // The gesture outlives the item's recompositions while it moves through the list, so it calls the latest callbacks.
                    val start by rememberUpdatedState(onDragStart)
                    val move by rememberUpdatedState(onDrag)
                    val end by rememberUpdatedState(onDragEnd)
                    Box {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                // Vertical only, so that a horizontal swipe from the handle deletes the rule like one from the rest of the row.
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragStart = { start() },
                                        onVerticalDrag = { change, amount ->
                                            change.consume()
                                            move(amount)
                                        },
                                        onDragEnd = { end() },
                                        onDragCancel = { end() },
                                    )
                                }
                                .clickable(role = Role.Button) { menu = true }
                                .semantics { contentDescription = description },
                        ) {
                            Icon(painterResource(R.drawable.ic_drag), null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.move_up)) },
                                enabled = index > 0,
                                onClick = {
                                    menu = false
                                    onMove(index - 1)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.move_down)) },
                                enabled = index < hours.lastIndex,
                                onClick = {
                                    menu = false
                                    onMove(index + 1)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * What the main screen says of the exceptions as of [now]: the first one in the list [running] now, also where working
 * days above it decide, or else the [next] of those to start later.
 */
data class ExceptionsPreview(val running: Once?, val next: Once?)

fun Config.exceptionsPreview(now: LocalDateTime): ExceptionsPreview {
    val live = withoutPast(now).hours.mapNotNull { it.once }
    return ExceptionsPreview(live.firstOrNull { it.covers(now) }, live.filter { it.from > now }.minByOrNull { it.from })
}

/**
 * One line on the working hours of [config] as of [now]: that work calls are always rejected without working days, and
 * the exceptions, or that none are planned.
 */
@Composable
fun hoursLine(config: Config, now: LocalDateTime): String {
    val (running, next) = config.exceptionsPreview(now)
    val exceptions = when {
        running != null -> running.until?.let { stringResource(R.string.exception_running, moment(it, now, end = true)) }
            ?: stringResource(R.string.exception_since, moment(running.from, now))
        next != null -> stringResource(R.string.exceptions_next, LocalContext.current.timeSpan(next.from, next.until, now, byEnd = false))
        else -> null
    }
    if (config.hours.plan.isNotEmpty()) return exceptions ?: stringResource(R.string.exceptions_none)
    return exceptions?.let { stringResource(R.string.hours_none_and, it) } ?: stringResource(R.string.hours_none)
}

/** The fixed end of the list: any time no rule covers, when work calls are rejected. The rail ends in its glyph when rules are [connected] above it. */
@Composable
private fun AnyOtherTime(connected: Boolean) {
    Column(Modifier.fillMaxWidth().then(if (connected) Modifier.rail(MaterialTheme.colorScheme.outlineVariant, first = false) else Modifier)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            // Wider than the rules above, as the floor they rest on, with its glyph where the rail ends.
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 28.dp, top = 14.dp, bottom = 16.dp)) {
                // A bare glyph, as a container would read as a rule of its own.
                Icon(painterResource(R.drawable.ic_clock), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                Column(Modifier.weight(1f).padding(start = 20.dp, end = 8.dp)) {
                    Text(stringResource(R.string.any_other_time), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.notification_rejected), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HourMark(available = false, once = false, 24.dp)
            }
        }
    }
}

@Composable
private fun AddButton(icon: Int, text: String, onClick: () -> Unit) {
    OutlinedButton(onClick, modifier = Modifier.padding(bottom = 8.dp)) {
        Icon(painterResource(icon), null, modifier = Modifier.size(18.dp))
        Text(text, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Lights an element up and lets it fade, so that the eye finds it; steady for a while when the system turns animations off. */
private suspend fun Animatable<Float, AnimationVector1D>.lightUp() {
    if (ValueAnimator.areAnimatorsEnabled()) {
        animateTo(1f, tween(250))
        animateTo(0f, tween(900, delayMillis = 600))
    } else {
        snapTo(1f)
        delay(1500)
        snapTo(0f)
    }
}

/**
 * The working hours: the coming days, how Padla reads the list, the rules that have not ended by [now] in the order
 * that decides, and any other time. A tap opens a rule, its handle reorders it, and a swipe either way deletes it, which
 * [snackbar] offers to undo. The rule with the id [reveal] is scrolled to and lit up, and then [onRevealed].
 */
@Composable
fun WorkingHoursScreen(
    config: Config,
    now: LocalDateTime,
    update: ((Config) -> Config) -> Unit,
    snackbar: SnackbarHostState,
    onRule: (id: Long) -> Unit,
    onNew: (HourDraft) -> Unit,
    onDelete: (id: Long) -> Unit,
    onBack: () -> Unit,
    reveal: Long? = null,
    onRevealed: () -> Unit = {},
) {
    // Undo belongs to this screen; once the user leaves it, the deletion stands.
    DisposableEffect(snackbar) { onDispose { snackbar.currentSnackbarData?.dismiss() } }
    val live = config.withoutPast(now)
    // While a rule is dragged, the list shows the order it would get, and the stored rules change on the drop.
    var shown by remember(live.hours) { mutableStateOf(live.hours) }
    var dragged by remember { mutableStateOf<Long?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val list = rememberLazyListState()
    // The rows' warnings follow the stored rules, and change only while nothing is dragged or touched, so that no row
    // changes its height under the finger.
    val touching = remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(live.hours to live.hourChecks(now)) }
    LaunchedEffect(live, now, touching.value, dragged) {
        if (!touching.value && dragged == null) checked = live.hours to live.hourChecks(now)
    }
    // The chart and the intro come before the rules.
    val firstRow = 2
    fun move(change: (Config) -> Config) {
        // Undo restores into the list as the deletion left it, so a move ends the offer.
        snackbar.currentSnackbarData?.dismiss()
        update(change)
    }

    val emphasis = remember { Animatable(0f) }
    var lit by remember { mutableStateOf<Long?>(null) }
    // Keyed by whether the rule is there yet, so that the stored list changing meanwhile does not restart it.
    LaunchedEffect(reveal, shown.any { it.id == reveal }) {
        val position = shown.indexOfFirst { it.id == reveal }.takeIf { reveal != null && it >= 0 } ?: return@LaunchedEffect
        try {
            list.animateScrollToItem(firstRow + position)
            lit = reveal
            emphasis.lightUp()
        } finally {
            lit = null
            onRevealed()
        }
    }

    fun drag(delta: Float) {
        val key = dragged ?: return
        val position = shown.indexOfFirst { it.id == key }.takeIf { it >= 0 } ?: return
        offset += delta
        val items = list.layoutInfo.visibleItemsInfo
        val current = items.find { it.key == key } ?: return
        // Until the list is laid out in the new order, its positions would swap the rule straight back.
        val laid = items.mapNotNull { item -> shown.indexOfFirst { it.id == item.key }.takeIf { it >= 0 } }
        if (laid != laid.sorted()) return
        val neighbor = if (offset > 0) position + 1 else position - 1
        if (neighbor !in shown.indices) return
        val other = items.find { it.key == shown[neighbor].id } ?: return
        val top = current.offset + offset
        if (offset > 0 && top + current.size > other.offset + other.size / 2) {
            shown = shown.toMutableList().apply { add(neighbor, removeAt(position)) }
            offset -= (other.offset + other.size) - (current.offset + current.size)
        } else if (offset < 0 && top < other.offset + other.size / 2) {
            shown = shown.toMutableList().apply { add(neighbor, removeAt(position)) }
            offset -= other.offset - current.offset
        }
    }

    // Scrolls while the dragged rule is held near an edge, so that it can reach rules out of view.
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    val step = with(LocalDensity.current) { 6.dp.toPx() }
    LaunchedEffect(dragged) {
        val key = dragged ?: return@LaunchedEffect
        while (true) {
            withFrameNanos {}
            val info = list.layoutInfo
            val current = info.visibleItemsInfo.find { it.key == key } ?: continue
            val top = current.offset + offset
            val speed = when {
                top < edge -> -step
                top + current.size > info.viewportEndOffset - edge -> step
                else -> continue
            }
            offset += list.scrollBy(speed)
            drag(0f)
        }
    }

    fun drop() {
        val key = dragged ?: return
        val to = shown.indexOfFirst { it.id == key }
        if (to >= 0 && shown != live.hours) move { it.withHourRuleMoved(key, shown.getOrNull(to + 1)?.id) }
        dragged = null
        offset = 0f
    }

    ScreenScaffold(stringResource(R.string.hours_title), onBack, state = list, snackbarHost = { SnackbarHost(snackbar) }, modifier = Modifier.touching(touching)) {
        item(key = "chart") {
            WeekChart(shown, now, Modifier.padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 4.dp))
        }
        item(key = "intro") {
            Text(
                stringResource(R.string.hours_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp).padding(top = 8.dp),
            )
        }
        itemsIndexed(shown, key = { _, it -> it.id }) { index, rule ->
            val isLifted = dragged == rule.id
            val delete = stringResource(R.string.delete_rule, index + 1, whenTitle(rule, now))
            HourRow(
                shown,
                index,
                checked.first.indexOfFirst { it.id == rule.id }.takeIf { it >= 0 }?.let { stored -> checked.first to checked.second[stored] },
                now,
                lifted = isLifted,
                emphasis = { if (lit == rule.id) emphasis.value else 0f },
                swipe = rememberSwipe(),
                onSwiped = { onDelete(rule.id) },
                onClick = { onRule(rule.id) },
                onMove = if (shown.size > 1) {
                    { to ->
                        // Before the rule that will follow it: the one now at its target, or the one after that downwards.
                        val before = shown.getOrNull(if (to > index) to + 1 else to)?.id
                        move { it.withHourRuleMoved(rule.id, before) }
                    }
                } else {
                    null
                },
                onDragStart = {
                    dragged = rule.id
                    offset = 0f
                },
                onDrag = ::drag,
                onDragEnd = ::drop,
                // A swiped-away rule is already out of sight, so it leaves without fading.
                modifier = (if (isLifted) {
                    Modifier.zIndex(1f).graphicsLayer { translationY = offset }
                } else {
                    Modifier.animateItem(fadeOutSpec = null).rail(MaterialTheme.colorScheme.outlineVariant, first = index == 0)
                })
                    .semantics { customActions = listOf(CustomAccessibilityAction(delete) { onDelete(rule.id); true }) },
            )
        }
        item(key = "any other time") {
            AnyOtherTime(connected = shown.isNotEmpty())
        }
        item(key = "add") {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) {
                Text(stringResource(R.string.add_rule), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    AddButton(R.drawable.ic_repeat, stringResource(R.string.working_days)) { onNew(newWeeklyDraft()) }
                    AddButton(R.drawable.ic_calendar, stringResource(R.string.exception)) { onNew(config.newOnceDraft(LocalDateTime.now())) }
                }
            }
        }
    }
}

/** The first day after the one of [now] on which the [plan] has working time, within a week. */
private fun nextWorkingDay(now: LocalDateTime, plan: Config): LocalDate? =
    (1L..7L).map { now.toLocalDate().plusDays(it) }.firstOrNull { date -> plan.dayPlan(date).any { it.duty == Duty.WORK } }

/**
 * The spans that suit an exception that makes the user [available] or not, as of [now] by the plan of [config]: each
 * changes when work calls ring, and none repeats another, from the shortest. They start and end on whole minutes.
 */
fun oncePresets(available: Boolean, now: LocalDateTime, config: Config): List<SpanPreset> =
    unsortedOncePresets(available, now, config).byLength(now.truncatedTo(ChronoUnit.MINUTES))

private fun unsortedOncePresets(available: Boolean, now: LocalDateTime, config: Config): List<SpanPreset> {
    val plan = config.hours.plan
    val minute = now.truncatedTo(ChronoUnit.MINUTES)
    val working = plan.availableAt(minute)
    val shiftEnd = if (working) plan.nextChangeAfter(minute) else null
    val midnight = minute.toLocalDate().plusDays(1).atStartOfDay()
    if (available) {
        if (!working) return listOf(SpanPreset(R.string.preset_half_hour, null, minute.plusMinutes(30)), SpanPreset(R.string.preset_hour, null, minute.plusHours(1)), SpanPreset(R.string.preset_two_hours, null, minute.plusHours(2)))
        // During working hours work calls ring until the day's work ends, past pauses that start on the day the current
        // shift started, so the span starts then. A shift that runs to or past midnight ends the day's work.
        var workEnd = shiftEnd ?: return emptyList()
        val shiftStart = plan.edges(minute.minusDays(8), minute.plusMinutes(1)).lastOrNull { plan.availableAt(it) && !plan.availableAt(it.minusMinutes(1)) } ?: minute
        val dayEnd = shiftStart.toLocalDate().plusDays(1).atStartOfDay()
        while (true) {
            val start = plan.nextChangeAfter(workEnd)?.takeIf { it < dayEnd } ?: break
            workEnd = plan.nextChangeAfter(start) ?: break
        }
        return listOf(SpanPreset(R.string.preset_hour_after, workEnd, workEnd.plusHours(1)), SpanPreset(R.string.preset_two_hours_after, workEnd, workEnd.plusHours(2)))
    }
    return buildList {
        if (working) {
            // A span that reaches the end of the shift stops work calls as the rest of the shift does.
            listOf(30L to R.string.preset_half_hour, 60L to R.string.preset_hour).forEach { (minutes, label) ->
                val end = minute.plusMinutes(minutes)
                if (shiftEnd == null || end < shiftEnd) add(SpanPreset(label, null, end))
            }
            if (shiftEnd != null) add(SpanPreset(R.string.preset_shift, null, shiftEnd))
        }
        val after = shiftEnd ?: minute
        val worksLater = after < midnight && (plan.availableAt(after) || plan.nextChangeAfter(after)?.let { it < midnight } == true)
        if (worksLater) add(SpanPreset(R.string.preset_day, null, midnight))
        nextWorkingDay(minute, Config(hours = plan))?.let { add(SpanPreset(R.string.preset_next_day, it.atStartOfDay(), it.plusDays(1).atStartOfDay())) }
    }
}

/**
 * A [rule] being edited before it is stored, which was [initial] when editing began, a new one while its id is 0. An
 * edited rule goes below the rules with the ids [above], and below rules stored meanwhile, whose ids are from [nextId]
 * on; a new one goes where it takes effect.
 */
@Serializable
data class HourDraft(val initial: HourRule, val rule: HourRule, val above: List<Long>, val nextId: Long = Long.MAX_VALUE) {
    val new: Boolean get() = initial.id == 0L

    val changed: Boolean get() = rule != initial

    /** Whether the times differ from those editing began with; an exception's effect is not one of them. */
    val timesChanged: Boolean get() = times(rule) != times(initial)

    private fun times(rule: HourRule) = rule.`when`.let { if (it is Once) it.copy(available = true) else it }
}

/** New working days during [week]. */
fun newWeeklyDraft(week: Weekly = TEN_TO_THREE): HourDraft {
    val rule = HourRule(week)
    return HourDraft(rule, rule, emptyList())
}

/**
 * A new exception as of [now] that makes the user [available] or not, by default the opposite of what work calls do now
 * by the rules, whether or not Padla is on, over the first span that suits it.
 */
fun Config.newOnceDraft(now: LocalDateTime, available: Boolean = !copy(enabled = true).globalState(now).duty.ringing): HourDraft {
    val minute = now.truncatedTo(ChronoUnit.MINUTES)
    val preset = oncePresets(available, minute, this).firstOrNull()
    val rule = HourRule(Once(preset?.from ?: minute, preset?.until ?: minute.plusHours(1), available))
    return HourDraft(rule, rule, emptyList())
}

/** Edits the stored [rule] in its place among the rules that have not ended by [now]. */
fun Config.hourDraft(rule: HourRule, now: LocalDateTime): HourDraft =
    HourDraft(rule, rule, withoutPast(now).hours.takeWhile { it.id != rule.id }.map { it.id }, nextId)

/**
 * Stores [draft]: a new rule where it takes effect with a new id, and an edited one with its id below the last of the
 * rules it goes below that is still there, or at the top. Returns where it is. Exceptions a tap added meanwhile at the
 * top stay above an edited rule.
 */
fun Config.withHourDraft(draft: HourDraft): Pair<Config, Int> {
    if (draft.new) return withNewHourRule(draft.rule)
    val others = hours.filter { it.id != draft.initial.id }
    val index = maxOf(others.indexOfLast { it.id in draft.above }, others.indexOfLast { it.id >= draft.nextId }) + 1
    return copy(hours = others.toMutableList().apply { add(index, draft.rule.copy(id = draft.initial.id)) }) to index
}

/** Moves the rule with [id] before the one with [before], or last if null or no longer there. */
fun Config.withHourRuleMoved(id: Long, before: Long?): Config {
    val rule = hours.find { it.id == id } ?: return this
    val rest = hours.filter { it.id != id }
    val index = rest.indexOfFirst { it.id == before }.takeIf { before != null && it >= 0 } ?: rest.size
    return copy(hours = rest.toMutableList().apply { add(index, rule) })
}

/** A deleted [rule] with the ids of the rules [next] to it and [previous] to it, which place it back. */
data class DeletedHourRule(val rule: HourRule, val next: Long?, val previous: Long?)

/** Removes the rule with [id], and returns what restores it. */
fun Config.withoutHourRule(id: Long): Pair<Config, DeletedHourRule?> {
    val index = hours.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return this to null
    return copy(hours = hours.filter { it.id != id }) to DeletedHourRule(hours[index], hours.getOrNull(index + 1)?.id, hours.getOrNull(index - 1)?.id)
}

/** Puts a deleted rule back before the rule that followed it, else after the one before it, else last, unless it is there. */
fun Config.withRestoredHourRule(deleted: DeletedHourRule): Config {
    if (hours.any { it.id == deleted.rule.id }) return this
    val index = hours.indexOfFirst { it.id == deleted.next }.takeIf { deleted.next != null && it >= 0 }
        ?: hours.indexOfFirst { it.id == deleted.previous }.takeIf { deleted.previous != null && it >= 0 }?.plus(1)
        ?: hours.size
    return copy(hours = hours.toMutableList().apply { add(index, deleted.rule) })
}

/** Whether [rule] can be stored as of [now]: working days with days and intervals, or an exception that ends after it starts and after now. */
private fun valid(rule: HourRule, now: LocalDateTime) = when (val time = rule.`when`) {
    is Weekly -> time.days.isNotEmpty() && time.intervals.isNotEmpty() && time.overlapping().isEmpty()
    is Once -> validSpan(time.from, time.until, now)
}

/**
 * Edits [draft] as of [now]: when the rule applies, and for an exception whether the user is available then. Nothing is stored before
 * [onSave], and closing asks first when it would lose a new rule or a change. It shows the rule's place in the list,
 * what the rules above leave of it there, and the rules below it that it overlaps.
 */
@Composable
fun HourRuleScreen(
    config: Config,
    draft: HourDraft,
    now: LocalDateTime,
    onChange: (HourDraft) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val rule = draft.rule
    // The configuration as it was when the rule was saved or deleted, so that the closing screen shows it unchanged.
    var closing by remember { mutableStateOf<Config?>(null) }
    val (drafted, index) = (closing ?: config).withoutPast(now).withHourDraft(draft)
    val hours = drafted.hours
    val valid = valid(rule, now)
    var discarding by rememberSaveable { mutableStateOf(false) }
    // A left editor stays composed while it animates away, and Back then must not ask about it.
    var left by remember { mutableStateOf(false) }
    val asks = !left && (draft.new || draft.changed)
    fun close() = if (asks) discarding = true else onClose()
    BackHandler(asks) { discarding = true }
    val outcome = LocalContext.current.hourOutcome(drafted, index, now)
    ScreenScaffold(
        stringResource(
            when {
                rule.`when` is Once -> if (draft.new) R.string.exception_new else R.string.exception
                else -> if (draft.new) R.string.working_days_new else R.string.working_days
            },
        ),
        ::close,
        closes = true,
        actions = {
            TextButton(
                {
                    closing = config
                    left = true
                    onSave()
                },
                enabled = (draft.new || draft.changed) && valid,
                modifier = Modifier.padding(start = 4.dp, end = if (draft.new) 12.dp else 0.dp),
            ) {
                Text(stringResource(if (draft.new) R.string.add else R.string.save))
            }
            if (!draft.new) {
                var menu by remember { mutableStateOf(false) }
                Box {
                    IconButton({ menu = true }) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more)) }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                            onClick = {
                                menu = false
                                closing = config
                                left = true
                                onDelete()
                            },
                        )
                    }
                }
            }
        },
    ) {
        item { StatusLine(outcome) }
        // The times offered depend on the effect, so it is chosen first.
        rule.once?.let { once ->
            item {
                Column(Modifier.selectableGroup().padding(horizontal = 16.dp).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.effect_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 4.dp).semantics { heading() },
                    )
                    listOf(true, false).forEach { option ->
                        val selected = once.available == option
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                                if (selected) return@selectable
                                // A new exception whose span was not edited takes the span that suits its new effect.
                                onChange(
                                    if (draft.new && !draft.timesChanged) config.newOnceDraft(now, option)
                                    else draft.copy(rule = rule.copy(`when` = once.copy(available = option))),
                                )
                            },
                        ) {
                            MarkRow(
                                leading = { RadioButton(selected, onClick = null, modifier = Modifier.padding(start = 8.dp)) },
                                trailing = { HourMark(option, once = true, 32.dp) },
                                modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 13.dp, bottom = 13.dp),
                            ) {
                                Text(effectName(option), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(if (option) R.string.available_summary else R.string.unavailable_summary),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        when (val time = rule.`when`) {
            is Weekly -> {
                fun change(change: (Weekly) -> Weekly) = onChange(draft.copy(rule = rule.copy(`when` = change(time))))
                item {
                    WeekDayBar(time, Modifier.padding(horizontal = 20.dp).padding(top = 8.dp))
                }
                if (draft.new) {
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 20.dp)) {
                            workingDaysPresets().forEach { preset ->
                                FilterChip(time == preset, onClick = { change { preset } }, label = { Text(hoursPresetLabel(preset)) })
                            }
                        }
                    }
                }
                item {
                    Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) {
                        Text(stringResource(R.string.days_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp).semantics { heading() })
                        DaysPicker(time.days, { day -> change { it.copy(days = if (day in it.days) it.days - day else it.days + day) } })
                    }
                }
                item {
                    Column(Modifier.padding(start = 20.dp, end = 8.dp).padding(top = 8.dp)) {
                        Text(stringResource(R.string.hours_section), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                        HoursList(time.intervals, time.overlapping(), { edit -> change { it.copy(intervals = edit(it.intervals)) } })
                    }
                }
            }
            is Once -> item {
                val minute = now.truncatedTo(ChronoUnit.MINUTES)
                WhenSection(time.from, time.until, now, oncePresets(time.available, now, config), open = false, openEnd = R.string.span_switch_back) { from, until ->
                    onChange(draft.copy(rule = rule.copy(`when` = time.copy(from = from ?: minute, until = until))))
                }
            }
        }
        // Last, so that they push no control.
        if (outcome.notes.isNotEmpty()) {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) { outcome.notes.forEach { Note(it) } }
            }
        }
    }
    if (discarding) {
        val title = when {
            !draft.new -> R.string.discard_title
            rule.`when` is Once -> R.string.discard_exception_new
            else -> R.string.discard_working_days_new
        }
        DiscardDialog(title, onDiscard = { discarding = false; left = true; onClose() }, onKeep = { discarding = false })
    }
}
