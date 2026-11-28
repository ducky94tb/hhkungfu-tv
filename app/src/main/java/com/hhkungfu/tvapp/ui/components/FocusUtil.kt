package com.hhkungfu.tvapp.ui.components

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester

/**
 * Requests focus, retrying for a few frames: a lazy-list item may be composed before it is attached,
 * and a request made then is silently lost (the remote would then start from an arbitrary element).
 */
suspend fun FocusRequester.requestFocusWhenReady(isFocused: () -> Boolean, maxFrames: Int = 30) {
    repeat(maxFrames) {
        if (isFocused()) return
        runCatching { requestFocus() }
        withFrameNanos { }
    }
}
