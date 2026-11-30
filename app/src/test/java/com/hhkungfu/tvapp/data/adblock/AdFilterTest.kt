package com.hhkungfu.tvapp.data.adblock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class AdFilterTest {
    private fun filter(vararg lines: String) = AdFilter.parse(lines.joinToString("\n"))
    private val page = "streamfree.vip"

    @Test fun domainAnchorBlocksHostAndSubdomainsOnly() {
        val f = filter("||ads.example.com^")
        assertTrue(f.shouldBlock("https://ads.example.com/x.js", page))
        assertTrue(f.shouldBlock("https://cdn.ads.example.com/a.png", page))
        assertFalse(f.shouldBlock("https://notads.example.com/x.js", page))
        assertFalse(f.shouldBlock("https://example.com/ads.example.com", page))
    }

    @Test fun anchoredPathOnlyBlocksThatPath() {
        val f = filter("||streamxx.net/api/v1/public/normal-ads")
        assertTrue(f.shouldBlock("https://streamxx.net/api/v1/public/normal-ads?domain=x&type=tvc_mp4", page))
        assertFalse(f.shouldBlock("https://streamxx.net/embed/abc", page))
    }

    @Test fun wildcardAndSeparator() {
        val f = filter("/obj/ad-site-*/2", "&adtype=^")
        assertTrue(f.shouldBlock("https://p21-ad-sg.ibyteimg.com/obj/ad-site-i18n-sg/2025", page))
        assertFalse(f.shouldBlock("https://p16-lp-sg.ibyteimg.com/origin/tos-alisg-i-375/36be", page))
        assertTrue(f.shouldBlock("https://x.com/q?a=1&adtype=", page))
    }

    @Test fun exceptionWins() {
        val f = filter("||cdn.example.com^", "@@||cdn.example.com/player/")
        assertTrue(f.shouldBlock("https://cdn.example.com/banner.png", page))
        assertFalse(f.shouldBlock("https://cdn.example.com/player/hls.js", page))
    }

    @Test fun thirdPartyOption() {
        val f = filter("||tracker.net^\$third-party")
        assertTrue(f.shouldBlock("https://tracker.net/t.gif", "streamfree.vip"))
        assertFalse(f.shouldBlock("https://tracker.net/t.gif", "www.tracker.net"))
    }

    @Test fun domainOption() {
        val f = filter("/qc/*\$domain=motchill.win|~a.motchill.win")
        assertTrue(f.shouldBlock("https://x.com/qc/1.png", "motchill.win"))
        assertFalse(f.shouldBlock("https://x.com/qc/1.png", "a.motchill.win"))
        assertFalse(f.shouldBlock("https://x.com/qc/1.png", "hhkungfu.ee"))
    }

    @Test fun resourceTypeOption() {
        val f = filter("/banner/*\$image")
        assertTrue(f.shouldBlock("https://x.com/banner/top.png", page))
        assertFalse(f.shouldBlock("https://x.com/banner/loader.js", page))
    }

    @Test fun ignoresCommentsCosmeticAndUnsupported() {
        val f = filter("[Adblock Plus 2.0]", "! comment", "##.ad", "example.com##.banner", "\$popup,domain=x.com", "||pop.com^\$popup", "/^regex/")
        assertEquals(0, f.size)
        assertFalse(f.shouldBlock("https://pop.com/a", page))
    }

    @Test fun slashDelimitedRulesAreRegexAndSkipped() = assertEquals(0, filter("/qc/", "/banner\\d+/").size)

    @Test fun caseInsensitive() = assertTrue(filter("||ADS.example.com^").shouldBlock("https://Ads.Example.COM/X", page))

    @Test fun builtInRulesBlockObservedAdsButNotVideo() {
        val f = AdFilter.parse(AdBlockRules.BUILT_IN)
        // motchill.win embed ads (streamxx.net) and streamfree ad images
        assertTrue(f.shouldBlock("https://streamxx.net/api/v1/public/normal-ads?domain=darkthunder.io&type=tvc_mp4", "a.motchill.win"))
        assertTrue(f.shouldBlock("https://streamxx.net/storage/embed_ads/pause_ads/2026.webp", "a.motchill.win"))
        assertTrue(f.shouldBlock("https://streamxx.net/api/t/v/56?d=darkthunder.io", "a.motchill.win"))
        assertTrue(f.shouldBlock("https://p21-ad-sg.ibyteimg.com/obj/ad-site-i18n-sg/202509", page))
        assertTrue(f.shouldBlock("https://static.cloudflareinsights.com/beacon.min.js/v", page))
        OBSERVED_VIDEO.forEach { assertFalse(it, f.shouldBlock(it.substringBefore('|'), it.substringAfter('|'))) }
    }

    /** Opt-in check against the real EasyList + ABPVN: ADBLOCK_LISTS=/path/a.txt:/path/b.txt */
    @Test fun realListsDoNotBlockObservedVideo() {
        val paths = System.getenv("ADBLOCK_LISTS")?.split(':')?.filter { File(it).exists() }.orEmpty()
        assumeTrue("set ADBLOCK_LISTS to run", paths.isNotEmpty())
        val f = AdFilter.parse(paths.joinToString("\n") { File(it).readText() } + "\n" + AdBlockRules.BUILT_IN)
        assertTrue("parsed ${f.size}", f.size > 40_000)
        OBSERVED_VIDEO.forEach { assertFalse(it, f.shouldBlock(it.substringBefore('|'), it.substringAfter('|'))) }
        assertTrue(f.shouldBlock("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", page))
    }

    private companion object {
        /** Requests the two embed players need to play (url|page host), recorded on the emulator. */
        val OBSERVED_VIDEO = listOf(
            "https://streamfree.vip/embed/v/ONNVVJCH|hhkungfu.ee",
            "https://streamfree.vip/public/js/jwplayer.5f8bd87f.js|streamfree.vip",
            "https://streamfree.vip/public/js/provider.hlsjs.17f0c66f.js|streamfree.vip",
            "https://streamfree.vip/hls/a4ced35c-82bc.m3u8?vid=ONNVVJCH&dt=1815&snonce=x|streamfree.vip",
            "https://photos.donghuavip14.com/ONNVVJCH/4606be8b0d175a057c455ac1d1cb83d0.html|streamfree.vip",
            "https://a.motchill.win/embed/9/295196?ts=1&sig=abc|hhkungfu.ee",
            "https://a.motchill.win/embed/static/hls.afcde07437ec.js|a.motchill.win",
            "https://a.motchill.win/embed/static/player.b552bfa45e0b.js|a.motchill.win",
            "https://a.motchill.win/embed/9/295196/stream?tier=cdn&embed_token=x|a.motchill.win",
            "https://p16-lp-sg.ibyteimg.com/origin/tos-alisg-i-375lmtcpo0-sg/36be7f43a34347b4ae36f4611dbb53e0|a.motchill.win",
        )
    }
}
