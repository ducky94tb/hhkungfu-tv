package com.hhkungfu.tvapp.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import com.hhkungfu.tvapp.AppGraph
import com.hhkungfu.tvapp.data.PlayerType
import com.hhkungfu.tvapp.ui.theme.Accent
import com.hhkungfu.tvapp.ui.theme.TextDim
import kotlinx.coroutines.delay

private const val OverlayTimeoutMs = 5_000L

@Composable
fun PlayerScreen(slug: String, postId: Int, sv: Int, ep: String, onExit: () -> Unit) {
    val vm: PlayerViewModel = viewModel(key = "player/$slug/$sv/$ep") {
        PlayerViewModel(slug, postId, sv, ep, AppGraph.repository, AppGraph.history, AppGraph.playerPrefs)
    }
    val controller = remember { EmbedController() }
    val keyCatcher = remember { FocusRequester() }
    val overlayFocus = remember { FocusRequester() }
    var overlay by remember { mutableStateOf(false) }
    var activity by remember { mutableIntStateOf(0) } // bumps on every key press, restarts the auto-hide timer
    var pointer by remember { mutableStateOf(false) } // remote-driven pointer for the embed's touch-only buttons

    // Problems (no video on this server, network error) keep the controls open so the user can act.
    val showOverlay = !pointer && (overlay || vm.message != null)

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    BackHandler {
        if (overlay && vm.message == null) overlay = false else onExit()
    }

    LaunchedEffect(showOverlay, pointer) {
        if (pointer) return@LaunchedEffect // the pointer layer takes focus itself
        runCatching { if (showOverlay) overlayFocus.requestFocus() else keyCatcher.requestFocus() }
    }
    LaunchedEffect(overlay, activity) {
        if (overlay) {
            delay(OverlayTimeoutMs)
            overlay = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown) activity++
                if (pointer || showOverlay || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (playerKeyAction(e.key.nativeKeyCode, e.nativeKeyEvent.repeatCount)) {
                    PlayerKeyAction.TOGGLE_PLAYBACK -> { controller.togglePlayback(); true }
                    PlayerKeyAction.SEEK_BACK -> { controller.seek(forward = false); true }
                    PlayerKeyAction.SEEK_FORWARD -> { controller.seek(forward = true); true }
                    PlayerKeyAction.SHOW_CONTROLS -> { overlay = true; true }
                    PlayerKeyAction.NEXT_EPISODE -> { vm.next()?.let(vm::goTo); true }
                    PlayerKeyAction.PREVIOUS_EPISODE -> { vm.prev()?.let(vm::goTo); true }
                    PlayerKeyAction.CONSUME -> true
                    PlayerKeyAction.NONE -> false
                }
            },
    ) {
        EmbedWebView(vm.embedUrl, controller, Modifier.fillMaxSize())
        // Invisible focus target that receives remote keys while the controls are hidden.
        Box(Modifier.fillMaxSize().focusRequester(keyCatcher).focusable())

        if (vm.loading) {
            Text("Đang tải ${vm.currentLabel}…", color = TextDim, fontSize = 18.sp, modifier = Modifier.align(Alignment.Center))
        }
        if (showOverlay) {
            Controls(vm, controller, overlayFocus, Modifier.align(Alignment.BottomCenter), onPointer = { overlay = false; pointer = true })
        }
        if (pointer) PointerLayer(controller, onExit = { pointer = false })
    }
}

@Composable
private fun Controls(vm: PlayerViewModel, controller: EmbedController, firstFocus: FocusRequester, modifier: Modifier, onPointer: () -> Unit) {
    val prev = vm.prev()
    val next = vm.next()
    val focus = controlsInitialFocus(hasNext = next != null, hasError = vm.message != null)
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
            .padding(horizontal = 48.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            listOfNotNull(vm.detail?.title, vm.currentLabel, vm.trackName).joinToString("  •  "),
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        vm.message?.let { msg ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(msg, color = Accent, fontSize = 16.sp)
                Button(onClick = vm::retry) { Text("Thử lại") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { prev?.let(vm::goTo) }, enabled = prev != null) { Text("⏮  Tập trước") }
            Button(
                onClick = { next?.let(vm::goTo) },
                enabled = next != null,
                modifier = if (focus == ControlsFocus.NEXT_EPISODE) Modifier.focusRequester(firstFocus) else Modifier,
            ) { Text("Tập sau  ⏭") }
            Spacer(Modifier.width(24.dp))
            Text("Server:", color = TextDim)
            PlayerType.entries.forEach { t ->
                val current = t == vm.type
                Button(
                    onClick = { vm.selectType(t) },
                    modifier = if (focus == ControlsFocus.CURRENT_SERVER && current) Modifier.focusRequester(firstFocus) else Modifier,
                    colors = if (current) ButtonDefaults.colors(containerColor = Accent, contentColor = Color.White)
                    else ButtonDefaults.colors(),
                ) { Text(t.label) }
            }
        }
        // Tools for the embed player on their own row, so the row above never overflows the screen.
        if (vm.embedUrl != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onPointer) { Text("🖱  Chạm màn hình") }
                AdBlockButton(controller)
            }
        }
    }
}
