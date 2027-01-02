package com.peachystream.iptv.ui.components

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class LiveTvBackAction {
    FOCUS_CATEGORIES,
    FOCUS_MAIN_MENU,
    PASS_THROUGH
}

enum class SettingsBackAction {
    POP_SUBPAGE,
    FOCUS_CATEGORY_LIST,
    PASS_THROUGH
}

enum class DialogSelectKeyDecision {
    /** Consume and ignore this key event (held-key repeat, orphan KeyUp, or within open grace period). */
    CONSUME_IGNORE,
    /** Pass this key event through to normal Compose click/navigation handling. */
    PASS_THROUGH
}

/**
 * Pure key-code classification and navigation helpers for Android TV remotes and gamepads.
 * Kept free of non-constant Android runtime calls so JVM unit tests can exercise them directly.
 */
object TvRemoteKeyPolicy {
    const val KEYCODE_BACK = 4
    const val KEYCODE_DPAD_LEFT = 21
    const val KEYCODE_DPAD_RIGHT = 22
    const val KEYCODE_DPAD_CENTER = 23
    const val KEYCODE_ENTER = 66
    const val KEYCODE_NUMPAD_ENTER = 160
    const val KEYCODE_BUTTON_A = 96
    const val KEYCODE_MENU = 82

    /** Deliberate TV remote hold duration before opening the press-and-hold popup menu. */
    const val TV_LONG_PRESS_TIMEOUT_MS = 850L

    /** Hold duration on Back button to jump Live TV mini-preview straight back to fullscreen. */
    const val TV_BACK_LONG_PRESS_TIMEOUT_MS = 650L

    /**
     * Grace window after a popup dialog opens during which bounced fresh Select/OK key-downs
     * are ignored so the first menu option cannot be triggered accidentally while releasing a hold.
     */
    const val DIALOG_OPEN_SELECT_GUARD_MS = 350L

    fun isSelectKeyCode(keyCode: Int): Boolean =
        keyCode == KEYCODE_DPAD_CENTER ||
            keyCode == KEYCODE_ENTER ||
            keyCode == KEYCODE_NUMPAD_ENTER ||
            keyCode == KEYCODE_BUTTON_A

    fun isBackKeyCode(keyCode: Int): Boolean = keyCode == KEYCODE_BACK

    fun isContextMenuKeyCode(keyCode: Int): Boolean = keyCode == KEYCODE_MENU

    /**
     * Resolves Android TV Back button stepping on Live TV:
     * Channels / EPG Guide -> Categories Drawer/Sidebar -> Main Menu Rail -> default system Back.
     */
    fun resolveLiveTvBackAction(
        isTv: Boolean,
        isGuideFocused: Boolean,
        isCategoriesFocused: Boolean,
        hasMainMenuRail: Boolean
    ): LiveTvBackAction {
        if (!isTv) return LiveTvBackAction.PASS_THROUGH
        return when {
            isGuideFocused -> LiveTvBackAction.FOCUS_CATEGORIES
            isCategoriesFocused && hasMainMenuRail -> LiveTvBackAction.FOCUS_MAIN_MENU
            else -> LiveTvBackAction.PASS_THROUGH
        }
    }

    /**
     * Resolves Android TV Back button when the Categories sidebar auto-hides to maximize EPG width:
     * - Guide focused (categories hidden) -> open & focus Categories drawer.
     * - Categories visible & focused -> close Categories drawer & focus Main Menu rail.
     */
    fun resolveLiveTvBackActionWithDrawer(
        isTv: Boolean,
        categoriesVisible: Boolean,
        isGuideFocused: Boolean,
        isCategoriesFocused: Boolean,
        hasMainMenuRail: Boolean
    ): LiveTvBackAction {
        if (!isTv) return LiveTvBackAction.PASS_THROUGH
        return when {
            !categoriesVisible && isGuideFocused -> LiveTvBackAction.FOCUS_CATEGORIES
            categoriesVisible && isCategoriesFocused && hasMainMenuRail -> LiveTvBackAction.FOCUS_MAIN_MENU
            categoriesVisible && isGuideFocused -> LiveTvBackAction.FOCUS_CATEGORIES
            else -> LiveTvBackAction.PASS_THROUGH
        }
    }

