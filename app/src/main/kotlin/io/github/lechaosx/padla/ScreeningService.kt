package io.github.lechaosx.padla

import android.Manifest.permission.READ_PHONE_STATE
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ScreeningService : CallScreeningService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onScreenCall(details: Call.Details) {
        if (details.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(details, ALLOW)
            return
        }
        val states = callStates()
        val sim = ringingSim(accountSubId(details), states)
        scope.launch {
            val config = config.data.first()
            val reject = config.rejecting && sim.subId != null && sim.subId == config.workSubId
            if (reject) CallLogCleanupJob.schedule(this@ScreeningService)
            journal.record(
                ScreenedCall(
                    at = System.currentTimeMillis(),
                    number = details.handle?.schemeSpecificPart.orEmpty(),
                    subId = sim.subId,
                    detection = sim.detection,
                    callStates = states,
                    rejected = reject,
                ),
            )
            respondToCall(details, if (reject) REJECT else ALLOW)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun accountSubId(details: Call.Details): Int? {
        val handle = details.accountHandle ?: return null
        if (checkSelfPermission(READ_PHONE_STATE) != PERMISSION_GRANTED) return null
        return getSystemService(TelephonyManager::class.java).getSubscriptionId(handle)
            .takeIf(SubscriptionManager::isValidSubscriptionId)
    }

    private fun callStates(): Map<Int, Int> {
        if (checkSelfPermission(READ_PHONE_STATE) != PERMISSION_GRANTED) return emptyMap()
        val telephony = getSystemService(TelephonyManager::class.java)
        return activeSims().associate { it.subId to telephony.createForSubscriptionId(it.subId).callStateForSubscription }
    }

    private companion object {
        val ALLOW: CallResponse = CallResponse.Builder().build()
        val REJECT: CallResponse = CallResponse.Builder()
            .setDisallowCall(true)
            .setRejectCall(true)
            .setSkipCallLog(true)
            .setSkipNotification(true)
            .build()
    }
}
