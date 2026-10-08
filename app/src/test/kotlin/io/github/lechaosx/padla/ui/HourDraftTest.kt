package io.github.lechaosx.padla.ui

import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.HourCheck
import io.github.lechaosx.padla.HourRule
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.NINE_TO_FIVE
import io.github.lechaosx.padla.Once
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.TEN_TO_THREE
import io.github.lechaosx.padla.Weekly
import io.github.lechaosx.padla.hourChecks
import io.github.lechaosx.padla.nineToFive
import io.github.lechaosx.padla.nextChangeAfter
import io.github.lechaosx.padla.once
import io.github.lechaosx.padla.plan
import io.github.lechaosx.padla.withNewHourRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

class HourDraftTest {
    /** Wednesday 7 October 2026 at [time]. */
    private fun wednesday(time: String) = LocalDateTime.of(2026, 10, 7, 0, 0).with(LocalTime.parse(time))

    private fun once(hour: Int, id: Long) = HourRule(Once(wednesday("00:00").withHour(hour), wednesday("00:00").withHour(hour + 1), true), id = id)

    private val week = HourRule(NINE_TO_FIVE, id = 1)
    private val a = once(18, 2)
    private val b = once(19, 3)
    private val c = once(20, 4)
    private val config = Config(enabled = true, hours = listOf(a, b, c, week), nextId = 5)
    private val split = Config(hours = listOf(HourRule(Weekly(DayOfWeek.entries.take(5).toSet(), listOf(Interval(LocalTime.of(8, 0), LocalTime.of(12, 0)), Interval(LocalTime.of(12, 30), LocalTime.of(16, 30)))))))

    private fun edit(rule: HourRule, edited: HourRule = rule) = HourDraft(rule, edited, config.hours.takeWhile { it != rule }.map { it.id })

    @Test
    fun `a rule is deleted by its id, also once another was removed, and undo puts it back in its place`() {
        val (without, deleted) = config.withoutHourRule(3)

        assertEquals(listOf(a, c, week), without.hours)
        assertEquals(listOf(a, b, c, week), without.withRestoredHourRule(deleted!!).hours)
        assertEquals(listOf(b, c, week), without.copy(hours = listOf(c, week)).withRestoredHourRule(deleted).hours)
        assertEquals(config to null, config.withoutHourRule(9))
    }

    @Test
    fun `saving an edited rule replaces it in place by its id`() {
        val later = b.copy(`when` = b.once!!.copy(until = b.once!!.until!!.plusHours(1), available = false))

        assertEquals(config.copy(hours = listOf(a, later, c, week)) to 1, config.withHourDraft(edit(b, later)))
    }

    @Test
    fun `saving keeps the place among the rules that are left after ended ones were removed, with the same id`() {
        val later = c.copy(`when` = c.once!!.copy(until = c.once!!.until!!.plusHours(1)))
        val draft = edit(c, later)

        assertEquals(config.copy(hours = listOf(b, later, week)) to 1, config.copy(hours = listOf(b, c, week)).withHourDraft(draft))
        // Removed meanwhile as it ended, it comes back where it was, with its id.
        assertEquals(config.copy(hours = listOf(b, later, week)) to 1, config.copy(hours = listOf(b, week)).withHourDraft(draft))
    }

    @Test
    fun `a new rule goes where it takes effect with the next id`() {
        val new = HourRule(Once(wednesday("10:00"), wednesday("11:00"), false))
        val friday = HourRule(Weekly(setOf(DayOfWeek.FRIDAY), listOf(Interval(LocalTime.of(18, 0), LocalTime.of(20, 0)))))

        assertEquals(config.copy(hours = listOf(new.copy(id = 5), a, b, c, week), nextId = 6) to 0, config.withHourDraft(HourDraft(new, new, emptyList())))
        assertEquals(config.copy(hours = listOf(a, b, c, friday.copy(id = 5), week), nextId = 6) to 3, config.withHourDraft(HourDraft(friday, friday, emptyList())))
    }

