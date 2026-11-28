package com.hhkungfu.tvapp.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hhkungfu.tvapp.data.Episode
import com.hhkungfu.tvapp.data.HhkRepository
import com.hhkungfu.tvapp.data.HistoryEntry
import com.hhkungfu.tvapp.data.HistoryStore
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.PlayerPrefs
import com.hhkungfu.tvapp.data.PlayerType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val slug: String,
    private val postId: Int,
    sv: Int,
    ep: String,
    private val repo: HhkRepository,
    private val history: HistoryStore,
    private val prefs: PlayerPrefs,
) : ViewModel() {
    var detail by mutableStateOf<MovieDetail?>(null); private set
    var sv by mutableStateOf(sv); private set
    var ep by mutableStateOf(ep); private set
    var type by mutableStateOf(prefs.type); private set
    var embedUrl by mutableStateOf<String?>(null); private set
    var loading by mutableStateOf(true); private set
    var message by mutableStateOf<String?>(null); private set

    private var job: Job? = null

    init {
        viewModelScope.launch {
            detail = runCatching { repo.detail(slug) }.getOrNull()
            resolve()
        }
    }

    val episodes: List<Episode>
        get() = detail?.tracks?.firstOrNull { it.sv == sv }?.episodes.orEmpty()

    val currentLabel: String
        get() = episodes.firstOrNull { it.ep == ep }?.label ?: ep

    val trackName: String?
        get() = detail?.tracks?.firstOrNull { it.sv == sv }?.name

    fun next(): Episode? = EpisodeNav.next(episodes, ep)
    fun prev(): Episode? = EpisodeNav.prev(episodes, ep)

    fun goTo(episode: Episode) {
        if (episode.ep == ep) return
        ep = episode.ep
        resolve()
    }

    fun selectType(t: PlayerType) {
        if (t == type && embedUrl != null) return
        type = t
        prefs.type = t
        resolve()
    }

    fun retry() = resolve()

    private fun resolve() {
        job?.cancel()
        loading = true
        message = null
        embedUrl = null
        job = viewModelScope.launch {
            try {
                val url = repo.embedUrl(postId, ep, sv, type)
                if (url == null) {
                    message = "Server này chưa có tập, thử server khác"
                } else {
                    embedUrl = url
                    saveHistory()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Không tải được video. Kiểm tra kết nối mạng hoặc thử server khác."
            } finally {
                loading = false
            }
        }
    }

    private fun saveHistory() {
        val d = detail
        history.save(
            HistoryEntry(
                slug = slug,
                title = d?.title ?: slug,
                poster = d?.poster.orEmpty(),
                ep = ep,
                epLabel = currentLabel,
                sv = sv,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }
}
