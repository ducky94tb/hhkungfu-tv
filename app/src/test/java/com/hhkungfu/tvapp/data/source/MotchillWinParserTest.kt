package com.hhkungfu.tvapp.data.source

import com.hhkungfu.tvapp.data.Episode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotchillWinParserTest {
    private fun fixture(name: String) =
        requireNotNull(javaClass.classLoader!!.getResource("fixtures/motchillwin/$name")) { "missing $name" }.readText(Charsets.UTF_8)

    @Test fun urls() {
        assertEquals("https://motchill.win/api/hub/movies?movie_type=phim-bo&page=2&page_size=24", MotchillWinApi.list("movie_type=phim-bo", 2))
        assertEquals("https://motchill.win/api/hub/search?q=ng%C6%B0%E1%BB%9Di+y%C3%AAu&page=1&page_size=24", MotchillWinApi.search(" người yêu ", 1))
        assertEquals("https://motchill.win/api/hub/movies/100-ngay-lua-doi", MotchillWinApi.movie("100-ngay-lua-doi"))
        assertEquals("https://motchill.win/api/hub/movies/32079/episodes", MotchillWinApi.episodes(32079))
    }

    @Test fun parsesMovieList() {
        val page = MotchillWinParser.parseMovies(fixture("movies_phim_bo_p1.json"))
        assertEquals(24, page.items.size)
        val first = page.items.first()
        assertEquals("100-ngay-lua-doi", first.slug)
        assertEquals("100 Ngày Lừa Dối", first.title)
        assertEquals("100 Days Of Deception", first.originalTitle)
        assertTrue(first.poster.startsWith("https://"))
        assertEquals("Full (16/16) Vietsub", first.badge)
        assertEquals("motchill", first.source)
        assertTrue(page.hasNextPage)
    }

    @Test fun pastTheEndHasNoNext() {
        val page = MotchillWinParser.parseMovies(fixture("movies_past_end.json"))
        assertTrue(page.items.isEmpty())
        assertFalse(page.hasNextPage)
    }

    @Test fun parsesSearch() = assertTrue(MotchillWinParser.parseMovies(fixture("search.json")).items.isNotEmpty())

    // A block/challenge page answered with 200 must show the row's error + "Thử lại", not an empty row.
    @Test(expected = java.io.IOException::class) fun nonJsonBodyIsAnError() { MotchillWinParser.parseMovies("<html>blocked</html>") }

    @Test fun pagingContinuesWhenAPageHasOnlyNonMovies() {
        val page = MotchillWinParser.parseMovies("""{"items":[{"item_type":"collection","slug":"x"}],"total":100,"page":1,"page_size":24}""")
        assertTrue(page.items.isEmpty())
        assertTrue(page.hasNextPage)
    }

    @Test fun pagingWithoutTotalFallsBackToAFullPage() {
        val items = (1..24).joinToString(",") { """{"slug":"m$it","title":"M"}""" }
        assertTrue(MotchillWinParser.parseMovies("""{"items":[$items],"total":0,"page":1,"page_size":24,"computing":true}""").hasNextPage)
    }

    @Test fun badgeWithoutCurrentEpisodeUsesTotal() = assertEquals(
        "Full (16/16)",
        MotchillWinParser.parseMovies("""{"items":[{"slug":"a","title":"A","status":"completed","episode_total":16}],"total":1,"page":1,"page_size":24}""").items[0].badge,
    )

    @Test fun parsesMovieDetail() {
        val (d, rawId) = MotchillWinParser.parseMovie(fixture("movie_series.json"))
        assertEquals(32079, rawId)
        assertEquals("100-ngay-lua-doi", d.slug)
        assertEquals("100 Ngày Lừa Dối", d.title)
        assertEquals("100 Days Of Deception", d.originalTitle)
        assertEquals(listOf("Chính Kịch", "Hành động"), d.genres)
        assertTrue(d.description.startsWith("Khao khát tự do") && !d.description.contains("<p>"))
        assertEquals("74 phút/tập", d.latest)
    }

    @Test fun seriesEpisodesNewestFirst() {
        val tracks = MotchillWinParser.parseEpisodes(fixture("episodes_series.json"))
        assertEquals(listOf("Vietsub"), tracks.map { it.name })
        assertEquals(16, tracks[0].episodes.size)
        assertEquals(Episode("Tập 16", "tap-16"), tracks[0].episodes.first())
        assertEquals(Episode("Tập 01", "tap-1"), tracks[0].episodes.last())
    }

    @Test fun singleFilm() =
        assertEquals(listOf(Episode("Full", "tap-full")), MotchillWinParser.parseEpisodes(fixture("episodes_single.json")).single().episodes)

    @Test fun dualLanguageMakesTwoTracks() {
        val tracks = MotchillWinParser.parseEpisodes(fixture("episodes_dual.json"))
        assertEquals(listOf("Vietsub", "Thuyết Minh"), tracks.map { it.name })
        assertEquals(listOf(0, 1), tracks.map { it.sv })
        assertEquals(12, tracks[1].episodes.size)
    }

    @Test fun serversForOneEpisodeAreEmbedsPerLanguage() {
        val servers = MotchillWinParser.parseServers(fixture("episodes_dual.json"), "tap-1")
        assertEquals(listOf("Vietsub", "Thuyết Minh"), servers.map { it.label })
        assertTrue(servers.all { (it.kind as StreamKind.Embed).url.startsWith("https://a.motchill.win/embed/") })
        assertTrue(MotchillWinParser.parseServers(fixture("episodes_dual.json"), "tap-99").isEmpty())
    }

    @Test fun directPlayUrlBecomesHls() {
        val json = """[{"episode_label":"Tập 01","slug":"tap-1","order_index":1,"sources":[
            {"language_name":"Vietsub","embed_url":"https://a.motchill.win/embed/1","play_url":"https://cdn.example/x/index.m3u8"}]}]"""
        assertEquals(StreamKind.Hls("https://cdn.example/x/index.m3u8", null), MotchillWinParser.parseServers(json, "tap-1").single().kind)
    }
}
