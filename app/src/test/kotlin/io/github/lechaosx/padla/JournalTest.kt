package io.github.lechaosx.padla

import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.LocalDateTime
import java.time.ZoneOffset

class JournalTest {
    private val zone = ZoneOffset.UTC

    /** Weekdays nine to five. */
    private val config = nineToFive(enabled = true)

    private fun ms(time: LocalDateTime) = time.toInstant(zone).toEpochMilli()

    private fun call(time: LocalDateTime, decision: Decision = Decision.OFF_DUTY) = ScreenedCall(ms(time), "+420 608 000 222", null, 1, decision)

    private fun period(start: LocalDateTime, vararg duties: Duty) = Period(ms(start), duties.toList())

    /** Refreshes at each moment with its configuration, each seeing what the refresh before it showed, as the refresh does. */
    private fun Journal.refreshes(vararg steps: Pair<LocalDateTime, Config>, seen: GlobalState? = null): Pair<Journal, GlobalState?> {
        var shown = seen
        val journal = steps.fold(this) { journal, (time, config) ->
            journal.refreshed(config, shown, time.toInstant(zone), zone, trusted = true).also { shown = config.globalState(time) }
        }
        return journal to shown
    }

    @Test
    fun `calls rejected while clocked out belong to one period from the end of work to its next start`() {
        val night = listOf(call(at(TUESDAY, "07:00")), call(at(MONDAY, "18:00")))

        val (worked, seen) = Journal().refreshes(at(MONDAY, "09:00") to config, at(MONDAY, "17:00") to config)
        val journal = worked.withCalls(night).refreshes(at(TUESDAY, "09:00") to config, seen = seen).first

        assertEquals(listOf(PeriodCalls(period(at(MONDAY, "17:00"), Duty.OFF), ms(at(TUESDAY, "09:00")), night)), journal.byPeriod())
    }

    @Test
    fun `a period starts when the state changed, also when the refresh comes late`() {
        val journal = Journal().refreshes(at(MONDAY, "09:00") to config, at(MONDAY, "17:03") to config).first

        assertEquals(listOf(period(at(MONDAY, "09:00"), Duty.WORK), period(at(MONDAY, "17:00"), Duty.OFF)), journal.periods)
    }

    @Test
    fun `a break and the time off after it are one period`() {
        val onBreak = config.toggle(at(MONDAY, "15:00"), Duty.WORK)
        val calls = listOf(call(at(MONDAY, "20:00")), call(at(MONDAY, "16:00"), Decision.BREAK))

        val (journal, seen) = Journal().refreshes(at(MONDAY, "09:00") to config, at(MONDAY, "15:00") to onBreak, at(MONDAY, "17:00") to onBreak)
        val next = journal.withCalls(calls).refreshes(at(TUESDAY, "09:00") to onBreak, seen = seen).first

        assertEquals(listOf(PeriodCalls(period(at(MONDAY, "15:00"), Duty.BREAK, Duty.OFF), ms(at(TUESDAY, "09:00")), calls)), next.byPeriod())
    }

    @Test
    fun `overtime starts a period of its own`() {
        val overtime = config.toggle(at(MONDAY, "18:00"), Duty.OFF)

        val (journal, _) = Journal().refreshes(at(MONDAY, "17:00") to config, at(MONDAY, "18:00") to overtime, at(TUESDAY, "09:00") to overtime)

        assertEquals(
            listOf(period(at(MONDAY, "17:00"), Duty.OFF), period(at(MONDAY, "18:00"), Duty.OVERTIME, Duty.WORK)),
            journal.periods,
        )
    }

    @Test
    fun `changes that no refresh saw, as after a lost alarm, split the periods as the hours say`() {
        val monday = call(at(MONDAY, "20:00"))
        val tuesday = call(at(TUESDAY, "18:00"))

        val (worked, seen) = Journal().refreshes(at(MONDAY, "09:00") to config)
        val journal = worked.withCalls(listOf(tuesday, monday)).refreshes(at(TUESDAY, "18:00") to config, seen = seen).first

        assertEquals(
            listOf(
                PeriodCalls(period(at(TUESDAY, "17:00"), Duty.OFF), null, listOf(tuesday)),
                PeriodCalls(period(at(MONDAY, "17:00"), Duty.OFF), ms(at(TUESDAY, "09:00")), listOf(monday)),
            ),
            journal.byPeriod(),
        )
    }

