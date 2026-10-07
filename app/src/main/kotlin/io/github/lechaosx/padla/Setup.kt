package io.github.lechaosx.padla

import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_NUMBERS
import android.Manifest.permission.READ_PHONE_STATE
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED

/** Whether Padla can screen calls, or what keeps it from that. */
enum class Readiness {
    READY, SETUP, NO_SIM, NO_WORK_SIM;

    /** Whether setup is complete but no SIM card in the phone is Work or Mixed. */
    val withoutWorkSim get() = this == NO_SIM || this == NO_WORK_SIM
}

data class Setup(
    val screening: Boolean,
    val permissions: Boolean,
    val phoneNumbers: Boolean,
    val notifications: Boolean,
    val sims: List<Sim>,
) {
    /** Whether Padla can reject calls; notifications only show the state, and phone numbers only name the SIMs. */
    val complete get() = screening && permissions

    /** Whether Padla can screen calls with the [stored] SIM cards. */
    fun readiness(stored: List<SimCard>): Readiness = when {
        !complete -> Readiness.SETUP
        sims.isEmpty() -> Readiness.NO_SIM
        !simCards(stored, sims).screenable -> Readiness.NO_WORK_SIM
        else -> Readiness.READY
    }

    companion object {
        val PERMISSIONS = arrayOf(READ_CONTACTS, READ_PHONE_STATE, READ_PHONE_NUMBERS)

        fun of(context: Context): Setup {
            fun granted(permission: String) = context.checkSelfPermission(permission) == PERMISSION_GRANTED
            return Setup(
                screening = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING),
                permissions = granted(READ_CONTACTS) && granted(READ_PHONE_STATE),
                phoneNumbers = granted(READ_PHONE_NUMBERS),
                notifications = granted(POST_NOTIFICATIONS),
                sims = context.activeSims(),
            )
        }
    }
}
