package io.github.lechaosx.padla

import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import android.os.Looper
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Process
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.PhoneAccountHandle
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.telephony.TelephonyManager.CALL_STATE_RINGING
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric.buildService
import org.robolectric.Robolectric.setupContentProvider
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowRoleManager
import org.robolectric.shadows.ShadowSubscriptionManager.SubscriptionInfoBuilder
import org.robolectric.util.ReflectionHelpers
import org.robolectric.annotation.Config as Robolectric

/** A Contacts provider that knows no contact, or fails with [failure] if set. */
class NoContacts : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor? {
        failure?.let { throw it }
        return MatrixCursor(projection ?: emptyArray())
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    companion object {
        var failure: Throwable? = null
    }
}

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35])
class ScreeningServiceTest {
    private val context get() = RuntimeEnvironment.getApplication()

    /** Padla on, set up, with its one SIM card Work and no working hours, so that a work call is rejected. */
    @Before
    fun rejecting() {
        shadowOf(context).grantPermissions(READ_PHONE_STATE, READ_CONTACTS)
        ShadowRoleManager.addRoleHolder(RoleManager.ROLE_CALL_SCREENING, context.packageName, Process.myUserHandle())
        sim(SubscriptionInfoBuilder.newBuilder().setId(1).setSimSlotIndex(0).setDisplayName("Vodafone CZ").setCountryIso("cz"))
        val telephony = context.getSystemService(TelephonyManager::class.java)
        shadowOf(telephony).setTelephonyManagerForSubscriptionId(1, telephony)
        shadowOf(telephony).setCallState(CALL_STATE_RINGING)
        NoContacts.failure = null
        setupContentProvider(NoContacts::class.java, ContactsContract.AUTHORITY)
        await { context.config.updateData { Config(sims = listOf(SimCard(1, SimRole.WORK)), enabled = true, hours = emptyList()) } }
    }

    @After
    fun reset() {
        await {
            context.config.updateData { Config() }
            context.journal.updateData { Journal() }
            context.observed.updateData { Observed() }
        }
    }

    /**
     * Runs [block] off the main thread and keeps the main looper going until it ends. Blocking the main thread on the
     * stores instead timed out after the screen tests in full runs of the suite.
     */
    private fun <T> await(block: suspend () -> T): T {
        val result = CoroutineScope(Dispatchers.IO).async { withTimeout(10_000) { block() } }
        while (!result.isCompleted) shadowOf(Looper.getMainLooper()).idle()
        return runBlocking { result.await() }
    }

    private fun sim(vararg sims: SubscriptionInfoBuilder) =
        shadowOf(context.getSystemService(SubscriptionManager::class.java)).setActiveSubscriptionInfoList(sims.map { it.buildSubscriptionInfo() })

    /** Screens an incoming call from [number], on the SIM with [subId] as Telecom says if given, and waits for the response: whether the call is rejected. */
    private fun screen(number: String = "+420 777 000 111", subId: Int? = null): Boolean {
        val details = ReflectionHelpers.callConstructor(Call.Details::class.java)
        ReflectionHelpers.setField(details, "mHandle", Uri.fromParts("tel", number, null))
        ReflectionHelpers.setField(details, "mCallDirection", Call.Details.DIRECTION_INCOMING)
        if (subId != null) {
            val account = PhoneAccountHandle(ComponentName("com.android.phone", "TelephonyConnectionService"), subId.toString())
            ReflectionHelpers.setField(details, "mAccountHandle", account)
            shadowOf(context.getSystemService(TelephonyManager::class.java)).setPhoneAccountHandleSubscriptionId(account, subId)
        }
        val service = buildService(ScreeningService::class.java).create().get()
        service.onScreenCall(details)
        return await {
            while (!shadowOf(service).lastRespondToCallInput.isPresent) delay(10)
            shadowOf(service).lastRespondToCallInput.get().callResponse.disallowCall
        }
    }

    @Test
    fun `a work call outside working hours is rejected`() {
        assertEquals(true, screen())
    }

    @Test
    fun `a call from a deleted contact that a rule lets ring still rings by the contact's last known numbers`() {
        val jana = CallerRule(Callers.Contact("jana", "Jana", listOf("+420777000111")), CallerKind.PERSONAL, id = 1)
        await { context.config.updateData { it.copy(rules = listOf(jana)) } }

        assertEquals(false, screen("777 000 111"))
        assertEquals(true, screen("608 000 222"))
    }

    @Test
    fun `a number typed without its country code matches calls in the country of the call's SIM, whatever the other SIMs are`() {
        sim(
            SubscriptionInfoBuilder.newBuilder().setId(1).setSimSlotIndex(0).setDisplayName("Plus").setCountryIso("pl"),
            SubscriptionInfoBuilder.newBuilder().setId(2).setSimSlotIndex(1).setDisplayName("Vodafone CZ").setCountryIso("cz"),
        )
        val telephony = context.getSystemService(TelephonyManager::class.java)
        shadowOf(telephony).setTelephonyManagerForSubscriptionId(2, telephony)
        // As the app saves a rule the user typed.
        val boss = CallerRule(context.stored(Callers.Number("601 234 567")), CallerKind.PERSONAL, id = 1)
        await { context.config.updateData { it.copy(sims = listOf(SimCard(1, SimRole.PERSONAL), SimCard(2, SimRole.WORK)), rules = listOf(boss)) } }

        assertEquals(false, screen("+420601234567", subId = 2))
        assertEquals(true, screen("+420608000222", subId = 2))
    }

    @Test
    fun `a call whose contacts fail with an error rings`() {
        NoContacts.failure = AssertionError("The provider crashed")

        assertEquals(false, screen())
    }

    @Test
    fun `a call whose SIM cards cannot be read rings`() {
        sim(SubscriptionInfoBuilder.newBuilder().setId(1).setSimSlotIndex(0).setCountryIso("cz"))

        assertEquals(false, screen())
    }
}
