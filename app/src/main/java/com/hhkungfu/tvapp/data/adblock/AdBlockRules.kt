package com.hhkungfu.tvapp.data.adblock

/** Filter lists the app downloads, like Adblock Plus subscriptions, and its own rules ("My filters"). */
object AdBlockRules {
    data class Subscription(val file: String, val url: String)

    val SUBSCRIPTIONS = listOf(
        Subscription("easylist.txt", "https://easylist.to/easylist/easylist.txt"),
        Subscription("abpvn.txt", "https://raw.githubusercontent.com/abpvn/abpvn/master/filter/abpvn.txt"),
    )

    /** Ads and trackers seen in the embed players that the public lists don't cover yet. */
    const val BUILT_IN = """
! motchill.win embed (streamxx.net ad server): video ads, overlay/pause banners, watermark, tracking
||streamxx.net/api/v1/public/normal-ads
||streamxx.net/storage/embed_ads/
||streamxx.net/api/t/
! streamfree.vip embed: ad creatives from the ByteDance ad CDN
/obj/ad-site-
! Analytics beacons
||static.cloudflareinsights.com^
/cdn-cgi/rum?
"""
}
