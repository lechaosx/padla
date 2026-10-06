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
    fun `the earlier configuration keeps its work SIM and rules`() {
        val stored = """
            {
              "workSubId": 3,
              "enabled": true,
              "override": {"duty": "BREAK", "until": "2026-10-06T17:00"},
              "contacts": {"mode": "ALWAYS_ALLOWED"},
              "unknownNumbers": {"mode": "OWN_HOURS", "hours": {"blocks": [{"days": ["SATURDAY"], "intervals": [{"start": 480, "end": 720}]}]}},
              "numbers": [
                {"number": "+420 777 000 111", "name": "Boss", "availability": {"mode": "ALWAYS_REJECTED"}},
                {"number": "+420 608 000 222", "availability": {}}
              ]
            }
        """

        assertEquals(
            Config(
                sims = listOf(SimCard(3, SimRole.WORK)),
                enabled = true,
                override = Override(Duty.BREAK, LocalDateTime.of(2026, 10, 6, 17, 0)),
                rules = listOf(
                    CallerRule(Callers.Contacts, Availability(Mode.ALWAYS_ALLOWED)),
                    CallerRule(Callers.Unknown, Availability(Mode.OWN_HOURS, saturdayMorning)),
                    CallerRule(Callers.Number("+420 777 000 111", "Boss"), Availability(Mode.ALWAYS_REJECTED)),
                    CallerRule(Callers.Number("+420 608 000 222"), Availability()),
                ),
            ),
            Json.decodeFromString(ConfigSerializer, stored),
        )
    }

    @Test
    fun `earlier groups that followed working hours need no rule`() {
        val stored = """{"contacts": {"hours": {"blocks": []}}, "unknownNumbers": {"mode": "WORKING_HOURS"}}"""

        assertEquals(Config(), Json.decodeFromString(ConfigSerializer, stored))
    }

    @Test
    fun `the earlier configuration without a chosen SIM has no SIM roles`() {
        assertEquals(Config(enabled = true), Json.decodeFromString(ConfigSerializer, """{"enabled": true}"""))
        assertEquals(Config(), Json.decodeFromString(ConfigSerializer, "{}"))
    }

    @Test
    fun `a stored configuration of the wrong shape counts as corrupt`() {
        for (stored in listOf("""{"numbers": 5}""", """{"workSubId": [], "contacts": "x"}""", "[]", "{")) {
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
                CallerRule(Callers.Number("+420 777 000 111", "Boss"), Availability(Mode.ALWAYS_ALLOWED)),
                CallerRule(Callers.Label("Work"), Availability(Mode.OWN_HOURS, saturdayMorning)),
                CallerRule(Callers.Contacts, Availability()),
                CallerRule(Callers.Unknown, Availability(Mode.ALWAYS_REJECTED)),
            ),
        )

        assertEquals(config, Json.decodeFromString(ConfigSerializer, Json.encodeToString(ConfigSerializer, config)))
    }

    @Test
    fun `earlier journal entries still read`() {
        val stored = """{"at": 1, "number": "", "name": null, "subId": 2, "detection": "CALL_STATE", "callStates": {"2": 1}, "decision": "NOT_WORK_SIM"}"""

        assertEquals(Decision.PERSONAL_SIM, Json.decodeFromString(ScreenedCall.serializer(), stored).decision)
    }
}
