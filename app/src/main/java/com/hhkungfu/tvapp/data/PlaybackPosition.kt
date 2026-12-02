package com.hhkungfu.tvapp.data

/** Resume only when the viewer got past the first 30 s; otherwise start from the beginning. */
fun resumePositionMs(savedMs: Long): Long = if (savedMs >= 30_000) savedMs else 0

/** A position within the last minute counts as finished, so the next open starts at 0. */
fun positionToSave(posMs: Long, durationMs: Long): Long =
    if (durationMs > 0 && posMs >= durationMs - 60_000) 0 else posMs.coerceAtLeast(0)

/** Position saved in [entry] if it is for episode [ep] (resume applies to the same episode only). */
fun savedPositionFor(entry: HistoryEntry?, ep: String): Long = entry?.takeIf { it.ep == ep }?.positionMs ?: 0
