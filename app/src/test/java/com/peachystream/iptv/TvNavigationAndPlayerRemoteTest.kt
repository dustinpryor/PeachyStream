package com.peachystream.iptv

import com.peachystream.iptv.player.LivePreviewPolicy
import com.peachystream.iptv.player.PlayerRemoteAction
import com.peachystream.iptv.player.PlayerRemoteControl
import com.peachystream.iptv.ui.components.DialogSelectKeyDecision
import com.peachystream.iptv.ui.components.DialogSelectKeyGuard
import com.peachystream.iptv.ui.components.LiveTvBackAction
import com.peachystream.iptv.ui.components.SettingsBackAction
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
        assertTrue(TvRemoteKeyPolicy.TV_LONG_PRESS_TIMEOUT_MS >= 800L)
    }

    @Test
    fun liveTvBackAction_stepsFromGuideToCategoriesToMainMenu() {
        // Scrolling channels in EPG grid -> Back focuses Categories sidebar
        assertEquals(
            LiveTvBackAction.FOCUS_CATEGORIES,
            TvRemoteKeyPolicy.resolveLiveTvBackAction(
                isTv = true,
                isGuideFocused = true,
                isCategoriesFocused = false,
                hasMainMenuRail = true
            )
        )
        // Focused on Categories sidebar -> Back focuses Main Menu rail
        assertEquals(
            LiveTvBackAction.FOCUS_MAIN_MENU,
            TvRemoteKeyPolicy.resolveLiveTvBackAction(
                isTv = true,
                isGuideFocused = false,
                isCategoriesFocused = true,
                hasMainMenuRail = true
            )
        )
        // Already on Main Menu rail -> default system Back
        assertEquals(
            LiveTvBackAction.PASS_THROUGH,
            TvRemoteKeyPolicy.resolveLiveTvBackAction(
                isTv = true,
                isGuideFocused = false,
                isCategoriesFocused = false,
                hasMainMenuRail = true
            )
        )
        // Phone / tablet -> default system Back
        assertEquals(
            LiveTvBackAction.PASS_THROUGH,
            TvRemoteKeyPolicy.resolveLiveTvBackAction(
                isTv = false,
                isGuideFocused = true,
                isCategoriesFocused = false,
                hasMainMenuRail = false
            )
        )
    }

    @Test
    fun settingsBackAction_stepsCleanlyOnPhoneAndTv() {
        // Phone inside sub-page -> Back pops to Settings hub
        assertEquals(
            SettingsBackAction.POP_SUBPAGE,
            TvRemoteKeyPolicy.resolveSettingsBackAction(
                isTv = false,
                useTwoPane = false,
                isDetailFocused = true,
                hasSelectedMobilePage = true
            )
        )
        // Phone on Settings hub -> default system Back
        assertEquals(
            SettingsBackAction.PASS_THROUGH,
            TvRemoteKeyPolicy.resolveSettingsBackAction(
                isTv = false,
                useTwoPane = false,
                isDetailFocused = false,
                hasSelectedMobilePage = false
            )
        )
        // TV two-pane with detail pane focused -> Back focuses category sidebar
        assertEquals(
            SettingsBackAction.FOCUS_CATEGORY_LIST,
            TvRemoteKeyPolicy.resolveSettingsBackAction(
                isTv = true,
                useTwoPane = true,
                isDetailFocused = true,
                hasSelectedMobilePage = false
            )
        )
        // TV two-pane already on category sidebar -> pass through to MainActivity rail BackHandler
        assertEquals(
            SettingsBackAction.PASS_THROUGH,
            TvRemoteKeyPolicy.resolveSettingsBackAction(
                isTv = true,
                useTwoPane = true,
                isDetailFocused = false,
                hasSelectedMobilePage = false
            )
        )
        // Tablet two-pane (non-TV) -> default system Back
        assertEquals(
            SettingsBackAction.PASS_THROUGH,
            TvRemoteKeyPolicy.resolveSettingsBackAction(
                isTv = false,
                useTwoPane = true,
                isDetailFocused = true,
                hasSelectedMobilePage = false
            )
        )
    }

    @Test
    fun dialogSelectKeyGuard_swallowsHeldRepeatsAndReleaseThenAllowsFreshSelect() {
        val guard = DialogSelectKeyGuard(openedAtMs = 1_000L, guardWindowMs = 350L)

        // Held repeat KeyDown events from opening the popup must be ignored
        assertEquals(
            DialogSelectKeyDecision.CONSUME_IGNORE,
            guard.onKeyEvent(TvRemoteKeyPolicy.KEYCODE_DPAD_CENTER, isKeyDown = true, isKeyUp = false, repeatCount = 4, nowMs = 1_060L)
        )
        assertEquals(
            DialogSelectKeyDecision.CONSUME_IGNORE,
            guard.onKeyEvent(TvRemoteKeyPolicy.KEYCODE_DPAD_CENTER, isKeyDown = true, isKeyUp = false, repeatCount = 5, nowMs = 1_120L)
        )
        // Releasing the long-press Select/OK button must NOT click the first option
        assertEquals(
            DialogSelectKeyDecision.CONSUME_IGNORE,
            guard.onKeyEvent(TvRemoteKeyPolicy.KEYCODE_DPAD_CENTER, isKeyDown = false, isKeyUp = true, repeatCount = 0, nowMs = 1_450L)
        )
        // Bounced fresh KeyDown within the opening grace window must also be ignored
        assertEquals(
            DialogSelectKeyDecision.CONSUME_IGNORE,
            guard.onKeyEvent(TvRemoteKeyPolicy.KEYCODE_DPAD_CENTER, isKeyDown = true, isKeyUp = false, repeatCount = 0, nowMs = 1_200L)
        )
        // D-pad Down passes through immediately so the user can browse options
        assertEquals(
            DialogSelectKeyDecision.PASS_THROUGH,
            guard.onKeyEvent(PlayerRemoteControl.KEYCODE_DPAD_DOWN, isKeyDown = true, isKeyUp = false, repeatCount = 0, nowMs = 1_500L)
        )
        // Deliberate fresh Select/OK press + release after grace window passes through cleanly
        assertEquals(
            DialogSelectKeyDecision.PASS_THROUGH,
            guard.onKeyEvent(TvRemoteKeyPolicy.KEYCODE_DPAD_CENTER, isKeyDown = true, isKeyUp = false, repeatCount = 0, nowMs = 1_800L)
        )
        assertEquals(
            DialogSelectKeyDecision.PASS_THROUGH,
            guard.onKeyEvent(TvRemoteKeyPolicy.KEYCODE_DPAD_CENTER, isKeyDown = false, isKeyUp = true, repeatCount = 0, nowMs = 1_880L)
        )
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
