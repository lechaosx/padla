package io.github.lechaosx.padla.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.HourCheck
import io.github.lechaosx.padla.HourRule
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.NINE_TO_FIVE
import io.github.lechaosx.padla.Once
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Weekly
import io.github.lechaosx.padla.available
import io.github.lechaosx.padla.hourChecks
import io.github.lechaosx.padla.moment
import io.github.lechaosx.padla.once
import io.github.lechaosx.padla.overlapping
import io.github.lechaosx.padla.overlapsBelow
import io.github.lechaosx.padla.timeFormat
import io.github.lechaosx.padla.timeSpan
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.util.Locale

/** What an edited rule will do as one plain sentence, or the problem with it as a [warning], with quieter [notes]. */
data class Outcome(val text: String, val warning: Boolean, val notes: List<String> = emptyList())

private val Context.locale: Locale get() = resources.configuration.locales[0]

/** The [intervals] by the phone's clock, such as 8:00 AM – 12:00 PM, 12:30 PM – 4:30 PM. */
fun Context.intervalsText(intervals: List<Interval>): String {
    val format = timeFormat(locale, DateFormat.is24HourFormat(this))
    return intervals.joinToString {
        getString(if (it.end > it.start) R.string.shift_range else R.string.shift_overnight, format.format(it.start), format.format(it.end))
    }
}

/** [days] in a few words: every day, weekdays, or the days themselves. */
fun Context.daysText(days: Set<DayOfWeek>): String = when (days) {
    DayOfWeek.entries.toSet() -> getString(R.string.days_every)
    NINE_TO_FIVE.days -> getString(R.string.days_weekdays)
    else -> daysLabel(days)
}

/** When [rule] applies as of [now], within a sentence: the days and hours of working days, or an exception's span. */
fun Context.whenText(rule: HourRule, now: LocalDateTime): String = when (val time = rule.`when`) {
    is Weekly -> "${daysLabel(time.days)} ${intervalsText(time.intervals)}"
    is Once -> timeSpan(time.from, time.until, now, byEnd = false)
}

/** [rule] within a sentence, as of [now]: the days and hours of working days, or the span and effect of an exception. */
fun Context.hourMention(rule: HourRule, now: LocalDateTime): String = when (val time = rule.`when`) {
    is Weekly -> whenText(rule, now)
    is Once -> getString(R.string.hour_named, whenText(rule, now), getString(if (time.available) R.string.available_mention else R.string.unavailable_mention))
}

/** The warning of the [check] of the rule at [index] among [hours] at [now]: the rules above that leave it nothing, or that it changes nothing then. */
fun Context.hourWarning(hours: List<HourRule>, index: Int, check: HourCheck, now: LocalDateTime): String? {
    val rule = hours[index]
    return when {
        check.never && check.above.size == 1 -> getString(R.string.hour_shadowed_one, check.above.single() + 1, hourMention(hours[check.above.single()], now))
        check.never -> getString(R.string.hour_shadowed_many, check.above.joinToString { "${it + 1}" })
        check.changesNothing -> getString(if (rule.available) R.string.hour_idle_available else R.string.hour_idle_unavailable, whenText(rule, now))
        else -> null
    }
}

/**
 * The quiet note of an exception at [index] among [hours] that the rules above with the other effect leave only part
 * of, by its [check] at [now], naming where those decide instead. A rule with the same effect above changes nothing the
 * user notices, and working days get no note, as the week chart's hatch shows where exceptions change the week.
 */
fun Context.exceptNote(hours: List<HourRule>, index: Int, check: HourCheck, now: LocalDateTime): String? {
    val rule = hours[index]
    val own = rule.once ?: return null
    if (check.never || check.changesNothing) return null
    val except = check.above.filter { hours[it].available != rule.available }.map {
        val where = when (val time = hours[it].`when`) {
            is Weekly -> whenText(hours[it], now)
            is Once -> timeSpan(maxOf(time.from, own.from), listOfNotNull(time.until, own.until).minOrNull(), now, byEnd = false)
        }
        getString(R.string.hour_except_item, where, it + 1)
    }
    return if (except.isEmpty()) null else getString(R.string.hour_except, except.joinToString("; "))
}

private fun Context.line(index: Int, size: Int, new: Boolean, text: String) =
    getString(R.string.outcome_line, getString(if (new) R.string.rule_new_position else R.string.rule_position, index + 1, size), text)

