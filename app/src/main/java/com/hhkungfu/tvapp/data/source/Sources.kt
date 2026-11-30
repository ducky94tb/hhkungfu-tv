package com.hhkungfu.tvapp.data.source

import com.hhkungfu.tvapp.AppGraph

/** Sources shown as tabs, in order; [byId] also finds hidden ones. Unknown ids fall back to HHKungfu. */
object Sources {
    val all: List<VideoSource> by lazy { listOf(HhkSource(AppGraph.repository), MotchillWinSource()) }

    /** Not shown as tabs: motchillko.com is unreachable; kept so it can come back as a tab. */
    private val hidden: List<VideoSource> by lazy { listOf(MotchillSource()) }

    fun byId(id: String): VideoSource = (all + hidden).firstOrNull { it.id == id } ?: all.first()
}
