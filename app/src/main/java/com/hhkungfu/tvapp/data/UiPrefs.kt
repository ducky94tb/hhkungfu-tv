package com.hhkungfu.tvapp.data

import android.content.Context

/** Small UI choices that survive restarts. */
class UiPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)

    var sourceId: String
        get() = prefs.getString("source", null) ?: "hhk"
        set(value) { prefs.edit().putString("source", value).apply() }
}
