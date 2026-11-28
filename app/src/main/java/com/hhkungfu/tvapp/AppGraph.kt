package com.hhkungfu.tvapp

import android.content.Context
import com.hhkungfu.tvapp.data.HhkRepository
import com.hhkungfu.tvapp.data.HistoryStore
import okhttp3.OkHttpClient

/** Process-wide singletons (no DI framework for an app this size). */
object AppGraph {
    val client: OkHttpClient by lazy { HhkRepository.createClient() }
    val repository: HhkRepository by lazy { HhkRepository(client) }
    lateinit var history: HistoryStore
        private set

    fun init(context: Context) {
        if (!::history.isInitialized) history = HistoryStore(context.applicationContext)
    }
}
