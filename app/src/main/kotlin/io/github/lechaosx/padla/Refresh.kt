package io.github.lechaosx.padla

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.service.quicksettings.TileService
import android.telephony.CarrierConfigManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

/** Changes the configuration; every write goes through here so that the surfaces follow it. */
suspend fun Context.updateConfig(change: (Config) -> Config) = withContext(NonCancellable) {
    // A written change must reach the surfaces even if the caller's scope ends, such as a closing activity.
    config.updateData(change)
    refresh()
}

// One refresh at a time, so each one compares with the duty the previous one stored.
private val refreshLock = Mutex()

/**
 * Shows the current state, records its period in the journal, posts a summary that is due, removes the exceptions and
 * caller rules whose spans ended, notes the numbers of contact rules' contacts, says what needs attention, and schedules
 * the next refresh for when the state changes or one of those ends, or for midnight while the status names another day.
 * After the clock was [set], or when it jumped since the last refresh, it removes nothing for its time, and the next
 * refresh does.
 */
suspend fun Context.refresh(set: Boolean = false) = withContext(NonCancellable) {
    // Once the watermark moves, the summary must be posted.
    refreshLock.withLock {
        val now = Instant.now()
        val current = config.data.first()
        val setup = Setup.of(this@refresh)
        val zone = ZoneId.systemDefault()
        val local = LocalDateTime.ofInstant(now, zone)
        val state = current.globalState(local)
        val previous = observed.data.first()
        // What a wrong clock removes is lost for good, while what it decides is right again once the clock is.
        val (clock, trusted) = Clock(now.toEpochMilli(), SystemClock.elapsedRealtime()).judged(previous.clock, set)
        val calls = journal.updateData { it.refreshed(current, previous.state, now, zone, trusted) }.calls
        // Only after the journal, which follows the exceptions through the changes of state that no refresh saw.
        if (trusted) config.updateData { it.withoutPast(local) }
        val (observing, summary) = previous.observe(state.duty, now.toEpochMilli(), calls)
        val cards = simCards(current.sims, setup.sims)
        val readiness = setup.readiness(current.sims)
        val setUp = previous.seenReady(readiness).setUp
        // The app and the screening service note what they see without this lock, so their notes are kept as written.
        val unscreened = observed.updateData { written ->
            observing.copy(state = state, setUp = setUp, askedToNotify = written.askedToNotify, clock = clock, unscreened = written.unscreened)
                .let { if (trusted) it.keptUnscreened(now) else it }
        }.unscreened
        createChannels()
        val fateUntil = current.fateChange(local)
        showStatus(state, fateUntil, current.untilSwitchedBack(local, fateUntil), toggleAction(current, state.duty, local), local, readiness, cards, setupStep(readiness, setUp))
        TileService.requestListeningState(this@refresh, ComponentName(this@refresh, StateTile::class.java))
        if (summary.isNotEmpty()) showSummary(summary, local)

        val alarms = getSystemService(AlarmManager::class.java)
        val alarm = PendingIntent.getBroadcast(this@refresh, 0, Intent(this@refresh, RefreshReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        val next = current.nextRefresh(local)
        if (next == null) {
            alarms.cancel(alarm)
        } else {
            // The notification, the tile, and the summary must change with the state, also in Doze.
            // USE_EXACT_ALARM allows this as well as SCHEDULE_EXACT_ALARM does, but lint knows only the latter.
            @SuppressLint("MissingPermission")
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmTime(next, now, zone).toEpochMilli(), alarm)
        }
        // Last, as the contacts can fail to read, which must keep nothing above from happening.
        val keys = current.rules.mapNotNull { (it.callers as? Callers.Contact)?.key }.distinct()
        val numbers = keys.mapNotNull { key -> lastKnownNumbers(key)?.let { key to it } }.toMap()
        config.updateData { it.withContactNumbers(numbers) }
        // Without access to the contacts, every contact reads as gone.
        val (gone, labels) = try {
            if (setup.access) keys.filter { contact(it) == null }.toSet() to contactLabels() else null to null
        } catch (_: IllegalStateException) {
            null to null
        }
        showAttention(current.causes(readiness, cards.new, gone, labels, unscreened))
    }
}

/**
 * The [wall] clock in epoch milliseconds and the time [sinceBoot] in milliseconds, as a refresh saw them, and the time
 * since boot when the wall clock last [jumped], until it has kept pace for [CLOCK_GRACE] since.
 */
@Serializable
data class Clock(val wall: Long, val sinceBoot: Long, val jumped: Long? = null)

/** How far the wall clock may move apart from the time since boot between refreshes, as the network corrects it by seconds. */
private const val CLOCK_DRIFT = 2 * 60_000L

/** How long the wall clock must keep pace after a jump to be trusted again, as a clock set wrong is noticed within a day. */
private const val CLOCK_GRACE = 24 * 3_600_000L

/**
 * This refresh's clock as compared with the [previous] refresh's, noting a jump of the wall clock against the time since
 * boot or one the time being [set] makes, and whether its time can tell what has ended: only once it has kept pace for
 * [CLOCK_GRACE] since the last jump. After a boot or without a previous refresh it cannot tell, but neither did it jump;
 * a jump still distrusted before the boot stays so for the rest of its grace, without the time the phone was off.
 */
fun Clock.judged(previous: Clock?, set: Boolean): Pair<Clock, Boolean> = when {
    previous == null -> this to false
    sinceBoot < previous.sinceBoot -> copy(jumped = previous.jumped?.let { sinceBoot - (previous.sinceBoot - it) }) to false
    set || abs((wall - previous.wall) - (sinceBoot - previous.sinceBoot)) > CLOCK_DRIFT -> copy(jumped = sinceBoot) to false
    previous.jumped != null && sinceBoot - previous.jumped < CLOCK_GRACE -> copy(jumped = previous.jumped) to false
    else -> this to true
}

/**
 * Refreshes on the alarm and on the system events in the manifest, toggles the state from the notification, and notes
 * the calls Padla could not screen as seen when the user dismisses the notification that says so.
 */
class RefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    TOGGLE -> {
                        val seen = Duty.valueOf(intent.getStringExtra(SEEN)!!)
                        context.updateConfig { it.toggle(LocalDateTime.now(), seen) }
                    }
                    DISMISSED -> context.seenUnscreened(intent.getLongExtra(EXTRA_UNSCREENED, 0))
                    else -> context.refresh(set = intent.action == Intent.ACTION_TIME_CHANGED)
                }
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        private const val TOGGLE = "io.github.lechaosx.padla.TOGGLE"
        private const val DISMISSED = "io.github.lechaosx.padla.DISMISSED"
        private const val SEEN = "seen"

        /** Toggles the state for a user who saw the state [seen]. */
        fun toggle(context: Context, seen: Duty): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, RefreshReceiver::class.java).setAction(TOGGLE).putExtra(SEEN, seen.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /** Notes the calls Padla could not screen [until] then as seen, by the [requestCode] of the notification that is dismissed. */
        fun dismissed(context: Context, requestCode: Int, until: Long): PendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, RefreshReceiver::class.java).setAction(DISMISSED).putExtra(EXTRA_UNSCREENED, until),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

