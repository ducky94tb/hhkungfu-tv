package com.hhkungfu.tvapp.data.source

import com.hhkungfu.tvapp.data.HhkRepository
import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.Page
import com.hhkungfu.tvapp.data.Section

/** hhkungfu.ee — plays in its own embed player (PlayerScreen with PlayerType servers). */
class HhkSource(private val repo: HhkRepository) : VideoSource {
    override val id = ID
    override val name = "HHKungfu"
    override val sections = Section.entries.map { SourceSection(it.name, it.title) }

    override suspend fun list(sectionId: String, page: Int): Page<MovieCard> = repo.list(Section.valueOf(sectionId), page)
    override suspend fun search(query: String, page: Int) = repo.search(query, page)
    override suspend fun detail(slug: String): MovieDetail = repo.detail(slug)
    override suspend fun servers(slug: String, ep: String): List<StreamServer> = emptyList()

    companion object {
        const val ID = "hhk"
    }
}
