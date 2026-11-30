package com.hhkungfu.tvapp.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hhkungfu.tvapp.data.HistoryStore
import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.UiPrefs
import com.hhkungfu.tvapp.data.source.SourceSection
import com.hhkungfu.tvapp.data.source.Sources
import com.hhkungfu.tvapp.data.source.VideoSource
import com.hhkungfu.tvapp.ui.Pager

class HomeViewModel(private val history: HistoryStore, private val prefs: UiPrefs) : ViewModel() {
    val sources: List<VideoSource> = Sources.all

    var source by mutableStateOf(Sources.byId(prefs.sourceId)); private set

    // Rows are created the first time a source tab is shown and kept, so switching back is instant.
    private val rowsBySource = mutableMapOf<String, List<Pair<SourceSection, Pager>>>()

    val rows: List<Pair<SourceSection, Pager>>
        get() = rowsBySource.getOrPut(source.id) {
            val s = source
            s.sections.map { section -> section to Pager(viewModelScope) { page -> s.list(section.id, page) }.also { it.loadMore() } }
        }

    /** "Đang xem" row across all sources: badge = last episode watched. */
    var continueWatching by mutableStateOf<List<MovieCard>>(emptyList()); private set

    /** Key ("row/source/slug") of the card that last had focus, to restore focus when coming back. */
    var lastFocusKey: String? = null

    // Load history before the first frame: inserting the row later, above an already visible row,
    // makes the list keep the visible row anchored and the history row ends up scrolled off screen.
    init { refreshHistory() }

    fun selectSource(s: VideoSource) {
        if (s.id == source.id) return
        source = s
        prefs.sourceId = s.id
    }

    fun refreshHistory() {
        continueWatching = history.all().map {
            MovieCard(it.slug, it.title, null, it.poster, badge = it.epLabel, status = null, source = it.source)
        }
    }
}
