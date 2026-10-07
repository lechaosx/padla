package io.github.lechaosx.padla

import android.telephony.TelephonyManager.CALL_STATE_RINGING

/**
 * Identifies the SIM a screened call arrives on, or null if it cannot.
 *
 * AOSP Telecom withholds the phone account from screening services, so the fallback asks each
 * SIM whether it is ringing. That state comes from the SIM's own telephony stack, not from Telecom.
 */
fun ringingSim(accountSubId: Int?, callStates: Map<Int, Int>): Int? =
    accountSubId ?: callStates.filterValues { it == CALL_STATE_RINGING }.keys.singleOrNull()
