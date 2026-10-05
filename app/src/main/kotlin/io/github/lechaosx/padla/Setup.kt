package io.github.lechaosx.padla

import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.Manifest.permission.WRITE_CALL_LOG
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.PowerManager

data class Setup(
    val screening: Boolean,
    val permissions: Boolean,
    val callLog: Boolean,
    val background: Boolean,
    val notifications: Boolean,
    val sims: List<Sim>,
) {
    /** Whether Padla can reject calls; notifications only show the state. */
    val complete get() = screening && permissions && callLog && background

    companion object {
        val PERMISSIONS = arrayOf(READ_CONTACTS, READ_PHONE_STATE)

        fun of(context: Context) = Setup(
            screening = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING),
            permissions = PERMISSIONS.all { context.checkSelfPermission(it) == PERMISSION_GRANTED },
            callLog = context.checkSelfPermission(WRITE_CALL_LOG) == PERMISSION_GRANTED,
            background = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
            notifications = context.checkSelfPermission(POST_NOTIFICATIONS) == PERMISSION_GRANTED,
            sims = context.activeSims(),
        )
    }
}
