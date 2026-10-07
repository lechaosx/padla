package io.github.lechaosx.padla.ui

import android.text.format.DateFormat
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Decision
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.PeriodCalls
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.ScreenedCall
import io.github.lechaosx.padla.byPeriod
import io.github.lechaosx.padla.dutyName
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun localTime(epochMillis: Long): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())

/**
 * [time] as briefly as it reads unambiguously at [now]: the time alone on [day], if any, with its weekday within the last
 * week, and with its date before that.
 */
@Composable
fun stamp(time: LocalDateTime, now: LocalDateTime, day: LocalDate? = now.toLocalDate()): String = when {
    time.toLocalDate() == day -> rememberTimeFormat().format(time)
    time.toLocalDate() > now.toLocalDate().minusDays(7) -> moment(time)
    else -> rememberTimeFormat("MMMd").format(time)
}

/**
 * The stretch from the start of a period, [since], to the end of a period, [until], or to now while null, as written, or
 * when [spoken] as TalkBack reads it.
 */
@Composable
fun span(since: Long, until: Long?, now: LocalDateTime, spoken: Boolean = false): String {
    val start = localTime(since)
    val span = if (until == null) {
        stringResource(R.string.span_since, stamp(start, now))
    } else {
        stringResource(if (spoken) R.string.span_spoken else R.string.span, stamp(start, now), stamp(localTime(until), now, start.toLocalDate()))
    }
    // It stands alone, so it starts with a capital also where weekdays are lowercase.
    return span.replaceFirstChar { it.titlecase(LocalLocale.current.platformLocale) }
}

/** A key for a [call] in a list, which no other call in the journal shares, as they are distinct. */
fun callKey(call: ScreenedCall) = call.toString()

/**
 * The rejected calls in the [journal], newest first under a header for each period, and divided by day in a period that
 * crosses midnight. A swipe either way deletes a call, [onClear] deletes them all, and [snackbar] offers to undo either.
 */
@Composable
fun CallsScreen(
    journal: Journal,
    now: LocalDateTime,
    simDetail: (Int) -> String,
    snackbar: SnackbarHostState,
    onDelete: (ScreenedCall) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    // Undo belongs to this list; once the user leaves it, the deletion stands.
    DisposableEffect(snackbar) { onDispose { snackbar.currentSnackbarData?.dismiss() } }
    val locale = LocalLocale.current.platformLocale
    val dateFormat = remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMMEEEEd"), locale) }
    val delete = stringResource(R.string.delete)
    val periods = journal.byPeriod()
    ScreenScaffold(
        stringResource(R.string.journal_title),
        onBack,
        actions = {
            if (journal.calls.isNotEmpty()) {
                var menu by remember { mutableStateOf(false) }
                Box {
                    IconButton({ menu = true }) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more)) }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.clear)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                            onClick = {
                                menu = false
                                onClear()
                            },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) {
        if (periods.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.journal_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        periods.forEach { period ->
            stickyHeader(key = "period ${period.period.start}") { PeriodHeader(period, now) }
            val last = period.until?.let { localTime(it - 1) } ?: now
            val crossesMidnight = localTime(period.period.start).toLocalDate() != last.toLocalDate()
            period.calls.groupBy { localTime(it.at).toLocalDate() }.forEach { (date, calls) ->
                if (crossesMidnight) {
                    item(key = "day ${period.period.start} $date") {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)) {
                            Text(
                                dateFormat.format(date).replaceFirstChar { it.titlecase(locale) },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            HorizontalDivider(Modifier.weight(1f).padding(start = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                items(calls, key = ::callKey) { call ->
                    val swipe = rememberSwipe()
                    SwipedAway(
                        swipe,
                        onDelete = { onDelete(call) },
                        Modifier.animateItem(fadeOutSpec = null).swipeable(swipe),
                    ) {
                        CallRow(
                            call,
                            // A sticky header covers the day's divider, so the rows of a period of several days name their day.
                            if (crossesMidnight) stamp(localTime(call.at), now, day = null) else rememberTimeFormat().format(localTime(call.at)),
                            simDetail,
                            Modifier.semantics { customActions = listOf(CustomAccessibilityAction(delete) { onDelete(call); true }) },
                        )
                    }
                }
            }
        }
    }
}

/** When a [period] was, what the state was, and how many calls it rejected; it stays at the top while its calls scroll. */
@Composable
private fun PeriodHeader(period: PeriodCalls, now: LocalDateTime) {
    val states = period.period.duties.map { stringResource(dutyName(it)) }.reduce { first, then -> stringResource(R.string.then, first, then) }
    val count = pluralStringResource(R.plurals.calls_count, period.calls.size, period.calls.size)
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        val spoken = span(period.period.start, period.until, now, spoken = true)
        Text(
            span(period.period.start, period.until, now),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp),
            modifier = Modifier.semantics { contentDescription = spoken },
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            StatesMark(period.period.duties)
            Text(
                stringResource(R.string.period_summary, states, count),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** A round mark in the colors of the [duties], split between them in turn, as a period can run from one state into the next. */
@Composable
private fun StatesMark(duties: List<Duty>) {
    val colors = LocalPadlaColors.current
    val fills = duties.map { colors.of(it).container }
    val ring = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(12.dp)) {
        val sweep = 360f / fills.size
        fills.forEachIndexed { i, fill -> drawArc(fill, 90f + i * sweep, sweep, useCenter = true, topLeft = Offset.Zero, size = Size(size.width, size.height)) }
        // A hairline keeps the dark states' marks visible on the dark background.
        drawCircle(ring, radius = size.minDimension / 2 - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
    }
}

/** A rejected call: its caller and [time]. Tapping it shows why and on which SIM, named by [simDetail]. */
@Composable
fun CallRow(call: ScreenedCall, time: String, simDetail: (Int) -> String, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable(callKey(call)) { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(if (expanded) R.string.hide_details else R.string.call_details)) { expanded = !expanded }
            .animateContentSize()
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                call.name ?: call.number.ifEmpty { stringResource(R.string.number_withheld) },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                time,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (expanded) Details(call, simDetail)
    }
}

/** The caller's number when the row shows a name, why the call was rejected, the SIM it arrived on, and the rule that decided. */
@Composable
private fun Details(call: ScreenedCall, simDetail: (Int) -> String) {
    val reason = when (call.decision) {
        Decision.BREAK -> stringResource(dutyName(Duty.BREAK))
        Decision.OFF_DUTY -> stringResource(dutyName(Duty.OFF))
        Decision.OUTSIDE_OWN_HOURS -> stringResource(R.string.decision_outside_own_hours)
        Decision.BLOCKED -> stringResource(kindName(CallerKind.BLOCKED))
        else -> null
    }
    val rule = when (val callers = call.rule) {
        is Callers.Number, is Callers.Contact -> stringResource(R.string.by_number)
        is Callers.Label -> stringResource(R.string.by_label, callers.title)
        Callers.Contacts -> stringResource(R.string.by_contacts)
        Callers.Unknown -> stringResource(R.string.by_unknown)
        // Only the state rejects a call that no rule matched, and only on a Work SIM.
        null -> stringResource(R.string.by_work_sim)
    }
    Text(
        listOfNotNull(
            call.number.takeIf { call.name != null },
            reason?.let { stringResource(R.string.call_reason, it) },
            call.subId?.let { stringResource(R.string.call_sim, simDetail(it)) } ?: stringResource(R.string.call_sim_unknown),
            stringResource(R.string.call_rule, rule),
        ).joinToString("\n"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}
