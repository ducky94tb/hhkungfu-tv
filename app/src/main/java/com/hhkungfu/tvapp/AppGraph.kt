package com.hhkungfu.tvapp

import android.content.Context
import com.hhkungfu.tvapp.data.HhkRepository
import com.hhkungfu.tvapp.data.HistoryStore
import com.hhkungfu.tvapp.data.PlayerPrefs
import com.hhkungfu.tvapp.data.UiPrefs
import com.hhkungfu.tvapp.data.adblock.AdBlocker
import okhttp3.OkHttpClient

/** Process-wide singletons (no DI framework for an app this size). */
object AppGraph {
    val client: OkHttpClient by lazy { HhkRepository.createClient() }
    val repository: HhkRepository by lazy { HhkRepository(client) }
    lateinit var history: HistoryStore
        private set
    lateinit var playerPrefs: PlayerPrefs
        private set
    lateinit var uiPrefs: UiPrefs
        private set
    lateinit var adBlocker: AdBlocker
        private set

    fun init(context: Context) {
        if (!::history.isInitialized) history = HistoryStore(context.applicationContext)
        if (!::playerPrefs.isInitialized) playerPrefs = PlayerPrefs(context.applicationContext)
        if (!::uiPrefs.isInitialized) uiPrefs = UiPrefs(context.applicationContext)
        if (!::adBlocker.isInitialized) adBlocker = AdBlocker(context.applicationContext).also { it.start() }
    }
}
