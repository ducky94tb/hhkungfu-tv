package com.hhkungfu.tvapp.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SeekStepTest {
    @Test fun singlePressIsTenSeconds() = assertEquals(10_000L, seekStepMs(0))
    @Test fun shortHoldStaysTenSeconds() = assertEquals(10_000L, seekStepMs(14))
    @Test fun longerHoldIsThirtySeconds() {
        assertEquals(30_000L, seekStepMs(15))
        assertEquals(30_000L, seekStepMs(44))
    }
    @Test fun longHoldIsOneMinute() = assertEquals(60_000L, seekStepMs(45))

    @Test fun seekTargetIsClampedToTheEpisode() {
        assertEquals(0L, seekTarget(positionMs = 5_000, deltaMs = -10_000, durationMs = 60_000))
        assertEquals(59_000L, seekTarget(positionMs = 55_000, deltaMs = 10_000, durationMs = 60_000))
        assertEquals(70_000L, seekTarget(positionMs = 60_000, deltaMs = 10_000, durationMs = 0)) // unknown duration
    }

    @Test fun formatsTime() {
        assertEquals("0:05", formatTime(5_000))
        assertEquals("14:02", formatTime(842_000))
        assertEquals("1:02:03", formatTime(3_723_000))
    }
}
