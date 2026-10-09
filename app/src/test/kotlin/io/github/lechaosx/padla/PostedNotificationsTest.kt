package io.github.lechaosx.padla

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.NotificationManager.IMPORTANCE_DEFAULT
import android.app.NotificationManager.IMPORTANCE_LOW
import android.os.Looper
import androidx.navigation3.runtime.NavKey
import io.github.lechaosx.padla.ui.Rules
import io.github.lechaosx.padla.ui.SimDetail
import io.github.lechaosx.padla.ui.Sims
import io.github.lechaosx.padla.ui.destination
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.DayOfWeek.WEDNESDAY
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35])
class PostedNotificationsTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val notifications get() = context.getSystemService(NotificationManager::class.java)

    private val sim = Sim(1, slot = 0, carrier = "Vodafone CZ", number = null)
    private val other = Sim(2, slot = 1, carrier = "O2 CZ", number = null)
    private val newSims = Cause.NewSims(listOf(sim))
    private val lost = Cause.LostCallers(listOf(Callers.Contact("jana", "Jana")))
    private val unscreened = Cause.Unscreened(listOf(100, 200))

    @Before
    fun channels() = context.createChannels()

    @After
    fun reset() {
        await {
            context.config.updateData { Config() }
            context.observed.updateData { Observed() }
        }
    }

    private fun <T> await(block: suspend () -> T): T = runBlocking { withTimeout(10_000) { block() } }

    private fun posted(): List<Notification> = shadowOf(notifications).allNotifications

    private fun Notification.channel(): NotificationChannel = notifications.getNotificationChannel(channelId)

    /** Where tapping the notification that needs attention for [causes] leads. */
    private fun opens(vararg causes: Cause): NavKey? {
        context.showAttention(causes.toList())
        return shadowOf(posted().single().contentIntent).savedIntent.destination()
    }

    @Test
    fun `the state and the summary notify at low importance`() {
        context.showStatus(GlobalState(Duty.WORK, null), null, false, null, at(WEDNESDAY, "10:00"), Readiness.READY, simCards(emptyList(), listOf(sim)), null)
        context.showSummary(listOf(ScreenedCall(100, "+420 608 000 222", null, 1, Decision.OFF_DUTY)), at(WEDNESDAY, "10:00"))

        assertEquals(listOf(IMPORTANCE_LOW, IMPORTANCE_LOW), posted().map { it.channel().importance })
    }

    @Test
    fun `what needs attention alerts at default importance, without sound or vibration`() {
        context.showAttention(listOf(newSims))

        val channel = posted().single().channel()
        assertEquals(IMPORTANCE_DEFAULT, channel.importance)
        assertNull(channel.sound)
        assertFalse(channel.shouldVibrate())
    }

    @Test
    fun `no channel bypasses Do Not Disturb`() {
        assertEquals(3, notifications.notificationChannels.size)
        notifications.notificationChannels.forEach { assertFalse(it.id, it.canBypassDnd()) }
    }

    @Test
    fun `a channel Padla no longer uses is deleted`() {
        notifications.createNotificationChannel(NotificationChannel("retired", "Retired", IMPORTANCE_DEFAULT))

        context.createChannels()

        assertNull(notifications.getNotificationChannel("retired"))
    }

    @Test
    fun `all causes share one notification, updated in place`() {
        context.showAttention(listOf(newSims))
        context.showAttention(listOf(newSims, lost, unscreened))

        assertEquals(1, posted().size)
    }

    @Test
    fun `updating the notification in place alerts no more`() {
        context.showAttention(listOf(lost))

        assertTrue(posted().single().flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
    }

    @Test
    fun `dismissing the notification counts its calls Padla could not screen as seen, not later ones`() {
        await {
            context.config.updateData { Config(enabled = true) }
            context.observed.updateData { Observed(unscreened = listOf(100, 200)) }
        }
        context.showAttention(listOf(lost, Cause.Unscreened(listOf(100))))

        posted().single().deleteIntent.send()

        // The refresh that follows ends by posting the notification again, now for the later call alone. It needs the
        // main looper meanwhile.
        val deadline = System.currentTimeMillis() + 10_000
        while (posted().firstNotNullOfOrNull { it.deleteIntent }?.let { shadowOf(it).savedIntent.getLongExtra(EXTRA_UNSCREENED, 0) } != 200L) {
            check(System.currentTimeMillis() < deadline) { "The notification was not posted again" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(listOf(200L), await { context.observed.data.first().unscreened })
    }

    @Test
    fun `dismissing a notification without calls Padla could not screen counts nothing as seen`() {
        context.showAttention(listOf(lost))

        assertNull(posted().single().deleteIntent)
    }

    @Test
    fun `the notification disappears once no cause remains`() {
        context.showAttention(listOf(lost, unscreened))

        context.showAttention(emptyList())

        assertEquals(0, posted().size)
    }

    // One tap each, as Robolectric merges the extras of an updated pending intent where Android replaces them.
    @Test
    fun `tapping a new SIM card opens it`() = assertEquals(SimDetail(1), opens(newSims))

    @Test
    fun `tapping several new SIM cards opens the SIM cards`() = assertEquals(Sims, opens(Cause.NewSims(listOf(sim, other))))

    @Test
    fun `tapping lost callers opens the caller rules`() = assertEquals(Rules, opens(lost))

    @Test
    fun `tapping calls Padla could not screen opens the main screen`() = assertNull(opens(unscreened))

    @Test
    fun `tapping several causes opens the main screen`() = assertNull(opens(newSims, lost))
}
