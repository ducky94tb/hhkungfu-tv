package com.hhkungfu.tvapp.ui.player

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.hhkungfu.tvapp.AppGraph
import java.io.ByteArrayInputStream
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.hhkungfu.tvapp.data.Urls

/** Holder so the screen can send a tap into the WebView without the WebView owning focus. */
class EmbedController {
    internal var webView: WebView? = null

    /** Whether the current embed has been tapped once (started, and the player inside has focus). */
    internal var started = false

    /** The embed page finished loading; a tap before that hits an empty page and must not count. */
    internal var pageReady = false

    /** Host of the embed page: ad-filter rules with "third-party"/"domain=" are judged against it. */
    @Volatile internal var pageHost: String = ""

    /** Requests blocked by the ad blocker on the current page. */
    var blocked by mutableIntStateOf(0)
        internal set

    /** Reloads the embed (e.g. after turning ad blocking on or off). */
    fun reload() {
        val v = webView ?: return
        v.tag = null
        reloadRequest?.invoke(v)
    }

    internal var reloadRequest: ((WebView) -> Unit)? = null

    /** Position reports from the video inside the embed (see [PlaybackBridge]); null if unsupported. */
    var onReport: ((PlaybackReport) -> Unit)? = null

    /** Called once when a requested resume seek has been sent to the player. */
    var onResumeSent: ((Long) -> Unit)? = null

    private var replyProxy: JavaScriptReplyProxy? = null
    private var pendingSeekMs = 0L

    /** Seeks the embed's video to [positionMs] as soon as it reports in (it may still be loading). */
    fun resumeAt(positionMs: Long) {
        pendingSeekMs = positionMs
        sendPendingSeek()
    }

    internal fun onBridgeMessage(message: String, proxy: JavaScriptReplyProxy) {
        replyProxy = proxy
        val r = PlaybackBridge.parse(message) ?: return
        if (r.durationMs > 120_000) sendPendingSeek()
        onReport?.invoke(r)
    }

    internal fun resetBridge() {
        replyProxy = null
    }

    private fun sendPendingSeek() {
        val proxy = replyProxy ?: return
        val ms = pendingSeekMs.takeIf { it > 0 } ?: return
        pendingSeekMs = 0
        runCatching { proxy.postMessage(PlaybackBridge.seekCommand(ms)) }
        onResumeSent?.invoke(ms)
    }

    /**
     * OK on the remote. The first press taps the player to start it; JW Player on a touch device
     * only shows its controls on later taps, so afterwards Space (its play/pause shortcut) is sent.
     */
    fun togglePlayback() {
        if (!started) {
            tapCenter()
            started = pageReady
        } else {
            sendKey(KeyEvent.KEYCODE_SPACE)
        }
    }

    /**
     * Left/Right on the remote: JW Player seeks with the arrow keys once it has focus. If the video was
     * never tapped yet, tap first (that starts it and gives the player focus) and seek from the next press.
     */
    fun seek(forward: Boolean) {
        if (!started) {
            tapCenter()
            started = pageReady
            return
        }
        repeat(SEEK_KEY_PRESSES) { sendKey(if (forward) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT) }
    }

    private fun sendKey(code: Int) {
        val v = webView ?: return
        val t = SystemClock.uptimeMillis()
        v.dispatchKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
        v.dispatchKeyEvent(KeyEvent(t, t + 50, KeyEvent.ACTION_UP, code, 0))
    }

    /** Simulates a finger tap in the middle of the player (play/pause in the embed player). */
    fun tapCenter() {
        val v = webView ?: return
        tapAt(v.width / 2f, v.height / 2f)
    }

    /** Simulates a finger tap at ([x], [y]) in WebView pixels (pointer mode). */
    fun tapAt(x: Float, y: Float) {
        val v = webView ?: return
        val t = SystemClock.uptimeMillis()
        // Chromium ignores touch events without a touchscreen source / finger tool type.
        val props = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_FINGER })
        fun event(action: Int, time: Long): MotionEvent {
            val coords = arrayOf(MotionEvent.PointerCoords().apply { this.x = x; this.y = y; pressure = 1f; size = 1f })
            return MotionEvent.obtain(t, time, action, 1, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        }
        val down = event(MotionEvent.ACTION_DOWN, t)
        v.dispatchTouchEvent(down)
        down.recycle()
        v.postDelayed({
            val up = event(MotionEvent.ACTION_UP, SystemClock.uptimeMillis())
            v.dispatchTouchEvent(up)
            up.recycle()
        }, 60)
    }
}

