package com.hhkungfu.tvapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.Page
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Incrementally loads 1-based pages of shows into observable Compose state. */
class Pager(
    private val scope: CoroutineScope,
    private val fetch: suspend (page: Int) -> Page<MovieCard>,
) {
    val items = mutableStateListOf<MovieCard>()
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var hasNext by mutableStateOf(true); private set
    /** True once at least one request finished (successfully or not). */
    var loaded by mutableStateOf(false); private set

    private var page = 0

    fun loadMore() {
        if (loading || !hasNext) return
        loading = true
        error = null
        scope.launch {
            try {
                val result = fetch(page + 1)
                page++
                val fresh = result.items.filter { new -> items.none { it.slug == new.slug } }
                items.addAll(fresh)
                hasNext = result.hasNextPage && fresh.isNotEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Không tải được dữ liệu. Kiểm tra kết nối mạng."
            } finally {
                loading = false
                loaded = true
            }
        }
    }
}
