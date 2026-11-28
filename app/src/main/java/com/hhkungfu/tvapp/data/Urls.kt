package com.hhkungfu.tvapp.data

import java.net.URLEncoder

/** Rows shown on Home, in order. [path] is relative to the site root. */
enum class Section(val title: String, val path: String) {
    MOI_CAP_NHAT("Mới cập nhật", "moi-cap-nhat"),
    HOAN_THANH("Hoàn thành", "hoan-thanh"),
    TOP("Top xem nhiều", "top-xem-nhieu"),
    TU_TIEN("Tu Tiên", "category/tu-tien"),
    KIEM_HIEP("Kiếm Hiệp", "category/kiem-hiep"),
    LUYEN_CAP("Luyện Cấp", "category/luyen-cap"),
    XUYEN_KHONG("Xuyên Không", "category/xuyen-khong"),
    TRUNG_SINH("Trùng Sinh", "category/trung-sinh"),
    HIEN_DAI("Hiện Đại", "category/hien-dai"),
    HAI_HUOC("Hài Hước", "category/hai-huoc"),
    OVA("OVA", "category/ova"),
}

/** Video servers offered by the site's player. */
enum class PlayerType(val id: String, val label: String) {
    TIKTIK("tiktik", "1080P V1"),
    PRO("pro", "1080P V2"),
    VIP4K("vip4k", "4K V1"),
    VIP4KV2("vip4kv2", "4K V2");

    companion object {
        val DEFAULT = PRO
        fun fromId(id: String?): PlayerType = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

object Urls {
    const val BASE = "https://hhkungfu.ee"

    fun list(section: Section, page: Int): String =
        if (page <= 1) "$BASE/${section.path}" else "$BASE/${section.path}/page/$page"

    fun search(query: String, page: Int): String {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        return if (page <= 1) "$BASE/?s=$q" else "$BASE/page/$page/?s=$q"
    }

    fun movie(slug: String): String = "$BASE/$slug"

    fun player(postId: Int, ep: String, sv: Int, type: PlayerType): String =
        "$BASE/player/player.php?action=dox_ajax_player&post_id=$postId" +
            "&chapter_st=${URLEncoder.encode(ep, "UTF-8")}&type=${type.id}&sv=$sv"
}
