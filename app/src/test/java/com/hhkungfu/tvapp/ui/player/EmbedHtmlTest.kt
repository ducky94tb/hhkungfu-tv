package com.hhkungfu.tvapp.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbedHtmlTest {
    @Test fun wrapsEmbedInFullScreenIframe() {
        val html = embedHtml("https://streamfree.vip/embed/v/3XQCVtFw")
        assertTrue(html.contains("<iframe src=\"https://streamfree.vip/embed/v/3XQCVtFw\""))
        assertTrue(html.contains("referrerpolicy=\"unsafe-url\""))
        assertTrue(html.contains("allowfullscreen"))
    }

    @Test fun escapesAttributeBreakingCharacters() {
        val html = embedHtml("https://e/x?a=1&b=\"><script>")
        assertTrue(html.contains("a=1&amp;b=&quot;>&lt;script>"))
        assertFalse(html.contains("<script>"))
    }
}
