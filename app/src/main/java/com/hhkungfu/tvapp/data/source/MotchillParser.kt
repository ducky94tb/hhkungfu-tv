package com.hhkungfu.tvapp.data.source

import com.hhkungfu.tvapp.data.Episode
import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.Page
import com.hhkungfu.tvapp.data.Track
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URLEncoder

object MotchillUrls {
    const val BASE = "https://motchillko.com"

    fun list(sectionId: String, page: Int): String =
        if (page <= 1) "$BASE/$sectionId/" else "$BASE/$sectionId/page/$page/"

    fun search(q: String, page: Int): String {
        val enc = URLEncoder.encode(q.trim(), "UTF-8")
        return if (page <= 1) "$BASE/?s=$enc" else "$BASE/page/$page/?s=$enc"
    }

    fun movie(slug: String) = "$BASE/phim/$slug/"
    fun watch(slug: String, ep: String) = "$BASE/xem-phim/$slug/$ep/"
}

/** Pure HTML → model conversion for motchillko.com (WordPress, ophim-theme-motchill). */
object MotchillParser {
    private val UNSUPPORTED_HLS_SOURCES = setOf("vs")
    private val epPattern = Regex("""/xem-phim/[^/]+/([^/]+)/?$""")
    private val svPattern = Regex("""-sv-(\d+)$""")

    fun parseList(html: String): Page<MovieCard> {
        val doc = Jsoup.parse(html, MotchillUrls.BASE + "/")
        val root = doc.selectFirst("#page-info") ?: doc
        val items = root.select(".list-films li.item").mapNotNull { li ->
            val a = li.selectFirst("a[href*=/phim/]") ?: return@mapNotNull null
            val slug = slugOf(a.absUrl("href")) ?: return@mapNotNull null
            MovieCard(
                slug = slug,
                title = a.attr("title").trim().ifEmpty { li.selectFirst(".name a")?.text()?.trim().orEmpty() },
                originalTitle = null,
                poster = li.selectFirst("img")?.let { img(it) }.orEmpty(),
                badge = li.selectFirst("span.label")?.text()?.trim()?.takeIf { it.isNotEmpty() },
                status = null,
                source = MotchillSource.ID,
            )
        }.distinctBy { it.slug }
        return Page(items, hasNextPage = items.isNotEmpty() && hasNext(doc))
    }

    /** The movie page has the info but not the episode list; also returns the first watch segment. */
    fun parseMovie(html: String, slug: String): Pair<MovieDetail, String?> {
        val doc = Jsoup.parse(html, MotchillUrls.BASE + "/")
        val info = doc.select(".dinfo dt").associate { dt ->
            dt.text().trim().trimEnd(':') to (dt.nextElementSibling() ?: dt)
        }
        val firstEp = doc.selectFirst("a.btn-stream-link[href]")?.absUrl("href")?.let { epOf(it) }
        val detail = MovieDetail(
            postId = 0,
            slug = slug,
            title = doc.selectFirst("h1 .title")?.text()?.trim() ?: doc.selectFirst("h1")?.text()?.trim().orEmpty(),
            originalTitle = doc.selectFirst("h2 .real-name")?.text()?.trim()?.takeIf { it.isNotEmpty() },
            poster = doc.selectFirst(".poster img")?.let { img(it) }.orEmpty(),
            genres = info["Thể loại"]?.select("a")?.map { it.text().trim() }.orEmpty(),
            status = info["Trạng thái"]?.text()?.trim()?.takeIf { it.isNotEmpty() },
            latest = info["Thời lượng"]?.text()?.trim()?.takeIf { it.isNotEmpty() },
            description = doc.selectFirst("#info-film .tab")?.text()?.trim().orEmpty(),
            tracks = emptyList(),
        )
        return detail to firstEp
    }

    /**
     * Episode groups on a watch page: ".server-episode-block" label followed by its ".list-episode".
     * The site lists oldest first; episodes are returned newest first like the rest of the app expects.
     */
    fun parseEpisodes(html: String): List<Track> {
        val doc = Jsoup.parse(html, MotchillUrls.BASE + "/")
        return doc.select(".server-episode-block").mapNotNull { block ->
            val list = generateSequence(block.nextElementSibling()) { it.nextElementSibling() }
                .firstNotNullOfOrNull { el -> if (el.hasClass("list-episode")) el else el.selectFirst(".list-episode") }
                ?: return@mapNotNull null
            val episodes = list.select("a[href]").mapNotNull { a ->
                val ep = epOf(a.absUrl("href")) ?: return@mapNotNull null
                val text = a.text().trim()
                Episode(label = if (text.firstOrNull()?.isDigit() == true) "Tập $text" else text.ifEmpty { ep }, ep = ep)
            }.distinctBy { it.ep }.reversed()
            if (episodes.isEmpty()) return@mapNotNull null
            val sv = svPattern.find(episodes.first().ep)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            Track(block.text().trim().trimEnd(':').trim().ifEmpty { "Server ${sv + 1}" }, sv, episodes)
        }.distinctBy { it.sv }
    }

    /**
     * Server buttons of a watch page. HLS servers from the "vs" host are skipped: their segments are
     * MPEG-TS hidden behind a PNG image header, which the native player can't decode (it hung the
     * decoder); the same video is offered by that host's embed server.
     */
    fun parseServers(html: String): List<StreamServer> =
        Jsoup.parse(html, MotchillUrls.BASE + "/").select("a.streaming-server[data-link]").mapNotNull { a ->
            if (a.attr("data-type") == "m3u8" && a.attr("data-source") in UNSUPPORTED_HLS_SOURCES) return@mapNotNull null
            val link = a.attr("data-link").trim().takeIf { it.startsWith("https://") || it.startsWith("http://") }
                ?: return@mapNotNull null
            val kind = when (a.attr("data-type")) {
                "m3u8" -> StreamKind.Hls(link, a.attr("data-subtitle").trim().takeIf { it.startsWith("http") })
                "embed" -> StreamKind.Embed(link)
                else -> return@mapNotNull null
            }
            StreamServer(a.text().trim().ifEmpty { "Server" }, kind)
        }.distinctBy { it.kind }

    private fun hasNext(doc: Document): Boolean {
        if (doc.selectFirst("link[rel=next], a.next.page-numbers") != null) return true
        val current = doc.selectFirst(".page-numbers.current")?.text()?.trim()?.toIntOrNull() ?: return false
        return doc.select("a.page-numbers[href]").any { (it.text().trim().toIntOrNull() ?: 0) > current }
    }

    private fun img(el: Element): String =
        listOf("data-original", "data-src", "src").map { el.absUrl(it) }.firstOrNull { it.startsWith("http") }.orEmpty()

    internal fun slugOf(url: String): String? =
        Regex("""^${Regex.escape(MotchillUrls.BASE)}/phim/([^/?#]+)/?""").find(url)?.groupValues?.get(1)

    private fun epOf(url: String): String? = epPattern.find(url.substringBefore('?'))?.groupValues?.get(1)
}
