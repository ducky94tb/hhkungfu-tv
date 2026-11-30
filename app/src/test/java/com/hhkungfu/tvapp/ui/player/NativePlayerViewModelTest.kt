package com.hhkungfu.tvapp.ui.player

import com.hhkungfu.tvapp.data.Episode
import com.hhkungfu.tvapp.data.HistoryCodec
import com.hhkungfu.tvapp.data.HistoryEntry
import com.hhkungfu.tvapp.data.HistoryStorage
import com.hhkungfu.tvapp.data.MovieCard
import com.hhkungfu.tvapp.data.MovieDetail
import com.hhkungfu.tvapp.data.Page
import com.hhkungfu.tvapp.data.ServerChoice
import com.hhkungfu.tvapp.data.Track
import com.hhkungfu.tvapp.data.source.SourceSection
import com.hhkungfu.tvapp.data.source.StreamKind
import com.hhkungfu.tvapp.data.source.StreamServer
import com.hhkungfu.tvapp.data.source.VideoSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class NativePlayerViewModelTest {
    private val hls = StreamServer("VIP #1", StreamKind.Hls("https://x/a.m3u8", null))
    private val embed = StreamServer("VIP #3", StreamKind.Embed("https://x/e"))
    private val eps = listOf(Episode("Tập 02", "tap-02-sv-0"), Episode("Tập 01", "tap-01-sv-0"))

    private class FakeSource(val serversFor: (String) -> List<StreamServer>) : VideoSource {
        override val id = "motchill"
        override val name = "Motchill"
        override val sections = emptyList<SourceSection>()
        var failServersFor: String? = null
        override suspend fun list(sectionId: String, page: Int) = Page<MovieCard>(emptyList(), false)
        override suspend fun search(query: String, page: Int) = Page<MovieCard>(emptyList(), false)
        override suspend fun detail(slug: String) = MovieDetail(
            0, slug, "Phim", null, "https://x/p.webp", emptyList(), null, null, "",
            listOf(Track("Vietsub", 0, listOf(Episode("Tập 02", "tap-02-sv-0"), Episode("Tập 01", "tap-01-sv-0")))),
        )
        override suspend fun servers(slug: String, ep: String): List<StreamServer> {
            if (ep == failServersFor) throw IOException("down")
            return serversFor(ep)
        }
    }

    private class MemHistory(var list: List<HistoryEntry> = emptyList()) : HistoryStorage {
        override fun all() = list
        override fun get(source: String, slug: String) = list.firstOrNull { it.source == source && it.slug == slug }
        override fun save(e: HistoryEntry) { list = HistoryCodec.upsert(list, e) }
    }

    private class MemServers(var label: String? = null) : ServerChoice {
        override fun serverLabel(sourceId: String) = label
        override fun setServerLabel(sourceId: String, label: String) { this.label = label }
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun saved(ep: String, pos: Long) =
        HistoryEntry("s", "Phim", "p", ep, "x", 0, 1, source = "motchill", positionMs = pos)

    @Test fun retryAfterErrorResumesWhereTheViewerWas() {
        val history = MemHistory(listOf(saved("tap-01-sv-0", 600_000)))
        val vm = NativePlayerViewModel(FakeSource { listOf(hls) }, "s", 0, "tap-01-sv-0", history, MemServers())
        assertEquals(600_000L, vm.startPositionMs)
        vm.savePosition(2_400_000, 5_000_000)
        vm.onPlaybackError()
        vm.retry()
        assertEquals(2_400_000L, vm.startPositionMs)
        assertEquals(2_400_000L, history.get("motchill", "s")!!.positionMs)
    }

    @Test fun switchingServerContinuesFromTheCurrentPosition() {
        val vm = NativePlayerViewModel(FakeSource { listOf(hls, StreamServer("VIP #5", StreamKind.Hls("https://y/b.m3u8", null))) },
            "s", 0, "tap-01-sv-0", MemHistory(), MemServers())
        vm.selectServer(1, currentPositionMs = 1_234_000)
        assertEquals(1, vm.serverIndex)
        assertEquals(1_234_000L, vm.startPositionMs)
    }

    @Test fun failedEpisodeChangeStopsTheOldStream() {
        val source = FakeSource { listOf(hls) }
        val vm = NativePlayerViewModel(source, "s", 0, "tap-01-sv-0", MemHistory(), MemServers())
        val tokenBefore = vm.loadToken
        source.failServersFor = "tap-02-sv-0"
        vm.goTo(eps[0])
        assertTrue(vm.servers.isEmpty())
        assertNull(vm.server)
        assertTrue(vm.loadToken > tokenBefore) // screen reloads → stops the old stream
        assertTrue(vm.message != null)
    }

    @Test fun embedChoiceIsNotRememberedButHlsIs() {
        val prefs = MemServers()
        val vm = NativePlayerViewModel(FakeSource { listOf(hls, embed) }, "s", 0, "tap-01-sv-0", MemHistory(), prefs)
        vm.selectServer(1, currentPositionMs = 0)
        assertNull(prefs.label)
        vm.selectServer(0, currentPositionMs = 0)
        assertEquals("VIP #1", prefs.label)
    }

    @Test fun playsTheServerOfTheChosenTrack() {
        val vi = StreamServer("Vietsub", StreamKind.Embed("https://x/vi"))
        val tm = StreamServer("Thuyết Minh", StreamKind.Embed("https://x/tm"))
        val source = object : VideoSource by FakeSource({ listOf(vi, tm) }) {
            override suspend fun detail(slug: String) = MovieDetail(
                0, slug, "Phim", null, "", emptyList(), null, null, "",
                listOf(Track("Vietsub", 0, eps), Track("Thuyết Minh", 1, eps)),
            )
        }
        val vm = NativePlayerViewModel(source, "s", 1, "tap-01-sv-0", MemHistory(), MemServers())
        assertEquals("Thuyết Minh", vm.server!!.label)
    }
}
