package com.hhkungfu.tvapp.data.source

import com.hhkungfu.tvapp.data.Episode
import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.Page
import com.hhkungfu.tvapp.data.Track
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.jsoup.Jsoup
import java.io.IOException
import java.net.URLEncoder

/** JSON API behind motchill.win (the site's own "/api/hub" proxy). */
object MotchillWinApi {
    const val BASE = "https://motchill.win"
    private const val HUB = "$BASE/api/hub"
    const val PAGE_SIZE = 24

    /** [query] is a section id such as "movie_type=phim-bo", "country=han-quoc" or "sort=newest". */
    fun list(query: String, page: Int) = "$HUB/movies?$query&page=$page&page_size=$PAGE_SIZE"

    fun search(q: String, page: Int) =
        "$HUB/search?q=${URLEncoder.encode(q.trim(), "UTF-8")}&page=$page&page_size=$PAGE_SIZE"

    fun movie(slug: String) = "$HUB/movies/$slug"
    fun episodes(rawMovieId: Int) = "$HUB/movies/$rawMovieId/episodes"
}

@Serializable
private data class WinNamed(val name: String = "")

@Serializable
private data class WinItem(
    val slug: String = "",
    val title: String = "",
    @SerialName("origin_name") val originName: String? = null,
    @SerialName("poster_url") val poster: String? = null,
    @SerialName("thumb_url") val thumb: String? = null,
    val status: String? = null,
    @SerialName("episode_current") val episodeCurrent: Int? = null,
    @SerialName("episode_total") val episodeTotal: Int? = null,
    @SerialName("latest_episode") val latestEpisode: String? = null,
    val languages: List<String>? = null,
    @SerialName("item_type") val itemType: String? = null,
)

@Serializable
private data class WinPage(val items: List<WinItem> = emptyList(), val total: Int = 0, val page: Int = 1, @SerialName("page_size") val pageSize: Int = 0)

@Serializable
private data class WinMovie(
    @SerialName("raw_movie_id") val rawMovieId: Int = 0,
    val slug: String = "",
    val title: String = "",
    @SerialName("origin_name") val originName: String? = null,
    @SerialName("poster_url") val poster: String? = null,
    val description: String? = null,
    val genres: List<WinNamed>? = null,
    val status: String? = null,
    val duration: String? = null,
)

@Serializable
private data class WinSource(
    @SerialName("language_name") val language: String = "",
    @SerialName("embed_url") val embedUrl: String? = null,
    @SerialName("play_url") val playUrl: String? = null,
)

@Serializable
private data class WinEpisode(
    @SerialName("episode_label") val label: String = "",
    val slug: String = "",
    @SerialName("order_index") val order: Int = 0,
    val sources: List<WinSource> = emptyList(),
)

/** Pure JSON → model conversion for motchill.win. */
object MotchillWinParser {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    /** Throws [IOException] for a body that isn't the API's JSON (block or challenge page), so the row shows "Thử lại". */
    fun parseMovies(body: String): Page<MovieCard> {
        val p = runCatching { json.decodeFromString(WinPage.serializer(), body) }.getOrNull()
            ?: throw IOException("unexpected response")
        val items = p.items.filter { it.slug.isNotBlank() && (it.itemType == null || it.itemType == "movie") }.map { it.toCard() }
        val size = if (p.pageSize > 0) p.pageSize else MotchillWinApi.PAGE_SIZE
        val more = if (p.total > 0) p.page * size < p.total else p.items.size >= size // total may be 0 while "computing"
        return Page(items, hasNextPage = p.items.isNotEmpty() && more)
    }

    /** The movie without episodes, plus its numeric id (needed for the episodes request). */
    fun parseMovie(body: String): Pair<MovieDetail, Int> {
        val m = json.decodeFromString(WinMovie.serializer(), body)
        val detail = MovieDetail(
            postId = m.rawMovieId,
            slug = m.slug,
            title = m.title,
            originalTitle = m.originName?.takeIf { it.isNotBlank() },
            poster = m.poster.orEmpty(),
            genres = m.genres.orEmpty().map { it.name }.filter { it.isNotBlank() },
            status = statusText(m.status),
            latest = m.duration?.takeIf { it.isNotBlank() },
            description = m.description?.let { Jsoup.parse(it).text().trim() }.orEmpty(),
            tracks = emptyList(),
        )
        return detail to m.rawMovieId
    }

    /** One track per language, in first-seen order; episodes newest first like the rest of the app. */
    fun parseEpisodes(body: String): List<Track> {
        val eps = decodeEpisodes(body).sortedBy { it.order }
        val languages = eps.flatMap { e -> e.sources.map { it.language } }.filter { it.isNotBlank() }.distinct()
        return languages.mapIndexed { i, lang ->
            val episodes = eps.filter { e -> e.sources.any { it.language == lang } }
                .map { Episode(it.label.ifBlank { it.slug }, it.slug) }
                .reversed()
            Track(lang, i, episodes)
        }.filter { it.episodes.isNotEmpty() }
    }

    /** Servers of episode [ep]: one per language; a direct .m3u8 play URL plays natively, else the signed embed. */
    fun parseServers(body: String, ep: String): List<StreamServer> =
        decodeEpisodes(body).firstOrNull { it.slug == ep }?.sources.orEmpty().mapNotNull { s ->
            val play = s.playUrl?.takeIf { it.startsWith("https://") && it.substringBefore('?').endsWith(".m3u8") }
            val kind = when {
                play != null -> StreamKind.Hls(play, null)
                s.embedUrl?.startsWith("https://") == true -> StreamKind.Embed(s.embedUrl)
                else -> return@mapNotNull null
            }
            StreamServer(s.language.ifBlank { "Server" }, kind)
        }

    private fun decodeEpisodes(body: String): List<WinEpisode> =
        runCatching { json.decodeFromString(ListSerializer(WinEpisode.serializer()), body) }.getOrDefault(emptyList())

    private fun WinItem.toCard(): MovieCard {
        val episodes = when {
            status == "completed" && (episodeTotal ?: 0) > 1 -> "Full (${episodeCurrent ?: episodeTotal}/$episodeTotal)"
            status == "completed" -> "Full"
            else -> latestEpisode?.takeIf { it.isNotBlank() }
        }
        val langs = languages.orEmpty().filter { it.isNotBlank() }.joinToString(" + ").takeIf { it.isNotEmpty() }
        return MovieCard(
            slug = slug,
            title = title,
            originalTitle = originName?.takeIf { it.isNotBlank() },
            poster = poster ?: thumb.orEmpty(),
            badge = listOfNotNull(episodes, langs).joinToString(" ").takeIf { it.isNotEmpty() },
            status = null,
            source = MotchillWinSource.ID,
        )
    }

    private fun statusText(status: String?) = when (status) {
        "completed" -> "Hoàn tất"
        "ongoing" -> "Đang chiếu"
        "upcoming", "trailer" -> "Sắp chiếu"
        null, "" -> null
        else -> status
    }
}
