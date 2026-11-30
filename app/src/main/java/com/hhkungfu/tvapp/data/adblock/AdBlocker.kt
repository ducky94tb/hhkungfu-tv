package com.hhkungfu.tvapp.data.adblock

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Ad blocking for the embed players, like Adblock Plus: subscribes to EasyList + ABPVN (downloaded
 * from their official URLs, cached, refreshed every 4 days) plus [AdBlockRules.BUILT_IN].
 * Requests are matched in WebView.shouldInterceptRequest.
 */
class AdBlocker(context: Context, private val client: OkHttpClient = defaultClient()) {
    private val dir = File(context.filesDir, "adblock").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("adblock", Context.MODE_PRIVATE)

    /** Current filter; starts with the cached lists (or just the built-in rules) and is swapped after updates. */
    @Volatile var filter: AdFilter = AdFilter.parse(AdBlockRules.BUILT_IN)
        private set

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", true)
        set(value) { prefs.edit().putBoolean("enabled", value).apply() }

    /** Loads cached lists, then downloads any that are missing or older than 4 days. Safe to call once per start. */
    fun start() {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            filter = buildFilter(dir)
            var changed = false
            for (s in AdBlockRules.SUBSCRIPTIONS) {
                val file = File(dir, s.file)
                if (!needsRefresh(file.lastModified(), System.currentTimeMillis())) continue
                val text = runCatching {
                    client.newCall(Request.Builder().url(s.url).build()).execute().use { if (it.isSuccessful) it.body?.string() else null }
                }.getOrNull()
                if (text != null && isFilterList(text)) {
                    val tmp = File(dir, s.file + ".tmp")
                    tmp.writeText(text)
                    if (tmp.renameTo(file)) changed = true
                }
            }
            if (changed) filter = buildFilter(dir)
        }
    }

    fun shouldBlock(url: String, pageHost: String, accept: String?): Boolean =
        enabled && filter.shouldBlock(url, pageHost, accept)

    companion object {
        private const val REFRESH_MS = 4L * 24 * 60 * 60 * 1000

        fun needsRefresh(lastModified: Long, now: Long): Boolean = lastModified <= 0 || now - lastModified >= REFRESH_MS

        /** Guards against caching an error or captive-portal page instead of a filter list. */
        fun isFilterList(text: String): Boolean = text.trimStart().startsWith("[Adblock")

        fun buildFilter(dir: File): AdFilter {
            val lists = AdBlockRules.SUBSCRIPTIONS.mapNotNull { s ->
                File(dir, s.file).takeIf { it.exists() }?.readText()?.takeIf { isFilterList(it) }
            }
            return AdFilter.parse((lists + AdBlockRules.BUILT_IN).joinToString("\n"))
        }

        private fun defaultClient() = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
