package io.github.lechaosx.padla

import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.DayOfWeek.SATURDAY
import java.time.LocalDateTime

class StorageTest {
    private val saturdayMorning = weekly(SATURDAY, intervals = listOf(interval("08:00", "12:00")))

    @Test
    fun `a stored configuration of the wrong shape counts as corrupt`() {
        val ruleWithoutKind = """{"rules": [{"callers": {"type": "contacts"}, "id": 1, "availability": {"mode": "ALWAYS_ALLOWED"}}]}"""
        // Edits and deletions find rules by their ids.
        val ruleWithoutId = """{"rules": [{"callers": {"type": "contacts"}, "kind": "WORK"}]}"""
        val hourRuleWithoutId = """{"hours": [{"when": {"type": "once", "from": "2026-10-06T17:00", "until": "2026-10-06T18:00", "available": true}}]}"""
        // Working hours of another shape, such as a weekly schedule of blocks, reset rather than reading as no hours.
        val blocks = """{"hours": {"blocks": [{"days": ["MONDAY"], "intervals": [{"start": 540, "end": 1020}]}]}}"""
        for (stored in listOf(ruleWithoutKind, ruleWithoutId, hourRuleWithoutId, blocks, """{"sims": 5}""", "[]", "{")) {
            assertThrows(CorruptionException::class.java) { runBlocking { ConfigFile.readFrom(stored.byteInputStream()) } }
        }
    }

    @Test
    fun `configuration survives serialization`() {
        val config = Config(
            sims = listOf(SimCard(1, SimRole.WORK, label = "Office", number = "+420 777 000 111", carrier = "T-Mobile CZ"), SimCard(2, SimRole.MIXED)),
            enabled = true,
            hours = listOf(
                available(LocalDateTime.of(2026, 10, 6, 17, 0), LocalDateTime.of(2026, 10, 7, 9, 0), id = 6),
                unavailable(LocalDateTime.of(2026, 10, 12, 0, 0), LocalDateTime.of(2026, 10, 17, 0, 0), id = 7),
                available(LocalDateTime.of(2026, 10, 20, 9, 0), null, id = 9),
                HourRule(weekly(SATURDAY, intervals = listOf(interval("22:00", "02:00"), interval("08:00", "12:00"))), id = 8),
            ),
            nextId = 10,
            rules = listOf(
                CallerRule(Callers.Number("+420 777 000 111"), CallerKind.PERSONAL, id = 1),
                CallerRule(Callers.Contact("3791r12-2C4A", "Boss"), CallerKind.BLOCKED, id = 2),
                CallerRule(Callers.Label("Work"), CallerKind.WORK_OWN_HOURS, listOf(saturdayMorning), id = 3),
                CallerRule(Callers.Contacts, CallerKind.WORK, from = LocalDateTime.of(2026, 10, 6, 18, 0), until = LocalDateTime.of(2026, 10, 6, 21, 0), id = 4),
                CallerRule(Callers.Unknown, CallerKind.BLOCKED, id = 5),
            ),
        )

        assertEquals(config, Json.decodeFromString(Config.serializer(), Json.encodeToString(Config.serializer(), config)))
    }

    @Test
    fun `a journal entry survives serialization`() {
        val call = ScreenedCall(1, "+420 777 000 111", "Boss", 2, Decision.OFF_DUTY, Callers.Label("Clients"))

        assertEquals(call, Json.decodeFromString(ScreenedCall.serializer(), Json.encodeToString(ScreenedCall.serializer(), call)))
    }
}
