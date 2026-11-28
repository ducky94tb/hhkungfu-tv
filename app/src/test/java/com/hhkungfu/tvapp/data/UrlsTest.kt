package com.hhkungfu.tvapp.data

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlsTest {
    @Test fun listFirstPage() =
        assertEquals("https://hhkungfu.ee/moi-cap-nhat", Urls.list(Section.MOI_CAP_NHAT, 1))

    @Test fun listLaterPage() =
        assertEquals("https://hhkungfu.ee/moi-cap-nhat/page/2", Urls.list(Section.MOI_CAP_NHAT, 2))

    @Test fun genreList() =
        assertEquals("https://hhkungfu.ee/category/tu-tien/page/3", Urls.list(Section.TU_TIEN, 3))

    @Test fun searchEncodesVietnamese() =
        assertEquals("https://hhkungfu.ee/?s=Ti%C3%AAn+ngh%E1%BB%8Bch", Urls.search("Tiên nghịch", 1))

    @Test fun searchLaterPage() =
        assertEquals("https://hhkungfu.ee/page/3/?s=Ti%C3%AAn+ngh%E1%BB%8Bch", Urls.search("Tiên nghịch", 3))

    @Test fun searchTrimsQuery() =
        assertEquals("https://hhkungfu.ee/?s=a%26b", Urls.search("  a&b ", 1))

    @Test fun movie() =
        assertEquals("https://hhkungfu.ee/tien-nghich", Urls.movie("tien-nghich"))

    @Test fun player() =
        assertEquals(
            "https://hhkungfu.ee/player/player.php?action=dox_ajax_player&post_id=991&chapter_st=tap-168&type=pro&sv=1",
            Urls.player(991, "tap-168", 1, PlayerType.PRO),
        )

    @Test fun playerTypesMatchSite() {
        assertEquals(listOf("tiktik", "pro", "vip4k", "vip4kv2"), PlayerType.entries.map { it.id })
        assertEquals(listOf("1080P V1", "1080P V2", "4K V1", "4K V2"), PlayerType.entries.map { it.label })
    }
}
