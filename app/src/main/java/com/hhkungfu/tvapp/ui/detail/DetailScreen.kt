package com.hhkungfu.tvapp.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.FilterChip
import androidx.tv.material3.FilterChipDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.hhkungfu.tvapp.AppGraph
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.source.Sources
import com.hhkungfu.tvapp.ui.components.ErrorBox
import com.hhkungfu.tvapp.ui.components.requestFocusWhenReady
import com.hhkungfu.tvapp.ui.theme.Accent
import com.hhkungfu.tvapp.ui.theme.Background
import com.hhkungfu.tvapp.ui.theme.SurfaceColor
import com.hhkungfu.tvapp.ui.theme.TextDim

private const val EpisodeColumns = 8

@Composable
fun DetailScreen(sourceId: String, slug: String, onPlay: (slug: String, postId: Int, sv: Int, ep: String) -> Unit) {
    val vm: DetailViewModel = viewModel(key = "detail/$sourceId/$slug") {
        DetailViewModel(Sources.byId(sourceId), slug, AppGraph.history)
    }
    LaunchedEffect(Unit) { vm.refreshHistory() }

    Box(Modifier.fillMaxSize().background(Background)) {
        val d = vm.detail
        val err = vm.error
        when {
            d != null -> DetailContent(d, vm, onPlay)
            err != null -> ErrorBox(err, onRetry = vm::load, modifier = Modifier.align(Alignment.Center))
            else -> Text("Đang tải…", color = TextDim, modifier = Modifier.align(Alignment.Center))
        }
    }
}

@OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
@Composable
private fun DetailContent(d: MovieDetail, vm: DetailViewModel, onPlay: (String, Int, Int, String) -> Unit) {
    val primaryFocus = remember { FocusRequester() }
    var primaryFocused by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val target = vm.playTarget()
    val episodes = vm.episodes()
    val track = d.tracks.getOrNull(vm.trackIndex)
    val watchedEp = vm.lastWatched?.takeIf { it.sv == track?.sv }?.ep

    LazyVerticalGrid(
        columns = GridCells.Fixed(EpisodeColumns),
        state = gridState,
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                AsyncImage(
                    model = d.poster,
                    contentDescription = d.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 200.dp, height = 300.dp).clip(RoundedCornerShape(10.dp)),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(d.title, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    d.originalTitle?.let { Text(it, color = TextDim, fontSize = 18.sp) }
                    val meta = listOfNotNull(
                        d.genres.takeIf { it.isNotEmpty() }?.joinToString(", "),
                        d.status,
                        d.latest,
                    ).joinToString("   •   ")
                    if (meta.isNotEmpty()) Text(meta, color = TextDim, fontSize = 15.sp)
                    if (d.description.isNotEmpty()) {
                        Text(
                            d.description,
                            color = Color(0xFFDDDDDD),
                            fontSize = 15.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Row(
                        Modifier.padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (target != null) {
                            Button(
                                onClick = { onPlay(d.slug, d.postId, target.sv, target.ep) },
                                modifier = Modifier
                                    .focusRequester(primaryFocus)
                                    .onFocusChanged { primaryFocused = it.isFocused },
                            ) { Text(target.label) }
                        }
                        if (d.tracks.size > 1) {
                            d.tracks.forEachIndexed { i, t ->
                                FilterChip(
                                    selected = i == vm.trackIndex,
                                    onClick = { vm.trackIndex = i },
                                    colors = FilterChipDefaults.colors(
                                        containerColor = SurfaceColor,
                                        contentColor = TextDim,
                                        selectedContainerColor = Accent,
                                        selectedContentColor = Color.White,
                                        focusedContainerColor = Color.White,
                                        focusedContentColor = Color.Black,
                                        focusedSelectedContainerColor = Color.White,
                                        focusedSelectedContentColor = Accent,
                                    ),
                                    border = FilterChipDefaults.border(
                                        border = Border(BorderStroke(1.dp, TextDim.copy(alpha = 0.5f)), shape = RoundedCornerShape(50)),
                                        selectedBorder = Border(BorderStroke(1.dp, Accent), shape = RoundedCornerShape(50)),
                                    ),
                                ) { Text(t.name) }
                            }
                        }
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "eps-title") {
            Text(
                if (episodes.isEmpty()) "Chưa có tập phim" else "Danh sách tập" + (track?.let { " • ${it.name}" } ?: ""),
                style = MaterialTheme.typography.titleLarge,
                color = if (episodes.isEmpty()) TextDim else Color.White,
                modifier = Modifier.padding(top = 24.dp, bottom = 4.dp),
            )
        }
        items(count = episodes.size, key = { "${track?.sv}/${episodes[it].ep}" }) { i ->
            val ep = episodes[i]
            val watched = ep.ep == watchedEp
            Surface(
                onClick = { onPlay(d.slug, d.postId, track!!.sv, ep.ep) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(6.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = if (watched) Accent.copy(alpha = 0.35f) else SurfaceColor,
                    focusedContainerColor = Accent,
                    contentColor = Color.White,
                    focusedContentColor = Color.White,
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                border = ClickableSurfaceDefaults.border(
                    focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = RoundedCornerShape(6.dp)),
                ),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(ep.label.removePrefix("Tập ").ifEmpty { ep.label }, fontSize = 16.sp, maxLines = 1)
                }
            }
        }
    }
    LaunchedEffect(target != null) {
        if (target != null) {
            primaryFocus.requestFocusWhenReady({ primaryFocused })
            gridState.scrollToItem(0) // bringing the button into view may scroll the title off screen
        }
    }
}
