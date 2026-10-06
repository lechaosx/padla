package io.github.lechaosx.padla

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.TileService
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

/** Changes the configuration; every write goes through here so that the surfaces follow it. */
suspend fun Context.updateConfig(change: (Config) -> Config) = withContext(NonCancellable) {
    // A written change must reach the surfaces even if the caller's scope ends, such as a closing activity.
    config.updateData(change)
    refresh()
}

// One refresh at a time, so each one compares with the duty the previous one stored.
private val refreshLock = Mutex()

/** Shows the current state, posts a summary that is due, and schedules the next refresh for when the state changes. */
suspend fun Context.refresh() = withContext(NonCancellable) {
    // Once the watermark moves, the summary must be posted.
    refreshLock.withLock {
        val now = Instant.now()
        val current = config.data.first()
        val state = current.globalState(LocalDateTime.ofInstant(now, ZoneId.systemDefault()))
        val (next, summary) = observed.data.first().observe(state.duty, now.toEpochMilli(), journal.data.first().calls)
        observed.updateData { next.copy(state = state) }
        showStatus(state, Setup.of(this@refresh).ready(current.workSubId))
        TileService.requestListeningState(this@refresh, ComponentName(this@refresh, StateTile::class.java))
        if (summary.isNotEmpty()) showSummary(summary)

        val alarms = getSystemService(AlarmManager::class.java)
        val alarm = PendingIntent.getBroadcast(this@refresh, 0, Intent(this@refresh, RefreshReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        if (state.until == null) {
            alarms.cancel(alarm)
        } else {
            // The notification, the tile, and the summary must change with the state, also in Doze.
            // USE_EXACT_ALARM allows this as well as SCHEDULE_EXACT_ALARM does, but lint knows only the latter.
            @SuppressLint("MissingPermission")
            alarms.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                state.until.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                alarm,
            )
        }
    }
}

/** Refreshes on the alarm and on the system events in the manifest, and toggles the override from the notification. */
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

        /** Toggles the override for a user who saw the state [seen]. */
        fun toggle(context: Context, seen: Duty): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, RefreshReceiver::class.java).setAction(TOGGLE).putExtra(SEEN, seen.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