    @Test
    fun `a rule added meanwhile at the top stays above the one being edited`() {
        val toggled = once(10, 9)

        assertEquals(listOf(toggled, a, b, c, week), config.copy(hours = listOf(toggled) + config.hours).withHourDraft(edit(b)).first.hours)
        // Also above the top rule, which has no rules above it to keep its place by.
        val top = config.hourDraft(a, wednesday("10:00"))
        assertEquals(listOf(toggled.copy(id = 5), a, b, c, week), config.copy(hours = listOf(toggled.copy(id = 5)) + config.hours, nextId = 6).withHourDraft(top).first.hours)
        assertFalse(edit(c).changed)
        assertFalse(edit(c).timesChanged)
        assertTrue(edit(c, c.copy(`when` = c.once!!.copy(until = c.once!!.until!!.plusMinutes(30)))).timesChanged)
        assertFalse(edit(c, c.copy(`when` = c.once!!.copy(available = false))).timesChanged)
        assertTrue(edit(week, week.copy(`when` = NINE_TO_FIVE.copy(days = setOf(DayOfWeek.MONDAY)))).timesChanged)
    }

    @Test
    fun `a rule moves before another one by their ids, or last`() {
        assertEquals(listOf(c, a, b, week), config.withHourRuleMoved(4, before = 2).hours)
        assertEquals(listOf(b, c, week, a), config.withHourRuleMoved(2, before = null).hours)
        assertEquals(listOf(b, c, week, a), config.withHourRuleMoved(2, before = 99).hours)
        assertEquals(config, config.withHourRuleMoved(99, before = 2))
    }

    @Test
    fun `the main screen names the exception running now, or else the next one`() {
        val now = wednesday("10:00")
        val running = Once(now.minusDays(1), now.plusHours(1), available = false)
        val ended = Once(now.minusDays(1), now, available = false)
        val soon = Once(wednesday("23:00"), wednesday("23:30"), available = true)
        val later = Once(wednesday("00:00").plusDays(7), wednesday("01:00").plusDays(7), available = true)
        fun preview(vararg rules: HourRule) = Config(hours = rules.toList()).exceptionsPreview(now)

        assertEquals(ExceptionsPreview(running, soon), preview(HourRule(running, 1), HourRule(later, 2), HourRule(soon, 3), HourRule(ended, 4), week))
        assertEquals(ExceptionsPreview(null, soon), preview(HourRule(later, 2), HourRule(soon, 3), HourRule(ended, 4), week))
        // Working days above an exception decide during it, but the exception still runs and is the one to name.
        assertEquals(ExceptionsPreview(running, null), preview(week, HourRule(running, 1)))
        assertEquals(ExceptionsPreview(null, null), preview(week))
    }

    private fun labels(available: Boolean, now: LocalDateTime, config: Config = nineToFive()) = oncePresets(available, now, config).map { it.label }

    @Test
    fun `unavailable during working hours stops the rest of the shift or less of it, or the next working day`() {
        val presets = oncePresets(available = false, wednesday("10:00").plusSeconds(15), nineToFive())

        assertEquals(
            listOf(
                SpanPreset(R.string.preset_half_hour, null, wednesday("10:30")),
                SpanPreset(R.string.preset_hour, null, wednesday("11:00")),
                SpanPreset(R.string.preset_shift, null, wednesday("17:00")),
                SpanPreset(R.string.preset_next_day, wednesday("00:00").plusDays(1), wednesday("00:00").plusDays(2)),
            ),
            presets,
        )
        assertEquals(listOf(R.string.preset_shift, R.string.preset_next_day), labels(false, wednesday("16:40")))
    }

    @Test
    fun `unavailable outside working hours plans the rest of today's working time or the next working day`() {
        assertEquals(listOf(R.string.preset_next_day), labels(false, wednesday("20:00")))
        assertEquals(listOf(R.string.preset_day, R.string.preset_next_day), labels(false, wednesday("07:00")))
        assertEquals(listOf(R.string.preset_half_hour, R.string.preset_hour, R.string.preset_shift, R.string.preset_day, R.string.preset_next_day), labels(false, wednesday("10:00"), split))
        assertEquals(wednesday("00:00").plusDays(5), oncePresets(false, wednesday("00:00").plusDays(2).withHour(20), nineToFive()).single().from)
    }

    @Test
    fun `available outside working hours starts now, and during them when the day's work ends`() {
        assertEquals(listOf(R.string.preset_half_hour, R.string.preset_hour, R.string.preset_two_hours), labels(true, wednesday("20:00")))
        assertEquals(
            listOf(SpanPreset(R.string.preset_hour_after, wednesday("17:00"), wednesday("18:00")), SpanPreset(R.string.preset_two_hours_after, wednesday("17:00"), wednesday("19:00"))),
            oncePresets(available = true, wednesday("10:00"), nineToFive()),
        )
        assertEquals(wednesday("16:30"), oncePresets(available = true, wednesday("10:00"), split).first().from)
    }

