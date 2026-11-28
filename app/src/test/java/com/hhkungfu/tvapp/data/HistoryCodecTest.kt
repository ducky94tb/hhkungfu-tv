package com.hhkungfu.tvapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryCodecTest {
    private fun entry(slug: String, ep: String = "tap-1", at: Long = 0) =
        HistoryEntry(slug, "T $slug", "https://x/$slug.webp", ep, "Tập ${ep.removePrefix("tap-")}", 1, at)

    @Test fun decodeNullIsEmpty() = assertTrue(HistoryCodec.decode(null).isEmpty())

    @Test fun decodeGarbageIsEmpty() = assertTrue(HistoryCodec.decode("garbage{").isEmpty())

    @Test fun roundTrip() {
        val list = listOf(entry("a", at = 2), entry("b", at = 1))
        assertEquals(list, HistoryCodec.decode(HistoryCodec.encode(list)))
    }

    @Test fun upsertReplacesSameSlugAndMovesToFront() {
        val list = listOf(entry("a"), entry("b"), entry("c"))
        val out = HistoryCodec.upsert(list, entry("c", ep = "tap-9", at = 5))
        assertEquals(listOf("c", "a", "b"), out.map { it.slug })
        assertEquals("tap-9", out.first().ep)
    }

    @Test fun upsertCapsAt50() {
        val list = (1..50).map { entry("s$it") }
        val out = HistoryCodec.upsert(list, entry("new"))
        assertEquals(50, out.size)
        assertEquals("new", out.first().slug)
        assertEquals("s49", out.last().slug)
    }
}
