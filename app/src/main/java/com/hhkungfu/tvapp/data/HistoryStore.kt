package com.hhkungfu.tvapp.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
data class HistoryEntry(
    val slug: String,
    val title: String,
    val poster: String,
    val ep: String,
    val epLabel: String,
    val sv: Int,
    val updatedAt: Long,
    /** Source id; entries written by v1.0.x have none and belong to HHKungfu. */
    val source: String = "hhk",
    /** Where playback stopped (native player only); 0 = start of the episode. */
    val positionMs: Long = 0,
)

object HistoryCodec {
    private const val MAX = 50
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(HistoryEntry.serializer())

    fun encode(list: List<HistoryEntry>): String = json.encodeToString(serializer, list)

    fun decode(raw: String?): List<HistoryEntry> =
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(emptyList())

    /** Puts [e] first, dropping any older entry for the same show of the same source, keeping at most [MAX]. */
    fun upsert(list: List<HistoryEntry>, e: HistoryEntry): List<HistoryEntry> =
        (listOf(e) + list.filter { it.slug != e.slug || it.source != e.source }).take(MAX)
}

class HistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("history", Context.MODE_PRIVATE)

    fun all(): List<HistoryEntry> = HistoryCodec.decode(prefs.getString(KEY, null))

    fun get(source: String, slug: String): HistoryEntry? = all().firstOrNull { it.source == source && it.slug == slug }

    fun save(e: HistoryEntry) {
        prefs.edit().putString(KEY, HistoryCodec.encode(HistoryCodec.upsert(all(), e))).apply()
    }

    private companion object {
        const val KEY = "entries"
    }
}