    @Test
    fun `presets follow the plan of the weekly rules, not the Once rules`() {
        val vacation = HourRule(Once(wednesday("00:00"), wednesday("00:00").plusDays(3), false), id = 9)

        assertEquals(labels(false, wednesday("10:00")), labels(false, wednesday("10:00"), Config().copy(hours = listOf(vacation) + Config().hours)))
    }

    @Test
    fun `every preset changes when work calls ring, starts and ends on whole minutes, and starts after work by the end of the next day`() {
        val untilMidnight = Config(hours = listOf(HourRule(Weekly(DayOfWeek.entries.take(5).toSet(), listOf(Interval(LocalTime.of(16, 0), LocalTime.MIDNIGHT))))))
        val overnight = Config(hours = listOf(HourRule(Weekly(DayOfWeek.entries.take(5).toSet(), listOf(Interval(LocalTime.of(22, 0), LocalTime.of(6, 0)))))))
        for (plan in listOf(nineToFive(), split, untilMidnight, overnight)) {
            var now = wednesday("00:00").minusDays(2).plusSeconds(20)
            while (now < wednesday("00:00").plusDays(5)) {
                val lengths = { presets: List<SpanPreset> -> presets.map { Duration.between(it.from ?: now.withSecond(0), it.until) } }
                assertEquals("caller rule presets at $now", lengths(rulePresets(now)).sorted(), lengths(rulePresets(now)))
                for (available in listOf(true, false)) {
                    assertEquals("presets at $now", lengths(oncePresets(available, now, plan)).sorted(), lengths(oncePresets(available, now, plan)))
                    oncePresets(available, now, plan).forEach { preset ->
                        val rule = HourRule(Once(preset.from ?: now.withSecond(0), preset.until, available))
                        assertEquals("$preset at $now", 0, rule.once!!.from.second)
                        assertEquals("$preset at $now", 0, rule.once!!.until!!.second)
                        assertEquals("$preset at $now", HourCheck(emptyList(), never = false, changesNothing = false), plan.withNewHourRule(rule).first.hourChecks(now).first())
                        // After work: when the plan next ends, or the day's last end after a pause, never days later.
                        if (available) preset.from?.let { assertTrue("$preset at $now", it >= plan.hours.plan.nextChangeAfter(now)!! && it < now.plusDays(1)) }
                    }
                }
                now = now.plusMinutes(37)
            }
        }
    }

    @Test
    fun `a new Once rule is the opposite of what work calls do now, over its first preset, and a new weekly rule is available on weekdays`() {
        assertEquals(HourRule(Once(wednesday("10:00"), wednesday("10:30"), false)), config.newOnceDraft(wednesday("10:00")).rule)
        assertEquals(HourRule(Once(wednesday("21:00"), wednesday("21:30"), true)), config.newOnceDraft(wednesday("21:00")).rule)
        val onBreak = config.copy(enabled = false, hours = listOf(HourRule(Once(wednesday("09:00"), wednesday("12:00"), false), id = 9)) + config.hours)
        assertEquals(HourRule(Once(wednesday("17:00"), wednesday("18:00"), true)), onBreak.newOnceDraft(wednesday("10:00")).rule)
        assertEquals(HourRule(TEN_TO_THREE), newWeeklyDraft().rule)
        assertTrue(newWeeklyDraft().new)
    }

    @Test
    fun `presets of working days go from the least working time, then the shortest span`() {
        assertEquals(WEEK_PRESETS.take(3), workingDaysPresets())
        assertEquals(TEN_TO_THREE, workingDaysPresets().first())
    }

    @Test
    fun `a caller rule's presets are from now or tomorrow`() {
        assertEquals(
            listOf(
                SpanPreset(R.string.preset_hour, null, wednesday("21:00")),
                SpanPreset(R.string.preset_two_hours, null, wednesday("22:00")),
                SpanPreset(R.string.preset_day, null, wednesday("00:00").plusDays(1)),
                SpanPreset(R.string.preset_tomorrow, wednesday("00:00").plusDays(1), wednesday("00:00").plusDays(2)),
            ),
            rulePresets(wednesday("20:00").plusSeconds(5)),
        )
    }
}
