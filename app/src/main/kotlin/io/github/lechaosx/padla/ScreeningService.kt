package io.github.lechaosx.padla

import android.Manifest.permission.READ_PHONE_STATE
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telephony.PhoneNumberUtils
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class ScreeningService : CallScreeningService() {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> Log.e("ScreeningService", "Screening failed", e) },
    )

    override fun onScreenCall(details: Call.Details) {
        if (details.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(details, ALLOW)
            return
        }
        val sims = activeSims(numbers = false)
        val subId = ringingSim(accountSubId(details), callStates(sims))
        scope.launch {
            val at = System.currentTimeMillis()
            val number = details.handle?.schemeSpecificPart.orEmpty()
            // Telecom waits for a response, so a call that cannot be decided is allowed.
            val (contact, verdict) = try {
                val config = config.data.first()
                val setup = Setup.of(this@ScreeningService, sims)
                // Without the access, Padla is not ready and decides nothing, so it looks up no contacts.
                val contacts = if (setup.access) contactsWith(number) else emptyList()
                val ids = contacts.map { it.id }.toSet()
                val labels = if (config.rules.any { it.callers is Callers.Label }) labels(ids) else emptySet()
                val ruleContacts = if (ids.isEmpty()) emptyMap() else ruleContacts(config.rules, contacts)
                val countryIso = countryIso(subId)
                val verdict = decide(
                    config = config,
                    readiness = setup.readiness(config.sims),
                    subId = subId,
                    number = number,
                    caller = caller(ids, labels, ruleContacts),
                    now = LocalDateTime.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault()),
                ) { a, b -> PhoneNumberUtils.areSamePhoneNumber(a, b, countryIso) }
                contacts.firstOrNull() to verdict
            } catch (e: Exception) {
                respondToCall(details, ALLOW)
                throw e
            }
            respondToCall(details, if (verdict.decision.reject) REJECT else ALLOW)
            // Telecom unbinds the service right after the response, and onDestroy cancels the scope.
            withContext(NonCancellable) {
                if (verdict.decision.reject) {
                    journal.record(
                        ScreenedCall(
                            at = at,
                            number = number,
                            name = contact?.name,
                            subId = subId,
                            decision = verdict.decision,
                            rule = verdict.rule,
                        ),
                    )
                }
                // Re-arms a refresh alarm that was lost, such as to a force-stop.
                refresh()
            }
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

    private fun callStates(sims: List<Sim>): Map<Int, Int> {
        if (checkSelfPermission(READ_PHONE_STATE) != PERMISSION_GRANTED) return emptyMap()
        val telephony = getSystemService(TelephonyManager::class.java)
        return sims.associate { it.subId to telephony.createForSubscriptionId(it.subId).callStateForSubscription }
    }

    private fun countryIso(subId: Int?): String {
        val info = if (subId != null && checkSelfPermission(READ_PHONE_STATE) == PERMISSION_GRANTED) {
            getSystemService(SubscriptionManager::class.java).getActiveSubscriptionInfo(subId)
        } else {
            null
        }
        return info?.countryIso?.ifEmpty { null } ?: getSystemService(TelephonyManager::class.java).networkCountryIso
    }

    private companion object {
        val ALLOW: CallResponse = CallResponse.Builder().build()
        val REJECT: CallResponse = CallResponse.Builder()
            .setDisallowCall(true)
            .setRejectCall(true)
            .setSkipNotification(true)
            .build()
    }
}