    /**
     * Resolves Back button behavior on Settings:
     * - Phone / single-pane: pop active sub-page back to the Settings hub.
     * - TV two-pane: step from the detail pane back to the Settings category list, then pass through.
     */
    fun resolveSettingsBackAction(
        isTv: Boolean,
        useTwoPane: Boolean,
        isDetailFocused: Boolean,
        hasSelectedMobilePage: Boolean
    ): SettingsBackAction {
        if (!useTwoPane) {
            return if (hasSelectedMobilePage) {
                SettingsBackAction.POP_SUBPAGE
            } else {
                SettingsBackAction.PASS_THROUGH
            }
        }
        return if (isTv && isDetailFocused) {
            SettingsBackAction.FOCUS_CATEGORY_LIST
        } else {
            SettingsBackAction.PASS_THROUGH
        }
    }
}

/**
 * Prevents a held remote Select/OK button (that opened a press-and-hold popup dialog) from
 * automatically triggering the first focused option via held repeat KeyDown events or the
 * subsequent release KeyUp event.
 */
class DialogSelectKeyGuard(
    private val openedAtMs: Long,
    private val guardWindowMs: Long = TvRemoteKeyPolicy.DIALOG_OPEN_SELECT_GUARD_MS
) {
    private var armedForKeyUp: Boolean = false

    fun onKeyEvent(
        keyCode: Int,
        isKeyDown: Boolean,
        isKeyUp: Boolean,
        repeatCount: Int,
        nowMs: Long
    ): DialogSelectKeyDecision {
        if (!TvRemoteKeyPolicy.isSelectKeyCode(keyCode)) {
            if (isKeyDown) armedForKeyUp = false
            return DialogSelectKeyDecision.PASS_THROUGH
        }

        return when {
            isKeyDown -> {
                if (repeatCount > 0) {
                    DialogSelectKeyDecision.CONSUME_IGNORE
                } else if (nowMs - openedAtMs < guardWindowMs) {
                    armedForKeyUp = false
                    DialogSelectKeyDecision.CONSUME_IGNORE
                } else {
                    armedForKeyUp = true
                    DialogSelectKeyDecision.PASS_THROUGH
                }
            }

            isKeyUp -> {
                if (armedForKeyUp) {
                    armedForKeyUp = false
                    DialogSelectKeyDecision.PASS_THROUGH
                } else {
                    DialogSelectKeyDecision.CONSUME_IGNORE
                }
            }

            else -> DialogSelectKeyDecision.PASS_THROUGH
        }
    }
}

/**
 * Attach to any popup/quick-action dialog root so releasing the remote Select/OK button that
 * opened the dialog never auto-activates the first focused menu option.
 */
fun Modifier.guardDialogInitialSelectKey(): Modifier = composed {
    val guard = remember { DialogSelectKeyGuard(openedAtMs = SystemClock.uptimeMillis()) }
    this.onPreviewKeyEvent { keyEvent ->
        val native = keyEvent.nativeKeyEvent
        val decision = guard.onKeyEvent(
            keyCode = native.keyCode,
            isKeyDown = keyEvent.type == KeyEventType.KeyDown,
            isKeyUp = keyEvent.type == KeyEventType.KeyUp,
            repeatCount = native.repeatCount,
            nowMs = SystemClock.uptimeMillis()
        )
        decision == DialogSelectKeyDecision.CONSUME_IGNORE
    }
}

private class RemoteHoldState {
    var keyDownActive: Boolean = false
    var longPressTriggered: Boolean = false
    var holdJob: Job? = null
    var activePress: PressInteraction.Press? = null

    fun cancelHold(interactionSource: MutableInteractionSource, scope: CoroutineScope) {
        holdJob?.cancel()
        holdJob = null
        val press = activePress
        if (press != null) {
            activePress = null
            scope.launch { interactionSource.emit(PressInteraction.Cancel(press)) }
        }
        keyDownActive = false
        longPressTriggered = false
    }

    fun releasePress(interactionSource: MutableInteractionSource, scope: CoroutineScope) {
        holdJob?.cancel()
        holdJob = null
        val press = activePress
        if (press != null) {
            activePress = null
            scope.launch { interactionSource.emit(PressInteraction.Release(press)) }
        }
    }
}

