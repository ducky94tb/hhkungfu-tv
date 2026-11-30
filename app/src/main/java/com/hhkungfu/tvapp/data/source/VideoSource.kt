package com.hhkungfu.tvapp.data.source

import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.Page

/** A row on Home: [id] is passed back to [VideoSource.list]. */
data class SourceSection(val id: String, val title: String)

sealed interface StreamKind {
    /** Direct HLS stream, played by the native player. */
    data class Hls(val url: String, val subtitleUrl: String?) : StreamKind
    /** Third-party embed page, played in the WebView embed player. */
    data class Embed(val url: String) : StreamKind
}

data class StreamServer(val label: String, val kind: StreamKind)

/** One website the app can browse and play from. */
interface VideoSource {
    val id: String
    val name: String
    val sections: List<SourceSection>
    suspend fun list(sectionId: String, page: Int): Page<MovieCard>
    suspend fun search(query: String, page: Int): Page<MovieCard>
    suspend fun detail(slug: String): MovieDetail
    /** Playable servers for one episode; empty for sources that resolve playback themselves. */
    suspend fun servers(slug: String, ep: String): List<StreamServer>
}