/**
 * What the hour rule at [index] of [config] will do as of [now], after its place in the list, a [new] one's or not: when
 * work calls ring or are rejected, or what keeps it from being saved, or from applying or changing anything.
 */
fun Context.hourOutcome(config: Config, index: Int, new: Boolean, now: LocalDateTime): Outcome {
    val hours = config.hours
    val rule = hours[index]
    fun warning(text: String) = Outcome(line(index, hours.size, new, text), warning = true)
    val problem = when (val time = rule.`when`) {
        is Weekly -> when {
            time.days.isEmpty() -> R.string.block_no_days
            time.overlapping().isNotEmpty() -> R.string.hours_overlap
            else -> null
        }
        is Once -> R.string.span_invalid.takeIf { !validSpan(time.from, time.until, now) }
    }
    if (problem != null) return warning(getString(problem))
    val check = config.hourChecks(now)[index]
    hourWarning(hours, index, check, now)?.let { return warning(it) }
    val text = when (val time = rule.`when`) {
        is Weekly -> getString(R.string.outcome_working_days, daysText(time.days), intervalsText(time.intervals))
        is Once -> when {
            time.until == null -> getString(if (time.available) R.string.outcome_ring_switch else R.string.outcome_reject_switch, moment(time.from, now))
            else -> getString(if (time.available) R.string.outcome_ring else R.string.outcome_reject, timeSpan(time.from, time.until, now, byEnd = false))
        }
    }
    val overlaps = config.overlapsBelow(index, now).map {
        getString(if (it.inside) R.string.hour_inside else R.string.hour_overlaps, it.index + 1, hourMention(hours[it.index], now))
    }
    return Outcome(line(index, hours.size, new, text), warning = false, notes = listOfNotNull(exceptNote(hours, index, check, now)) + overlaps)
}

/** The days and hours of own [hours], within a sentence. */
fun Context.ownHoursText(hours: List<Weekly>): String =
    hours.filter { it.days.isNotEmpty() && it.intervals.isNotEmpty() }.joinToString("; ") { "${daysLabel(it.days)} ${intervalsText(it.intervals)}" }
        .ifEmpty { getString(R.string.hours_never) }

/**
 * What the caller [rule] named [name], at [index] of [size] rules, a [new] one's or not, will do as of [now]: who its
 * callers are and when they ring, with its span, or the [problem] with it.
 */
fun Context.callerOutcome(name: String, rule: CallerRule, index: Int, size: Int, new: Boolean, problem: String?, now: LocalDateTime): Outcome {
    if (problem != null) return Outcome(line(index, size, new, problem), warning = true)
    val text = when (rule.kind) {
        CallerKind.WORK -> getString(R.string.caller_outcome_work, name)
        CallerKind.WORK_OWN_HOURS -> getString(R.string.caller_outcome_own_hours, name, ownHoursText(rule.hours))
        CallerKind.PERSONAL -> getString(R.string.caller_outcome_personal, name)
        CallerKind.BLOCKED -> getString(R.string.caller_outcome_blocked, name)
    }
    val pending = rule.from != null && rule.from > now
    val span = when {
        pending && rule.until != null -> timeSpan(rule.from, rule.until, now)
        pending -> getString(R.string.span_from, moment(rule.from, now))
        rule.until != null -> getString(R.string.status_until, moment(rule.until, now))
        else -> null
    }?.replaceFirstChar { it.titlecase(locale) }
    return Outcome(line(index, size, new, if (span == null) text else getString(R.string.outcome_span, text, span)), warning = false)
}

/**
 * The [outcome] of an editor, pinned below its content: one sentence of what the rule will do, or in the error colors
 * with an icon what is wrong with it, below its notes. It grows upward with its text, so the controls above never move.
 */
@Composable
fun OutcomeBar(outcome: Outcome) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = if (outcome.warning) scheme.errorContainer else scheme.surfaceContainer, contentColor = if (outcome.warning) scheme.onErrorContainer else scheme.onSurface) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        ) {
            outcome.notes.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
            }
            Row {
                if (outcome.warning) Icon(painterResource(R.drawable.ic_warning), null, modifier = Modifier.padding(top = 2.dp, end = 8.dp).size(18.dp))
                Text(outcome.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
