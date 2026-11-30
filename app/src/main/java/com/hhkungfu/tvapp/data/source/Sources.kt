package com.hhkungfu.tvapp.data.source

import com.hhkungfu.tvapp.AppGraph

/** All sources, in tab order. Unknown ids fall back to HHKungfu (old history entries). */
object Sources {
    val all: List<VideoSource> by lazy { listOf(HhkSource(AppGraph.repository), MotchillSource()) }
    fun byId(id: String): VideoSource = all.firstOrNull { it.id == id } ?: all.first()
}
