package com.hhkungfu.tvapp.data

/** A show as it appears in a list/grid on the site. [slug] is the path segment, e.g. "tien-nghich". */
data class MovieCard(
    val slug: String,
    val title: String,
    val originalTitle: String?,
    val poster: String,
    val badge: String?,
    val status: String?,
    /** Id of the [com.hhkungfu.tvapp.data.source.VideoSource] the show comes from. */
    val source: String = "hhk",
)

/** One episode button: [label] is what the site shows ("Tập 168"), [ep] is the id used by the player ("tap-168"). */
data class Episode(val label: String, val ep: String)

/** An audio/subtitle track ("Vietsub", "Thuyết Minh"); [sv] is the site's server number. Episodes are newest first. */
data class Track(val name: String, val sv: Int, val episodes: List<Episode>)

data class MovieDetail(
    val postId: Int,
    val slug: String,
    val title: String,
    val originalTitle: String?,
    val poster: String,
    val genres: List<String>,
    val status: String?,
    val latest: String?,
    val description: String,
    val tracks: List<Track>,
)

data class Page<T>(val items: List<T>, val hasNextPage: Boolean)