/**
 * Unified click + long-press modifier for both touchscreens and Android TV remotes.
 *
 * Compose Foundation 1.7.6's `combinedClickable` only triggers `onClick` on remote Select/Enter
 * key-up and ignores long-holds of the Select button. This modifier intercepts Select key-down
 * / key-up in `onPreviewKeyEvent` so holding Select deliberately (or pressing the Menu key)
 * triggers [onLongClick] with the same behavior as touch-and-hold on phones and tablets.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.peachyClickable(
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val longPressTimeoutMs = TvRemoteKeyPolicy.TV_LONG_PRESS_TIMEOUT_MS
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnLongClick by rememberUpdatedState(onLongClick)
    val interactionSource = remember { MutableInteractionSource() }
    val holdState = remember { RemoteHoldState() }

    DisposableEffect(Unit) {
        onDispose {
            holdState.cancelHold(interactionSource, scope)
        }
    }

    this
        .onFocusChanged { focusState ->
            if (!focusState.isFocused) {
                holdState.cancelHold(interactionSource, scope)
            }
        }
        .onPreviewKeyEvent { keyEvent ->
            if (!enabled) return@onPreviewKeyEvent false
            val native = keyEvent.nativeKeyEvent
            val keyCode = native.keyCode

            val longClickHandler = latestOnLongClick
            if (longClickHandler != null &&
                TvRemoteKeyPolicy.isContextMenuKeyCode(keyCode) &&
                keyEvent.type == KeyEventType.KeyDown &&
                native.repeatCount == 0
            ) {
                holdState.cancelHold(interactionSource, scope)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                longClickHandler()
                return@onPreviewKeyEvent true
            }

            if (!TvRemoteKeyPolicy.isSelectKeyCode(keyCode)) {
                return@onPreviewKeyEvent false
            }

            when (keyEvent.type) {
                KeyEventType.KeyDown -> {
                    if (native.repeatCount == 0) {
                        holdState.cancelHold(interactionSource, scope)
                        holdState.keyDownActive = true
                        holdState.longPressTriggered = false
                        val press = PressInteraction.Press(Offset.Zero)
                        holdState.activePress = press
                        scope.launch { interactionSource.emit(press) }
                        if (longClickHandler != null) {
                            holdState.holdJob = scope.launch {
                                delay(longPressTimeoutMs)
                                if (holdState.keyDownActive && !holdState.longPressTriggered) {
                                    holdState.longPressTriggered = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    longClickHandler()
                                }
                            }
                        }
                    }
                    // Consume both initial and repeat KeyDown events while holding Select/OK
                    true
                }

                KeyEventType.KeyUp -> {
                    // Never swallow an orphan KeyUp from another element (e.g. right after a dialog opens).
                    if (!holdState.keyDownActive) {
                        return@onPreviewKeyEvent false
                    }
                    val didLong = holdState.longPressTriggered
                    val canceled = (native.flags and KeyEvent.FLAG_CANCELED) != 0
                    holdState.releasePress(interactionSource, scope)
                    holdState.keyDownActive = false
                    holdState.longPressTriggered = false
                    if (!didLong && !canceled) {
                        latestOnClick()
                    }
                    true
                }

                else -> false
            }
        }
        .combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            onClick = { latestOnClick() },
            onLongClick = latestOnLongClick?.let { cb ->
                {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    cb()
                }
            }
        )
}

/**
 * Distinguishes a quick TV remote Back press from a deliberate 650 ms Back hold
 * (used on Live TV to jump the playing mini-preview straight back to fullscreen).
 */
fun Modifier.onTvBackPressHandler(
    enabled: Boolean,
    canLongPress: Boolean,
    onShortBack: () -> Unit,
    onLongBack: () -> Unit
): Modifier = composed {
    if (!enabled) return@composed this
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val latestCanLongPress by rememberUpdatedState(canLongPress)
    val latestOnShortBack by rememberUpdatedState(onShortBack)
    val latestOnLongBack by rememberUpdatedState(onLongBack)
    val state = remember {
        object {
            var backDown = false
            var longTriggered = false
            var holdJob: Job? = null
            fun cancel() {
                holdJob?.cancel()
                holdJob = null
                backDown = false
                longTriggered = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { state.cancel() }
    }

    this.onPreviewKeyEvent { keyEvent ->
        val native = keyEvent.nativeKeyEvent
        if (!TvRemoteKeyPolicy.isBackKeyCode(native.keyCode)) {
            return@onPreviewKeyEvent false
        }
        if (!latestCanLongPress) {
            return@onPreviewKeyEvent false
        }
        when (keyEvent.type) {
            KeyEventType.KeyDown -> {
                if (native.repeatCount == 0) {
                    state.cancel()
                    state.backDown = true
                    state.longTriggered = false
                    state.holdJob = scope.launch {
                        delay(TvRemoteKeyPolicy.TV_BACK_LONG_PRESS_TIMEOUT_MS)
                        if (state.backDown && !state.longTriggered) {
                            state.longTriggered = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnLongBack()
                        }
                    }
                }
                true
            }

            KeyEventType.KeyUp -> {
                val wasDown = state.backDown
                val wasLong = state.longTriggered
                state.cancel()
                if (wasDown && !wasLong) {
                    latestOnShortBack()
                }
                true
            }

            else -> false
        }
    }
}

