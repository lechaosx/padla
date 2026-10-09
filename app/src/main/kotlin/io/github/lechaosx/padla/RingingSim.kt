package io.github.lechaosx.padla

import android.telephony.TelephonyManager.CALL_STATE_IDLE
import android.telephony.TelephonyManager.CALL_STATE_RINGING

/**
 * Identifies the SIM a screened call arrives on, or null if it cannot.
 *
 * AOSP Telecom withholds the phone account from screening services, so the fallback asks each
 * SIM whether it is ringing. That state comes from the SIM's own telephony stack, not from Telecom.
 * It names the SIM only while every other SIM is idle: beside another call, the ringing state is no
 * longer sure to be this call's.
 */
fun ringingSim(accountSubId: Int?, callStates: Map<Int, Int>): Int? {
    if (accountSubId != null) return accountSubId
    val ringing = callStates.filterValues { it == CALL_STATE_RINGING }.keys.singleOrNull() ?: return null
    return ringing.takeIf { callStates.all { (subId, state) -> subId == ringing || state == CALL_STATE_IDLE } }
}
