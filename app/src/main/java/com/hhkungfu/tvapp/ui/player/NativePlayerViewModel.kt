package com.hhkungfu.tvapp.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hhkungfu.tvapp.data.Episode
import com.hhkungfu.tvapp.data.HistoryEntry
import com.hhkungfu.tvapp.data.HistoryStore
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.PlayerPrefs
import com.hhkungfu.tvapp.data.positionToSave
import com.hhkungfu.tvapp.data.resumePositionMs
import com.hhkungfu.tvapp.data.source.StreamServer
import com.hhkungfu.tvapp.data.source.VideoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** State of the native player for sources that expose servers (Motchill). */
class NativePlayerViewModel(
    private val source: VideoSource,
    private val slug: String,
    sv: Int,
    ep: String,
    private val history: HistoryStore,
    private val prefs: PlayerPrefs,
) : ViewModel() {
    var detail by mutableStateOf<MovieDetail?>(null); private set
    var sv by mutableIntStateOf(sv); private set
    var ep by mutableStateOf(ep); private set
    var servers by mutableStateOf<List<StreamServer>>(emptyList()); private set
    var serverIndex by mutableIntStateOf(0); private set
    var loading by mutableStateOf(true); private set
    var message by mutableStateOf<String?>(null); private set

    /** Where the player should start the current episode (resume), consumed once by the screen. */
    var startPositionMs by mutableLongStateOf(0L); private set

    /** Bumps when the stream must be (re)loaded: new episode, new server, retry. */
    var loadToken by mutableIntStateOf(0); private set

    private var job: Job? = null

    init {
        viewModelScope.launch {
            detail = runCatching { source.detail(slug) }.getOrNull()
            resolve(resume = true)
        }
    }

    val server: StreamServer? get() = servers.getOrNull(serverIndex)
    val episodes: List<Episode> get() = detail?.tracks?.firstOrNull { it.sv == sv }?.episodes.orEmpty()
    val currentLabel: String get() = episodes.firstOrNull { it.ep == ep }?.label ?: ep
    val title: String get() = detail?.title ?: slug

    fun next(): Episode? = EpisodeNav.next(episodes, ep)
    fun prev(): Episode? = EpisodeNav.prev(episodes, ep)

    fun goTo(episode: Episode) {
        if (episode.ep == ep) return
        ep = episode.ep
        resolve(resume = false)
    }

    fun selectServer(index: Int) {
        if (index !in servers.indices) return
        serverIndex = index
        message = null
        prefs.setServerLabel(source.id, servers[index].label)
        loadToken++
    }

    fun retry() = resolve(resume = false)

    /** The stream failed to play: keep the controls open and point at the other servers. */
    fun onPlaybackError() {
        val others = servers.indices.filter { it != serverIndex }.joinToString { servers[it].label }
        message = "${server?.label ?: "Server"} không phát được." + if (others.isNotEmpty()) " Thử $others." else ""
    }

    fun savePosition(positionMs: Long, durationMs: Long) {
        history.save(
            HistoryEntry(
                slug = slug,
                title = title,
                poster = detail?.poster.orEmpty(),
                ep = ep,
                epLabel = currentLabel,
                sv = sv,
                updatedAt = System.currentTimeMillis(),
                source = source.id,
                positionMs = positionToSave(positionMs, durationMs),
            )
        )
    }

    private fun resolve(resume: Boolean) {
        job?.cancel()
        loading = true
        message = null
        job = viewModelScope.launch {
            try {
                val list = source.servers(slug, ep)
                servers = list
                val preferred = prefs.serverLabel(source.id)
                serverIndex = list.indexOfFirst { it.label == preferred }.takeIf { it >= 0 } ?: 0
                val saved = history.get(source.id, slug)?.takeIf { it.ep == ep }?.positionMs ?: 0
                startPositionMs = if (resume) resumePositionMs(saved) else 0
                if (list.isEmpty()) message = "Tập này chưa có server phát." else savePosition(startPositionMs, 0)
                loadToken++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Không tải được tập phim. Kiểm tra kết nối mạng."
            } finally {
                loading = false
            }
        }
    }
}
