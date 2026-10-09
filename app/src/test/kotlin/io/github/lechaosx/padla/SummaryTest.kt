package io.github.lechaosx.padla

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek.MONDAY
import java.time.Duration
import java.time.Instant

class SummaryTest {
    private fun call(at: Long, decision: Decision = Decision.OFF_DUTY) =
        ScreenedCall(at, "+420 608 000 222", null, 1, decision)

    @Test
    fun `the first refresh summarizes nothing and starts the watermark`() {
        assertEquals(Observed(Duty.WORK, 100) to null, Observed().observe(Duty.WORK, 100, listOf(call(50))))
    }

    @Test
    fun `work calls ringing again summarize the calls rejected since the last summary`() {
        val calls = listOf(call(300), call(250, Decision.WORK), call(200, Decision.OUTSIDE_OWN_HOURS), call(100), call(50))

        val (next, summary) = Observed(Duty.OFF, summarizedUntil = 100).observe(Duty.WORK, now = 350, calls)

        assertEquals(Observed(Duty.WORK, 300), next)
        assertEquals(listOf(call(300), call(200, Decision.OUTSIDE_OWN_HOURS)), summary?.calls)
    }

    @Test
    fun `ending a break and starting overtime summarize too`() {
        assertEquals(listOf(call(200)), Observed(Duty.BREAK, 100).observe(Duty.WORK, 300, listOf(call(200))).second?.calls)
        assertEquals(listOf(call(200)), Observed(Duty.OFF, 100).observe(Duty.OVERTIME, 300, listOf(call(200))).second?.calls)
    }

    @Test
    fun `nothing is summarized unless work calls start ringing after being rejected`() {
        val transitions = listOf(
            Duty.WORK to Duty.OFF,
            Duty.WORK to Duty.BREAK,
            Duty.OVERTIME to Duty.WORK,
            Duty.OFF to Duty.OFF,
            Duty.WORK to Duty.INACTIVE,
            Duty.OVERTIME to Duty.INACTIVE,
        )
        for ((from, to) in transitions) {
            val observed = Observed(from, 100, unscreened = listOf(250))
            assertEquals(observed.copy(duty = to) to null, observed.observe(to, 300, listOf(call(200))))
        }
    }

    @Test
    fun `switching Padla off while work calls are rejected summarizes them, as they ring again`() {
        assertEquals(Observed(Duty.INACTIVE, 150) to Summary(listOf(call(150)), emptyList()), Observed(Duty.OFF, 100).observe(Duty.INACTIVE, 200, listOf(call(150))))
        assertEquals(listOf(call(150)), Observed(Duty.BREAK, 100).observe(Duty.INACTIVE, 200, listOf(call(150))).second?.calls)
    }

    @Test
    fun `switching Padla on after it summarized the calls summarizes them no more`() {
        val off = Observed(Duty.OFF, 100).observe(Duty.INACTIVE, 200, listOf(call(150))).first

        assertEquals(null, off.observe(Duty.WORK, 300, listOf(call(150))).second)
    }

    @Test
    fun `each rejected call is summarized once`() {
        val calls = listOf(call(200))

        val (first, summary) = Observed(Duty.OFF, 0).observe(Duty.WORK, 300, calls)
        val (_, next) = first.observe(Duty.OFF, 400, calls).first.observe(Duty.WORK, 500, calls)

        assertEquals(calls, summary?.calls)
        assertEquals(null, next)
    }

    @Test
    fun `a call recorded after its summary is in the next one`() {
        val first = Observed(Duty.OFF, 0).observe(Duty.WORK, 300, listOf(call(200))).first
        val late = listOf(call(290), call(200))

        assertEquals(listOf(call(290)), first.observe(Duty.OFF, 400, late).first.observe(Duty.WORK, 500, late).second?.calls)
    }

    @Test
    fun `calls Padla could not screen are in the summary of the rejected calls beside them`() {
        val (next, summary) = Observed(Duty.OFF, summarizedUntil = 100, unscreened = listOf(150, 250)).observe(Duty.WORK, 350, listOf(call(200)))

        assertEquals(Summary(listOf(call(200)), listOf(150, 250)), summary)
        assertEquals(Observed(Duty.WORK, 250), next)
    }

    @Test
    fun `calls Padla could not screen are summarized also without a rejected call`() {
        assertEquals(Summary(emptyList(), listOf(150)), Observed(Duty.OFF, 100, unscreened = listOf(150)).observe(Duty.WORK, 300, emptyList()).second)
    }

    @Test
    fun `each call Padla could not screen is summarized once, and a later one in the next summary`() {
        val first = Observed(Duty.OFF, 0, unscreened = listOf(200)).observe(Duty.WORK, 300, emptyList()).first
        val again = first.observe(Duty.OFF, 400, emptyList()).first

        assertEquals(null, again.observe(Duty.WORK, 500, emptyList()).second)
        assertEquals(Summary(emptyList(), listOf(450)), again.copy(unscreened = again.unscreened + 450).observe(Duty.WORK, 500, emptyList()).second)
    }

    @Test
    fun `calls Padla could not screen are kept as long as the journal keeps calls`() {
        val now = Instant.parse("2026-10-09T12:00:00Z")
        val old = now.minus(Duration.ofDays(31)).toEpochMilli()
        val recent = now.minus(Duration.ofDays(29)).toEpochMilli()

        assertEquals(listOf(recent), Observed(unscreened = listOf(old, recent)).keptUnscreened(now).unscreened)
    }

    @Test
    fun `the observation survives serialization`() {
        for (observed in listOf(Observed(), Observed(Duty.OFF, 100, GlobalState(Duty.OFF, at(MONDAY, "09:00"))))) {
            assertEquals(observed, Json.decodeFromString(Observed.serializer(), Json.encodeToString(Observed.serializer(), observed)))
        }
    }

    @Test
    fun `first setup ends only once Padla can screen calls, not when a switched-on Padla sees a duty`() {
        assertEquals(false, Observed(duty = Duty.WORK).seenReady(Readiness.ACCESS).setUp)
        assertEquals(true, Observed().seenReady(Readiness.READY).setUp)
        assertEquals(true, Observed(setUp = true).seenReady(Readiness.NO_SIM).setUp)
    }
}
