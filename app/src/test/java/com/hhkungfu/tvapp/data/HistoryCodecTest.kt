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

    @Test fun decodesHistoryWrittenByV10() {
        val old = """[{"slug":"a","title":"T","poster":"p","ep":"tap-1","epLabel":"Tập 1","sv":1,"updatedAt":1}]"""
        val e = HistoryCodec.decode(old).single()
        assertEquals("hhk", e.source)
        assertEquals(0L, e.positionMs)
    }

    @Test fun sameSlugInTwoSourcesKeepsBoth() {
        val a = entry("x").copy(source = "hhk")
        val b = entry("x").copy(source = "motchill")
        val out = HistoryCodec.upsert(HistoryCodec.upsert(emptyList(), a), b)
        assertEquals(listOf("motchill", "hhk"), out.map { it.source })
    }

    @Test fun resumeOnlyAfterThirtySeconds() {
        assertEquals(0L, resumePositionMs(29_999))
        assertEquals(30_000L, resumePositionMs(30_000))
    }

    @Test fun nearTheEndSavesZero() {
        assertEquals(0L, positionToSave(posMs = 59 * 60_000L, durationMs = 60 * 60_000L))
        assertEquals(58 * 60_000L, positionToSave(posMs = 58 * 60_000L, durationMs = 60 * 60_000L))
        assertEquals(5_000L, positionToSave(posMs = 5_000, durationMs = 0)) // duration unknown
    }

    @Test fun motchillkoEpisodeIdsAreMappedToMotchillWin() {
        val old = """[
            {"slug":"a","title":"T","poster":"p","ep":"tap-05-sv-0","epLabel":"Tập 05","sv":0,"updatedAt":2,"source":"motchill","positionMs":600000},
            {"slug":"b","title":"T","poster":"p","ep":"tap-full-sv-0","epLabel":"Full","sv":0,"updatedAt":1,"source":"motchill"},
            {"slug":"c","title":"T","poster":"p","ep":"tap-05","epLabel":"Tập 5","sv":1,"updatedAt":0,"source":"hhk"}
        ]"""
        val list = HistoryCodec.decode(old)
        assertEquals(listOf("tap-5", "tap-full", "tap-05"), list.map { it.ep })
        assertEquals(600_000L, list[0].positionMs)
    }

    @Test fun savedPositionOnlyForTheSameEpisode() {
        val e = entry("a", ep = "tap-3").copy(positionMs = 120_000)
        assertEquals(120_000L, savedPositionFor(e, "tap-3"))
        assertEquals(0L, savedPositionFor(e, "tap-4"))
        assertEquals(0L, savedPositionFor(null, "tap-3"))
    }
}
