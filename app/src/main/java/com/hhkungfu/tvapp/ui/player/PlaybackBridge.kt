package com.hhkungfu.tvapp.ui.player

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class PlaybackReport(val positionMs: Long, val durationMs: Long, val paused: Boolean)

/**
 * Talks to the video inside an embed player's iframe (cross-origin, so the app can't read it directly):
 * [SCRIPT] is injected at document start into frames of [ORIGINS] (androidx.webkit), reports the
 * playing position through [JS_OBJECT] every 2 s and applies "seek:<seconds>" commands from the app.
 * Only videos longer than 2 minutes count, so pre-roll ads are never reported or seeked.
 */
object PlaybackBridge {
    const val JS_OBJECT = "PhimTVBridge"

    /** Motchill only: streamfree.vip (HHKungfu) treats injected scripts as developer tools and stops playback. */
    val ORIGINS = setOf("https://a.motchill.win", "https://*.motchill.win")

    val SCRIPT = """
(function () {
  if (window.__phimtvBridge) return; window.__phimtvBridge = true;
  var bridge = window.$JS_OBJECT; if (!bridge) return;
  var pending = null;
  function main() {
    var best = null, vs = document.querySelectorAll('video');
    for (var i = 0; i < vs.length; i++) { var d = vs[i].duration; if (isFinite(d) && d > 120 && (!best || d > best.duration)) best = vs[i]; }
    return best;
  }
  function apply() {
    var v = main();
    if (pending !== null && v && v.readyState >= 1 && v.duration > pending + 5) {
      try { v.currentTime = pending; pending = null; } catch (e) {}
    }
  }
  bridge.onmessage = function (ev) {
    var m = String(ev.data);
    if (m.indexOf('seek:') === 0) { var t = parseFloat(m.substring(5)); if (t > 0) { pending = t; apply(); } }
  };
  setInterval(function () {
    apply();
    var v = main();
    if (v && !isNaN(v.currentTime)) bridge.postMessage(JSON.stringify({ t: v.currentTime, d: v.duration, p: v.paused }));
  }, 2000);
})();
""".trimIndent()

    @Serializable
    private data class Msg(val t: Double? = null, val d: Double? = null, val p: Boolean = false)

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    fun parse(message: String): PlaybackReport? {
        val m = runCatching { json.decodeFromString(Msg.serializer(), message) }.getOrNull() ?: return null
        val t = m.t?.takeIf { it.isFinite() && it >= 0 } ?: return null
        val d = m.d?.takeIf { it.isFinite() && it > 0 } ?: 0.0
        return PlaybackReport((t * 1000).toLong(), (d * 1000).toLong(), m.p)
    }

    fun seekCommand(positionMs: Long): String = "seek:" + (positionMs / 1000.0).toString().removeSuffix(".0")
}

/** Saves reported positions to history at most every 10 s, plus the last one on [flush] (exit, Home). */
class PositionSaver(private val save: (positionMs: Long, durationMs: Long) -> Unit) {
    private var last: PlaybackReport? = null
    private var lastSaved: PlaybackReport? = null
    private var lastSaveAt = Long.MIN_VALUE

    fun report(r: PlaybackReport, nowMs: Long = System.currentTimeMillis()) {
        last = r
        if (lastSaveAt == Long.MIN_VALUE || nowMs - lastSaveAt >= 10_000) {
            lastSaveAt = nowMs
            write(r)
        }
    }

    fun flush() { last?.takeIf { it != lastSaved }?.let(::write) }

    private fun write(r: PlaybackReport) {
        lastSaved = r
        save(r.positionMs, r.durationMs)
    }
}