    @Test
    fun `a planned Once rule starts and ends its period when it says, also when no refresh saw it`() {
        val planned = config.copy(
            hours = listOf(
                unavailable(at(MONDAY, "12:00"), at(MONDAY, "14:00")),
                available(at(MONDAY, "17:00"), at(MONDAY, "19:00")),
            ) + config.hours,
        )

        val journal = Journal().refreshes(at(MONDAY, "09:00") to planned, at(MONDAY, "20:00") to planned).first

        assertEquals(
            listOf(
                period(at(MONDAY, "09:00"), Duty.WORK),
                period(at(MONDAY, "12:00"), Duty.BREAK),
                period(at(MONDAY, "14:00"), Duty.WORK, Duty.OVERTIME),
                period(at(MONDAY, "19:00"), Duty.OFF),
            ),
            journal.periods,
        )
    }

    @Test
    fun `a call that a rule rejects during work belongs to the work period`() {
        val blocked = call(at(MONDAY, "10:00"), Decision.BLOCKED)
        val outside = call(at(MONDAY, "11:00"), Decision.OUTSIDE_OWN_HOURS)

        val (worked, seen) = Journal().refreshes(at(MONDAY, "09:00") to config)
        val journal = worked.withCalls(listOf(outside, blocked)).refreshes(at(MONDAY, "17:00") to config, seen = seen).first

        assertEquals(listOf(PeriodCalls(period(at(MONDAY, "09:00"), Duty.WORK), ms(at(MONDAY, "17:00")), listOf(outside, blocked))), journal.byPeriod())
    }

    @Test
    fun `editing the hours afterwards keeps the periods as they were`() {
        val earlier = hours(weekly(MONDAY, TUESDAY, intervals = listOf(interval("09:00", "16:00"))))
        val edited = config.copy(hours = earlier)
        val night = call(at(MONDAY, "18:00"))
        val (worked, seen) = Journal().refreshes(at(MONDAY, "09:00") to config, at(MONDAY, "17:00") to config)

        val journal = worked.withCalls(listOf(night))
            .refreshes(at(TUESDAY, "09:00") to config, at(TUESDAY, "16:30") to edited, seen = seen).first

        assertEquals(
            listOf(PeriodCalls(period(at(MONDAY, "17:00"), Duty.OFF), ms(at(TUESDAY, "09:00")), listOf(night))),
            journal.byPeriod(),
        )
        // Work calls were rejected only once the hours were edited, so the period starts then.
        assertEquals(period(at(TUESDAY, "16:30"), Duty.OFF), journal.periods.last())
    }

    @Test
    fun `switching Padla off and on starts a new period`() {
        val (journal, _) = Journal().refreshes(
            at(MONDAY, "17:00") to config,
            at(MONDAY, "20:00") to config.copy(enabled = false),
            at(MONDAY, "20:30") to config,
        )

        assertEquals(
            listOf(period(at(MONDAY, "17:00"), Duty.OFF), period(at(MONDAY, "20:00"), Duty.INACTIVE), period(at(MONDAY, "20:30"), Duty.OFF)),
            journal.periods,
        )
    }

    @Test
    fun `entries older than 30 days are removed, with the periods that ended before then`() {
        val day = { n: Long -> at(MONDAY, "12:00").plusDays(n) }
        val journal = Journal(
            calls = listOf(call(day(41)), call(day(12)), call(day(5))),
            periods = listOf(period(day(0), Duty.OFF), period(day(10), Duty.OFF), period(day(40), Duty.INACTIVE)),
        )

        val kept = journal.refreshed(Config(), GlobalState(Duty.INACTIVE, null), day(41).toInstant(zone), zone, trusted = true)

        assertEquals(Journal(listOf(call(day(41)), call(day(12))), listOf(period(day(10), Duty.OFF), period(day(40), Duty.INACTIVE))), kept)
    }

