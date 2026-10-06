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

@Serializable
data class ScreenedCall(
    val at: Long,
    val number: String,
    val name: String?,
    val subId: Int?,
    val detection: Detection,
    val callStates: Map<Int, Int>,
    val decision: Decision,
    val rule: Callers? = null,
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

internal val ConfigFile = JsonSerializer(Config.serializer(), Config())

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
