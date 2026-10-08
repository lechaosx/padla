package io.github.lechaosx.padla

import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_NUMBERS
import android.Manifest.permission.READ_PHONE_STATE
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED

/** Whether Padla can screen calls, or the first thing it lacks, in the order the user gives it. */
enum class Readiness {
    READY, SCREENING, ACCESS, NO_SIM, NO_WORK_SIM
}

/**
 * What screening needs: the call-screening role; [access] to the phone's state, which tells the SIM cards and the one a
 * call arrives on, and to the contacts, without which Telecom passes no call from a contact to the screening service;
 * and the [sims] in the phone.
 */
data class Setup(
    val screening: Boolean,
    val access: Boolean,
    val sims: List<Sim>,
) {
    /**
     * Whether Padla can screen calls with the [stored] SIM cards. Notifications only show the state, and phone numbers
     * only name the SIMs.
     */
    fun readiness(stored: List<SimCard>): Readiness = when {
        !screening -> Readiness.SCREENING
        !access -> Readiness.ACCESS
        sims.isEmpty() -> Readiness.NO_SIM
        !simCards(stored, sims).screenable -> Readiness.NO_WORK_SIM
        else -> Readiness.READY
    }

    companion object {
        /** Phone numbers share the Phone permission group with the phone's state, so one request asks for all of them. */
        val ACCESS_PERMISSIONS = arrayOf(READ_PHONE_STATE, READ_PHONE_NUMBERS, READ_CONTACTS)

        /** What screening has now, with the [sims] in the phone as read already, if they are. */
        fun of(context: Context, sims: List<Sim> = context.activeSims()): Setup {
            fun granted(permission: String) = context.checkSelfPermission(permission) == PERMISSION_GRANTED
            return Setup(
                screening = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING),
                access = granted(READ_PHONE_STATE) && granted(READ_CONTACTS),
                sims = sims,
            )
        }
    }
}

/** Which of the three steps of first setup [readiness] is, until Padla could screen calls once and is [setUp]. */
fun setupStep(readiness: Readiness, setUp: Boolean): Int? = if (setUp) null else when (readiness) {
    Readiness.READY -> null
    Readiness.SCREENING -> 1
    Readiness.ACCESS -> 2
    Readiness.NO_SIM, Readiness.NO_WORK_SIM -> 3
}

/**
 * Why Padla is inactive, by its string resource, with the [cards] in the phone: what keeps it from screening calls, or
 * that it is switched off while not [enabled]. Null while it screens calls.
 */
fun inactiveReason(enabled: Boolean, readiness: Readiness, cards: SimCards): Int? = when (readiness) {
    Readiness.READY -> if (enabled) null else R.string.inactive_switched_off
    Readiness.SCREENING -> R.string.inactive_screening
    Readiness.ACCESS -> R.string.inactive_access
    Readiness.NO_SIM -> R.string.inactive_no_sim
    Readiness.NO_WORK_SIM -> when {
        cards.new.isNotEmpty() -> R.string.no_work_sim_new
        cards.present.size == 1 -> R.string.no_work_sim_personal_one
        else -> R.string.no_work_sim_personal
    }
}

/** What happens to work calls while Padla is inactive: switched on, they are not rejected yet, as it starts by itself once it can. */
fun inactiveConsequence(enabled: Boolean): Int = if (enabled) R.string.inactive_pending else R.string.status_inactive_summary
