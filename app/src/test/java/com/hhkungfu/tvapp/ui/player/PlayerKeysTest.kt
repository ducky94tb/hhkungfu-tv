package com.hhkungfu.tvapp.ui.player

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerKeysTest {
    @Test fun okTogglesPlayback() =
        assertEquals(PlayerKeyAction.TOGGLE_PLAYBACK, playerKeyAction(KeyEvent.KEYCODE_DPAD_CENTER, repeatCount = 0))

    @Test fun heldOkDoesNotToggleAgain() =
        assertEquals(PlayerKeyAction.CONSUME, playerKeyAction(KeyEvent.KEYCODE_DPAD_CENTER, repeatCount = 1))

    @Test fun mediaPlayPauseToggles() =
        assertEquals(PlayerKeyAction.TOGGLE_PLAYBACK, playerKeyAction(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0))

    @Test fun arrowsShowControls() {
        for (k in listOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)) {
            assertEquals(PlayerKeyAction.SHOW_CONTROLS, playerKeyAction(k, 0))
        }
    }

    @Test fun mediaNextAndPrevious() {
        assertEquals(PlayerKeyAction.NEXT_EPISODE, playerKeyAction(KeyEvent.KEYCODE_MEDIA_NEXT, 0))
        assertEquals(PlayerKeyAction.PREVIOUS_EPISODE, playerKeyAction(KeyEvent.KEYCODE_MEDIA_PREVIOUS, 0))
    }

    @Test fun otherKeysPassThrough() =
        assertEquals(PlayerKeyAction.NONE, playerKeyAction(KeyEvent.KEYCODE_BACK, 0))

    @Test fun errorFocusesCurrentServer() {
        assertEquals(ControlsFocus.CURRENT_SERVER, controlsInitialFocus(hasNext = true, hasError = true))
        assertEquals(ControlsFocus.CURRENT_SERVER, controlsInitialFocus(hasNext = false, hasError = false))
    }

    @Test fun normallyFocusesNextEpisode() =
        assertEquals(ControlsFocus.NEXT_EPISODE, controlsInitialFocus(hasNext = true, hasError = false))
}
