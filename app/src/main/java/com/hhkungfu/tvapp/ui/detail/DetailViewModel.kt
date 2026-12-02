package com.hhkungfu.tvapp.ui.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hhkungfu.tvapp.data.Episode
import com.hhkungfu.tvapp.data.source.VideoSource
import com.hhkungfu.tvapp.data.HistoryEntry
import com.hhkungfu.tvapp.data.HistoryStore
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.resumePositionMs
import com.hhkungfu.tvapp.ui.player.formatTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Where the primary button sends the user. */
data class PlayTarget(val label: String, val sv: Int, val ep: String)

class DetailViewModel(
    private val source: VideoSource,
    private val slug: String,
    private val history: HistoryStore,
) : ViewModel() {
    var detail by mutableStateOf<MovieDetail?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    var lastWatched by mutableStateOf<HistoryEntry?>(null); private set
    var trackIndex by mutableIntStateOf(0)

    init { load() }

    fun load() {
        error = null
        viewModelScope.launch {
            try {
                val d = source.detail(slug)
                detail = d
                refreshHistory()
                lastWatched?.let { h -> d.tracks.indexOfFirst { it.sv == h.sv }.takeIf { it >= 0 }?.let { trackIndex = it } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Không tải được thông tin phim. Kiểm tra kết nối mạng."
            }
        }
    }

    fun refreshHistory() { lastWatched = history.get(source.id, slug) }

    fun episodes(): List<Episode> = detail?.tracks?.getOrNull(trackIndex)?.episodes.orEmpty()

    fun playTarget(): PlayTarget? = detail?.let { playTargetFor(it, lastWatched, trackIndex) }
}

/**
 * Resume the last watched episode (on its track if that still exists, else the first track);
 * otherwise start from the oldest episode of the selected track. Null when there is nothing to play.
 */
fun playTargetFor(d: MovieDetail, lastWatched: HistoryEntry?, trackIndex: Int): PlayTarget? {
    if (lastWatched != null) {
        val track = d.tracks.firstOrNull { it.sv == lastWatched.sv } ?: d.tracks.firstOrNull()
        if (track != null && track.episodes.any { it.ep == lastWatched.ep }) {
            val label = if (track.episodes.size == 1) "▶  Xem tiếp" else "▶  Xem tiếp ${lastWatched.epLabel}"
            val at = resumePositionMs(lastWatched.positionMs).takeIf { it > 0 }?.let { " · ${formatTime(it)}" }.orEmpty()
            return PlayTarget(label + at, track.sv, lastWatched.ep)
        }
    }
    val track = d.tracks.getOrNull(trackIndex) ?: d.tracks.firstOrNull() ?: return null
    val first = track.episodes.lastOrNull() ?: return null // list is newest-first
    // A film with a single episode ("Full") has nothing to choose between.
    val label = if (track.episodes.size == 1) "▶  Xem phim" else "▶  Xem từ ${first.label}"
    return PlayTarget(label, track.sv, first.ep)
}
