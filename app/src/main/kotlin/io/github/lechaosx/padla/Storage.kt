package io.github.lechaosx.padla

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.InputStream
import java.io.OutputStream

@Serializable
data class Config(
    val sims: List<SimCard> = emptyList(),
    val enabled: Boolean = false,
    val hours: Schedule = Schedule.DEFAULT,
    val override: Override? = null,
    val rules: List<CallerRule> = emptyList(),
)

/** Reads the configuration, also in the earlier format with one work SIM and separate group and number rules. */
object ConfigSerializer : JsonTransformingSerializer<Config>(Config.serializer()) {
    private val earlier = listOf("workSubId", "contacts", "unknownNumbers", "numbers")

    override fun transformDeserialize(element: JsonElement): JsonElement {
        if (element !is JsonObject || earlier.none(element::containsKey)) return element
        val sims = element["workSubId"]?.jsonPrimitive?.intOrNull?.let { subId ->
            buildJsonObject {
                put("subId", subId)
                put("role", SimRole.WORK.name)
            }
        }
        // A group that followed the working hours behaves as no rule on the work SIM.
        fun group(key: String, type: String) = element[key]?.jsonObject
            ?.takeIf { it["mode"]?.jsonPrimitive?.content.let { mode -> mode != null && mode != Mode.WORKING_HOURS.name } }
            ?.let { rule(buildJsonObject { put("type", type) }, it) }
        val numbers = element["numbers"]?.jsonArray.orEmpty().map { number ->
            val callers = buildJsonObject {
                put("type", "number")
                number.jsonObject["number"]?.let { put("number", it) }
                number.jsonObject["name"]?.let { put("name", it) }
            }
            rule(callers, number.jsonObject["availability"] ?: JsonObject(emptyMap()))
        }
        return JsonObject(
            element.filterKeys { it !in earlier } + mapOf(
                "sims" to JsonArray(listOfNotNull(sims)),
                "rules" to JsonArray(listOfNotNull(group("contacts", "contacts"), group("unknownNumbers", "unknown")) + numbers),
            ),
        )
    }

    private fun rule(callers: JsonObject, availability: JsonElement) = JsonObject(mapOf("callers" to callers, "availability" to availability))
}

@Serializable
data class ScreenedCall(
    val at: Long,
    val number: String,
    val name: String?,
    val subId: Int?,
    val detection: Detection,
    val callStates: Map<Int, Int>,
    val decision: Decision,
    val label: String? = null,
)

@Serializable
data class Journal(val calls: List<ScreenedCall> = emptyList())

private const val JOURNAL_SIZE = 100

suspend fun DataStore<Journal>.record(call: ScreenedCall) {
    updateData { it.copy(calls = (listOf(call) + it.calls).take(JOURNAL_SIZE)) }
}

private val json = Json { ignoreUnknownKeys = true }

internal class JsonSerializer<T>(
    private val serializer: KSerializer<T>,
    override val defaultValue: T,
) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T =
        try {
            json.decodeFromString(serializer, input.readBytes().decodeToString())
        } catch (e: IllegalArgumentException) {
            // Malformed JSON throws a SerializationException, which is one; JSON of another shape throws others.
            throw CorruptionException("Cannot read ${serializer.descriptor.serialName}", e)
        }

    override suspend fun writeTo(t: T, output: OutputStream) =
        output.write(json.encodeToString(serializer, t).encodeToByteArray())
}

internal val ConfigFile = JsonSerializer(ConfigSerializer, Config())

// An unreadable file starts over rather than failing every reader; a fresh Config has Padla off.
val Context.config: DataStore<Config> by dataStore(
    "config.json",
    ConfigFile,
    ReplaceFileCorruptionHandler { Config() },
)
val Context.journal: DataStore<Journal> by dataStore(
    "journal.json",
    JsonSerializer(Journal.serializer(), Journal()),
    ReplaceFileCorruptionHandler { Journal() },
)
val Context.observed: DataStore<Observed> by dataStore(
    "observed.json",
    JsonSerializer(Observed.serializer(), Observed()),
    ReplaceFileCorruptionHandler { Observed() },
)