    @Test
    fun `a refresh under a clock that jumped removes nothing for its age`() {
        val day = { n: Long -> at(MONDAY, "12:00").plusDays(n) }
        val journal = Journal(
            calls = listOf(call(day(41)), call(day(12)), call(day(5))),
            periods = listOf(period(day(0), Duty.OFF), period(day(10), Duty.OFF), period(day(40), Duty.INACTIVE)),
        )

        assertEquals(journal, journal.refreshed(Config(), GlobalState(Duty.INACTIVE, null), day(41).toInstant(zone), zone, trusted = false))
    }

    @Test
    fun `a refresh under a clock that jumped back keeps the periods after it`() {
        val (worked, seen) = Journal().refreshes(at(MONDAY, "09:00") to config, at(MONDAY, "17:00") to config, at(TUESDAY, "09:00") to config)

        val back = worked.refreshed(config, seen, at(MONDAY, "19:00").toInstant(zone), zone, trusted = false)

        assertEquals(worked.periods, back.periods)
    }

    @Test
    fun `periods recorded under a clock set ahead are dropped once it is back, and recording goes on`() {
        val night = call(at(MONDAY, "18:00"))
        val (worked, seen) = Journal().refreshes(at(MONDAY, "09:00") to config, at(MONDAY, "17:00") to config)
        val (ahead, aheadSeen) = worked.withCalls(listOf(night)).refreshes(at(THURSDAY, "10:00") to config, seen = seen)

        val back = ahead.refreshes(at(MONDAY, "19:00") to config, at(TUESDAY, "09:00") to config, seen = aheadSeen).first

        assertEquals(
            listOf(period(at(MONDAY, "09:00"), Duty.WORK), period(at(MONDAY, "17:00"), Duty.OFF), period(at(TUESDAY, "09:00"), Duty.WORK)),
            back.periods,
        )
        assertEquals(listOf(night), back.calls)
    }

    @Test
    fun `a clock back from more than 30 days ahead keeps what the journal still has`() {
        val calls = listOf(call(at(MONDAY, "18:00")), call(at(MONDAY, "18:00", week = -5)))
        val ahead = Journal(
            calls = calls,
            periods = listOf(period(at(MONDAY, "17:00", week = -5), Duty.OFF), period(at(MONDAY, "09:00", week = 6), Duty.WORK)),
        )

        val back = ahead.refreshed(config, config.globalState(at(MONDAY, "09:00", week = 6)), at(MONDAY, "19:00").toInstant(zone), zone, trusted = true)

        // The clock may still be wrong, so this refresh removes nothing for being old.
        assertEquals(Journal(calls, listOf(period(at(MONDAY, "17:00", week = -5), Duty.OFF))), back)
    }

    private val weekend = Journal(
        calls = emptyList(),
        periods = listOf(
            period(at(FRIDAY, "09:00"), Duty.WORK),
            period(at(FRIDAY, "12:00"), Duty.BREAK, Duty.OFF),
            period(at(FRIDAY, "13:00"), Duty.WORK),
            period(at(FRIDAY, "17:00"), Duty.OFF),
            period(at(MONDAY, "09:00", week = 1), Duty.WORK),
        ),
    )

    @Test
    fun `while off, the main screen shows the newest three calls of the current period`() {
        val calls = listOf(call(at(SUNDAY, "20:00")), call(at(SUNDAY, "09:00")), call(at(SATURDAY, "10:00")), call(at(FRIDAY, "18:00")))
        val journal = weekend.copy(periods = weekend.periods.dropLast(1), calls = calls)

        assertEquals(Recent(calls.take(3), since = ms(at(FRIDAY, "17:00")), until = null), journal.recent(ms(at(SUNDAY, "21:00"))))
    }

    @Test
    fun `during work, the main screen shows the last period off, however long ago it started`() {
        val calls = listOf(call(at(SATURDAY, "10:00")), call(at(FRIDAY, "18:00")))
        val journal = weekend.copy(calls = calls)

        assertEquals(
            Recent(calls, since = ms(at(FRIDAY, "17:00")), until = ms(at(MONDAY, "09:00", week = 1))),
            journal.recent(ms(at(MONDAY, "10:00", week = 1))),
        )
    }

