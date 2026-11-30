package com.hhkungfu.tvapp.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class HhkRepository(private val client: OkHttpClient) {

    suspend fun list(section: Section, page: Int): Page<MovieCard> =
        HhkParser.parseList(get(Urls.list(section, page)))

    suspend fun search(q: String, page: Int): Page<MovieCard> =
        HhkParser.parseList(get(Urls.search(q, page)))

    suspend fun detail(slug: String): MovieDetail =
        HhkParser.parseDetail(get(Urls.movie(slug)), slug)

    /** The embed player URL for one episode on one server, or null if the site has nothing there. */
    suspend fun embedUrl(postId: Int, ep: String, sv: Int, type: PlayerType): String? =
        HhkParser.parsePlayerIframe(get(Urls.player(postId, ep, sv, type)))

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).execute().use { res ->
            // A page number past the end answers 404 on WordPress; treat that as an empty page.
            if (res.code == 404) return@use ""
            if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
            res.body?.string().orEmpty()
        }
    }

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"

        /** Desktop UA + the given site Referer on every request (each source scrapes with its own). */
        fun createClient(referer: String = Urls.BASE + "/"): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .header("Referer", referer)
                        .header("Accept-Language", "vi-VN,vi;q=0.9")
                        .build()
                )
            }
            .build()
    }
}
