package com.hhkungfu.tvapp.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hhkungfu.tvapp.data.HhkRepository
import com.hhkungfu.tvapp.data.HistoryStore
import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.Section
import com.hhkungfu.tvapp.ui.Pager

class HomeViewModel(repo: HhkRepository, private val history: HistoryStore) : ViewModel() {
    val rows: List<Pair<Section, Pager>> = Section.entries.map { section ->
        section to Pager(viewModelScope) { page -> repo.list(section, page) }.also { it.loadMore() }
    }

    /** "Đang xem" row: last watched shows, badge = last episode watched. */
    var continueWatching by mutableStateOf<List<MovieCard>>(emptyList()); private set

    /** Key ("row/slug") of the card that last had focus, to restore focus when coming back. */
    var lastFocusKey: String? = null

    // Load history before the first frame: inserting the row later, above an already visible row,
    // makes the list keep the visible row anchored and the history row ends up scrolled off screen.
    init { refreshHistory() }

    fun refreshHistory() {
        continueWatching = history.all().map {
            MovieCard(it.slug, it.title, null, it.poster, badge = it.epLabel, status = null)
        }
    }
}
