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

        assertEquals(2, sim)
    }

    @Test
    fun `the only ringing SIM is the called one`() {
        val sim = ringingSim(accountSubId = null, callStates = mapOf(1 to CALL_STATE_IDLE, 2 to CALL_STATE_RINGING))

        assertEquals(2, sim)
    }

    @Test
    fun `a ringing SIM beside one in another call leaves the SIM unknown`() {
        val sim = ringingSim(accountSubId = null, callStates = mapOf(1 to CALL_STATE_OFFHOOK, 2 to CALL_STATE_RINGING))

        assertEquals(null, sim)
    }

    @Test
    fun `no ringing SIM leaves the SIM unknown`() {
        val sim = ringingSim(accountSubId = null, callStates = mapOf(1 to CALL_STATE_IDLE, 2 to CALL_STATE_IDLE))

        assertEquals(null, sim)
    }

    @Test
    fun `two ringing SIMs leave the SIM unknown`() {
        val sim = ringingSim(accountSubId = null, callStates = mapOf(1 to CALL_STATE_RINGING, 2 to CALL_STATE_RINGING))

        assertEquals(null, sim)
    }
}
