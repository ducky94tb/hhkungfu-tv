package com.hhkungfu.tvapp.ui.player

import com.hhkungfu.tvapp.data.Episode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodeNavTest {
    private val e3 = Episode("Tập 3", "tap-3")
    private val e2 = Episode("Tập 2", "tap-2")
    private val e1 = Episode("Tập 1", "tap-1")
    private val eps = listOf(e3, e2, e1) // newest first, as on the site

    @Test fun nextIsNewer() = assertEquals(e3, EpisodeNav.next(eps, "tap-2"))
    @Test fun prevIsOlder() = assertEquals(e1, EpisodeNav.prev(eps, "tap-2"))
    @Test fun noNextAfterNewest() = assertNull(EpisodeNav.next(eps, "tap-3"))
    @Test fun noPrevBeforeOldest() = assertNull(EpisodeNav.prev(eps, "tap-1"))
    @Test fun unknownEpisode() {
        assertNull(EpisodeNav.next(eps, "tap-9"))
        assertNull(EpisodeNav.prev(eps, "tap-9"))
    }
}
