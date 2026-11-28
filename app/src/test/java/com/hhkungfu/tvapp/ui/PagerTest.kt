package com.hhkungfu.tvapp.ui

import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.Page
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class PagerTest {
    private fun card(slug: String) = MovieCard(slug, slug, null, "https://x/$slug", null, null)

    @Test
    fun loadsPagesInOrderAndStopsAtLastPage() = runTest {
        val requested = mutableListOf<Int>()
        val pager = Pager(this) { page ->
            requested += page
            when (page) {
                1 -> Page(listOf(card("a"), card("b")), hasNextPage = true)
                2 -> Page(listOf(card("c")), hasNextPage = false)
                else -> error("page $page should never be requested")
            }
        }
        pager.loadMore(); advanceUntilIdle()
        pager.loadMore(); advanceUntilIdle()
        pager.loadMore(); advanceUntilIdle()
        assertEquals(listOf(1, 2), requested)
        assertEquals(listOf("a", "b", "c"), pager.items.map { it.slug })
        assertFalse(pager.hasNext)
    }

    @Test
    fun stopsWhenAPageBringsNothingNew() = runTest {
        var calls = 0
        val pager = Pager(this) { calls++; Page(listOf(card("a")), hasNextPage = true) }
        repeat(4) { pager.loadMore(); advanceUntilIdle() }
        assertEquals(2, calls)
        assertEquals(listOf("a"), pager.items.map { it.slug })
        assertFalse(pager.hasNext)
    }

    @Test
    fun ignoresLoadMoreWhileLoading() = runTest {
        var calls = 0
        val pager = Pager(this) { calls++; Page(listOf(card("p$calls")), hasNextPage = true) }
        pager.loadMore(); pager.loadMore()
        advanceUntilIdle()
        assertEquals(1, calls)
    }

    @Test
    fun errorIsReportedAndRetryWorks() = runTest {
        var fail = true
        val pager = Pager(this) { if (fail) throw IOException("down") else Page(listOf(card("a")), false) }
        pager.loadMore(); advanceUntilIdle()
        assertNotNull(pager.error)
        assertTrue(pager.items.isEmpty())
        fail = false
        pager.loadMore(); advanceUntilIdle()
        assertNull(pager.error)
        assertEquals(listOf("a"), pager.items.map { it.slug })
        assertTrue(pager.loaded)
    }
}

