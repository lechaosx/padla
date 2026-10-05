package io.github.lechaosx.padla

import android.telephony.TelephonyManager.CALL_STATE_RINGING
import kotlinx.serialization.Serializable

@Serializable
enum class Detection { ACCOUNT_HANDLE, CALL_STATE, UNKNOWN }

data class RingingSim(val subId: Int?, val detection: Detection)

/**
 * Identifies the SIM a screened call arrives on.
 *
 * AOSP Telecom withholds the phone account from screening services, so the fallback asks each
 * SIM whether it is ringing. That state comes from the SIM's own telephony stack, not from Telecom.
 */
fun ringingSim(accountSubId: Int?, callStates: Map<Int, Int>): RingingSim {
    if (accountSubId != null) return RingingSim(accountSubId, Detection.ACCOUNT_HANDLE)
    val ringing = callStates.filterValues { it == CALL_STATE_RINGING }.keys
    return if (ringing.size == 1) RingingSim(ringing.single(), Detection.CALL_STATE) else RingingSim(null, Detection.UNKNOWN)
}
