package com.hhkungfu.tvapp.data

import android.content.Context

/** The server a source's native player should start on. */
interface ServerChoice {
    fun serverLabel(sourceId: String): String?
    fun setServerLabel(sourceId: String, label: String)
}

/** Remembers the last server the user picked. */
class PlayerPrefs(context: Context) : ServerChoice {
    private val prefs = context.getSharedPreferences("player", Context.MODE_PRIVATE)

    var type: PlayerType
        get() = PlayerType.fromId(prefs.getString("type", null))
        set(value) { prefs.edit().putString("type", value.id).apply() }

    /** Label of the server last chosen in the native player of [sourceId] (e.g. "VIP #1"). */
    override fun serverLabel(sourceId: String): String? = prefs.getString("server.$sourceId", null)
    override fun setServerLabel(sourceId: String, label: String) { prefs.edit().putString("server.$sourceId", label).apply() }
}
