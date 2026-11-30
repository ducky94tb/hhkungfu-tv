package com.hhkungfu.tvapp.ui.player

/**
 * How far one seek moves in the native player: a press is 10 s; holding the key speeds up to 30 s
 * and then 1 min steps (repeat counts from the held key; seeks fire on every 3rd repeat).
 */
fun seekStepMs(repeatCount: Int): Long = when {
    repeatCount >= 45 -> 60_000
    repeatCount >= 15 -> 30_000
    else -> 10_000
}

/** New position after a seek, kept inside the episode (1 s before the end so it doesn't finish). */
fun seekTarget(positionMs: Long, deltaMs: Long, durationMs: Long): Long {
    val target = (positionMs + deltaMs).coerceAtLeast(0)
    return if (durationMs > 0) target.coerceAtMost((durationMs - 1_000).coerceAtLeast(0)) else target
}

/** "m:ss" or "h:mm:ss". */
fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
