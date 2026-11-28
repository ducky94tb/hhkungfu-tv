package com.hhkungfu.tvapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HhkParserTest {

    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader!!.getResource("fixtures/$name")) { "missing fixture $name" }
            .readText(Charsets.UTF_8)

    @Test
    fun parseList_moiCapNhat() {
        val page = HhkParser.parseList(fixture("list_moi_cap_nhat.html"))
        assertEquals(16, page.items.size)
        val first = page.items.first()
        assertTrue("slug '${first.slug}'", first.slug.isNotBlank() && !first.slug.contains('/') && !first.slug.contains("hhkungfu"))
        assertTrue(first.title.isNotBlank())
        assertTrue(first.poster.startsWith("https://"))
        assertTrue(page.hasNextPage)
    }

    @Test
    fun parseList_homeFirstCard() {
        val page = HhkParser.parseList(fixture("home.html"))
        val first = page.items.first()
        assertEquals("pham-nhan-tu-tien", first.slug)
        assertEquals("Phàm Nhân Tu Tiên", first.title)
        assertEquals("Fan Ren Xiu Xian Zhuan", first.originalTitle)
        assertEquals("https://hhkungfu.ee/wp-content/uploads/2025/03/Pham-Nhan-Tu-Tien-300x450.webp", first.poster)
        assertEquals("Tập 202 [4K]", first.badge)
        assertEquals("FULL HD", first.status)
    }

    @Test
    fun parseList_lastPage() {
        val page = HhkParser.parseList(fixture("list_last_page.html"))
        assertTrue(page.items.isEmpty())
        assertFalse(page.hasNextPage)
    }

    @Test
    fun parseDetail_tienNghich() {
        val d = HhkParser.parseDetail(fixture("movie_tien_nghich.html"), "tien-nghich")
        assertEquals(991, d.postId)
        assertEquals("tien-nghich", d.slug)
        assertEquals("Tiên Nghịch", d.title)
        assertEquals("Xian Ni", d.originalTitle)
        assertEquals(listOf("Kiếm Hiệp", "Luyện Cấp", "Tu Tiên"), d.genres)
        assertEquals("Đang chiếu", d.status)
        assertEquals("Tập 168/180 [4K]", d.latest)
        assertEquals("https://hhkungfu.ee/wp-content/uploads/2025/03/Tien-Nghich-300x450.webp", d.poster)
        assertTrue(d.description.startsWith("Tiên Nghịch là phim"))
        assertEquals(listOf("Vietsub", "Thuyết Minh"), d.tracks.map { it.name })
        assertEquals(listOf(1, 2), d.tracks.map { it.sv })
        assertEquals(Episode("Tập 168", "tap-168"), d.tracks[0].episodes.first())
        assertEquals(Episode("Tập 1", "tap-1"), d.tracks[0].episodes.last())
        assertEquals(168, d.tracks[0].episodes.size)
    }

    @Test
    fun parseDetail_singleEpisodeShow() {
        val d = HhkParser.parseDetail(fixture("movie_trailer_only.html"), "vu-dong-can-khon-phan-7")
        assertEquals(listOf("Vietsub"), d.tracks.map { it.name })
        assertEquals(listOf(Episode("Tập 1", "tap-1")), d.tracks[0].episodes)
    }

    @Test
    fun parseDetail_noEpisodes() {
        val html = """
            <main class="single-movie" data-id="5"><div class="movie-poster"><img src="https://x/p.webp"></div>
            <div class="movie-detail"><h1 class="entry-title">Phim Mới</h1></div></main>
        """.trimIndent()
        val d = HhkParser.parseDetail(html, "phim-moi")
        assertEquals("Phim Mới", d.title)
        assertTrue(d.tracks.isEmpty())
        assertNull(d.originalTitle)
        assertEquals("", d.description)
    }

    @Test
    fun parsePlayerIframe_pro() {
        val src = HhkParser.parsePlayerIframe(fixture("player_pro.html"))
        assertTrue("src=$src", src!!.startsWith("https://streamfree.vip/embed/"))
    }

    @Test
    fun parsePlayerIframe_empty() {
        assertNull(HhkParser.parsePlayerIframe(""))
        assertNull(HhkParser.parsePlayerIframe("<div>Không có dữ liệu</div>"))
    }
}
