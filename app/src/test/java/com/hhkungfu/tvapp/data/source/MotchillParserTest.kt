package com.hhkungfu.tvapp.data.source

import com.hhkungfu.tvapp.data.Episode
import com.hhkungfu.tvapp.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotchillParserTest {
    private fun fixture(name: String) =
        requireNotNull(javaClass.classLoader!!.getResource("fixtures/motchill/$name")) { "missing $name" }.readText(Charsets.UTF_8)

    @Test fun parsesListCards() {
        val page = MotchillParser.parseList(fixture("list_phim_bo.html"))
        assertTrue("got ${page.items.size}", page.items.size >= 15)
        assertEquals(page.items.size, page.items.map { it.slug }.toSet().size)
        val first = page.items.first()
        assertTrue(first.slug.isNotBlank() && !first.slug.contains('/'))
        assertTrue(first.title.isNotBlank())
        assertTrue(first.poster, first.poster.startsWith("https://motchillko.com/wp-content/"))
        assertTrue(!first.badge.isNullOrBlank())
        assertEquals(MotchillSource.ID, first.source)
        assertTrue(page.hasNextPage)
    }

    @Test fun searchPageParses() = assertTrue(MotchillParser.parseList(fixture("search.html")).items.isNotEmpty())

    @Test fun emptyPageHasNoNext() {
        val page = MotchillParser.parseList("")
        assertTrue(page.items.isEmpty())
        assertFalse(page.hasNextPage)
    }

    @Test fun parsesSeriesMovie() {
        val (d, firstEp) = MotchillParser.parseMovie(fixture("movie_series.html"), "100-ngay-lua-doi")
        assertEquals("100-ngay-lua-doi", d.slug)
        assertEquals("100 Ngày Lừa Dối", d.title)
        assertEquals("100 Days Of Deception (2026)", d.originalTitle)
        assertTrue(d.poster, d.poster.startsWith("https://motchillko.com/wp-content/"))
        assertTrue(d.description.startsWith("Khao khát tự do"))
        assertTrue(d.genres.contains("Hành Động"))
        assertEquals("tap-01-sv-0", firstEp)
        assertTrue(d.tracks.isEmpty())
    }

    @Test fun parsesSeriesEpisodes() {
        val tracks = MotchillParser.parseEpisodes(fixture("watch_series_ep1.html"))
        assertEquals(1, tracks.size)
        assertEquals("Vietsub", tracks[0].name)
        assertEquals(0, tracks[0].sv)
        assertEquals(16, tracks[0].episodes.size)
        // Newest first, like HHKungfu: "Xem từ" and Tập sau/Tập trước rely on that order.
        assertEquals(Episode("Tập 16", "tap-16-sv-0"), tracks[0].episodes.first())
        assertEquals(Episode("Tập 01", "tap-01-sv-0"), tracks[0].episodes.last())
    }

    @Test fun parsesSingleFilmEpisode() =
        assertEquals(
            listOf(Track("Vietsub", 0, listOf(Episode("Full", "tap-full-sv-0")))),
            MotchillParser.parseEpisodes(fixture("watch_single.html")),
        )

    @Test fun parsesSeriesServers() {
        val s = MotchillParser.parseServers(fixture("watch_series_ep1.html"))
        // VIP #2 (data-source="vs") disguises its HLS segments as PNG images, which hangs the decoder;
        // it is skipped — VIP #4 is the same video in its own embed player.
        assertEquals(listOf("VIP #1", "VIP #3", "VIP #4"), s.map { it.label })
        val hls1 = s[0].kind as StreamKind.Hls
        assertTrue(hls1.url.startsWith("https://") && hls1.url.endsWith(".m3u8"))
        assertNull(hls1.subtitleUrl)
        assertTrue((s[1].kind as StreamKind.Embed).url.startsWith("https://"))
        assertTrue((s[2].kind as StreamKind.Embed).url.startsWith("https://"))
    }

    @Test fun singleFilmServersIncludeEmbedFallback() {
        val s = MotchillParser.parseServers(fixture("watch_single.html"))
        assertEquals(2, s.size)
        assertTrue(s[0].kind is StreamKind.Hls)
        assertTrue(s[1].kind is StreamKind.Embed)
    }
}
