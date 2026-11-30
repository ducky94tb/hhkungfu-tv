package com.hhkungfu.tvapp.data.source

import org.junit.Assert.assertEquals
import org.junit.Test

class MotchillUrlsTest {
    @Test fun listFirstPage() = assertEquals("https://motchillko.com/danh-sach/phim-bo/", MotchillUrls.list("danh-sach/phim-bo", 1))
    @Test fun listLaterPage() = assertEquals("https://motchillko.com/danh-sach/phim-bo/page/2/", MotchillUrls.list("danh-sach/phim-bo", 2))
    @Test fun searchEncodesVietnamese() =
        assertEquals("https://motchillko.com/?s=ng%C6%B0%E1%BB%9Di+y%C3%AAu", MotchillUrls.search("người yêu", 1))
    @Test fun searchLaterPage() =
        assertEquals("https://motchillko.com/page/3/?s=ng%C6%B0%E1%BB%9Di+y%C3%AAu", MotchillUrls.search(" người yêu ", 3))
    @Test fun movie() = assertEquals("https://motchillko.com/phim/100-ngay-lua-doi/", MotchillUrls.movie("100-ngay-lua-doi"))
    @Test fun watch() = assertEquals(
        "https://motchillko.com/xem-phim/100-ngay-lua-doi/tap-01-sv-0/", MotchillUrls.watch("100-ngay-lua-doi", "tap-01-sv-0"),
    )
}
