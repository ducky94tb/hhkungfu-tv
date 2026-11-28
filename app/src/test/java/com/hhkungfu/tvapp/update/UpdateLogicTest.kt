package com.hhkungfu.tvapp.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicTest {
    private fun fixture(name: String) =
        requireNotNull(javaClass.classLoader!!.getResource("fixtures/$name")).readText(Charsets.UTF_8)

    @Test fun parsesTagsWithOrWithoutV() {
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("v1.2.3"))
        assertEquals(AppVersion(1, 2, 0), AppVersion.parse("1.2"))
        assertNull(AppVersion.parse("latest"))
        assertNull(AppVersion.parse(""))
    }

    @Test fun comparesNumericallyNotAlphabetically() {
        assertTrue(AppVersion.parse("1.10.0")!! > AppVersion.parse("1.9.9")!!)
        assertTrue(AppVersion.parse("2.0.0")!! > AppVersion.parse("1.99.99")!!)
    }

    @Test fun versionCodeIsMonotonic() {
        assertEquals(10203, AppVersion(1, 2, 3).versionCode)
        assertTrue(AppVersion(1, 10, 0).versionCode > AppVersion(1, 9, 99).versionCode)
    }

    @Test fun parsesLatestReleaseWithApkAsset() {
        val r = parseLatestRelease(fixture("github_latest_release.json"))!!
        assertEquals(AppVersion(1, 0, 1), r.version)
        assertEquals("v1.0.1", r.tag)
        assertEquals("https://github.com/ducky94tb/hhkungfu-tv/releases/download/v1.0.1/HHKungfuTV-v1.0.1.apk", r.apkUrl)
        assertEquals(8158963L, r.apkSize)
        assertTrue(r.notes.contains("Sửa lỗi"))
    }

    @Test fun releaseWithoutApkIsIgnored() =
        assertNull(parseLatestRelease("""{"tag_name":"v2.0.0","body":"x","assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt","size":1}]}"""))

    @Test fun garbageIsIgnored() {
        assertNull(parseLatestRelease("not json"))
        assertNull(parseLatestRelease("""{"message":"Not Found"}"""))
    }

    @Test fun updateOnlyWhenStrictlyNewer() {
        val r = parseLatestRelease(fixture("github_latest_release.json"))!!
        assertTrue(r.isNewerThan("1.0.0"))
        assertFalse(r.isNewerThan("1.0.1"))
        assertFalse(r.isNewerThan("1.2.0"))
        assertFalse(r.isNewerThan("dev")) // unparseable current version: never nag
    }
}