/**
 * Refreshes when a SIM is added, removed, or loaded. Telephony sends the broadcast from the phone process, so this
 * receiver is exported; its action is protected, so only telephony can send it.
 */
class SimReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != CarrierConfigManager.ACTION_CARRIER_CONFIG_CHANGED) return
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                context.refresh()
            } finally {
                result.finish()
            }
        }
    }
}

/**
 * When the alarm for the local time [next] goes off as of [now]. In the hour repeated when daylight saving time ends,
 * the current offset keeps it from falling before now, which would refresh again at once.
 */
fun alarmTime(next: LocalDateTime, now: Instant, zone: ZoneId): Instant = ZonedDateTime.ofLocal(next, zone, now.atZone(zone).offset).toInstant()

/**
 * When to refresh after [now]: when the global state changes, when a caller rule's span starts so that it counts as
 * permanent, when an exception or a caller rule's span ends so that it is removed, or before those at midnight while the
 * time the status shows is on another day, so that it drops its weekday on that day.
 */
fun Config.nextRefresh(now: LocalDateTime): LocalDateTime? {
    val fateUntil = fateChange(now)
    val midnight = now.toLocalDate().plusDays(1).atStartOfDay().takeIf { fateUntil != null && fateUntil.toLocalDate() > now.toLocalDate() }
    val ends = hours.mapNotNull { it.once?.until } + rules.flatMap { listOfNotNull(it.from, it.until) }
    return (listOfNotNull(globalState(now).until, midnight) + ends.filter { it > now }).minOrNull()
}
