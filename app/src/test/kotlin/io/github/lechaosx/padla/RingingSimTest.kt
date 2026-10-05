package io.github.lechaosx.padla

import android.telephony.TelephonyManager.CALL_STATE_IDLE
import android.telephony.TelephonyManager.CALL_STATE_OFFHOOK
import android.telephony.TelephonyManager.CALL_STATE_RINGING
import org.junit.Assert.assertEquals
import org.junit.Test

class RingingSimTest {
    @Test
    fun `account handle identifies the SIM regardless of call states`() {
        val sim = ringingSim(accountSubId = 2, callStates = mapOf(1 to CALL_STATE_RINGING, 2 to CALL_STATE_IDLE))

        assertEquals(RingingSim(2, Detection.ACCOUNT_HANDLE), sim)
    }

    @Test
    fun `the only ringing SIM is the called one`() {
        val sim = ringingSim(accountSubId = null, callStates = mapOf(1 to CALL_STATE_IDLE, 2 to CALL_STATE_RINGING))

        assertEquals(RingingSim(2, Detection.CALL_STATE), sim)
    }

    @Test
    fun `a SIM in another call does not hide the ringing one`() {
        val sim = ringingSim(accountSubId = null, callStates = mapOf(1 to CALL_STATE_OFFHOOK, 2 to CALL_STATE_RINGING))

        assertEquals(RingingSim(2, Detection.CALL_STATE), sim)
    }

    @Test
    fun `no ringing SIM leaves the SIM unknown`() {
        val sim = ringingSim(accountSubId = null, callStates = mapOf(1 to CALL_STATE_IDLE, 2 to CALL_STATE_IDLE))

        assertEquals(RingingSim(null, Detection.UNKNOWN), sim)
    }

    @Test
    fun `two ringing SIMs leave the SIM unknown`() {
        val sim = ringingSim(accountSubId = null, callStates = mapOf(1 to CALL_STATE_RINGING, 2 to CALL_STATE_RINGING))

        assertEquals(RingingSim(null, Detection.UNKNOWN), sim)
    }
}
