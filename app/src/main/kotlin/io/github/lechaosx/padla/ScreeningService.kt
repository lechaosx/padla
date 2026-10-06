package io.github.lechaosx.padla

import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.GroupMembership
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.PhoneLookup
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
        val states = callStates(sims)
        val sim = ringingSim(accountSubId(details), states)
        scope.launch {
            val at = System.currentTimeMillis()
            val number = details.handle?.schemeSpecificPart.orEmpty()
            // Telecom waits for a response, so a call that cannot be decided is allowed.
            val (contact, verdict) = try {
                val config = config.data.first()
                val contact = contact(number)
                val labels = if (contact != null && config.rules.any { it.callers is Callers.Label }) labels(contact.id) else emptySet()
                val countryIso = countryIso(sim.subId)
                val verdict = decide(
                    config = config,
                    subId = sim.subId,
                    number = number,
                    known = contact != null,
                    labels = labels,
                    now = LocalDateTime.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault()),
                ) { a, b -> PhoneNumberUtils.areSamePhoneNumber(a, b, countryIso) }
                contact to verdict
            } catch (e: Exception) {
                respondToCall(details, ALLOW)
                throw e
            }
            respondToCall(details, if (verdict.decision.reject) REJECT else ALLOW)
            // Telecom unbinds the service right after the response, and onDestroy cancels the scope.
            withContext(NonCancellable) {
                journal.record(
                    ScreenedCall(
                        at = at,
                        number = number,
                        name = contact?.name,
                        subId = sim.subId,
                        detection = sim.detection,
                        callStates = states,
                        decision = verdict.decision,
                        label = verdict.label,
                    ),
                )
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

    private class Contact(val id: Long, val name: String)

    private fun contact(number: String): Contact? {
        if (number.isEmpty() || checkSelfPermission(READ_CONTACTS) != PERMISSION_GRANTED) return null
        val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        return contentResolver.query(uri, arrayOf(PhoneLookup._ID, PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) Contact(it.getLong(0), it.getString(1)) else null
        }
    }

    /** The titles of the contact labels (groups) that the contact with [contactId] belongs to in any of its accounts. */
    private fun labels(contactId: Long): Set<String> {
        val groups = contentResolver.query(
            Data.CONTENT_URI,
            arrayOf(GroupMembership.GROUP_ROW_ID),
            "${Data.CONTACT_ID} = ? AND ${Data.MIMETYPE} = ?",
            arrayOf(contactId.toString(), GroupMembership.CONTENT_ITEM_TYPE),
            null,
        )?.use { buildList { while (it.moveToNext()) add(it.getLong(0)) } }.orEmpty()
        if (groups.isEmpty()) return emptySet()
        return contentResolver.query(Groups.CONTENT_URI, arrayOf(Groups.TITLE), "${Groups._ID} IN (${groups.joinToString()}) AND ${Groups.DELETED} = 0", null, null)
            ?.use { buildSet { while (it.moveToNext()) it.getString(0)?.let(::add) } }.orEmpty()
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
