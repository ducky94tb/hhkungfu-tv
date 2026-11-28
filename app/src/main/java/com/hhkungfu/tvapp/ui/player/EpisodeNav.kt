package com.hhkungfu.tvapp.ui.player

import com.hhkungfu.tvapp.data.Episode

/** Previous/next episode in a newest-first list (as the site lists them). */
object EpisodeNav {
    fun next(eps: List<Episode>, ep: String): Episode? {
        val i = eps.indexOfFirst { it.ep == ep }
        return if (i > 0) eps[i - 1] else null
    }

    fun prev(eps: List<Episode>, ep: String): Episode? {
        val i = eps.indexOfFirst { it.ep == ep }
        return if (i >= 0) eps.getOrNull(i + 1) else null
    }
}
