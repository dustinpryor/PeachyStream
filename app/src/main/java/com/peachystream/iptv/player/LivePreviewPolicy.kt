package com.peachystream.iptv.player

enum class LiveChannelTapAction {
    OPEN_FULLSCREEN_DIRECT,
    START_OR_SWITCH_PREVIEW,
    EXPAND_PREVIEW_TO_FULLSCREEN
}

object LivePreviewPolicy {
    const val TABLET_MIN_SMALLEST_WIDTH_DP = 600

    /**
     * Enables the top mini preview only on Android TVs and tablets (smallestScreenWidthDp >= 600),
     * preventing phones rotated into landscape from showing the mini preview layout.
     */
    fun supportsLiveMiniPreview(isTv: Boolean, smallestScreenWidthDp: Int): Boolean {
        return isTv || smallestScreenWidthDp >= TABLET_MIN_SMALLEST_WIDTH_DP
    }

    /**
     * Defaults Android TV devices to the scrollable timeline EPG grid while keeping phones
     * and tablets on channel cards unless overridden in settings.
     */
    fun defaultLiveViewMode(isTv: Boolean): String = if (isTv) "GRID" else "CARDS"

    fun resolveChannelTap(
        supportsPreview: Boolean,
        currentPreviewChannelId: Long?,
        tappedChannelId: Long
    ): LiveChannelTapAction {
        if (!supportsPreview) return LiveChannelTapAction.OPEN_FULLSCREEN_DIRECT
        return if (currentPreviewChannelId != null && currentPreviewChannelId == tappedChannelId) {
            LiveChannelTapAction.EXPAND_PREVIEW_TO_FULLSCREEN
        } else {
            LiveChannelTapAction.START_OR_SWITCH_PREVIEW
        }
    }

    /**
     * Sizes the top preview panel compactly on 540dp-tall 1080p Android TVs so 4-5 guide rows
     * stay visible beneath it, while giving taller tablets a slightly larger preview viewport.
     */
    fun computePreviewHeightDp(screenHeightDp: Int): Int = when {
        screenHeightDp < 620 -> 144
        screenHeightDp < 780 -> 168
        else -> 188
    }

    fun formatRemainingMinutes(nowMs: Long, endTimeMs: Long): String {
        if (endTimeMs <= nowMs) return ""
        val totalMinutes = ((endTimeMs - nowMs) / 60_000L).coerceAtLeast(1L)
        if (totalMinutes < 60L) {
            return "${totalMinutes}m left"
        }
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (mins == 0L) "${hours}h left" else "${hours}h ${mins}m left"
    }
}
