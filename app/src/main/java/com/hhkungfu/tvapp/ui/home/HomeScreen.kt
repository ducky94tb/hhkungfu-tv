package com.hhkungfu.tvapp.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.hhkungfu.tvapp.AppGraph
import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.ui.Pager
import com.hhkungfu.tvapp.ui.components.ErrorBox
import com.hhkungfu.tvapp.ui.components.MovieCardView
import com.hhkungfu.tvapp.ui.components.requestFocusWhenReady
import com.hhkungfu.tvapp.ui.theme.Accent
import com.hhkungfu.tvapp.ui.theme.Background
import com.hhkungfu.tvapp.ui.theme.TextDim

private val SidePadding = 48.dp

@Composable
fun HomeScreen(
    onOpenMovie: (MovieCard) -> Unit,
    onOpenSearch: (sourceId: String) -> Unit,
    versionName: String,
    onCheckUpdate: () -> Unit,
) {
    val vm: HomeViewModel = viewModel { HomeViewModel(AppGraph.history, AppGraph.uiPrefs) }
    LaunchedEffect(Unit) { vm.refreshHistory() }
    val listState = rememberLazyListState()

    Column(Modifier.fillMaxSize().background(Background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SidePadding, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Phim", color = Accent, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(" TV", color = TextDim, fontSize = 28.sp, modifier = Modifier.padding(end = 32.dp))
            // Source tabs: the selected one is filled with the accent colour.
            vm.sources.forEach { s ->
                val selected = s.id == vm.source.id
                Button(
                    onClick = { vm.selectSource(s) },
                    modifier = Modifier.padding(end = 12.dp),
                    colors = if (selected) ButtonDefaults.colors(containerColor = Accent, contentColor = Color.White)
                    else ButtonDefaults.colors(),
                ) { Text(s.name) }
            }
            Spacer(Modifier.weight(1f))
            Text("v$versionName", color = TextDim, fontSize = 14.sp, modifier = Modifier.padding(end = 16.dp))
            Button(onClick = onCheckUpdate, modifier = Modifier.padding(end = 12.dp)) { Text("⟳  Cập nhật") }
            Button(onClick = { onOpenSearch(vm.source.id) }) { Text("🔍  Tìm kiếm") }
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            if (vm.continueWatching.isNotEmpty()) {
                item(key = "history") {
                    CardRow(
                        rowKey = "history",
                        title = "Đang xem",
                        items = vm.continueWatching,
                        vm = vm,
                        onOpenMovie = onOpenMovie,
                    )
                }
            }
            vm.rows.forEach { (section, pager) ->
                val rowKey = "${vm.source.id}:${section.id}"
                item(key = rowKey) {
                    PagedRow(rowKey = rowKey, title = section.title, pager = pager, vm = vm, onOpenMovie = onOpenMovie)
                }
            }
        }
    }
}

@Composable
private fun PagedRow(rowKey: String, title: String, pager: Pager, vm: HomeViewModel, onOpenMovie: (MovieCard) -> Unit) {
    if (pager.loaded && pager.items.isEmpty() && pager.error == null) return // empty rows are hidden
    if (pager.items.isEmpty()) {
        Column(Modifier.padding(horizontal = SidePadding)) {
            RowTitle(title)
            val err = pager.error
            if (err != null) ErrorBox(err, onRetry = pager::loadMore)
            else Text("Đang tải…", color = TextDim, modifier = Modifier.height(240.dp).padding(top = 12.dp))
        }
        return
    }
    CardRow(rowKey, title, pager.items, vm, onOpenMovie, onNearEnd = pager::loadMore)
}

@Composable
private fun CardRow(
    rowKey: String,
    title: String,
    items: List<MovieCard>,
    vm: HomeViewModel,
    onOpenMovie: (MovieCard) -> Unit,
    onNearEnd: () -> Unit = {},
) {
    Column {
        Box(Modifier.padding(horizontal = SidePadding)) { RowTitle(title) }
        LazyRow(
            contentPadding = PaddingValues(horizontal = SidePadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            itemsIndexedWithKey(items) { index, movie ->
                val key = "$rowKey/${movie.source}/${movie.slug}"
                val requester = remember { FocusRequester() }
                var hasFocus by remember { mutableStateOf(false) }
                val restore = vm.lastFocusKey == key || (vm.lastFocusKey == null && index == 0 && isFirstRow(vm, rowKey))
                MovieCardView(
                    movie = movie,
                    onClick = { onOpenMovie(movie) },
                    modifier = Modifier.focusRequester(requester),
                    onFocused = {
                        hasFocus = true
                        vm.lastFocusKey = key
                        if (index >= items.size - 4) onNearEnd()
                    },
                )
                if (restore) LaunchedEffect(Unit) { requester.requestFocusWhenReady({ hasFocus }) }
            }
        }
    }
}

private fun isFirstRow(vm: HomeViewModel, rowKey: String): Boolean =
    if (vm.continueWatching.isNotEmpty()) rowKey == "history" else rowKey == "${vm.source.id}:${vm.rows.first().first.id}"

@Composable
private fun RowTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White)
}

private inline fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexedWithKey(
    items: List<MovieCard>,
    crossinline content: @Composable androidx.compose.foundation.lazy.LazyItemScope.(Int, MovieCard) -> Unit,
) = items(count = items.size, key = { "${items[it].source}/${items[it].slug}" }) { i -> content(i, items[i]) }

