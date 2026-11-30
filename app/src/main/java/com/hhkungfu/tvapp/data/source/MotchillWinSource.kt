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

/**
 * motchill.win — the "Motchill" tab. Same slugs as the old motchillko.com (now unreachable), so history
 * entries keep working. Episodes play through the site's signed embed links (fetched fresh each time,
 * they expire), or natively when the API gives a direct .m3u8.
 */
class MotchillWinSource(
    private val client: OkHttpClient = HhkRepository.createClient(MotchillWinApi.BASE + "/"),
) : VideoSource {
    override val id = ID
    override val name = "Motchill"
    override val sections = listOf(
        SourceSection("sort=newest", "Mới cập nhật"),
        SourceSection("movie_type=phim-bo", "Phim bộ"),
        SourceSection("movie_type=phim-le", "Phim lẻ"),
        SourceSection("genre=hoat-hinh", "Hoạt hình"),
        SourceSection("country=han-quoc", "Hàn Quốc"),
        SourceSection("country=trung-quoc", "Trung Quốc"),
        SourceSection("country=au-my", "Âu Mỹ"),
        SourceSection("country=nhat-ban", "Nhật Bản"),
        SourceSection("country=thai-lan", "Thái Lan"),
        SourceSection("country=viet-nam", "Việt Nam"),
    )

    override suspend fun list(sectionId: String, page: Int): Page<MovieCard> =
        MotchillWinParser.parseMovies(get(MotchillWinApi.list(sectionId, page)))

    override suspend fun search(query: String, page: Int): Page<MovieCard> =
        MotchillWinParser.parseMovies(get(MotchillWinApi.search(query, page)))

    override suspend fun detail(slug: String): MovieDetail {
        val (detail, rawId) = MotchillWinParser.parseMovie(get(MotchillWinApi.movie(slug)))
        if (rawId == 0 || detail.title.isEmpty()) throw IOException("movie not found")
        return detail.copy(tracks = MotchillWinParser.parseEpisodes(get(MotchillWinApi.episodes(rawId))))
    }

    override suspend fun servers(slug: String, ep: String): List<StreamServer> {
        val (_, rawId) = MotchillWinParser.parseMovie(get(MotchillWinApi.movie(slug)))
        if (rawId == 0) throw IOException("movie not found")
        return MotchillWinParser.parseServers(get(MotchillWinApi.episodes(rawId)), ep)
    }

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).header("Accept", "application/json").build()).execute().use { res ->
            if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
            res.body?.string().orEmpty()
        }
    }

    companion object {
        /** Kept as "motchill" so history written by v1.1.0 (motchillko.com) opens here. */
        const val ID = "motchill"
    }
}
