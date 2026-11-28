package com.hhkungfu.tvapp.ui.player

import android.view.KeyEvent

/** JW Player moves 5 s per arrow key (measured on the TV emulator), so one remote press sends two: 10 s. */
const val SEEK_KEY_PRESSES = 2

/** A held key repeats ~20x/s; seeking on every 3rd repeat gives ~7 seeks (~70 s of video) per second. */
private const val SEEK_REPEAT_EVERY = 3

private fun seekOrThrottle(action: PlayerKeyAction, repeatCount: Int) =
    if (repeatCount % SEEK_REPEAT_EVERY == 0) action else PlayerKeyAction.CONSUME

enum class PlayerKeyAction { TOGGLE_PLAYBACK, SEEK_BACK, SEEK_FORWARD, SHOW_CONTROLS, NEXT_EPISODE, PREVIOUS_EPISODE, CONSUME, NONE }

/**
 * What a remote key does while the player controls are hidden. Left/Right seek (holding keeps seeking);
 * Up/Down/Menu open the controls; auto-repeats of OK are swallowed.
 */
fun playerKeyAction(keyCode: Int, repeatCount: Int): PlayerKeyAction = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE ->
        if (repeatCount == 0) PlayerKeyAction.TOGGLE_PLAYBACK else PlayerKeyAction.CONSUME
    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> seekOrThrottle(PlayerKeyAction.SEEK_BACK, repeatCount)
    KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> seekOrThrottle(PlayerKeyAction.SEEK_FORWARD, repeatCount)
    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MENU -> PlayerKeyAction.SHOW_CONTROLS
    KeyEvent.KEYCODE_MEDIA_NEXT -> PlayerKeyAction.NEXT_EPISODE
    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> PlayerKeyAction.PREVIOUS_EPISODE
    else -> PlayerKeyAction.NONE
}

enum class ControlsFocus { NEXT_EPISODE, CURRENT_SERVER }

/** On an error the fix is another server, so focus goes there; otherwise to "Tập sau" when there is one. */
fun controlsInitialFocus(hasNext: Boolean, hasError: Boolean): ControlsFocus =
    if (hasNext && !hasError) ControlsFocus.NEXT_EPISODE else ControlsFocus.CURRENT_SERVER
