package com.peachystream.iptv.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.PlayerView
import com.peachystream.iptv.data.local.ChannelEntity
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient

/**
 * Owns a single application-scoped ExoPlayer shared between the tablet/TV Live TV mini preview
 * and fullscreen [PlayerActivity]. Switching between preview and fullscreen uses Media3's
 * [PlayerView.switchTargetView] so video decoders transfer output surfaces with zero rebuffering.
 */
@OptIn(UnstableApi::class)
class LivePreviewPlayerManager(
    appContext: Context,
    private val okHttpClient: OkHttpClient
) {
    private val safeAppContext: Context = appContext.applicationContext

    enum class PlaybackOwner {
        NONE,
        PREVIEW,
        HANDING_OFF_TO_FULLSCREEN,
        FULLSCREEN,
        RETURNING_TO_PREVIEW
    }

    data class ClaimedLivePlayer(
        val player: ExoPlayer,
        val hlsMediaSourceFactory: HlsMediaSource.Factory,
        val channel: ChannelEntity?
    )

    private val _previewChannel = MutableStateFlow<ChannelEntity?>(null)
    val previewChannel: StateFlow<ChannelEntity?> = _previewChannel.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _errorText = MutableStateFlow<String?>(null)
    val errorText: StateFlow<String?> = _errorText.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private var hlsFactory: HlsMediaSource.Factory? = null
    private var configuredUserAgent: String? = null
    private var configuredReferrer: String? = null
    private var owner: PlaybackOwner = PlaybackOwner.NONE
    private var previewViewRef: WeakReference<PlayerView>? = null
    private var fullscreenViewRef: WeakReference<PlayerView>? = null
    private var wasPausedByHostStop: Boolean = false
    private var lastAudioSignature: String = ""

    private val mainHandler = Handler(Looper.getMainLooper())
    private var transitionTimeoutRunnable: Runnable? = null

    private val previewListener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            if (owner == PlaybackOwner.PREVIEW || owner == PlaybackOwner.RETURNING_TO_PREVIEW) {
                _isPlaying.value = playing
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (owner == PlaybackOwner.PREVIEW || owner == PlaybackOwner.RETURNING_TO_PREVIEW) {
                _isBuffering.value = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    _errorText.value = null
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            if (owner == PlaybackOwner.PREVIEW) {
                exoPlayer?.let { p ->
                    lastAudioSignature = PeachyPlayerBuilder.autoSelectPreferredEnglishAudio(
                        player = p,
                        tracks = tracks,
                        lastSignature = lastAudioSignature
                    )
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (owner == PlaybackOwner.PREVIEW || owner == PlaybackOwner.RETURNING_TO_PREVIEW) {
                _isBuffering.value = false
                _isPlaying.value = false
                _errorText.value = "Preview unavailable (${error.errorCodeName})"
            }
        }
    }

    fun startOrSwitchPreview(channel: ChannelEntity) {
        cancelTransitionTimeout()
        wasPausedByHostStop = false
        _previewChannel.value = channel
        _errorText.value = null
        _isBuffering.value = true

        val needsRebuild = exoPlayer == null ||
            hlsFactory == null ||
            configuredUserAgent != channel.userAgent ||
            configuredReferrer != channel.referrer

        val player: ExoPlayer
        if (needsRebuild) {
            previewViewRef?.get()?.player = null
            fullscreenViewRef?.get()?.player = null
            fullscreenViewRef = null
            exoPlayer?.removeListener(previewListener)
            exoPlayer?.release()

            val built = PeachyPlayerBuilder.build(
                appContext = safeAppContext,
                okHttpClient = okHttpClient,
                isLiveContent = true,
                userAgent = channel.userAgent,
                referrer = channel.referrer
            )
            exoPlayer = built.player
            hlsFactory = built.hlsMediaSourceFactory
            configuredUserAgent = channel.userAgent
            configuredReferrer = channel.referrer
            player = built.player
            player.addListener(previewListener)
            player.volume = if (_isMuted.value) 0f else 1f
            previewViewRef?.get()?.let { it.player = player }
        } else {
            player = exoPlayer!!
            player.removeListener(previewListener)
            player.addListener(previewListener)
            player.volume = if (_isMuted.value) 0f else 1f
            previewViewRef?.get()?.let { view ->
                if (view.player !== player) {
                    view.player = player
                }
            }
        }

        owner = PlaybackOwner.PREVIEW
        lastAudioSignature = ""
        PeachyPlayerBuilder.disableSubtitles(player)
        PeachyPlayerBuilder.prepareMedia(
            player = player,
            hlsFactory = hlsFactory,
            url = channel.streamUrl
        )
    }

    fun retryPreview() {
        val ch = _previewChannel.value ?: return
        startOrSwitchPreview(ch)
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        if (owner == PlaybackOwner.PREVIEW) {
            exoPlayer?.volume = if (next) 0f else 1f
        }
    }

    fun updatePreviewChannelFavorite(channelId: Long, isFavorite: Boolean) {
        val current = _previewChannel.value ?: return
        if (current.id == channelId) {
            _previewChannel.value = current.copy(isFavorite = isFavorite)
        }
    }

    fun attachPreviewView(view: PlayerView) {
        previewViewRef = WeakReference(view)
        if (owner == PlaybackOwner.HANDING_OFF_TO_FULLSCREEN || owner == PlaybackOwner.FULLSCREEN) {
            return
        }
        val player = exoPlayer ?: return
        if (owner == PlaybackOwner.RETURNING_TO_PREVIEW) {
            cancelTransitionTimeout()
            owner = PlaybackOwner.PREVIEW
            player.volume = if (_isMuted.value) 0f else 1f
            player.playWhenReady = true
            val oldFullscreenView = fullscreenViewRef?.get()
            PlayerView.switchTargetView(player, oldFullscreenView, view)
            fullscreenViewRef = null
            _isPlaying.value = player.isPlaying
            _isBuffering.value = player.playbackState == Player.STATE_BUFFERING
        } else if (owner == PlaybackOwner.PREVIEW && view.player !== player) {
            view.player = player
        }
    }

    fun detachPreviewView(view: PlayerView?) {
        if (view != null && previewViewRef?.get() === view) {
            if (owner != PlaybackOwner.HANDING_OFF_TO_FULLSCREEN && owner != PlaybackOwner.FULLSCREEN) {
                view.player = null
            }
            previewViewRef = null
        }
    }

    fun beginHandoffToFullscreen(channel: ChannelEntity): Boolean {
        val player = exoPlayer ?: return false
        val ready = _previewChannel.value?.id == channel.id &&
            _errorText.value == null &&
            (owner == PlaybackOwner.PREVIEW || owner == PlaybackOwner.HANDING_OFF_TO_FULLSCREEN)
        if (!ready) return false

        cancelTransitionTimeout()
        owner = PlaybackOwner.HANDING_OFF_TO_FULLSCREEN
        wasPausedByHostStop = false
        player.volume = 1f
        player.playWhenReady = true
        scheduleTransitionTimeout(3_000L) {
            if (owner == PlaybackOwner.HANDING_OFF_TO_FULLSCREEN) {
                owner = PlaybackOwner.PREVIEW
                exoPlayer?.volume = if (_isMuted.value) 0f else 1f
                previewViewRef?.get()?.let { attachPreviewView(it) }
            }
        }
        return true
    }

    fun claimForFullscreen(channelId: Long, streamUrl: String): ClaimedLivePlayer? {
        val player = exoPlayer ?: return null
        val hls = hlsFactory ?: return null
        val ch = _previewChannel.value ?: return null
        val ownerEligible = owner == PlaybackOwner.HANDING_OFF_TO_FULLSCREEN || owner == PlaybackOwner.PREVIEW
        if (!ownerEligible) return null
        if (ch.id != channelId && ch.streamUrl != streamUrl) return null

        cancelTransitionTimeout()
        owner = PlaybackOwner.FULLSCREEN
        wasPausedByHostStop = false
        player.removeListener(previewListener)
        player.volume = 1f
        player.playWhenReady = true
        return ClaimedLivePlayer(
            player = player,
            hlsMediaSourceFactory = hls,
            channel = ch
        )
    }

    fun attachFullscreenView(view: PlayerView) {
        val player = exoPlayer ?: return
        val oldPreviewView = previewViewRef?.get()
        // Transfers the hardware video surface to fullscreen before detaching preview so playback stays seamless.
        PlayerView.switchTargetView(player, oldPreviewView, view)
        fullscreenViewRef = WeakReference(view)
    }

    fun updateActiveChannelFromFullscreen(channel: ChannelEntity) {
        if (owner == PlaybackOwner.FULLSCREEN) {
            _previewChannel.value = channel
        }
    }

    fun beginReturnToPreview(player: ExoPlayer, fullscreenView: PlayerView?) {
        if (exoPlayer !== player) return
        cancelTransitionTimeout()
        owner = PlaybackOwner.RETURNING_TO_PREVIEW
        fullscreenViewRef = fullscreenView?.let { WeakReference(it) } ?: fullscreenViewRef
        player.removeListener(previewListener)
        player.addListener(previewListener)
        _isPlaying.value = player.isPlaying
        _isBuffering.value = player.playbackState == Player.STATE_BUFFERING
        _errorText.value = null
        // Safety release in case the user exits the app instead of returning to MainActivity.
        scheduleTransitionTimeout(3_000L) {
            if (owner == PlaybackOwner.RETURNING_TO_PREVIEW) {
                releaseAll()
            }
        }
    }

    fun onFullscreenReleased(player: ExoPlayer?) {
        if (player == null || exoPlayer === player) {
            cancelTransitionTimeout()
            fullscreenViewRef?.get()?.player = null
            fullscreenViewRef = null
            previewViewRef?.get()?.player = null
            exoPlayer?.removeListener(previewListener)
            exoPlayer = null
            hlsFactory = null
            configuredUserAgent = null
            configuredReferrer = null
            owner = PlaybackOwner.NONE
            wasPausedByHostStop = false
            _isPlaying.value = false
            _isBuffering.value = false
            _errorText.value = null
            _previewChannel.value = null
        }
    }

    fun onHostResumed() {
        when (owner) {
            PlaybackOwner.RETURNING_TO_PREVIEW -> {
                previewViewRef?.get()?.let { attachPreviewView(it) }
            }
            PlaybackOwner.HANDING_OFF_TO_FULLSCREEN -> {
                cancelTransitionTimeout()
                owner = PlaybackOwner.PREVIEW
                exoPlayer?.volume = if (_isMuted.value) 0f else 1f
                previewViewRef?.get()?.let { attachPreviewView(it) }
            }
            PlaybackOwner.PREVIEW -> {
                if (wasPausedByHostStop) {
                    wasPausedByHostStop = false
                    exoPlayer?.playWhenReady = true
                }
                previewViewRef?.get()?.let { view ->
                    val player = exoPlayer
                    if (player != null && view.player !== player) {
                        view.player = player
                    }
                }
            }
            PlaybackOwner.NONE, PlaybackOwner.FULLSCREEN -> Unit
        }
    }

    fun onHostStopped() {
        if (owner == PlaybackOwner.PREVIEW) {
            wasPausedByHostStop = true
            exoPlayer?.pause()
        }
    }

    fun stopAndClearPreview() {
        if (owner == PlaybackOwner.HANDING_OFF_TO_FULLSCREEN || owner == PlaybackOwner.FULLSCREEN) {
            return
        }
        releaseAll()
    }

    fun releaseAll() {
        cancelTransitionTimeout()
        previewViewRef?.get()?.player = null
        fullscreenViewRef?.get()?.player = null
        fullscreenViewRef = null
        exoPlayer?.removeListener(previewListener)
        exoPlayer?.release()
        exoPlayer = null
        hlsFactory = null
        configuredUserAgent = null
        configuredReferrer = null
        owner = PlaybackOwner.NONE
        wasPausedByHostStop = false
        lastAudioSignature = ""
        _previewChannel.value = null
        _isPlaying.value = false
        _isBuffering.value = false
        _errorText.value = null
    }

    private fun scheduleTransitionTimeout(delayMs: Long, action: () -> Unit) {
        cancelTransitionTimeout()
        val runnable = Runnable {
            transitionTimeoutRunnable = null
            action()
        }
        transitionTimeoutRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelTransitionTimeout() {
        transitionTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        transitionTimeoutRunnable = null
    }
}
