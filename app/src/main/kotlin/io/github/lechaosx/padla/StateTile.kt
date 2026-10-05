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

/** Shows the global state in Quick Settings; a tap toggles the override, or opens Padla while it cannot. */
class StateTile : TileService() {
    private val scope = MainScope()
    private var showing: Job? = null

    /** The duty a tap toggles, or null if a tap opens Padla. */
    private var shown: Duty? = null

    override fun onTileAdded() = requestListeningState(this, ComponentName(this, StateTile::class.java))

    override fun onStartListening() {
        showing = scope.launch { show() }
    }

    override fun onClick() {
        scope.launch {
            showing?.join()
            val seen = shown
            if (seen == null) {
                startActivityAndCollapse(openPadla())
            } else if (isLocked) {
                unlockAndRun { toggle(seen) }
            } else {
                toggle(seen)
            }
        }
    }

    private fun toggle(seen: Duty) {
        scope.launch {
            updateConfig { it.toggleOverride(LocalDateTime.now(), seen) }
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
        val setup = Setup.of(this)
        shown = state.duty.takeIf { it != Duty.INACTIVE && setup.complete }
        // SystemUI ignores taps on STATE_UNAVAILABLE, so a tile that opens Padla is only inactive.
        tile.state = if (state.duty.ringing && shown != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(this, dutyIcon(state.duty))
        if (shown == null) {
            tile.label = getString(R.string.app_name)
            tile.subtitle = getString(if (setup.complete) R.string.status_inactive else R.string.setup_title)
        } else {
            tile.label = getString(dutyName(state.duty))
            tile.subtitle = state.until?.let { getString(R.string.status_until, moment(it)) }
        }
        tile.updateTile()
    }
}
