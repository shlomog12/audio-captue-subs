package com.audiocapture.subs.history

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.File

data class HistoryEntry(
    val timestamp: Long,
    /** Start time of the capture session the entry belongs to. */
    val sessionId: Long,
    val original: String,
    val translation: String,
)

/** Stores past subtitles as JSON lines in app-private storage. */
class HistoryRepository(context: Context) {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)

    suspend fun append(entry: HistoryEntry) = withContext(Dispatchers.IO) {
        mutex.withLock { file.appendText(encode(entry) + "\n") }
    }

    /** Newest first. Trims the file when it grows past [MAX_ENTRIES]. */
    suspend fun load(): List<HistoryEntry> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!file.exists()) return@withLock emptyList()
            val lines = file.readLines().filter { it.isNotBlank() }
            val kept = if (lines.size > MAX_ENTRIES) {
                lines.takeLast(MAX_ENTRIES).also { file.writeText(it.joinToString("\n", postfix = "\n")) }
            } else {
                lines
            }
            kept.mapNotNull(::decode).asReversed()
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        mutex.withLock { file.delete() }
    }

    companion object {
        private const val FILE_NAME = "history.jsonl"
        private const val MAX_ENTRIES = 2_000

        /** Shared across instances: the service writes while the UI may read. */
        private val mutex = Mutex()

        internal fun encode(entry: HistoryEntry): String = JSONObject()
            .put("t", entry.timestamp)
            .put("s", entry.sessionId)
            .put("o", entry.original)
            .put("tr", entry.translation)
            .toString()

        internal fun decode(line: String): HistoryEntry? = try {
            val json = JSONObject(line)
            HistoryEntry(
                timestamp = json.getLong("t"),
                sessionId = json.optLong("s"),
                original = json.optString("o"),
                translation = json.optString("tr"),
            )
        } catch (e: JSONException) {
            null
        }
    }
}
