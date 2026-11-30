package com.hhkungfu.tvapp.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PointerMathTest {
    @Test fun stepGrowsWhileHeld() {
        assertEquals(24f, pointerStepPx(repeatCount = 0, density = 1f))
        assertEquals(48f, pointerStepPx(repeatCount = 8, density = 1f))
        assertEquals(96f, pointerStepPx(repeatCount = 20, density = 1f))
        assertEquals(48f, pointerStepPx(repeatCount = 0, density = 2f)) // scales with screen density
    }

    @Test fun movesAndStaysOnScreen() {
        assertEquals(Pair(124f, 100f), movePointer(100f, 100f, dx = 1, dy = 0, step = 24f, width = 1920f, height = 1080f))
        assertEquals(Pair(0f, 100f), movePointer(10f, 100f, dx = -1, dy = 0, step = 24f, width = 1920f, height = 1080f))
        assertEquals(Pair(1919f, 1079f), movePointer(1910f, 1070f, dx = 1, dy = 1, step = 24f, width = 1920f, height = 1080f))
    }
}
