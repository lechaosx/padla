package io.github.lechaosx.padla

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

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
 * caller rules whose spans ended, and schedules the next refresh for when the state changes or one of those ends, or for
 * midnight while the status names another day.
 */
suspend fun Context.refresh() = withContext(NonCancellable) {
    // Once the watermark moves, the summary must be posted.
    refreshLock.withLock {
        val now = Instant.now()
        val current = config.data.first()
        val setup = Setup.of(this@refresh)
        val zone = ZoneId.systemDefault()
        val local = LocalDateTime.ofInstant(now, zone)
        val state = current.globalState(local)
        val previous = observed.data.first()
        val calls = journal.updateData { it.refreshed(current, previous.state, now, zone) }.calls
        // Only after the journal, which follows the exceptions through the changes of state that no refresh saw.
        config.updateData { it.withoutPast(local) }
        val (observing, summary) = previous.observe(state.duty, now.toEpochMilli(), calls)
        val cards = simCards(current.sims, setup.sims)
        val newSims = cards.new
        val newIds = newSims.map { it.subId }.toSet()
        val asked = if (observing.unannounced(newIds).isNotEmpty() && showNewSims(newSims)) newIds else emptySet()
        val readiness = setup.readiness(current.sims)
        val setUp = previous.seenReady(readiness).setUp
        // The app notes that it asked to notify without this lock, so that note is kept from the record as written.
        observed.updateData { written ->
            observing.announced(asked, current.sims.filter { it.role != null }.map { it.subId }.toSet())
                .copy(state = state, setUp = setUp, askedToNotify = written.askedToNotify)
        }
        val fateUntil = current.fateChange(local)
        showStatus(state, fateUntil, current.untilSwitchedBack(local, fateUntil), toggleAction(current, state.duty, local), local, readiness, cards, setupStep(readiness, setUp))
        TileService.requestListeningState(this@refresh, ComponentName(this@refresh, StateTile::class.java))
        if (summary.isNotEmpty()) showSummary(summary, local)
        if (newSims.isEmpty()) cancelNewSims()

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
    }
}

/** Refreshes on the alarm and on the system events in the manifest, and toggles the state from the notification. */
class RefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (intent.action == TOGGLE) {
                    val seen = Duty.valueOf(intent.getStringExtra(SEEN)!!)
                    context.updateConfig { it.toggle(LocalDateTime.now(), seen) }
                } else {
                    context.refresh()
                }
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        private const val TOGGLE = "io.github.lechaosx.padla.TOGGLE"
        private const val SEEN = "seen"

        /** Toggles the state for a user who saw the state [seen]. */
        fun toggle(context: Context, seen: Duty): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, RefreshReceiver::class.java).setAction(TOGGLE).putExtra(SEEN, seen.name),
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
