package com.hhkungfu.tvapp.data.adblock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AdBlockerTest {
    @get:Rule val tmp = TemporaryFolder()

    private val day = 24 * 60 * 60 * 1000L

    @Test fun refreshEveryFourDays() {
        assertTrue(AdBlocker.needsRefresh(lastModified = 0, now = 10 * day)) // missing file
        assertFalse(AdBlocker.needsRefresh(lastModified = 10 * day, now = 13 * day))
        assertTrue(AdBlocker.needsRefresh(lastModified = 10 * day, now = 14 * day))
    }

    @Test fun onlyRealFilterListsAreAccepted() {
        assertTrue(AdBlocker.isFilterList("[Adblock Plus 2.0]\n! Title: EasyList\n||ads.com^"))
        assertFalse(AdBlocker.isFilterList("<!DOCTYPE html><html>blocked by ISP</html>"))
        assertFalse(AdBlocker.isFilterList(""))
    }

    @Test fun buildsFilterFromCachedListsPlusBuiltIns() {
        tmp.newFile("easylist.txt").writeText("[Adblock Plus 2.0]\n||ads.example.com^\n")
        val f = AdBlocker.buildFilter(tmp.root)
        assertTrue(f.shouldBlock("https://ads.example.com/a.js", "streamfree.vip"))
        assertTrue(f.shouldBlock("https://streamxx.net/api/v1/public/normal-ads?x=1", "a.motchill.win")) // built-in
    }

    @Test fun corruptCachedListIsIgnored() {
        tmp.newFile("easylist.txt").writeText("<html>captive portal</html>")
        val f = AdBlocker.buildFilter(tmp.root)
        assertEquals(AdFilter.parse(AdBlockRules.BUILT_IN).size, f.size)
    }
}
