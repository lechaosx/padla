package io.github.lechaosx.padla

import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.app.Notification
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Looper
import android.os.Process
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.PhoneAccountHandle
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.telephony.TelephonyManager.CALL_STATE_IDLE
import android.telephony.TelephonyManager.CALL_STATE_RINGING
import java.time.DayOfWeek
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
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

/** A Contacts provider that knows no contact, or fails with [failure] if set, and that holds a query at [gate] once it [reached] it. */
class NoContacts : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor? {
        failure?.let { throw it }
        reached?.countDown()
        gate?.await()
        return MatrixCursor(projection ?: emptyArray())
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    companion object {
        var failure: Throwable? = null
        var reached: CountDownLatch? = null
        var gate: CountDownLatch? = null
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
        NoContacts.reached = null
        NoContacts.gate = null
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

    private fun <T> await(block: suspend () -> T): T = runBlocking { withTimeout(10_000) { block() } }

    private fun sim(vararg sims: SubscriptionInfoBuilder) =
        shadowOf(context.getSystemService(SubscriptionManager::class.java)).setActiveSubscriptionInfoList(sims.map { it.buildSubscriptionInfo() })

    /** An incoming call from [number], on the SIM with [subId] as Telecom says if given. */
    private fun incoming(number: String, subId: Int?): Call.Details {
        val details = ReflectionHelpers.callConstructor(Call.Details::class.java)
        ReflectionHelpers.setField(details, "mHandle", Uri.fromParts("tel", number, null))
        ReflectionHelpers.setField(details, "mCallDirection", Call.Details.DIRECTION_INCOMING)
        if (subId != null) {
            val account = PhoneAccountHandle(ComponentName("com.android.phone", "TelephonyConnectionService"), subId.toString())
            ReflectionHelpers.setField(details, "mAccountHandle", account)
            shadowOf(context.getSystemService(TelephonyManager::class.java)).setPhoneAccountHandleSubscriptionId(account, subId)
        }
        return details
    }

    /** Screens an incoming call from [number], on the SIM with [subId] as Telecom says if given, and waits for the response: whether the call is rejected. */
    private fun screen(number: String = "+420 777 000 111", subId: Int? = null): Boolean {
        val service = buildService(ScreeningService::class.java).create().get()
        service.onScreenCall(incoming(number, subId))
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

    /** The times of the calls noted as rung because Padla could not screen them, once there are [count]. */
    private fun unscreened(count: Int) = await { context.observed.data.first { it.unscreened.size >= count }.unscreened }

    @Test
    fun `a call whose contacts fail with an error rings, and Padla notes that it could not screen it`() {
        NoContacts.failure = AssertionError("The provider crashed")

        assertEquals(false, screen())
        assertEquals(1, unscreened(1).size)
    }

    @Test
    fun `a call whose screening fails while Padla is switched off would have rung anyway, so Padla notes nothing`() {
        await { context.config.updateData { it.copy(enabled = false) } }
        NoContacts.failure = AssertionError("The provider crashed")

        assertEquals(false, screen())
        // The refresh after the call stores its state after the call would have been noted.
        assertEquals(emptyList<Long>(), refreshed().unscreened)
    }

    @Test
    fun `a call whose screening fails while Padla could screen no call would have rung anyway, so Padla notes nothing`() {
        await { context.config.updateData { it.copy(sims = listOf(SimCard(1, SimRole.PERSONAL))) } }
        NoContacts.failure = AssertionError("The provider crashed")

        assertEquals(false, screen())
        assertEquals(emptyList<Long>(), refreshed().unscreened)
    }

    @Test
    fun `a call whose screening fails while work calls ring would have rung anyway, so Padla notes nothing`() {
        await { context.config.updateData { it.copy(hours = ALWAYS) } }
        NoContacts.failure = AssertionError("The provider crashed")

        assertEquals(false, screen())
        assertEquals(emptyList<Long>(), refreshed().unscreened)
    }

    /** What the refresh after a call observed, once it stored that, idling the main looper that the refresh needs meanwhile. */
    private fun refreshed(): Observed {
        val deadline = System.currentTimeMillis() + 10_000
        while (true) {
            val observed = await { context.observed.data.first() }
            if (observed.state != null) return observed
            check(System.currentTimeMillis() < deadline) { "The refresh did not store what it observed" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    @Test
    fun `a call Telecom stopped waiting for rang, so Padla notes that it could not screen it and journals no rejection`() {
        // A rule whose label no contact has, so that the refresh after the call ends by saying what needs attention.
        await { context.config.updateData { it.copy(rules = listOf(CallerRule(Callers.Label("Colleagues"), CallerKind.PERSONAL, id = 1))) } }
        NoContacts.reached = CountDownLatch(1)
        NoContacts.gate = CountDownLatch(1)
        val service = buildService(ScreeningService::class.java).create().get()
        service.onScreenCall(incoming("+420 777 000 111", null))
        NoContacts.reached!!.await(10, TimeUnit.SECONDS)

        // Telecom unbinds the service once it stops waiting for the response. Robolectric's shadow fails the service's
        // call to its super, after the service cancelled its work.
        try {
            service.onDestroy()
        } catch (_: ClassCastException) {
        }
        NoContacts.gate!!.countDown()

        assertEquals(1, unscreened(1).size)
        assertEquals(emptyList<ScreenedCall>(), await { context.journal.data.first().calls })
        // The refresh after the call must end before the next test refreshes.
        val notifications = shadowOf(context.getSystemService(NotificationManager::class.java))
        val lost = context.getString(R.string.lost_callers_title)
        await { while (notifications.allNotifications.none { it.extras.getString(Notification.EXTRA_TITLE) == lost }) delay(10) }
    }

    @Test
    fun `a call whose SIM card cannot be identified rings, and Padla notes that it could not screen it`() {
        shadowOf(context.getSystemService(TelephonyManager::class.java)).setCallState(CALL_STATE_IDLE)

        assertEquals(false, screen())
        assertEquals(1, unscreened(1).size)
    }

    @Test
    fun `a call whose SIM card cannot be identified while work calls ring would have rung anyway, so Padla notes nothing`() {
        await { context.config.updateData { it.copy(hours = ALWAYS) } }
        shadowOf(context.getSystemService(TelephonyManager::class.java)).setCallState(CALL_STATE_IDLE)

        assertEquals(false, screen())
        assertEquals(emptyList<Long>(), refreshed().unscreened)
    }

    @Test
    fun `a call whose SIM card cannot be identified on a phone whose strictest SIM card is Mixed would have rung on it, so Padla notes nothing`() {
        await { context.config.updateData { it.copy(sims = listOf(SimCard(1, SimRole.MIXED))) } }
        shadowOf(context.getSystemService(TelephonyManager::class.java)).setCallState(CALL_STATE_IDLE)

        assertEquals(false, screen())
        assertEquals(emptyList<Long>(), refreshed().unscreened)
    }

    @Test
    fun `calls noted while refreshes run stay noted`() {
        val calls = (1..5).map { System.currentTimeMillis() + it }
        val work = CoroutineScope(Dispatchers.Default).async {
            coroutineScope {
                calls.forEach { at ->
                    launch { context.noteUnscreened(at) }
                    launch { context.refresh() }
                }
            }
        }
        // The refreshes need the main looper meanwhile.
        val deadline = System.currentTimeMillis() + 10_000
        while (!work.isCompleted) {
            check(System.currentTimeMillis() < deadline) { "The refreshes did not end" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }

        assertEquals(calls, await { context.observed.data.first().unscreened.sorted() })
    }

    @Test
    fun `a call whose SIM card cannot be identified from a caller a rule lets ring would have rung on a Work SIM, so Padla notes nothing`() {
        val boss = CallerRule(Callers.Number("+420777000111"), CallerKind.PERSONAL, id = 1)
        await { context.config.updateData { it.copy(rules = listOf(boss)) } }
        shadowOf(context.getSystemService(TelephonyManager::class.java)).setCallState(CALL_STATE_IDLE)

        assertEquals(false, screen("+420 777 000 111"))
        assertEquals(emptyList<Long>(), refreshed().unscreened)
    }

    @Test
    fun `a call whose SIM cards cannot be read rings`() {
        sim(SubscriptionInfoBuilder.newBuilder().setId(1).setSimSlotIndex(0).setCountryIso("cz"))

        assertEquals(false, screen())
    }

    private companion object {
        /** Working hours around the clock, so that work calls always ring. */
        val ALWAYS = hours(weekly(*DayOfWeek.entries.toTypedArray(), intervals = listOf(interval("00:00", "00:00"))))
    }
}