/**
 * Wraps the embed URL in an iframe whose document lives at the site's origin, so the embed host
 * sees hhkungfu.ee as referrer (as it does on the site). Only the embed is ever loaded; any attempt
 * to navigate the top frame (ads, redirects) is blocked and popups are disabled.
 */
internal fun embedHtml(embedUrl: String): String {
    val src = embedUrl.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;")
    return """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>html,body{margin:0;padding:0;width:100%;height:100%;background:#000;overflow:hidden}iframe{position:fixed;top:0;left:0;border:0;width:100%;height:100%;display:block}</style>
</head><body><iframe src="$src" referrerpolicy="unsafe-url" allow="autoplay; fullscreen; encrypted-media" allowfullscreen scrolling="no"></iframe></body></html>"""
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmbedWebView(embedUrl: String?, controller: EmbedController, modifier: Modifier = Modifier) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                // AndroidView defaults to WRAP_CONTENT, which gives the page a 0px-high viewport.
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setBackgroundColor(Color.BLACK)
                isFocusable = false
                isFocusableInTouchMode = false
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(false)
                webViewClient = object : WebViewClient() {
                    // Ad blocking (Adblock Plus filter lists): answer blocked requests with an empty 204.
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                        if (request.isForMainFrame) return null
                        val url = request.url.toString()
                        val accept = request.requestHeaders["Accept"] ?: request.requestHeaders["accept"]
                        if (!AppGraph.adBlocker.shouldBlock(url, controller.pageHost, accept)) return null
                        view.post { controller.blocked++ }
                        return WebResourceResponse("text/plain", "utf-8", 204, "No Content", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                    }

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                        request.isForMainFrame

                    @Deprecated("Deprecated in Java")
                    override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean = true
                }
                webChromeClient = object : WebChromeClient() {
                    // Avoid the grey "play" placeholder Android draws before a <video> has frames.
                    override fun getDefaultVideoPoster(): Bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                        if (newProgress >= 100) controller.pageReady = true
                    }
                }
                // Resume support: a small script inside the player iframe reports the position and accepts seeks.
                if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) &&
                    WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
                ) {
                    runCatching {
                        WebViewCompat.addWebMessageListener(this, PlaybackBridge.JS_OBJECT, PlaybackBridge.ORIGINS) { _, message, _, _, proxy ->
                            message.data?.let { controller.onBridgeMessage(it, proxy) }
                        }
                        WebViewCompat.addDocumentStartJavaScript(this, PlaybackBridge.SCRIPT, PlaybackBridge.ORIGINS)
                    }
                }
                controller.webView = this
            }
        },
        update = { view ->
            val wanted = embedUrl
            controller.reloadRequest = { v ->
                v.tag = wanted
                controller.resetBridge()
                controller.started = false
                controller.pageReady = false
                controller.blocked = 0
                if (wanted != null) v.loadDataWithBaseURL(Urls.BASE + "/", embedHtml(wanted), "text/html", "utf-8", null)
            }
            if (view.tag != wanted) {
                view.tag = wanted
                controller.resetBridge()
                controller.pageHost = wanted?.let { android.net.Uri.parse(it).host.orEmpty() }.orEmpty()
                controller.blocked = 0
                controller.started = false
                controller.pageReady = false
                if (wanted == null) view.loadUrl("about:blank")
                else view.loadDataWithBaseURL(Urls.BASE + "/", embedHtml(wanted), "text/html", "utf-8", null)
            }
        },
        onRelease = { view ->
            controller.webView = null
            view.stopLoading()
            view.destroy()
        },
    )
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> controller.webView?.onPause()
                Lifecycle.Event.ON_RESUME -> controller.webView?.onResume()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}
