package com.peachystream.iptv

import com.peachystream.iptv.player.LiveChannelTapAction
import com.peachystream.iptv.player.LivePreviewPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePreviewPolicyTest {

    @Test
    fun supportsLiveMiniPreview_enablesOnlyOnTabletsAndTvsNotPhones() {
        // Phone portrait
        assertFalse(LivePreviewPolicy.supportsLiveMiniPreview(isTv = false, smallestScreenWidthDp = 390))
        // Phone rotated into landscape still has smallestScreenWidthDp < 600
        assertFalse(LivePreviewPolicy.supportsLiveMiniPreview(isTv = false, smallestScreenWidthDp = 412))
        // Tablets (portrait or landscape)
        assertTrue(LivePreviewPolicy.supportsLiveMiniPreview(isTv = false, smallestScreenWidthDp = 600))
        assertTrue(LivePreviewPolicy.supportsLiveMiniPreview(isTv = false, smallestScreenWidthDp = 800))
        // Android TV (even when reported smallest width is 540dp at 1080p)
        assertTrue(LivePreviewPolicy.supportsLiveMiniPreview(isTv = true, smallestScreenWidthDp = 540))
    }

    @Test
    fun resolveChannelTap_handlesDirectPreviewAndSecondTapFullscreen() {
        // Phones always open fullscreen immediately
        assertEquals(
            LiveChannelTapAction.OPEN_FULLSCREEN_DIRECT,
            LivePreviewPolicy.resolveChannelTap(supportsPreview = false, currentPreviewChannelId = null, tappedChannelId = 10L)
        )
        assertEquals(
            LiveChannelTapAction.OPEN_FULLSCREEN_DIRECT,
            LivePreviewPolicy.resolveChannelTap(supportsPreview = false, currentPreviewChannelId = 10L, tappedChannelId = 10L)
        )

        // Tablets & TVs: first tap starts preview, tapping a different channel switches preview
        assertEquals(
            LiveChannelTapAction.START_OR_SWITCH_PREVIEW,
            LivePreviewPolicy.resolveChannelTap(supportsPreview = true, currentPreviewChannelId = null, tappedChannelId = 10L)
        )
        assertEquals(
            LiveChannelTapAction.START_OR_SWITCH_PREVIEW,
            LivePreviewPolicy.resolveChannelTap(supportsPreview = true, currentPreviewChannelId = 10L, tappedChannelId = 20L)
        )

        // Tablets & TVs: second tap on the same channel expands seamlessly to fullscreen
        assertEquals(
            LiveChannelTapAction.EXPAND_PREVIEW_TO_FULLSCREEN,
            LivePreviewPolicy.resolveChannelTap(supportsPreview = true, currentPreviewChannelId = 10L, tappedChannelId = 10L)
        )
    }

    @Test
    fun computePreviewHeightDp_scalesForTvAndTablets() {
        assertEquals(144, LivePreviewPolicy.computePreviewHeightDp(540))
        assertEquals(168, LivePreviewPolicy.computePreviewHeightDp(700))
        assertEquals(188, LivePreviewPolicy.computePreviewHeightDp(900))
    }

    @Test
    fun formatRemainingMinutes_formatsAllRangesCleanly() {
        val now = 1_000_000L
        assertEquals("", LivePreviewPolicy.formatRemainingMinutes(now, now))
        assertEquals("", LivePreviewPolicy.formatRemainingMinutes(now, now - 60_000L))
        assertEquals("1m left", LivePreviewPolicy.formatRemainingMinutes(now, now + 20_000L))
        assertEquals("42m left", LivePreviewPolicy.formatRemainingMinutes(now, now + 42L * 60_000L))
        assertEquals("2h left", LivePreviewPolicy.formatRemainingMinutes(now, now + 120L * 60_000L))
        assertEquals("1h 25m left", LivePreviewPolicy.formatRemainingMinutes(now, now + 85L * 60_000L))
    }
}
