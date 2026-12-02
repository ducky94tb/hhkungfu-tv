@file:OptIn(UnstableApi::class)

package com.hhkungfu.tvapp.ui.player

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import com.hhkungfu.tvapp.AppGraph
import com.hhkungfu.tvapp.data.HhkRepository
import com.hhkungfu.tvapp.data.source.Sources
import com.hhkungfu.tvapp.data.source.StreamKind
import com.hhkungfu.tvapp.ui.components.requestFocusWhenReady
import com.hhkungfu.tvapp.ui.theme.Accent
import com.hhkungfu.tvapp.ui.theme.TextDim
import kotlinx.coroutines.delay
import android.view.KeyEvent as AndroidKeyEvent

private const val OverlayTimeoutMs = 5_000L
private const val SaveEveryMs = 10_000L

/** Player for sources with direct streams: ExoPlayer for HLS servers, the WebView embed player otherwise. */
@Composable
fun NativePlayerScreen(sourceId: String, slug: String, sv: Int, ep: String, onExit: () -> Unit) {
    val vm: NativePlayerViewModel = viewModel(key = "watch/$sourceId/$slug/$sv/$ep") {
        NativePlayerViewModel(Sources.byId(sourceId), slug, sv, ep, AppGraph.history, AppGraph.playerPrefs)
    }
    val context = LocalContext.current
    val player = remember {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(HhkRepository.USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(http))
            // Take audio focus: pause when another app starts playing, don't mix with it.
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                /* handleAudioFocus = */ true,
            )
            .build()
    }
    val embed = remember { EmbedController() }
    val keyCatcher = remember { FocusRequester() }
    val overlayFocus = remember { FocusRequester() }
    var overlayFocused by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf(false) }
    var activity by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }
    var playWhenReady by remember { mutableStateOf(true) }
    var subtitlesOn by remember { mutableStateOf(true) }
    var pointer by remember { mutableStateOf(false) } // remote-driven pointer for embed servers' touch-only buttons

    val server = vm.server
    val hls = server?.kind as? StreamKind.Hls
    val embedUrl = (server?.kind as? StreamKind.Embed)?.url
    // "Paused" means the viewer paused — not buffering, which also has isPlaying == false.
    val paused = hls != null && !playWhenReady && !vm.loading
    // Problems and pauses keep the controls open so the user always sees what to do next.
    val showOverlay = !pointer && (overlay || vm.message != null || paused)

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlayWhenReadyChanged(ready: Boolean, reason: Int) { playWhenReady = ready }
            override fun onPlayerError(error: PlaybackException) = vm.onPlaybackError()
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    vm.savePosition(player.duration, player.duration)
                    vm.next()?.let(vm::goTo)
                }
            }
        }
        player.addListener(listener)
        onDispose {
            if (vm.server?.kind is StreamKind.Hls) vm.savePosition(player.currentPosition, player.duration.coerceAtLeast(0))
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(embedUrl) { if (embedUrl == null) pointer = false }

    // Leaving the app (Home, another app, the update installer) pauses playback and saves the position.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (vm.server?.kind is StreamKind.Hls) vm.savePosition(player.currentPosition, player.duration.coerceAtLeast(0))
                player.pause()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // (Re)load the stream whenever the episode or server changes.
    LaunchedEffect(vm.loadToken) {
        val h = vm.server?.kind as? StreamKind.Hls
        if (h == null) {
            player.stop()
            return@LaunchedEffect
        }
        val item = MediaItem.Builder()
            .setUri(h.url)
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .apply {
                h.subtitleUrl?.let {
                    setSubtitleConfigurations(
                        listOf(
                            MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(it))
                                .setMimeType(MimeTypes.TEXT_VTT)
                                .setLanguage("vi")
                                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                .build()
                        )
                    )
                }
            }
            .build()
        player.setMediaItem(item, vm.startPositionMs)
        player.prepare()
        player.playWhenReady = true
    }

    LaunchedEffect(subtitlesOn) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesOn)
            .build()
    }

    // Progress for the overlay + periodic save of the position (resume).
    LaunchedEffect(player) {
        var sinceSave = 0L
        while (true) {
            delay(500)
            positionMs = player.currentPosition
            durationMs = player.duration.coerceAtLeast(0)
            sinceSave += 500
            if (sinceSave >= SaveEveryMs && player.isPlaying) {
                sinceSave = 0
                vm.savePosition(positionMs, durationMs)
            }
        }
    }

    fun seekBy(deltaMs: Long) {
        if (hls != null) {
            player.seekTo(seekTarget(player.currentPosition, deltaMs, player.duration.coerceAtLeast(0)))
            positionMs = player.currentPosition
        } else {
            embed.seek(forward = deltaMs > 0)
        }
    }

    fun togglePlayback() {
        if (hls != null) {
            if (player.isPlaying) player.pause() else player.play()
        } else {
            embed.togglePlayback()
        }
    }

    BackHandler {
        when {
            overlay -> overlay = false
            else -> onExit()
        }
    }

    LaunchedEffect(showOverlay, pointer) {
        if (pointer) return@LaunchedEffect // the pointer layer takes focus itself
        if (showOverlay) overlayFocus.requestFocusWhenReady({ overlayFocused }) else runCatching { keyCatcher.requestFocus() }
    }
    LaunchedEffect(overlay, activity, paused) {
        if (overlay && !paused) {
            delay(OverlayTimeoutMs)
            overlay = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown) activity++
                if (pointer || showOverlay || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val repeat = e.nativeKeyEvent.repeatCount
                when (playerKeyAction(e.key.nativeKeyCode, repeat)) {
                    PlayerKeyAction.TOGGLE_PLAYBACK -> { togglePlayback(); true }
                    PlayerKeyAction.SEEK_BACK -> { seekBy(-seekStepMs(repeat)); overlay = hls != null; true }
                    PlayerKeyAction.SEEK_FORWARD -> { seekBy(seekStepMs(repeat)); overlay = hls != null; true }
                    PlayerKeyAction.SHOW_CONTROLS -> { overlay = true; true }
                    PlayerKeyAction.NEXT_EPISODE -> { vm.next()?.let(vm::goTo); true }
                    PlayerKeyAction.PREVIOUS_EPISODE -> { vm.prev()?.let(vm::goTo); true }
                    PlayerKeyAction.CONSUME -> true
                    PlayerKeyAction.NONE -> false
                }
            },
    ) {
        if (embedUrl != null) {
            EmbedWebView(embedUrl, embed, Modifier.fillMaxSize())
            EmbedResume(embed, key = embedUrl, resumeMs = vm.startPositionMs, save = vm::savePosition, modifier = Modifier.align(Alignment.TopStart))
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        useController = false
                        isFocusable = false
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        this.player = player
                    }
                },
            )
        }
        Box(Modifier.fillMaxSize().focusRequester(keyCatcher).focusable())

        if (vm.loading) {
            Text("Đang tải ${vm.currentLabel}…", color = TextDim, fontSize = 18.sp, modifier = Modifier.align(Alignment.Center))
        }
        if (showOverlay) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
                    .padding(horizontal = 48.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    listOfNotNull(vm.title, vm.currentLabel, server?.label).joinToString("  •  "),
                    color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                )
                vm.message?.let { msg ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, color = Accent, fontSize = 16.sp)
                        Button(onClick = vm::retry) { Text("Thử lại") }
                    }
                }
                if (hls != null) {
                    ProgressBar(
                        positionMs = positionMs,
                        durationMs = durationMs,
                        playing = playing,
                        modifier = Modifier
                            .focusRequester(overlayFocus)
                            .onFocusChanged { overlayFocused = it.isFocused },
                        onSeek = { delta -> seekBy(delta) },
                        onToggle = { togglePlayback() },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val prev = vm.prev()
                    val next = vm.next()
                    Button(onClick = { prev?.let(vm::goTo) }, enabled = prev != null) { Text("⏮  Tập trước") }
                    Button(
                        onClick = { next?.let(vm::goTo) },
                        enabled = next != null,
                        modifier = if (hls == null) {
                            Modifier.focusRequester(overlayFocus).onFocusChanged { overlayFocused = it.isFocused }
                        } else Modifier,
                    ) { Text("Tập sau  ⏭") }
                    Spacer(Modifier.width(16.dp))
                    Text("Server:", color = TextDim)
                    vm.servers.forEachIndexed { i, s ->
                        val current = i == vm.serverIndex
                        Button(
                            onClick = { vm.selectServer(i, currentPositionMs = if (hls != null) player.currentPosition else 0) },
                            colors = if (current) ButtonDefaults.colors(containerColor = Accent, contentColor = Color.White)
                            else ButtonDefaults.colors(),
                        ) { Text(s.label) }
                    }
                    if (hls?.subtitleUrl != null) {
                        Spacer(Modifier.width(16.dp))
                        Button(onClick = { subtitlesOn = !subtitlesOn }) {
                            Text(if (subtitlesOn) "Phụ đề: Bật" else "Phụ đề: Tắt")
                        }
                    }
                }
                // Embed tools on their own row so the row above never overflows the screen.
                if (embedUrl != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { overlay = false; pointer = true }) { Text("🖱  Chạm màn hình") }
                        AdBlockButton(embed)
                    }
                }
            }
        }
        if (pointer && embedUrl != null) PointerLayer(embed, onExit = { pointer = false })
    }
}

