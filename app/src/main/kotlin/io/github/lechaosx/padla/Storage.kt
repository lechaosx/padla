package io.github.lechaosx.padla

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Required
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

@Serializable
data class Config(
    val sims: List<SimCard> = emptyList(),
    val enabled: Boolean = false,
    /** The hour rules in the order that decides between them; at any time none covers, work calls are rejected. */
    val hours: List<HourRule> = listOf(HourRule(TEN_TO_THREE, id = 1)),
    val rules: List<CallerRule> = emptyList(),
    val nextId: Long = 2,
)

@Serializable
data class ScreenedCall(
    val at: Long,
    val number: String,
    val name: String?,
    val subId: Int?,
    val decision: Decision,
    val rule: Callers? = null,
)

/** The rejected [calls], newest first, and the [periods] they fall into, oldest first. */
@Serializable
data class Journal(
    val calls: List<ScreenedCall> = emptyList(),
    // Required, so that a journal from before periods, which held calls of every outcome, resets rather than showing them as rejected.
    @Required val periods: List<Period> = emptyList(),
)

suspend fun DataStore<Journal>.record(call: ScreenedCall) {
    updateData { it.withCalls(listOf(call)) }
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

internal val ConfigFile = JsonSerializer(Config.serializer(), Config())
internal val JournalFile = JsonSerializer(Journal.serializer(), Journal())

// An unreadable file starts over rather than failing every reader; a fresh Config has Padla off.
val Context.config: DataStore<Config> by dataStore(
    "config.json",
    ConfigFile,
    ReplaceFileCorruptionHandler { Config() },
)
val Context.journal: DataStore<Journal> by dataStore(
    "journal.json",
    JournalFile,
    ReplaceFileCorruptionHandler { Journal() },
)
val Context.observed: DataStore<Observed> by dataStore(
    "observed.json",
    JsonSerializer(Observed.serializer(), Observed()),
    ReplaceFileCorruptionHandler { Observed() },
)
