package com.hhkungfu.tvapp.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackBridgeTest {
    @Test fun parsesPositionReport() =
        assertEquals(PlaybackReport(positionMs = 754_300, durationMs = 7_333_380, paused = false),
            PlaybackBridge.parse("""{"t":754.3,"d":7333.38,"p":false}"""))

    @Test fun unknownDurationIsZero() =
        assertEquals(PlaybackReport(12_000, 0, true), PlaybackBridge.parse("""{"t":12,"d":null,"p":true}"""))

    @Test fun ignoresJunk() {
        assertNull(PlaybackBridge.parse("hello"))
        assertNull(PlaybackBridge.parse("""{"t":-5,"d":10}"""))
        assertNull(PlaybackBridge.parse("""{"t":"NaN"}"""))
    }

    @Test fun seekCommandIsSeconds() = assertEquals("seek:754.3", PlaybackBridge.seekCommand(754_300))

    @Test fun scriptTalksToTheAppObjectOnly() {
        assertTrue(PlaybackBridge.SCRIPT.contains(PlaybackBridge.JS_OBJECT))
        assertTrue(PlaybackBridge.SCRIPT.contains("currentTime"))
    }

    // streamfree.vip (HHKungfu) treats injected scripts as developer tools and stops playback; it is
    // deliberately left out — no attempt is made to get around that check.
    @Test fun bridgeRunsOnlyInsideMotchillPlayers() =
        assertEquals(setOf("https://a.motchill.win", "https://*.motchill.win"), PlaybackBridge.ORIGINS)

    @Test fun saverWritesEveryTenSecondsAndOnFlush() {
        val saved = mutableListOf<Pair<Long, Long>>()
        val saver = PositionSaver { pos, dur -> saved += pos to dur }
        saver.report(PlaybackReport(1_000, 600_000, false), nowMs = 0)
        saver.report(PlaybackReport(3_000, 600_000, false), nowMs = 2_000)
        saver.report(PlaybackReport(11_000, 600_000, false), nowMs = 10_000)
        assertEquals(listOf(1_000L to 600_000L, 11_000L to 600_000L), saved)
        saver.report(PlaybackReport(13_000, 600_000, false), nowMs = 12_000)
        saver.flush()
        assertEquals(13_000L to 600_000L, saved.last())
        saver.flush() // nothing new
        assertEquals(3, saved.size)
    }
}
