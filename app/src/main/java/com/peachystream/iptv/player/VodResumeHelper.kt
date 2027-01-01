package com.peachystream.iptv.player

/**
 * Consistent resume-point rules shared by Movies, Series Episodes, Quick Actions, and PlayerActivity.
 */
object VodResumeHelper {
    const val MIN_RESUME_MS = 5_000L
    private const val MIN_DURATION_FOR_COMPLETION_MS = 60_000L
    private const val COMPLETION_FRACTION = 0.95f
    private const val COMPLETION_TAIL_MS = 15_000L

    /**
     * Returns the position to resume from, or 0L if playback hasn't reached [MIN_RESUME_MS]
     * or has essentially finished (>= 95% watched or within the final 15 seconds).
     */
    fun effectiveResumeMs(positionMs: Long, durationMs: Long): Long {
        if (positionMs < MIN_RESUME_MS) return 0L
        if (durationMs >= MIN_DURATION_FOR_COMPLETION_MS) {
            val fraction = positionMs.toFloat() / durationMs.toFloat()
            if (fraction >= COMPLETION_FRACTION || (durationMs - positionMs) <= COMPLETION_TAIL_MS) {
                return 0L
            }
        }
        return positionMs
    }

    fun hasResumableProgress(positionMs: Long, durationMs: Long): Boolean {
        return effectiveResumeMs(positionMs, durationMs) > 0L
    }

    fun progressFraction(positionMs: Long, durationMs: Long): Float {
        if (positionMs <= 0L || durationMs <= 0L) return 0f
        return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun formatTimestamp(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hrs = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%02d:%02d".format(mins, secs)
    }
}