/** Focusable progress bar: ←/→ seek (accelerating when held), OK play/pause. */
@Composable
private fun ProgressBar(
    positionMs: Long,
    durationMs: Long,
    playing: Boolean,
    modifier: Modifier,
    onSeek: (Long) -> Unit,
    onToggle: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                val repeat = e.nativeKeyEvent.repeatCount
                when (e.key.nativeKeyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_MEDIA_REWIND ->
                        { if (repeat % 3 == 0) onSeek(-seekStepMs(repeat)); true }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD ->
                        { if (repeat % 3 == 0) onSeek(seekStepMs(repeat)); true }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER,
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { if (repeat == 0) onToggle(); true }
                    else -> false
                }
            }
            .focusable(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (focused) 10.dp else 6.dp)
                .background(Color(0x55FFFFFF), RoundedCornerShape(5.dp))
                .then(if (focused) Modifier.border(2.dp, Color.White, RoundedCornerShape(5.dp)) else Modifier),
        ) {
            Box(Modifier.fillMaxWidth(fraction).height(if (focused) 10.dp else 6.dp).background(Accent, RoundedCornerShape(5.dp)))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (playing) "▶" else "⏸", color = Color.White, fontSize = 16.sp)
            Spacer(Modifier.width(12.dp))
            Text("${formatTime(positionMs)} / ${formatTime(durationMs)}", color = Color.White, fontSize = 16.sp)
            Spacer(Modifier.weight(1f))
            if (focused) Text("← → tua  •  giữ phím để tua nhanh  •  OK phát/dừng", color = TextDim, fontSize = 14.sp)
        }
    }
}
