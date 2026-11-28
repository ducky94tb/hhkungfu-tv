package com.hhkungfu.tvapp.ui.player

import android.view.KeyEvent as AndroidKeyEvent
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

    // Problems (no video on this server, network error) keep the controls open so the user can act.
    val showOverlay = overlay || vm.message != null

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    BackHandler {
        if (overlay && vm.message == null) overlay = false else onExit()
    }

    LaunchedEffect(showOverlay) {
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
                if (showOverlay || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key.nativeKeyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.KEYCODE_NUMPAD_ENTER, AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY, AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        controller.togglePlayback(); true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_RIGHT,
                    AndroidKeyEvent.KEYCODE_DPAD_UP, AndroidKeyEvent.KEYCODE_DPAD_DOWN,
                    AndroidKeyEvent.KEYCODE_MENU -> {
                        overlay = true; true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_NEXT -> { vm.next()?.let(vm::goTo); true }
                    AndroidKeyEvent.KEYCODE_MEDIA_PREVIOUS -> { vm.prev()?.let(vm::goTo); true }
                    else -> false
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
            Controls(vm, overlayFocus, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun Controls(vm: PlayerViewModel, firstFocus: FocusRequester, modifier: Modifier) {
    val prev = vm.prev()
    val next = vm.next()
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
        vm.message?.let { Text(it, color = Accent, fontSize = 16.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            // Focus lands on "Tập sau" when there is one, otherwise on the current server button.
            Button(onClick = { prev?.let(vm::goTo) }, enabled = prev != null) { Text("⏮  Tập trước") }
            Button(
                onClick = { next?.let(vm::goTo) },
                enabled = next != null,
                modifier = if (next != null) Modifier.focusRequester(firstFocus) else Modifier,
            ) { Text("Tập sau  ⏭") }
            Spacer(Modifier.width(24.dp))
            Text("Server:", color = TextDim)
            PlayerType.entries.forEach { t ->
                val current = t == vm.type
                Button(
                    onClick = { vm.selectType(t) },
                    modifier = if (next == null && current) Modifier.focusRequester(firstFocus) else Modifier,
                    colors = if (current) ButtonDefaults.colors(containerColor = Accent, contentColor = Color.White)
                    else ButtonDefaults.colors(),
                ) { Text(t.label) }
            }
        }
    }
}
