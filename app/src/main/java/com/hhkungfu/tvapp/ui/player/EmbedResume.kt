package com.hhkungfu.tvapp.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

/**
 * Resume for embed players: asks the video to jump to [resumeMs] once it loads, saves the position
 * every 10 s and when leaving (Back, Home), and shows "▶ Tiếp tục từ 12:34" for a few seconds.
 * [key] changes per episode/server so each one gets a fresh saver.
 */
@Composable
fun EmbedResume(
    controller: EmbedController,
    key: Any?,
    resumeMs: Long,
    save: (positionMs: Long, durationMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val saver = remember(key) { PositionSaver(save) }
    var toastMs by remember(key) { mutableLongStateOf(0L) }

    DisposableEffect(key) {
        controller.onReport = { saver.report(it) }
        controller.onResumeSent = { toastMs = it }
        if (resumeMs > 0) controller.resumeAt(resumeMs)
        onDispose {
            saver.flush()
            controller.onReport = null
            controller.onResumeSent = null
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, key) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) saver.flush() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (toastMs > 0) {
        LaunchedEffect(toastMs) { delay(4_000); toastMs = 0 }
        Text(
            "▶  Tiếp tục từ ${formatTime(toastMs)}",
            color = Color.White,
            fontSize = 18.sp,
            modifier = modifier
                .padding(32.dp)
                .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}