    @Test
    fun `calls a rule rejected during work come first`() {
        val blocked = call(at(MONDAY, "09:30", week = 1), Decision.BLOCKED)
        val journal = weekend.copy(calls = listOf(blocked, call(at(SATURDAY, "10:00")), call(at(FRIDAY, "18:00"))))

        assertEquals(Recent(journal.calls, since = ms(at(FRIDAY, "17:00")), until = null), journal.recent(ms(at(MONDAY, "10:00", week = 1))))
    }

    @Test
    fun `earlier periods top the calls up to three, but only from the last 24 hours`() {
        val evening = call(at(FRIDAY, "19:00"))
        val lunch = listOf(call(at(FRIDAY, "12:40")), call(at(FRIDAY, "12:10")))
        val morning = call(at(FRIDAY, "10:00", week = -1), Decision.BLOCKED)
        val journal = weekend.copy(periods = weekend.periods.dropLast(1), calls = listOf(evening) + lunch + morning)

        assertEquals(Recent(listOf(evening) + lunch, since = ms(at(FRIDAY, "12:00")), until = null), journal.recent(ms(at(FRIDAY, "20:00"))))
        assertEquals(
            Recent(listOf(evening, lunch[0]), since = ms(at(FRIDAY, "12:00")), until = null),
            journal.recent(ms(at(SATURDAY, "12:30"))),
        )
        assertEquals(Recent(listOf(evening), since = ms(at(FRIDAY, "17:00")), until = null), journal.recent(ms(at(SATURDAY, "13:00"))))
    }

    @Test
    fun `with nothing rejected, the main screen says since when`() {
        assertEquals(Recent(emptyList(), since = ms(at(FRIDAY, "17:00")), until = ms(at(MONDAY, "09:00", week = 1))), weekend.recent(ms(at(MONDAY, "10:00", week = 1))))
        assertEquals(Recent(emptyList(), since = null, until = null), Journal().recent(ms(at(MONDAY, "10:00"))))
    }

    @Test
    fun `without a period in which work calls were rejected, nothing names since when`() {
        val working = Journal(periods = listOf(period(at(MONDAY, "09:00"), Duty.WORK)))

        assertEquals(Recent(emptyList(), since = null, until = null), working.recent(ms(at(MONDAY, "10:00"))))
    }

    @Test
    fun `undoing a deletion puts calls back in their place by time, among calls recorded since`() {
        val calls = listOf(call(at(MONDAY, "20:00")), call(at(MONDAY, "19:00")), call(at(MONDAY, "18:00")))
        val later = call(at(MONDAY, "21:00"))

        val deleted = Journal(calls = calls - calls[1], periods = emptyList()).withCalls(listOf(later)).withCalls(listOf(calls[1]))
        val cleared = Journal().withCalls(listOf(later)).withCalls(calls)

        assertEquals(listOf(later) + calls, deleted.calls)
        assertEquals(listOf(later) + calls, cleared.calls)
    }

    @Test
    fun `undo restores exactly the calls that a deletion removed, once`() {
        val calls = listOf(call(at(MONDAY, "20:00")), call(at(MONDAY, "19:00")))
        val gone = call(at(MONDAY, "18:00"))

        val (without, removed) = Journal(calls = calls, periods = emptyList()).withoutCalls(listOf(calls[1], gone))

        assertEquals(listOf(calls[1]), removed)
        assertEquals(listOf(calls[0]), without.calls)
        assertEquals(calls, without.withCalls(removed).withCalls(removed).calls)
    }

    @Test
    fun `a journal without periods counts as corrupt, and one with them survives serialization`() {
        val journal = Journal(listOf(call(at(MONDAY, "18:00"))), listOf(period(at(MONDAY, "17:00"), Duty.BREAK, Duty.OFF)))

        assertEquals(journal, Json.decodeFromString(Journal.serializer(), Json.encodeToString(Journal.serializer(), journal)))
        assertThrows(CorruptionException::class.java) { runBlocking { JournalFile.readFrom("""{"calls": []}""".byteInputStream()) } }
    }
}
