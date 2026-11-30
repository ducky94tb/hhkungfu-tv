package com.hhkungfu.tvapp.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.hhkungfu.tvapp.ui.components.requestFocusWhenReady
import com.hhkungfu.tvapp.ui.theme.Accent
import android.view.KeyEvent as AndroidKeyEvent
import kotlin.math.roundToInt

/** Pointer speed in px per key press: grows while an arrow key is held. */
fun pointerStepPx(repeatCount: Int, density: Float): Float = density * when {
    repeatCount >= 20 -> 96f
    repeatCount >= 8 -> 48f
    else -> 24f
}

/** Moves the pointer by one step in direction ([dx], [dy]) and keeps it on screen. */
fun movePointer(x: Float, y: Float, dx: Int, dy: Int, step: Float, width: Float, height: Float): Pair<Float, Float> =
    (x + dx * step).coerceIn(0f, (width - 1).coerceAtLeast(0f)) to (y + dy * step).coerceIn(0f, (height - 1).coerceAtLeast(0f))

private val CursorSize = 28.dp

/**
 * Remote-driven pointer over an embed player, for its touch-only buttons (ad skip, notices):
 * arrows move it, OK taps at it, Back leaves pointer mode.
 */
@Composable
fun PointerLayer(controller: EmbedController, onExit: () -> Unit) {
    val density = LocalDensity.current.density
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var width by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableFloatStateOf(0f) }
    var x by remember { mutableFloatStateOf(-1f) }
    var y by remember { mutableFloatStateOf(-1f) }

    BackHandler(onBack = onExit)
    LaunchedEffect(Unit) { focus.requestFocusWhenReady({ focused }) }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged {
                width = it.width.toFloat()
                height = it.height.toFloat()
                if (x < 0) { x = width / 2; y = height / 2 }
            }
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                val step = pointerStepPx(e.nativeKeyEvent.repeatCount, density)
                fun move(dx: Int, dy: Int): Boolean {
                    val (nx, ny) = movePointer(x, y, dx, dy, step, width, height)
                    x = nx; y = ny
                    return true
                }
                when (e.key.nativeKeyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> move(-1, 0)
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> move(1, 0)
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> move(0, -1)
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> move(0, 1)
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER, AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        if (e.nativeKeyEvent.repeatCount == 0) controller.tapAt(x, y)
                        true
                    }
                    else -> false
                }
            }
            .focusable(),
    ) {
        if (x >= 0) {
            val half = (CursorSize.value * density / 2).roundToInt()
            Box(
                Modifier
                    .offset { IntOffset(x.roundToInt() - half, y.roundToInt() - half) }
                    .size(CursorSize)
                    .background(Accent.copy(alpha = 0.55f), CircleShape)
                    .border(3.dp, Color.White, CircleShape),
            )
        }
        Text(
            "🖱  Mũi tên: di chuyển  •  OK: chạm  •  Back: thoát con trỏ",
            color = Color.White,
            fontSize = 16.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 24.dp)
                .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}
