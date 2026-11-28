package com.hhkungfu.tvapp.ui.player

import android.view.KeyEvent

enum class PlayerKeyAction { TOGGLE_PLAYBACK, SHOW_CONTROLS, NEXT_EPISODE, PREVIOUS_EPISODE, CONSUME, NONE }

/** What a remote key does while the player controls are hidden. Auto-repeats of OK are swallowed. */
fun playerKeyAction(keyCode: Int, repeatCount: Int): PlayerKeyAction = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE ->
        if (repeatCount == 0) PlayerKeyAction.TOGGLE_PLAYBACK else PlayerKeyAction.CONSUME
    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MENU -> PlayerKeyAction.SHOW_CONTROLS
    KeyEvent.KEYCODE_MEDIA_NEXT -> PlayerKeyAction.NEXT_EPISODE
    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> PlayerKeyAction.PREVIOUS_EPISODE
    else -> PlayerKeyAction.NONE
}

enum class ControlsFocus { NEXT_EPISODE, CURRENT_SERVER }

/** On an error the fix is another server, so focus goes there; otherwise to "Tập sau" when there is one. */
fun controlsInitialFocus(hasNext: Boolean, hasError: Boolean): ControlsFocus =
    if (hasNext && !hasError) ControlsFocus.NEXT_EPISODE else ControlsFocus.CURRENT_SERVER
