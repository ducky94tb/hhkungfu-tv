package com.hhkungfu.tvapp.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Text
import com.hhkungfu.tvapp.AppGraph
import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.source.Sources
import com.hhkungfu.tvapp.data.source.VideoSource
import com.hhkungfu.tvapp.ui.Pager
import com.hhkungfu.tvapp.ui.components.ErrorBox
import com.hhkungfu.tvapp.ui.components.MovieCardView
import com.hhkungfu.tvapp.ui.components.requestFocusWhenReady
import com.hhkungfu.tvapp.ui.theme.Accent
import com.hhkungfu.tvapp.ui.theme.Background
import com.hhkungfu.tvapp.ui.theme.SurfaceColor
import com.hhkungfu.tvapp.ui.theme.TextDim

class SearchViewModel(private val source: VideoSource) : ViewModel() {
    var query by mutableStateOf(""); private set
    var pager by mutableStateOf<Pager?>(null); private set

    /** Slug of the result that last had focus, to put focus back there after returning from Detail. */
    var lastFocusedSlug: String? = null

    fun search(q: String) {
        val trimmed = q.trim()
        if (trimmed.isEmpty() || (trimmed == query && pager?.error == null)) return
        query = trimmed
        lastFocusedSlug = null
        pager = Pager(viewModelScope) { page -> source.search(trimmed, page) }.also { it.loadMore() }
    }
}

private const val Columns = 6

@Composable
fun SearchScreen(sourceId: String, onOpenMovie: (MovieCard) -> Unit) {
    val source = Sources.byId(sourceId)
    val vm: SearchViewModel = viewModel(key = "search/${source.id}") { SearchViewModel(source) }
    var text by rememberSaveable { mutableStateOf(vm.query) }
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var fieldFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val firstResult = remember { FocusRequester() }
    var firstResultFocused by remember { mutableStateOf(false) }
    var focusResultsFor by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { if (vm.pager == null) runCatching { fieldFocus.requestFocus() } }

    Column(Modifier.fillMaxSize().background(Background).padding(horizontal = 48.dp, vertical = 24.dp)) {
        Text("Tìm kiếm phim — ${source.name}", color = Color.White, fontSize = 24.sp, modifier = Modifier.padding(bottom = 16.dp))
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 20.sp),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                vm.search(text)
                focusResultsFor = vm.query
            }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(fieldFocus)
                .onPreviewKeyEvent { e ->
                    // A text field keeps D-pad keys for its cursor; Down must still reach the results.
                    if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionDown) {
                        keyboard?.hide()
                        focusManager.moveFocus(FocusDirection.Down)
                    } else false
                }
                .onFocusChanged {
                    fieldFocused = it.isFocused
                    if (it.isFocused) keyboard?.show()
                },
            decorationBox = { inner ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(SurfaceColor, RoundedCornerShape(8.dp))
                        .border(BorderStroke(2.dp, if (fieldFocused) Accent else Color.Transparent), RoundedCornerShape(8.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    if (text.isEmpty()) Text("Nhập tên phim rồi bấm Tìm trên bàn phím…", color = TextDim, fontSize = 20.sp)
                    inner()
                }
            },
        )

        val pager = vm.pager
        LaunchedEffect(focusResultsFor, pager?.items?.isNotEmpty()) {
            if (focusResultsFor != null && focusResultsFor == vm.query && pager?.items?.isNotEmpty() == true) {
                firstResultFocused = false
                firstResult.requestFocusWhenReady({ firstResultFocused })
                focusResultsFor = null
            }
        }
        Box(Modifier.padding(top = 20.dp)) {
            when {
                pager == null -> {}
                pager.items.isEmpty() && pager.error != null -> ErrorBox(pager.error!!, onRetry = pager::loadMore)
                pager.items.isEmpty() && pager.loaded -> Text("Không tìm thấy phim cho “${vm.query}”", color = TextDim)
                pager.items.isEmpty() -> Text("Đang tìm…", color = TextDim)
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(Columns),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    items(count = pager.items.size, key = { pager.items[it].slug }) { i ->
                        val movie = pager.items[i]
                        val restore = remember { FocusRequester() }
                        var restored by remember { mutableStateOf(false) }
                        MovieCardView(
                            movie = movie,
                            width = 150.dp,
                            onClick = { onOpenMovie(movie) },
                            modifier = (if (i == 0) Modifier.focusRequester(firstResult) else Modifier).focusRequester(restore),
                            onFocused = {
                                restored = true
                                vm.lastFocusedSlug = movie.slug
                                if (i == 0) firstResultFocused = true
                                if (i >= pager.items.size - Columns) pager.loadMore()
                            },
                        )
                        if (focusResultsFor == null && movie.slug == vm.lastFocusedSlug) {
                            LaunchedEffect(Unit) { restore.requestFocusWhenReady({ restored }) }
                        }
                    }
                }
            }
        }
    }
}
