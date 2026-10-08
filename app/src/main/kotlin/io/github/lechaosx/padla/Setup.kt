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
    READY, SETUP, NO_SIM, NO_WORK_SIM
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

/**
 * Why Padla is inactive and what to do, as sentences by their string resources, with the [cards] in the phone: what
 * keeps it from screening calls, or that it is switched off while not [enabled]. Empty while it screens calls.
 */
fun inactiveReason(enabled: Boolean, readiness: Readiness, cards: SimCards): List<Int> = when (readiness) {
    Readiness.READY -> if (enabled) emptyList() else listOf(R.string.master_summary)
    Readiness.SETUP -> listOf(R.string.inactive_setup)
    Readiness.NO_SIM -> listOf(R.string.inactive_no_sim)
    Readiness.NO_WORK_SIM -> listOf(
        when {
            cards.new.isNotEmpty() -> R.string.no_work_sim_new
            cards.present.size == 1 -> R.string.no_work_sim_personal_one
            else -> R.string.no_work_sim_personal
        },
        R.string.inactive_no_work_sim,
    )
}

/**
 * What happens to work calls while Padla is inactive, by its string resource: switched on, it starts screening by itself
 * once what [readiness] lacks is there; switched off, work calls are not rejected.
 */
fun inactiveSummary(enabled: Boolean, readiness: Readiness): Int = when {
    !enabled -> R.string.status_inactive_summary
    readiness == Readiness.SETUP -> R.string.inactive_pending_setup
    readiness == Readiness.NO_SIM -> R.string.inactive_pending_no_sim
    readiness == Readiness.NO_WORK_SIM -> R.string.inactive_pending_sim
    else -> R.string.status_inactive_summary
}
