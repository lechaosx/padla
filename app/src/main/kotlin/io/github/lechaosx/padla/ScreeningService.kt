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
import kotlinx.coroutines.isActive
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
        scope.launch {
            val at = System.currentTimeMillis()
            // Telecom waits for a response, so a call that anything keeps from being decided is allowed.
            val screened = try {
                screened(details, at)
            } catch (e: Throwable) {
                respondToCall(details, ALLOW)
                withContext(NonCancellable) {
                    // Without a decision, only the stored state tells whether Padla would have rejected the call.
                    val rejecting = runCatching {
                        val stored = config.data.first()
                        Setup.of(this@ScreeningService).readiness(stored.sims) == Readiness.READY &&
                            stored.globalState(LocalDateTime.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault())).duty.rejecting
                    }
                    if (rejecting.getOrDefault(false)) noteUnscreened(at)
                    refresh()
                }
                throw e
            }
            // Telecom unbinds the service when it stops waiting for the response, and onDestroy cancels the scope: such
            // a call rang whatever Padla decided.
            val answered = isActive
            if (screened == null) {
                respondToCall(details, ALLOW)
                return@launch
            }
            val (call, unidentified) = screened
            respondToCall(details, if (call.decision.reject) REJECT else ALLOW)
            // Telecom unbinds the service right after the response, and onDestroy cancels the scope.
            withContext(NonCancellable) {
                if (answered && call.decision.reject) journal.record(call)
                if (unidentified || !answered && call.decision.reject) noteUnscreened(at)
                // Re-arms a refresh alarm that was lost, such as to a force-stop.
                refresh()
            }
        }
    }

    /**
     * The incoming call of [details] at [at] as decided, and whether it rings only as its SIM is unidentified, as it would
     * be rejected on the strictest SIM card in the phone; null for an outgoing one.
     */
    private suspend fun screened(details: Call.Details, at: Long): Pair<ScreenedCall, Boolean>? {
        if (details.callDirection != Call.Details.DIRECTION_INCOMING) return null
        val sims = activeSims(numbers = false)
        val subId = ringingSim(accountSubId(details), callStates(sims))
        val number = details.handle?.schemeSpecificPart.orEmpty()
        val config = config.data.first()
        val setup = Setup.of(this, sims)
        // Without the access, Padla is not ready and decides nothing, so it looks up no contacts.
        val contacts = if (setup.access) contactsWith(number) else emptyList()
        val ids = contacts.map { it.id }.toSet()
        val labels = if (config.rules.any { it.callers is Callers.Label }) labels(ids) else emptySet()
        val countryIso = countryIso(subId)
        // A contact rule can match only a contact, or by its last known numbers a caller whose contact is gone.
        val contactRules = config.rules.filter { rule ->
            (rule.callers as? Callers.Contact)?.let { ids.isNotEmpty() || it.numbers.any { known -> PhoneNumberUtils.areSamePhoneNumber(known, number, countryIso) } } == true
        }
        val ruleContacts = ruleContacts(contactRules, contacts)
        val who = caller(ids, labels, ruleContacts)
        val now = LocalDateTime.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault())
        val sameNumber = { a: String, b: String -> PhoneNumberUtils.areSamePhoneNumber(a, b, countryIso) }
        val verdict = decide(config, setup.readiness(config.sims), subId, number, who, now, sameNumber)
        val roles = simCards(config.sims, sims).present.mapNotNull { it.second?.role }
        val strictest = listOf(SimRole.WORK, SimRole.MIXED).firstOrNull { it in roles }
        val unidentified = verdict.decision == Decision.SIM_UNKNOWN && strictest != null && decide(config, strictest, number, who, now, sameNumber).decision.reject
        return ScreenedCall(at = at, number = number, name = contacts.firstOrNull()?.name, subId = subId, decision = verdict.decision, rule = verdict.rule) to unidentified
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
