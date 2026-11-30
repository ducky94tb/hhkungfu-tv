package com.hhkungfu.tvapp.data.source

import com.hhkungfu.tvapp.data.HhkRepository
import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.Page
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** motchillko.com — exposes direct HLS links, played by the native player. Unreachable since 2026-11-30 (hidden). */
class MotchillSource(
    private val client: OkHttpClient = HhkRepository.createClient(MotchillUrls.BASE + "/"),
) : VideoSource {
    override val id = ID
    override val name = "Motchill (motchillko.com)"
    override val sections = listOf(
        SourceSection("danh-sach/phim-bo", "Phim bộ"),
        SourceSection("danh-sach/phim-le", "Phim lẻ"),
        SourceSection("danh-sach/hoat-hinh", "Hoạt hình"),
        SourceSection("danh-sach/phim-chieu-rap", "Chiếu rạp"),
        SourceSection("danh-sach/tv-shows", "TV Shows"),
        SourceSection("quoc-gia/han-quoc", "Hàn Quốc"),
        SourceSection("quoc-gia/trung-quoc", "Trung Quốc"),
        SourceSection("quoc-gia/au-my", "Âu Mỹ"),
        SourceSection("quoc-gia/nhat-ban", "Nhật Bản"),
        SourceSection("quoc-gia/thai-lan", "Thái Lan"),
    )

    override suspend fun list(sectionId: String, page: Int): Page<MovieCard> =
        MotchillParser.parseList(get(MotchillUrls.list(sectionId, page)))

    override suspend fun search(query: String, page: Int): Page<MovieCard> =
        MotchillParser.parseList(get(MotchillUrls.search(query, page)))

    /** Movie page for the info + its first watch page for the episode list (both must succeed). */
    override suspend fun detail(slug: String): MovieDetail {
        val (detail, firstEp) = MotchillParser.parseMovie(get(MotchillUrls.movie(slug)), slug)
        if (detail.title.isEmpty()) throw IOException("movie not found")
        val tracks = firstEp?.let { MotchillParser.parseEpisodes(get(MotchillUrls.watch(slug, it), notFoundIsEmpty = false)) }.orEmpty()
        return detail.copy(tracks = tracks)
    }

    override suspend fun servers(slug: String, ep: String): List<StreamServer> =
        MotchillParser.parseServers(get(MotchillUrls.watch(slug, ep), notFoundIsEmpty = false))

    private suspend fun get(url: String, notFoundIsEmpty: Boolean = true): String = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).execute().use { res ->
            // WordPress answers 404 past the last list page: that is just "no more items".
            if (res.code == 404 && notFoundIsEmpty) return@use ""
            if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
            res.body?.string().orEmpty()
        }
    }

    companion object {
        const val ID = "motchillko"
    }
}
