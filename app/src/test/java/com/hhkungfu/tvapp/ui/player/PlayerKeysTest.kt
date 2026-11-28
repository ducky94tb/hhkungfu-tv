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

    @Test fun upDownAndMenuShowControls() {
        for (k in listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MENU)) {
            assertEquals(PlayerKeyAction.SHOW_CONTROLS, playerKeyAction(k, 0))
        }
    }

    @Test fun leftRightSeek() {
        assertEquals(PlayerKeyAction.SEEK_BACK, playerKeyAction(KeyEvent.KEYCODE_DPAD_LEFT, 0))
        assertEquals(PlayerKeyAction.SEEK_FORWARD, playerKeyAction(KeyEvent.KEYCODE_DPAD_RIGHT, 0))
    }

    // Android repeats a held key ~20x/s; seeking on every 3rd repeat keeps a held key at ~70 s per second.
    @Test fun holdingLeftRightKeepsSeekingAtAThrottledRate() {
        assertEquals(PlayerKeyAction.SEEK_BACK, playerKeyAction(KeyEvent.KEYCODE_DPAD_LEFT, 3))
        assertEquals(PlayerKeyAction.SEEK_FORWARD, playerKeyAction(KeyEvent.KEYCODE_DPAD_RIGHT, 6))
        assertEquals(PlayerKeyAction.CONSUME, playerKeyAction(KeyEvent.KEYCODE_DPAD_RIGHT, 1))
        assertEquals(PlayerKeyAction.CONSUME, playerKeyAction(KeyEvent.KEYCODE_DPAD_LEFT, 2))
    }

    @Test fun oneSeekIsTenSecondsOfFiveSecondPlayerSteps() =
        assertEquals(2, SEEK_KEY_PRESSES)

    @Test fun mediaRewindAndFastForwardSeek() {
        assertEquals(PlayerKeyAction.SEEK_BACK, playerKeyAction(KeyEvent.KEYCODE_MEDIA_REWIND, 0))
        assertEquals(PlayerKeyAction.SEEK_FORWARD, playerKeyAction(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, 0))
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
