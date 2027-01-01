package com.peachystream.iptv

import com.peachystream.iptv.player.LivePreviewPolicy
import com.peachystream.iptv.player.PlayerRemoteAction
import com.peachystream.iptv.player.PlayerRemoteControl
import com.peachystream.iptv.ui.components.TvRemoteKeyPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvNavigationAndPlayerRemoteTest {

    @Test
    fun defaultLiveViewMode_usesGridOnTvAndCardsOnMobileTablet() {
        assertEquals("GRID", LivePreviewPolicy.defaultLiveViewMode(isTv = true))
        assertEquals("CARDS", LivePreviewPolicy.defaultLiveViewMode(isTv = false))
    }

    @Test
    fun tvRemoteKeyPolicy_classifiesSelectAndMenuKeys() {
        assertTrue(TvRemoteKeyPolicy.isSelectKeyCode(TvRemoteKeyPolicy.KEYCODE_DPAD_CENTER))
        assertTrue(TvRemoteKeyPolicy.isSelectKeyCode(TvRemoteKeyPolicy.KEYCODE_ENTER))
        assertTrue(TvRemoteKeyPolicy.isSelectKeyCode(TvRemoteKeyPolicy.KEYCODE_NUMPAD_ENTER))
        assertTrue(TvRemoteKeyPolicy.isSelectKeyCode(TvRemoteKeyPolicy.KEYCODE_BUTTON_A))
        assertFalse(TvRemoteKeyPolicy.isSelectKeyCode(PlayerRemoteControl.KEYCODE_DPAD_LEFT))

        assertTrue(TvRemoteKeyPolicy.isContextMenuKeyCode(TvRemoteKeyPolicy.KEYCODE_MENU))
        assertFalse(TvRemoteKeyPolicy.isContextMenuKeyCode(TvRemoteKeyPolicy.KEYCODE_DPAD_CENTER))
    }

    @Test
    fun playerRemote_liveHiddenControls_mapsDirectionalShortcuts() {
        assertEquals(
            PlayerRemoteAction.ZAP_PREV_CHANNEL,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_UP,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.ZAP_NEXT_CHANNEL,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_DOWN,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.OPEN_MINI_EPG,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_LEFT,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.SWITCH_LAST_CHANNEL,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_RIGHT,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.SHOW_CONTROLS,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_CENTER,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.SHOW_CONTROLS,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_ENTER,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
    }

    @Test
    fun playerRemote_liveControlsVisible_passesDpadToUiForAudioAndSubtitles() {
        val dpadKeys = listOf(
            PlayerRemoteControl.KEYCODE_DPAD_UP,
            PlayerRemoteControl.KEYCODE_DPAD_DOWN,
            PlayerRemoteControl.KEYCODE_DPAD_LEFT,
            PlayerRemoteControl.KEYCODE_DPAD_RIGHT,
            PlayerRemoteControl.KEYCODE_DPAD_CENTER,
            PlayerRemoteControl.KEYCODE_ENTER,
            PlayerRemoteControl.KEYCODE_NUMPAD_ENTER
        )
        for (key in dpadKeys) {
            assertEquals(
                "Expected key $key to pass to UI when controls are visible",
                PlayerRemoteAction.PASS_TO_UI,
                PlayerRemoteControl.resolveKeyDown(
                    keyCode = key,
                    isLive = true, isCatchup = false, isInPip = false,
                    showControls = true, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
                )
            )
        }
        assertEquals(
            PlayerRemoteAction.ZAP_PREV_CHANNEL,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_CHANNEL_UP,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = true, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.ZAP_NEXT_CHANNEL,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_CHANNEL_DOWN,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = true, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
    }

    @Test
    fun playerRemote_miniEpgAndTrackDialog_handleNavigationProperly() {
        assertEquals(
            PlayerRemoteAction.CLOSE_MINI_EPG,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_RIGHT,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = true, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.PASS_TO_UI,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_UP,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = true, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.PASS_TO_UI,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_DOWN,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = true, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.PASS_TO_UI,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_CENTER,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = true, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.PASS_TO_UI,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_RIGHT,
                isLive = true, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = true, hasTrackDialog = true, hasActiveSkipSegment = false
            )
        )
    }

    @Test
    fun playerRemote_vodHiddenControls_handlesSeekAndSkip() {
        assertEquals(
            PlayerRemoteAction.SEEK_BACK_10S,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_LEFT,
                isLive = false, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.SEEK_FORWARD_10S,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_RIGHT,
                isLive = false, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
        assertEquals(
            PlayerRemoteAction.SKIP_ACTIVE_SEGMENT,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_CENTER,
                isLive = false, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = true
            )
        )
        assertEquals(
            PlayerRemoteAction.SHOW_CONTROLS,
            PlayerRemoteControl.resolveKeyDown(
                keyCode = PlayerRemoteControl.KEYCODE_DPAD_CENTER,
                isLive = false, isCatchup = false, isInPip = false,
                showControls = false, showMiniEpg = false, hasTrackDialog = false, hasActiveSkipSegment = false
            )
        )
    }
}
