package io.github.lechaosx.padla

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

@Serializable
data class Config(val workSubId: Int? = null, val rejecting: Boolean = false)

@Serializable
data class ScreenedCall(
    val at: Long,
    val number: String,
    val subId: Int?,
    val detection: Detection,
    val callStates: Map<Int, Int>,
    val rejected: Boolean,
)

@Serializable
data class Journal(val calls: List<ScreenedCall> = emptyList())

private const val JOURNAL_SIZE = 100

suspend fun DataStore<Journal>.record(call: ScreenedCall) {
    updateData { it.copy(calls = (listOf(call) + it.calls).take(JOURNAL_SIZE)) }
}

private val json = Json { ignoreUnknownKeys = true }

private class JsonSerializer<T>(
    private val serializer: KSerializer<T>,
    override val defaultValue: T,
) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T =
        try {
            json.decodeFromString(serializer, input.readBytes().decodeToString())
        } catch (e: SerializationException) {
            throw CorruptionException("Cannot read ${serializer.descriptor.serialName}", e)
        }

    override suspend fun writeTo(t: T, output: OutputStream) =
        output.write(json.encodeToString(serializer, t).encodeToByteArray())
}

val Context.config: DataStore<Config> by dataStore("config.json", JsonSerializer(Config.serializer(), Config()))
val Context.journal: DataStore<Journal> by dataStore("journal.json", JsonSerializer(Journal.serializer(), Journal()))
