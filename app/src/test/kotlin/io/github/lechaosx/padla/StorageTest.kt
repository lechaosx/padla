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
    private val saturdayMorning = schedule(block(SATURDAY, intervals = listOf(interval("08:00", "12:00"))))

    @Test
    fun `a stored configuration of the wrong shape counts as corrupt`() {
        val ruleWithoutKind = """{"rules": [{"callers": {"type": "contacts"}, "availability": {"mode": "ALWAYS_ALLOWED"}}]}"""
        for (stored in listOf(ruleWithoutKind, """{"sims": 5}""", "[]", "{")) {
            assertThrows(CorruptionException::class.java) { runBlocking { ConfigFile.readFrom(stored.byteInputStream()) } }
        }
    }

    @Test
    fun `configuration survives serialization`() {
        val config = Config(
            sims = listOf(SimCard(1, SimRole.WORK, label = "Office", number = "+420 777 000 111", carrier = "T-Mobile CZ"), SimCard(2, SimRole.MIXED)),
            enabled = true,
            hours = schedule(block(SATURDAY, intervals = listOf(interval("22:00", "02:00")))),
            override = Override(Duty.OVERTIME, LocalDateTime.of(2026, 10, 6, 17, 0)),
            rules = listOf(
                CallerRule(Callers.Number("+420 777 000 111"), CallerKind.PERSONAL),
                CallerRule(Callers.Contact("3791r12-2C4A", "Boss"), CallerKind.BLOCKED),
                CallerRule(Callers.Label("Work"), CallerKind.WORK_OWN_HOURS, saturdayMorning),
                CallerRule(Callers.Contacts, CallerKind.WORK),
                CallerRule(Callers.Unknown, CallerKind.BLOCKED),
            ),
        )

        assertEquals(config, Json.decodeFromString(Config.serializer(), Json.encodeToString(Config.serializer(), config)))
    }

    @Test
    fun `a journal entry survives serialization`() {
        val call = ScreenedCall(1, "+420 777 000 111", "Boss", 2, Detection.CALL_STATE, mapOf(2 to 1), Decision.OFF_DUTY, Callers.Label("Clients"))

        assertEquals(call, Json.decodeFromString(ScreenedCall.serializer(), Json.encodeToString(ScreenedCall.serializer(), call)))
    }
}
