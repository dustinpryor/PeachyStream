package com.peachystream.iptv.player

enum class PlayerRemoteAction {
    PASS_TO_UI,
    SHOW_CONTROLS,
    HIDE_CONTROLS,
    OPEN_MINI_EPG,
    CLOSE_MINI_EPG,
    ZAP_PREV_CHANNEL,
    ZAP_NEXT_CHANNEL,
    SWITCH_LAST_CHANNEL,
    TOGGLE_PLAY_PAUSE,
    SKIP_ACTIVE_SEGMENT,
    SEEK_BACK_10S,
    SEEK_FORWARD_10S
}

/**
 * Pure key-down state machine for TV remote navigation inside [PlayerActivity].
 * Uses mirror constants of Android `KeyEvent.KEYCODE_*` values so JVM unit tests run without
 * Android runtime mocks.
 */
object PlayerRemoteControl {
    const val KEYCODE_DPAD_UP = 19
    const val KEYCODE_DPAD_DOWN = 20
    const val KEYCODE_DPAD_LEFT = 21
    const val KEYCODE_DPAD_RIGHT = 22
    const val KEYCODE_DPAD_CENTER = 23
    const val KEYCODE_ENTER = 66
    const val KEYCODE_MEDIA_PLAY_PAUSE = 85
    const val KEYCODE_NUMPAD_ENTER = 160
    const val KEYCODE_CHANNEL_UP = 166
    const val KEYCODE_CHANNEL_DOWN = 167

    fun resolveKeyDown(
        keyCode: Int,
        isLive: Boolean,
        isCatchup: Boolean,
        isInPip: Boolean,
        showControls: Boolean,
        showMiniEpg: Boolean,
        hasTrackDialog: Boolean,
        hasActiveSkipSegment: Boolean
    ): PlayerRemoteAction {
        if (keyCode == KEYCODE_MEDIA_PLAY_PAUSE) {
            return PlayerRemoteAction.TOGGLE_PLAY_PAUSE
        }
        if (isInPip || hasTrackDialog) {
            return PlayerRemoteAction.PASS_TO_UI
        }

        if (showMiniEpg) {
            return when (keyCode) {
                KEYCODE_DPAD_RIGHT -> PlayerRemoteAction.CLOSE_MINI_EPG
                KEYCODE_CHANNEL_UP -> if (isLive) PlayerRemoteAction.ZAP_PREV_CHANNEL else PlayerRemoteAction.PASS_TO_UI
                KEYCODE_CHANNEL_DOWN -> if (isLive) PlayerRemoteAction.ZAP_NEXT_CHANNEL else PlayerRemoteAction.PASS_TO_UI
                else -> PlayerRemoteAction.PASS_TO_UI
            }
        }

        if (showControls) {
            // While player controls are visible, let ALL D-pad keys navigate on-screen controls
            // (Audio, Subtitles, Aspect Ratio, Play/Pause, etc.) instead of changing channels.
            return when (keyCode) {
                KEYCODE_CHANNEL_UP -> if (isLive) PlayerRemoteAction.ZAP_PREV_CHANNEL else PlayerRemoteAction.PASS_TO_UI
                KEYCODE_CHANNEL_DOWN -> if (isLive) PlayerRemoteAction.ZAP_NEXT_CHANNEL else PlayerRemoteAction.PASS_TO_UI
                else -> PlayerRemoteAction.PASS_TO_UI
            }
        }

        // Clean fullscreen playback (controls & Mini EPG hidden)
        return when (keyCode) {
            KEYCODE_DPAD_CENTER, KEYCODE_ENTER, KEYCODE_NUMPAD_ENTER -> {
                if (!isLive && !isCatchup && hasActiveSkipSegment) {
                    PlayerRemoteAction.SKIP_ACTIVE_SEGMENT
                } else {
                    PlayerRemoteAction.SHOW_CONTROLS
                }
            }

            KEYCODE_DPAD_UP, KEYCODE_CHANNEL_UP -> {
                if (isLive) PlayerRemoteAction.ZAP_PREV_CHANNEL else PlayerRemoteAction.PASS_TO_UI
            }

            KEYCODE_DPAD_DOWN, KEYCODE_CHANNEL_DOWN -> {
                if (isLive) PlayerRemoteAction.ZAP_NEXT_CHANNEL else PlayerRemoteAction.PASS_TO_UI
            }

            KEYCODE_DPAD_LEFT -> {
                if (isLive) PlayerRemoteAction.OPEN_MINI_EPG else PlayerRemoteAction.SEEK_BACK_10S
            }

            KEYCODE_DPAD_RIGHT -> {
                if (isLive) PlayerRemoteAction.SWITCH_LAST_CHANNEL else PlayerRemoteAction.SEEK_FORWARD_10S
            }

            else -> PlayerRemoteAction.PASS_TO_UI
        }
    }
}
