package com.hhkungfu.tvapp.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Pure HTML → model conversion for hhkungfu.ee (WordPress + HaLim theme). No network here. */
object HhkParser {

    fun parseList(html: String): Page<MovieCard> {
        val doc = Jsoup.parse(html, Urls.BASE + "/")
        val items = doc.select("article.thumb a.halim-thumb").mapNotNull { a ->
            val slug = slugOf(a.absUrl("href")) ?: return@mapNotNull null
            val title = a.selectFirst("h2.entry-title")?.text()?.takeIf { it.isNotBlank() }
                ?: a.attr("title").trim()
            MovieCard(
                slug = slug,
                title = title,
                originalTitle = a.selectFirst("p.original_title").textOrNull(),
                poster = a.selectFirst("img")?.let { imgUrl(it) }.orEmpty(),
                badge = a.selectFirst("span.episode").textOrNull(),
                status = a.selectFirst("span.status").textOrNull(),
            )
        }.distinctBy { it.slug }
        return Page(items, hasNextPage = items.isNotEmpty() && hasNext(doc))
    }

    fun parseDetail(html: String, slug: String): MovieDetail {
        val doc = Jsoup.parse(html, Urls.BASE + "/")
        val detail = doc.selectFirst(".movie-detail")
        val tracks = doc.select("#halim-list-server .halim-server").mapNotNull { server ->
            val links = server.select("a[data-ep]")
            if (links.isEmpty()) return@mapNotNull null
            val sv = links.first()!!.attr("data-sv").toIntOrNull() ?: return@mapNotNull null
            val name = server.selectFirst(".halim-server-name")?.text().orEmpty()
                .trim().trimStart('#').trimEnd(':').trim()
                .ifEmpty { "Server $sv" }
            val episodes = links.map { a ->
                val ep = a.attr("data-ep")
                Episode(label = a.attr("title").trim().ifEmpty { a.text().trim() }.ifEmpty { ep }, ep = ep)
            }.distinctBy { it.ep }
            Track(name, sv, episodes)
        }.distinctBy { it.sv }

        return MovieDetail(
            postId = postIdOf(doc),
            slug = slug,
            title = detail?.selectFirst("h1.entry-title").textOrNull()
                ?: doc.selectFirst("h1").textOrNull().orEmpty(),
            originalTitle = detail?.selectFirst(".org_title").textOrNull(),
            poster = doc.selectFirst(".movie-poster img")?.let { imgUrl(it) }.orEmpty(),
            genres = detail?.select(".list_cate a")?.map { it.text().trim() }.orEmpty(),
            status = detail?.select(".hh3d-info")
                ?.firstOrNull { it.text().contains("Tình trạng") }
                ?.children()?.getOrNull(1).textOrNull(),
            latest = detail?.selectFirst(".hh3d-new-ep .new-ep").textOrNull(),
            description = doc.selectFirst(".video-item.halim-entry-box article")?.text()?.trim().orEmpty(),
            tracks = tracks,
        )
    }

    /** The player endpoint answers with an `<iframe src=…>`; returns that src, or null if there is none. */
    fun parsePlayerIframe(html: String): String? =
        Jsoup.parse(html, Urls.BASE + "/").selectFirst("iframe[src]")
            ?.absUrl("src")?.takeIf { it.startsWith("http") }

    private fun hasNext(doc: Document): Boolean =
        doc.selectFirst("a.next.page-numbers, a.next, link[rel=next]") != null

    private fun postIdOf(doc: Document): Int =
        doc.body().classNames().firstNotNullOfOrNull { c -> c.removePrefix("postid-").takeIf { c.startsWith("postid-") }?.toIntOrNull() }
            ?: doc.selectFirst("[data-post_id]")?.attr("data-post_id")?.toIntOrNull()
            ?: doc.selectFirst("a[data-post-id]")?.attr("data-post-id")?.toIntOrNull()
            ?: doc.selectFirst("main[data-id]")?.attr("data-id")?.toIntOrNull()
            ?: 0

    private fun imgUrl(img: Element): String =
        listOf("data-src", "data-lazy-src", "src").map { img.absUrl(it) }.firstOrNull { it.startsWith("http") }.orEmpty()

    /** "https://hhkungfu.ee/tien-nghich" → "tien-nghich"; anything not a single path segment on the site → null. */
    internal fun slugOf(url: String): String? {
        if (!url.startsWith(Urls.BASE + "/")) return null
        val path = url.removePrefix(Urls.BASE + "/").substringBefore('?').substringBefore('#').trim('/')
        return path.takeIf { it.isNotEmpty() && !it.contains('/') }
    }

    private fun Element?.textOrNull(): String? = this?.text()?.trim()?.takeIf { it.isNotEmpty() }
}
