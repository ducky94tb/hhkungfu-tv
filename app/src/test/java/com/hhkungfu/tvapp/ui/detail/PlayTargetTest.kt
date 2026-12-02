package com.hhkungfu.tvapp.ui.detail

import com.hhkungfu.tvapp.data.Episode
import com.hhkungfu.tvapp.data.HistoryEntry
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayTargetTest {
    private val eps = listOf(Episode("Tập 3", "tap-3"), Episode("Tập 2", "tap-2"), Episode("Tập 1", "tap-1"))
    private fun detail(vararg tracks: Track) =
        MovieDetail(1, "s", "T", null, "", emptyList(), null, null, "", tracks.toList())
    private fun hist(ep: String, sv: Int) = HistoryEntry("s", "T", "", ep, "Tập ${ep.removePrefix("tap-")}", sv, 0)

    @Test fun noHistoryStartsAtOldestEpisode() =
        assertEquals(PlayTarget("▶  Xem từ Tập 1", 1, "tap-1"), playTargetFor(detail(Track("Vietsub", 1, eps)), null, 0))

    @Test fun noHistoryUsesSelectedTrack() =
        assertEquals(2, playTargetFor(detail(Track("Vietsub", 1, eps), Track("Thuyết Minh", 2, eps)), null, 1)!!.sv)

    @Test fun historyResumesSameTrackAndEpisode() =
        assertEquals(
            PlayTarget("▶  Xem tiếp Tập 2", 2, "tap-2"),
            playTargetFor(detail(Track("Vietsub", 1, eps), Track("Thuyết Minh", 2, eps)), hist("tap-2", 2), 0),
        )

    @Test fun historyOnMissingTrackFallsBackToFirstTrack() =
        assertEquals(PlayTarget("▶  Xem tiếp Tập 2", 1, "tap-2"), playTargetFor(detail(Track("Vietsub", 1, eps)), hist("tap-2", 2), 0))

    @Test fun historyEpisodeGoneStartsFromOldest() =
        assertEquals("tap-1", playTargetFor(detail(Track("Vietsub", 1, eps)), hist("tap-99", 1), 0)!!.ep)

    @Test fun noEpisodesMeansNothingToPlay() {
        assertNull(playTargetFor(detail(), null, 0))
        assertNull(playTargetFor(detail(Track("Vietsub", 1, emptyList())), null, 0))
    }

    @Test fun singleEpisodeFilmSaysWatchFilm() {
        val full = listOf(Episode("Full", "tap-full-sv-0"))
        assertEquals(PlayTarget("▶  Xem phim", 0, "tap-full-sv-0"), playTargetFor(detail(Track("Vietsub", 0, full)), null, 0))
        assertEquals(
            PlayTarget("▶  Xem tiếp", 0, "tap-full-sv-0"),
            playTargetFor(detail(Track("Vietsub", 0, full)), hist("tap-full-sv-0", 0), 0),
        )
    }

    @Test fun resumeLabelShowsTheMinute() {
        val h = hist("tap-2", 1).copy(positionMs = 754_000)
        assertEquals("▶  Xem tiếp Tập 2 · 12:34", playTargetFor(detail(Track("Vietsub", 1, eps)), h, 0)!!.label)
    }

    @Test fun shortPositionsAreNotShown() {
        val h = hist("tap-2", 1).copy(positionMs = 20_000)
        assertEquals("▶  Xem tiếp Tập 2", playTargetFor(detail(Track("Vietsub", 1, eps)), h, 0)!!.label)
    }
}
