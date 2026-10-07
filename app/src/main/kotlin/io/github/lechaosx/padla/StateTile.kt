package io.github.lechaosx.padla

import android.content.ComponentName
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** Shows the global state in Quick Settings; a tap toggles it where it can change. */
class StateTile : TileService() {
    private val scope = MainScope()
    private var showing: Job? = null

    /** The duty a tap toggles, or null while a tap cannot change it. */
    private var shown: Duty? = null

    override fun onTileAdded() = requestListeningState(this, ComponentName(this, StateTile::class.java))

    override fun onStartListening() {
        showing = scope.launch { show() }
    }

    override fun onClick() {
        scope.launch {
            showing?.join()
            val seen = shown ?: return@launch
            if (isLocked) {
                unlockAndRun { toggle(seen) }
            } else {
                toggle(seen)
            }
        }
    }

    private fun toggle(seen: Duty) {
        scope.launch {
            updateConfig { it.toggle(LocalDateTime.now(), seen) }
            show()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun show() {
        val tile = qsTile ?: return
        // The state the last refresh stored, so that a tap on a stale tile toggles nothing and that refresh corrects it.
        val state = observed.data.first().state ?: GlobalState(Duty.INACTIVE, null)
        // Without a SIM to screen, Padla would show a state but reject nothing.
        val current = config.data.first()
        val readiness = Setup.of(this).readiness(current.sims)
        val ready = readiness == Readiness.READY
        // An override ends at the schedule's next transition, so a schedule that never changes allows none.
        val togglable = ready && (state.duty == Duty.INACTIVE || state.until != null)
        shown = state.duty.takeIf { togglable }
        tile.state = when {
            !togglable -> Tile.STATE_UNAVAILABLE
            state.duty.rejecting -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.icon = Icon.createWithResource(this, dutyIcon(if (ready) state.duty else Duty.INACTIVE))
        if (!ready) {
            tile.label = getString(R.string.app_name)
            tile.subtitle = getString(if (current.enabled && readiness.withoutWorkSim) R.string.status_no_work_sim else readinessName(readiness))
        } else if (state.duty == Duty.INACTIVE) {
            tile.label = getString(R.string.app_name)
            tile.subtitle = getString(R.string.status_inactive)
        } else {
            tile.label = getString(dutyName(state.duty))
            val fateUntil = current.fateChange(LocalDateTime.now())
            tile.subtitle = fateUntil?.let { getString(R.string.status_until, moment(it)) } ?: getString(R.string.tile_fixed)
        }
        tile.updateTile()
    }
}
