package com.peachystream.iptv.player

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.peachystream.iptv.PeachyStreamApp
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.SeriesEpisodeEntity
import com.peachystream.iptv.data.remote.SkipSegment
import com.peachystream.iptv.data.remote.SkipSegmentType
import com.peachystream.iptv.data.remote.SkipSegmentsResult
import com.peachystream.iptv.ui.ChannelNowNext
import com.peachystream.iptv.ui.components.peachyClickable
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.PeachyStreamTheme
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean,
    val trackGroup: Tracks.Group,
    val isSupported: Boolean = true
)

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    private var exoPlayer: ExoPlayer? = null
    private var isInPip by mutableStateOf(false)
    private var showControls by mutableStateOf(true)
    private var currentTitle by mutableStateOf("")
    private var currentSubtitle by mutableStateOf("")
    private var currentStreamUrl by mutableStateOf("")
    private var fallbackStreamUrl: String? = null
    private var triedFallbackUrl = false
    private var isLiveStream by mutableStateOf(true)
    private var isCatchupStream by mutableStateOf(false)
    private var isPlaying by mutableStateOf(true)
    private var isBuffering by mutableStateOf(true)
    private var errorText by mutableStateOf<String?>(null)
    private var currentPositionMs by mutableLongStateOf(0L)
    private var durationMs by mutableLongStateOf(0L)
    private var resizeModeIndex by mutableIntStateOf(0) // 0=FIT, 1=FILL, 2=ZOOM
    private var playbackSpeed by mutableFloatStateOf(1f)
    private var audioTracks by mutableStateOf<List<TrackOption>>(emptyList())
    private var subtitleTracks by mutableStateOf<List<TrackOption>>(emptyList())
    private var subtitlesDisabled by mutableStateOf(true)
    private var userSelectedAudioTrack = false
    private var lastAutoEvaluatedAudioSignature: String = ""
    private var hlsMediaSourceFactory: HlsMediaSource.Factory? = null
    private var liveChannels by mutableStateOf<List<ChannelEntity>>(emptyList())
    private var activeChannelIndex by mutableIntStateOf(-1)
    private var currentCategoryLabel by mutableStateOf("Channels")
    private var activeChannel by mutableStateOf<ChannelEntity?>(null)
    private var previousChannel by mutableStateOf<ChannelEntity?>(null)
    private var miniEpgNowNextMap by mutableStateOf<Map<Long, ChannelNowNext>>(emptyMap())
    private var showMiniEpg by mutableStateOf(false)
    private var controlsInteractionTick by mutableIntStateOf(0)
    private var showZapBanner by mutableStateOf(false)
    private var zapBannerTick by mutableIntStateOf(0)
    private var activeProfileId: Long = -1L
    private var hideAdultForPlayer: Boolean = false
    private var liveSortOrderForPlayer: String = "CHANNEL_NUMBER"
    private var showTrackDialog by mutableStateOf<String?>(null) // "AUDIO" or "SUBTITLE"
    private var activeThemeId by mutableStateOf("PEACH_GLOW")
    private var autoPipEnabled = false
    private var showChannelNumbers by mutableStateOf(true)
    private var startedFromLivePreview = false
    private var handedBackToPreview = false
    private var enteredPipDuringSession = false
    private var playerListener: Player.Listener? = null
    private var fullscreenPlayerView: PlayerView? = null

    // SkipDB intro/recap/credits/preview & auto-next episode state
    private var skipDbEnabled by mutableStateOf(true)
    private var autoSkipSegments by mutableStateOf(false)
    private var autoPlayNextEpisode by mutableStateOf(true)
    private var settingsLoaded by mutableStateOf(false)
    private var tmdbApiKey: String = ""
    private var skipSegmentsResult by mutableStateOf<SkipSegmentsResult?>(null)
    private var dismissedSkipTypes by mutableStateOf<Set<SkipSegmentType>>(emptySet())
    private var autoSkippedTypes by mutableStateOf<Set<SkipSegmentType>>(emptySet())
    private var skipToastMessage by mutableStateOf<String?>(null)
    private var resumedFromBannerMs by mutableLongStateOf(0L)
    private var episodePlaybackKey by mutableIntStateOf(0)
    private var seriesEpisodes: List<SeriesEpisodeEntity> = emptyList()
    private var nextEpisode by mutableStateOf<SeriesEpisodeEntity?>(null)
    private var transitioningToNextEpisode = false

    private var vodId: Long = -1L
    private var episodeId: Long = -1L
    private var seriesId: Long = -1L
    private var initialResumeMs: Long = 0L
    private var startFromBeginningRequested: Boolean = false
    private var mediaTitle: String = ""
    private var mediaYear: String = ""
    private var isSeriesVod: Boolean = false
    private var seasonNumber: Int = 0
    private var episodeNumber: Int = 0

    // Simkl real-time scrobbling & cross-device resume state (VOD only; never Live TV)
    private var simklHasScrobbledStart: Boolean = false
    private var simklHasScrobbledStop: Boolean = false
    private var simklResumeCheckedForKey: Int = -1
    private var localLastWatchedAtMs: Long = 0L
    private val scrobbleScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        val app = application as PeachyStreamApp
        val container = app.container

        currentTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        currentSubtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty()
        currentStreamUrl = intent.getStringExtra(EXTRA_STREAM_URL).orEmpty()
        fallbackStreamUrl = intent.getStringExtra(EXTRA_FALLBACK_STREAM_URL)?.takeIf { it.isNotBlank() }
        triedFallbackUrl = false
        isLiveStream = intent.getBooleanExtra(EXTRA_IS_LIVE, true)
        isCatchupStream = intent.getBooleanExtra(EXTRA_IS_CATCHUP, false)
        vodId = intent.getLongExtra(EXTRA_VOD_ID, -1L)
        episodeId = intent.getLongExtra(EXTRA_EPISODE_ID, -1L)
        seriesId = intent.getLongExtra(EXTRA_SERIES_ID, -1L)
        startFromBeginningRequested = intent.getBooleanExtra(EXTRA_START_FROM_BEGINNING, false)
        initialResumeMs = if (startFromBeginningRequested) 0L else intent.getLongExtra(EXTRA_RESUME_MS, 0L)
        if (!isLiveStream && !isCatchupStream && initialResumeMs >= VodResumeHelper.MIN_RESUME_MS) {
            resumedFromBannerMs = initialResumeMs
        }
        mediaTitle = intent.getStringExtra(EXTRA_MEDIA_TITLE).orEmpty().ifBlank { currentTitle }
        mediaYear = intent.getStringExtra(EXTRA_MEDIA_YEAR).orEmpty()
        isSeriesVod = intent.getBooleanExtra(EXTRA_IS_SERIES, seriesId > 0L)
        seasonNumber = intent.getIntExtra(EXTRA_SEASON_NUMBER, 0)
        episodeNumber = intent.getIntExtra(EXTRA_EPISODE_NUMBER, 0)
        val channelId = intent.getLongExtra(EXTRA_CHANNEL_ID, -1L)
        val intentCategory = intent.getStringExtra(EXTRA_CATEGORY_NAME)
        val userAgent = intent.getStringExtra(EXTRA_USER_AGENT)
        val referrer = intent.getStringExtra(EXTRA_REFERRER)
        val reuseLivePreview = intent.getBooleanExtra(EXTRA_REUSE_LIVE_PREVIEW, false)

        if (isLiveStream) {
            // Start live TV ready for instant Up/Down/Left/Right remote surfing with a brief info banner.
            showControls = false
            showZapBanner = true
            zapBannerTick++
        }

        if (reuseLivePreview && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        }

        lifecycleScope.launch {
            val settings = container.preferences.playerSettings.first()
            autoPipEnabled = settings.autoPipEnabled
            showChannelNumbers = settings.showChannelNumbers
            resizeModeIndex = settings.preferredResizeMode
            activeThemeId = settings.themeId
            skipDbEnabled = settings.skipDbEnabled
            autoSkipSegments = settings.autoSkipSegments
            autoPlayNextEpisode = settings.autoPlayNextEpisode
            tmdbApiKey = settings.tmdbApiKey
            liveSortOrderForPlayer = settings.liveSortOrder
            settingsLoaded = true
            updatePipParams()

            if (isLiveStream) {
                val activeProfile = container.repository.getActiveProfile()
                if (activeProfile != null) {
                    activeProfileId = activeProfile.id
                    hideAdultForPlayer = activeProfile.parentalLockEnabled
                    // Capture previous channel BEFORE marking the current channel watched!
                    previousChannel = container.repository.getLastPlayedChannel(activeProfile.id, channelId)
                    if (channelId > 0L) {
                        container.repository.markChannelWatched(channelId)
                    }
                    val currentCh = if (channelId > 0L) container.repository.getChannelById(channelId) else null
                    activeChannel = currentCh
                    if (currentCh != null) {
                        currentSubtitle = if (showChannelNumbers) {
                            "${currentCh.groupTitle} • #${currentCh.channelNumber}"
                        } else {
                            currentCh.groupTitle
                        }
                    }
                    val (label, list) = container.repository.getChannelsForPlayer(
                        profileId = activeProfile.id,
                        categoryName = intentCategory,
                        fallbackGroupTitle = currentCh?.groupTitle,
                        currentChannelId = channelId,
                        hideAdult = hideAdultForPlayer,
                        sortOrder = liveSortOrderForPlayer
                    )
                    currentCategoryLabel = label
                    liveChannels = list
                    activeChannelIndex = list.indexOfFirst { it.id == channelId }
                    if (currentCh == null && activeChannelIndex >= 0) {
                        activeChannel = list[activeChannelIndex]
                    }
                    miniEpgNowNextMap = container.repository.getChannelNowNextSnapshot(activeProfile.id, list)
                } else if (channelId > 0L) {
                    container.repository.markChannelWatched(channelId)
                }
            } else if (isCatchupStream) {
                if (channelId > 0L) {
                    container.repository.markChannelWatched(channelId)
                }
            } else {
                // Capture local timestamp BEFORE markVodWatched updates it so newest-progress-wins works accurately
                localLastWatchedAtMs = runCatching {
                    if (episodeId > 0L) {
                        container.database.episodeDao().getEpisodeById(episodeId)?.lastWatchedAt ?: 0L
                    } else if (vodId > 0L) {
                        container.database.vodDao().getVodById(vodId)?.lastWatchedAt ?: 0L
                    } else {
                        0L
                    }
                }.getOrDefault(0L)
                val targetVodId = if (seriesId > 0L) seriesId else vodId
                if (targetVodId > 0L) {
                    container.repository.markVodWatched(targetVodId)
                }
                if (startFromBeginningRequested) {
                    if (episodeId > 0L && seriesId > 0L) {
                        container.repository.saveEpisodeProgress(episodeId, seriesId, 0L, 0L)
                    } else if (vodId > 0L) {
                        container.repository.saveVodProgress(vodId, 0L, 0L)
                    }
                }
                if (isSeriesVod && seriesId > 0L) {
                    val eps = runCatching {
                        container.database.episodeDao().getEpisodesSnapshot(seriesId)
                    }.getOrDefault(emptyList())
                    seriesEpisodes = eps
                    nextEpisode = EpisodeQueueHelper.findNextEpisode(
                        episodes = eps,
                        currentEpisodeId = episodeId,
                        currentSeason = seasonNumber,
                        currentEpisodeNumber = episodeNumber
                    )
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.registerReceiver(
                this,
                pipActionReceiver,
                IntentFilter(ACTION_PIP_TOGGLE_PLAY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            pipReceiverRegistered = true
        }

        val claimed = if (isLiveStream && reuseLivePreview) {
            container.livePreviewPlayerManager.claimForFullscreen(channelId, currentStreamUrl)
        } else {
            null
        }

        val player: ExoPlayer
        if (claimed != null) {
            startedFromLivePreview = true
            player = claimed.player
            exoPlayer = player
            hlsMediaSourceFactory = claimed.hlsMediaSourceFactory
            isPlaying = player.isPlaying
            isBuffering = player.playbackState == Player.STATE_BUFFERING
            durationMs = player.duration.coerceAtLeast(0L)
            errorText = null
        } else {
            container.livePreviewPlayerManager.releaseAll()
            val built = PeachyPlayerBuilder.build(
                appContext = applicationContext,
                okHttpClient = container.okHttpClient,
                isLiveContent = isLiveStream,
                userAgent = userAgent,
                referrer = referrer
            )
            player = built.player
            exoPlayer = player
            hlsMediaSourceFactory = built.hlsMediaSourceFactory
        }
        // Apply initial auto-PiP state (default OFF) immediately before async settings load finishes
        updatePipParams()

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                updatePipParams()
                if (!isLiveStream && !isCatchupStream) {
                    val state = player.playbackState
                    if (playing && state == Player.STATE_READY) {
                        simklHasScrobbledStart = true
                        simklHasScrobbledStop = false
                        dispatchSimklScrobble("start", player.currentPosition, player.duration)
                    } else if (!playing && state == Player.STATE_READY && simklHasScrobbledStart && !simklHasScrobbledStop) {
                        dispatchSimklScrobble("pause", player.currentPosition, player.duration)
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    errorText = null
                    durationMs = player.duration.coerceAtLeast(0L)
                    transitioningToNextEpisode = false
                    maybeApplySimklCrossDeviceResume(player)
                    if (!isLiveStream && !isCatchupStream && player.isPlaying && !simklHasScrobbledStart) {
                        simklHasScrobbledStart = true
                        simklHasScrobbledStop = false
                        dispatchSimklScrobble("start", player.currentPosition, player.duration)
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    if (!isLiveStream && !isCatchupStream && !simklHasScrobbledStop) {
                        simklHasScrobbledStop = true
                        val dur = player.duration.coerceAtLeast(durationMs).coerceAtLeast(1L)
                        dispatchSimklScrobble("stop", dur, dur)
                    }
                    val upcoming = nextEpisode
                    if (isSeriesVod && autoPlayNextEpisode && upcoming != null && !transitioningToNextEpisode) {
                        transitioningToNextEpisode = true
                        markCurrentEpisodeCompleted()
                        playNextEpisode(upcoming)
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshAvailableTracks(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                val fallback = fallbackStreamUrl
                if (!triedFallbackUrl && !fallback.isNullOrBlank() && fallback != currentStreamUrl) {
                    triedFallbackUrl = true
                    currentStreamUrl = fallback
                    errorText = null
                    isBuffering = true
                    playMedia(fallback, startPositionMs = 0L)
                    return
                }
                isBuffering = false
                errorText = "Stream error: ${error.errorCodeName} (${error.localizedMessage ?: "Unable to play"})"
            }
        }
        playerListener = listener
        player.addListener(listener)

        if (claimed != null) {
            subtitlesDisabled = C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes
            refreshAvailableTracks(player.currentTracks)
        } else {
            playMedia(currentStreamUrl, startPositionMs = if (!isLiveStream) initialResumeMs else 0L)
        }

        setContent {
            PeachyStreamTheme(themeId = activeThemeId) {
                BackHandler(enabled = showMiniEpg || showControls) {
                    if (showMiniEpg) {
                        showMiniEpg = false
                    } else if (showControls) {
                        showControls = false
                    }
                }

                LaunchedEffect(showControls, isPlaying, showMiniEpg, showTrackDialog, controlsInteractionTick) {
                    if (showControls && isPlaying && !showMiniEpg && showTrackDialog == null) {
                        delay(5_000L)
                        showControls = false
                    }
                }

                LaunchedEffect(showZapBanner, zapBannerTick) {
                    if (showZapBanner) {
                        delay(3_500L)
                        showZapBanner = false
                    }
                }

                LaunchedEffect(Unit) {
                    while (true) {
                        exoPlayer?.let { p ->
                            currentPositionMs = p.currentPosition.coerceAtLeast(0L)
                            val dur = p.duration
                            if (dur > 0L) durationMs = dur
                        }
                        delay(500)
                    }
                }

                // Fetch SkipDB timestamps once settings are ready; wait briefly for duration without cancelling on updates
                LaunchedEffect(settingsLoaded, skipDbEnabled, isLiveStream, isCatchupStream, episodePlaybackKey) {
                    if (settingsLoaded && skipDbEnabled && !isLiveStream && !isCatchupStream && mediaTitle.isNotBlank()) {
                        var waitedMs = 0
                        while (durationMs < 10_000L && waitedMs < 4_000) {
                            delay(200L)
                            waitedMs += 200
                        }
                        val result = runCatching {
                            container.skipDbClient.fetchSegmentsForTitle(
                                rawTitle = mediaTitle,
                                yearHint = mediaYear,
                                isSeries = isSeriesVod,
                                season = seasonNumber,
                                episode = episodeNumber,
                                durationMs = durationMs,
                                tmdbApiKey = tmdbApiKey
                            )
                        }.getOrNull()
                        skipSegmentsResult = result
                    }
                }

                // Auto-hide the "Resumed at MM:SS • Start Over" pill after 6.5 seconds
                LaunchedEffect(resumedFromBannerMs, episodePlaybackKey) {
                    if (resumedFromBannerMs > 0L) {
                        delay(6_500L)
                        resumedFromBannerMs = 0L
                    }
                }

                val activeSkipSegment = remember(
                    skipSegmentsResult,
                    currentPositionMs,
                    durationMs,
                    dismissedSkipTypes,
                    isInPip,
                    isLiveStream,
                    isCatchupStream
                ) {
                    if (isLiveStream || isCatchupStream || isInPip) {
                        null
                    } else {
                        skipSegmentsResult
                            ?.activeSegmentAt(currentPositionMs, durationMs)
                            ?.takeUnless { it.type in dismissedSkipTypes }
                    }
                }

                LaunchedEffect(activeSkipSegment, autoSkipSegments) {
                    if (activeSkipSegment != null &&
                        autoSkipSegments &&
                        activeSkipSegment.type !in autoSkippedTypes
                    ) {
                        autoSkippedTypes = autoSkippedTypes + activeSkipSegment.type
                        performSkipSegment(activeSkipSegment)
                    }
                }

                LaunchedEffect(skipToastMessage) {
                    if (skipToastMessage != null) {
                        delay(2_500L)
                        skipToastMessage = null
                    }
                }

                // Periodically save VOD / episode resume progress every 10 seconds
                LaunchedEffect(isLiveStream, vodId, episodeId, episodePlaybackKey) {
                    if (!isLiveStream && (vodId > 0L || episodeId > 0L)) {
                        while (true) {
                            delay(10_000)
                            persistVodProgress()
                        }
                    }
                }

                val nextEpLabel = nextEpisode?.let { "S%02dE%02d".format(it.seasonNumber, it.episodeNumber) }
                val activeNowNext = activeChannel?.id?.let { miniEpgNowNextMap[it] }

                PlayerScreenContent(
                    player = player,
                    title = currentTitle,
                    subtitle = currentSubtitle,
                    isLive = isLiveStream,
                    isCatchup = isCatchupStream,
                    isInPip = isInPip,
                    showControls = showControls && !isInPip && !showMiniEpg,
                    showZapBanner = showZapBanner && !showControls && !showMiniEpg && !isInPip,
                    hasTrackDialog = showTrackDialog != null,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    errorText = errorText,
                    positionMs = currentPositionMs,
                    durationMs = durationMs,
                    resizeModeIndex = resizeModeIndex,
                    playbackSpeed = playbackSpeed,
                    hasLiveChannels = liveChannels.size > 1,
                    showMiniEpg = showMiniEpg && !isInPip,
                    showChannelNumbers = showChannelNumbers,
                    currentCategoryLabel = currentCategoryLabel,
                    activeChannel = activeChannel,
                    activeChannelNowNext = activeNowNext,
                    channels = liveChannels,
                    activeChannelIndex = activeChannelIndex,
                    miniEpgNowNextMap = miniEpgNowNextMap,
                    activeSkipSegment = activeSkipSegment,
                    skipToastMessage = skipToastMessage,
                    resumedFromBannerMs = resumedFromBannerMs,
                    nextEpisodeLabel = nextEpLabel,
                    autoPlayNextEpisode = autoPlayNextEpisode,
                    onSkipSegment = { seg -> performSkipSegment(seg) },
                    onDismissSkipSegment = { seg -> dismissedSkipTypes = dismissedSkipTypes + seg.type },
                    onStartOver = { restartVodFromBeginning() },
                    onDismissResumeBanner = { resumedFromBannerMs = 0L },
                    onPlayNextEpisode = {
                        nextEpisode?.let { upcoming ->
                            markCurrentEpisodeCompleted()
                            playNextEpisode(upcoming)
                        }
                    },
                    onToggleControls = {
                        val nextShow = !showControls
                        showControls = nextShow
                        if (nextShow) {
                            showZapBanner = false
                            controlsInteractionTick++
                        }
                    },
                    onBack = { finish() },
                    onPlayPause = {
                        if (player.isPlaying) player.pause() else player.play()
                        showControls = true
                        controlsInteractionTick++
                    },
                    onSeekDelta = { deltaMs ->
                        val target = (player.currentPosition + deltaMs).coerceAtLeast(0L)
                        player.seekTo(target)
                        showControls = true
                        controlsInteractionTick++
                    },
                    onSeekTo = { targetMs ->
                        player.seekTo(targetMs)
                        currentPositionMs = targetMs
                        controlsInteractionTick++
                    },
                    onPrevChannel = { zapChannel(-1, openControls = showControls) },
                    onNextChannel = { zapChannel(+1, openControls = showControls) },
                    onSelectChannel = { idx ->
                        switchToChannelIndex(idx, openControls = false)
                        showMiniEpg = false
                    },
                    onCloseMiniEpg = { showMiniEpg = false },
                    onToggleChannelFavorite = { ch -> toggleFavoriteInMiniEpg(ch) },
                    onOpenAudioDialog = { showTrackDialog = "AUDIO" },
                    onOpenSubtitleDialog = { showTrackDialog = "SUBTITLE" },
                    onCycleResizeMode = { resizeModeIndex = (resizeModeIndex + 1) % 3 },
                    onCycleSpeed = {
                        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
                        val nextIdx = (speeds.indexOf(playbackSpeed) + 1) % speeds.size
                        playbackSpeed = speeds[nextIdx]
                        player.setPlaybackSpeed(playbackSpeed)
                    },
                    onEnterPip = { enterPipIfSupported() },
                    onRetry = {
                        errorText = null
                        playMedia(currentStreamUrl, startPositionMs = if (!isLiveStream) currentPositionMs else 0L)
                    },
                    onPlayerViewReady = { view ->
                        fullscreenPlayerView = view
                        if (startedFromLivePreview) {
                            container.livePreviewPlayerManager.attachFullscreenView(view)
                        } else {
                            view.player = player
                        }
                    }
                )

                when (showTrackDialog) {
                    "AUDIO" -> TrackSelectorDialog(
                        title = "Audio Tracks",
                        options = audioTracks,
                        includeDisableOption = false,
                        isDisabled = false,
                        onDisable = {},
                        onSelect = { opt ->
                            applyTrackSelection(opt)
                            showTrackDialog = null
                        },
                        onDismiss = { showTrackDialog = null }
                    )

                    "SUBTITLE" -> TrackSelectorDialog(
                        title = "Subtitles / Closed Captions",
                        options = subtitleTracks,
                        includeDisableOption = true,
                        isDisabled = subtitlesDisabled,
                        onDisable = {
                            disableSubtitles()
                            showTrackDialog = null
                        },
                        onSelect = { opt ->
                            applyTrackSelection(opt)
                            showTrackDialog = null
                        },
                        onDismiss = { showTrackDialog = null }
                    )
                }
            }
        }
    }

    private fun playMedia(url: String, startPositionMs: Long = 0L) {
        val player = exoPlayer ?: return
        if (url.isBlank()) return
        isBuffering = true
        errorText = null
        userSelectedAudioTrack = false
        lastAutoEvaluatedAudioSignature = ""
        PeachyPlayerBuilder.prepareMedia(
            player = player,
            hlsFactory = hlsMediaSourceFactory,
            url = url,
            startPositionMs = startPositionMs
        )
    }

    private fun zapChannel(delta: Int, openControls: Boolean = false) {
        if (liveChannels.isEmpty()) return
        val current = if (activeChannelIndex >= 0) activeChannelIndex else 0
        val next = (current + delta + liveChannels.size) % liveChannels.size
        switchToChannelIndex(next, openControls = openControls)
    }

    private fun switchToChannelIndex(index: Int, openControls: Boolean = false) {
        if (index !in liveChannels.indices) return
        switchToChannel(liveChannels[index], openControls = openControls)
    }

    private fun switchToChannel(target: ChannelEntity, openControls: Boolean = false) {
        val old = activeChannel
        if (old != null && old.id != target.id) {
            previousChannel = old
        }
        activeChannel = target
        activeChannelIndex = liveChannels.indexOfFirst { it.id == target.id }
        currentTitle = target.name
        currentSubtitle = if (showChannelNumbers) "${target.groupTitle} • #${target.channelNumber}" else target.groupTitle
        currentStreamUrl = target.streamUrl
        if (openControls) {
            showControls = true
            showZapBanner = false
            controlsInteractionTick++
        } else {
            showControls = false
            showZapBanner = true
            zapBannerTick++
        }
        val container = (application as PeachyStreamApp).container
        if (startedFromLivePreview) {
            container.livePreviewPlayerManager.updateActiveChannelFromFullscreen(target)
        }
        playMedia(target.streamUrl)
        val switchedToDifferentCategory = activeChannelIndex < 0 && activeProfileId > 0L
        lifecycleScope.launch {
            container.repository.markChannelWatched(target.id)
            if (switchedToDifferentCategory) {
                val (label, list) = container.repository.getChannelsForPlayer(
                    profileId = activeProfileId,
                    categoryName = target.groupTitle,
                    fallbackGroupTitle = target.groupTitle,
                    currentChannelId = target.id,
                    hideAdult = hideAdultForPlayer,
                    sortOrder = liveSortOrderForPlayer
                )
                currentCategoryLabel = label
                liveChannels = list
                activeChannelIndex = list.indexOfFirst { it.id == target.id }
                miniEpgNowNextMap = container.repository.getChannelNowNextSnapshot(activeProfileId, list)
            }
        }
    }

    private fun switchToLastPlayedChannel() {
        val prev = previousChannel
        if (prev == null) {
            skipToastMessage = "No previous channel"
            return
        }
        switchToChannel(prev, openControls = false)
    }

    private fun refreshMiniEpgIfNeeded() {
        val profileId = activeProfileId
        val list = liveChannels
        if (profileId <= 0L || list.isEmpty()) return
        lifecycleScope.launch {
            miniEpgNowNextMap = (application as PeachyStreamApp).container.repository
                .getChannelNowNextSnapshot(profileId, list)
        }
    }

    private fun toggleFavoriteInMiniEpg(channel: ChannelEntity) {
        val newFav = !channel.isFavorite
        val updated = channel.copy(isFavorite = newFav)
        liveChannels = liveChannels.map { if (it.id == channel.id) updated else it }
        if (activeChannel?.id == channel.id) activeChannel = updated
        if (previousChannel?.id == channel.id) previousChannel = updated
        skipToastMessage = if (newFav) "Added ${channel.name} to Favorites" else "Removed ${channel.name} from Favorites"
        lifecycleScope.launch {
            (application as PeachyStreamApp).container.repository.toggleChannelFavorite(channel.id, newFav)
        }
    }

    private fun refreshAvailableTracks(tracks: Tracks) {
        val audios = mutableListOf<TrackOption>()
        val audioCandidates = mutableListOf<Pair<AudioTrackCandidate, Tracks.Group>>()
        val subs = mutableListOf<TrackOption>()

        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val supported = group.isTrackSupported(i)
                        val candidate = AudioTrackCandidate(
                            groupIndex = groupIdx,
                            trackIndex = i,
                            language = fmt.language,
                            label = fmt.label,
                            mimeType = fmt.sampleMimeType,
                            codecs = fmt.codecs,
                            channelCount = fmt.channelCount,
                            bitrate = fmt.bitrate,
                            roleFlags = fmt.roleFlags,
                            selectionFlags = fmt.selectionFlags,
                            isSupported = supported,
                            isSelected = group.isTrackSelected(i)
                        )
                        audioCandidates.add(candidate to group)
                        audios.add(
                            TrackOption(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = AudioTrackSelectorHelper.formatTrackLabel(candidate),
                                isSelected = candidate.isSelected,
                                trackGroup = group,
                                isSupported = supported
                            )
                        )
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lang = AudioTrackSelectorHelper.friendlyLanguageName(fmt.language)
                        val labelParts = listOfNotNull(
                            fmt.label?.takeIf { it.isNotBlank() },
                            lang.takeIf { it != "Original" || fmt.label.isNullOrBlank() }
                        ).distinct()
                        subs.add(
                            TrackOption(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = labelParts.joinToString(" • ").ifBlank { "Subtitle ${i + 1}" },
                                isSelected = group.isTrackSelected(i),
                                trackGroup = group,
                                isSupported = group.isTrackSupported(i)
                            )
                        )
                    }
                }
            }
        }
        audioTracks = audios
        subtitleTracks = subs

        // Automatically ensure the best supported primary English / default audio track is active.
        // Re-evaluates whenever the discovered audio track set changes (e.g. late-arriving AC-3 English
        // PIDs in live MPEG-TS / HLS broadcasts), unless the user manually picked a track.
        if (!userSelectedAudioTrack && audioCandidates.isNotEmpty()) {
            val signature = audioCandidates.joinToString("|") { (c, _) ->
                "${c.groupIndex}:${c.trackIndex}:${c.language}:${c.label}:${c.mimeType}:${c.channelCount}:${c.isSupported}"
            }
            if (signature != lastAutoEvaluatedAudioSignature) {
                lastAutoEvaluatedAudioSignature = signature
                val best = AudioTrackSelectorHelper.pickBestAudioTrack(audioCandidates.map { it.first })
                if (best != null && !best.isSelected) {
                    val targetGroup = audioCandidates.firstOrNull {
                        it.first.groupIndex == best.groupIndex && it.first.trackIndex == best.trackIndex
                    }?.second
                    if (targetGroup != null) {
                        val player = exoPlayer
                        if (player != null) {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setOverrideForType(
                                    TrackSelectionOverride(
                                        targetGroup.mediaTrackGroup,
                                        listOf(best.trackIndex)
                                    )
                                )
                                .build()
                        }
                    }
                }
            }
        }
    }

    private fun applyTrackSelection(option: TrackOption) {
        val player = exoPlayer ?: return
        val builder = player.trackSelectionParameters.buildUpon()
        if (option.trackGroup.type == C.TRACK_TYPE_TEXT) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            subtitlesDisabled = false
        } else if (option.trackGroup.type == C.TRACK_TYPE_AUDIO) {
            userSelectedAudioTrack = true
        }
        builder.setOverrideForType(
            TrackSelectionOverride(option.trackGroup.mediaTrackGroup, listOf(option.trackIndex))
        )
        player.trackSelectionParameters = builder.build()
    }

    private fun disableSubtitles() {
        val player = exoPlayer ?: return
        subtitlesDisabled = true
        PeachyPlayerBuilder.disableSubtitles(player)
    }

    private var pipReceiverRegistered = false

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_PIP_TOGGLE_PLAY) {
                val player = exoPlayer ?: return
                if (player.isPlaying) player.pause() else player.play()
                updatePipParams()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipParams(): PictureInPictureParams {
        val toggleIntent = PendingIntent.getBroadcast(
            this,
            101,
            Intent(ACTION_PIP_TOGGLE_PLAY).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playingNow = exoPlayer?.isPlaying ?: isPlaying
        val iconRes = if (playingNow) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val label = if (playingNow) "Pause" else "Play"
        val action = RemoteAction(
            AndroidIcon.createWithResource(this, iconRes),
            label,
            label,
            toggleIntent
        )
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(listOf(action))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoPipEnabled && playingNow)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun updatePipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { setPictureInPictureParams(buildPipParams()) }
        }
    }

    private fun enterPipIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                isInPip = true
                showControls = false
                showMiniEpg = false
                showTrackDialog = null
                enterPictureInPictureMode(buildPipParams())
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
            autoPipEnabled &&
            (exoPlayer?.isPlaying == true || isPlaying)
        ) {
            enterPipIfSupported()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPip = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            enteredPipDuringSession = true
            showControls = false
            showMiniEpg = false
            showTrackDialog = null
        } else {
            enteredPipDuringSession = false
            hideSystemBars()
        }
        updatePipParams()
    }

    private fun performSkipSegment(segment: SkipSegment) {
        val player = exoPlayer ?: return
        val upcoming = nextEpisode
        if (segment.type == SkipSegmentType.OUTRO &&
            isSeriesVod &&
            autoPlayNextEpisode &&
            upcoming != null
        ) {
            dismissedSkipTypes = dismissedSkipTypes + segment.type
            markCurrentEpisodeCompleted()
            playNextEpisode(upcoming)
            return
        }
        val rawEnd = if (segment.endMs == Long.MAX_VALUE) durationMs else segment.endMs
        val maxTarget = if (durationMs > 1_000L) durationMs - 1_000L else rawEnd
        val targetMs = rawEnd.coerceAtMost(maxTarget).coerceAtLeast(0L)
        player.seekTo(targetMs)
        currentPositionMs = targetMs
        dismissedSkipTypes = dismissedSkipTypes + segment.type
        skipToastMessage = segment.type.skippedLabel
    }

    private fun restartVodFromBeginning() {
        val player = exoPlayer ?: return
        if (isLiveStream) return
        resumedFromBannerMs = 0L
        dismissedSkipTypes = emptySet()
        autoSkippedTypes = emptySet()
        player.seekTo(0L)
        currentPositionMs = 0L
        if (!player.isPlaying) {
            player.play()
        }
        skipToastMessage = "Started over from beginning"
        val repo = (application as PeachyStreamApp).container.repository
        val dur = player.duration.coerceAtLeast(0L)
        lifecycleScope.launch {
            if (episodeId > 0L && seriesId > 0L) {
                repo.saveEpisodeProgress(episodeId, seriesId, 0L, dur)
            } else if (vodId > 0L) {
                repo.saveVodProgress(vodId, 0L, dur)
            }
        }
    }

    private fun markCurrentEpisodeCompleted() {
        if (!isSeriesVod || episodeId <= 0L || seriesId <= 0L) return
        val repo = (application as PeachyStreamApp).container.repository
        val dur = (exoPlayer?.duration ?: durationMs).coerceAtLeast(0L)
        val finishedEpId = episodeId
        val finishedSeriesId = seriesId
        if (!simklHasScrobbledStop) {
            simklHasScrobbledStop = true
            val scrobbleDur = dur.coerceAtLeast(1L)
            dispatchSimklScrobble("stop", scrobbleDur, scrobbleDur)
        }
        lifecycleScope.launch {
            if (dur > 0L) {
                repo.saveEpisodeProgress(finishedEpId, finishedSeriesId, dur, dur)
            }
        }
    }

    private fun playNextEpisode(next: SeriesEpisodeEntity) {
        if (next.streamUrl.isBlank()) return
        val code = "S%02dE%02d".format(next.seasonNumber, next.episodeNumber)
        val resumeMs = VodResumeHelper.effectiveResumeMs(next.resumePositionMs, next.durationMs)
        episodeId = next.id
        seasonNumber = next.seasonNumber
        episodeNumber = next.episodeNumber
        currentTitle = "$mediaTitle • $code"
        currentSubtitle = next.title
        currentStreamUrl = next.streamUrl
        initialResumeMs = resumeMs
        localLastWatchedAtMs = next.lastWatchedAt
        startFromBeginningRequested = false
        simklHasScrobbledStart = false
        simklHasScrobbledStop = false
        resumedFromBannerMs = if (resumeMs >= VodResumeHelper.MIN_RESUME_MS) resumeMs else 0L
        currentPositionMs = resumeMs
        durationMs = 0L
        skipSegmentsResult = null
        dismissedSkipTypes = emptySet()
        autoSkippedTypes = emptySet()
        nextEpisode = EpisodeQueueHelper.findNextEpisode(
            episodes = seriesEpisodes,
            currentEpisodeId = next.id,
            currentSeason = next.seasonNumber,
            currentEpisodeNumber = next.episodeNumber
        )
        episodePlaybackKey++
        skipToastMessage = "Up Next: $code"
        playMedia(next.streamUrl, startPositionMs = resumeMs)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (showControls && event.action == KeyEvent.ACTION_DOWN) {
            controlsInteractionTick++
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val player = exoPlayer
        val activeSeg = if (!isLiveStream && !isCatchupStream) {
            skipSegmentsResult
                ?.activeSegmentAt(currentPositionMs, durationMs)
                ?.takeUnless { it.type in dismissedSkipTypes }
        } else {
            null
        }
        val action = PlayerRemoteControl.resolveKeyDown(
            keyCode = keyCode,
            isLive = isLiveStream,
            isCatchup = isCatchupStream,
            isInPip = isInPip,
            showControls = showControls,
            showMiniEpg = showMiniEpg,
            hasTrackDialog = showTrackDialog != null,
            hasActiveSkipSegment = activeSeg != null
        )
        when (action) {
            PlayerRemoteAction.SHOW_CONTROLS -> {
                showZapBanner = false
                showControls = true
                controlsInteractionTick++
                return true
            }

            PlayerRemoteAction.HIDE_CONTROLS -> {
                showControls = false
                return true
            }

            PlayerRemoteAction.OPEN_MINI_EPG -> {
                showControls = false
                showZapBanner = false
                showMiniEpg = true
                refreshMiniEpgIfNeeded()
                return true
            }

            PlayerRemoteAction.CLOSE_MINI_EPG -> {
                showMiniEpg = false
                return true
            }

            PlayerRemoteAction.TOGGLE_PLAY_PAUSE -> {
                if (player != null) {
                    if (player.isPlaying) player.pause() else player.play()
                    showControls = true
                    controlsInteractionTick++
                    return true
                }
            }

            PlayerRemoteAction.ZAP_PREV_CHANNEL -> {
                zapChannel(-1, openControls = false)
                return true
            }

            PlayerRemoteAction.ZAP_NEXT_CHANNEL -> {
                zapChannel(+1, openControls = false)
                return true
            }

            PlayerRemoteAction.SWITCH_LAST_CHANNEL -> {
                switchToLastPlayedChannel()
                return true
            }

            PlayerRemoteAction.SKIP_ACTIVE_SEGMENT -> {
                if (activeSeg != null) {
                    performSkipSegment(activeSeg)
                    return true
                }
            }

            PlayerRemoteAction.SEEK_BACK_10S -> {
                if (player != null) {
                    player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                    showControls = true
                    controlsInteractionTick++
                    return true
                }
            }

            PlayerRemoteAction.SEEK_FORWARD_10S -> {
                if (player != null) {
                    player.seekTo(player.currentPosition + 10_000L)
                    showControls = true
                    controlsInteractionTick++
                    return true
                }
            }

            PlayerRemoteAction.PASS_TO_UI -> Unit
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun finish() {
        super.finish()
        if (startedFromLivePreview && isLiveStream && !isInPip && !enteredPipDuringSession) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Do NOT pause ExoPlayer in onPause(): Android keeps PiP and multi-window activities
        // in the paused (but still started & visible) state. Playback pauses cleanly in onStop()
        // when the user actually closes PiP or backgrounds the app without PiP.
        persistVodProgress()

        // Hand the shared live player back BEFORE MainActivity.onResume() runs so there is zero stutter.
        if (isFinishing &&
            !isChangingConfigurations &&
            startedFromLivePreview &&
            isLiveStream &&
            !isInPip &&
            !enteredPipDuringSession &&
            !handedBackToPreview
        ) {
            exoPlayer?.let { p ->
                handedBackToPreview = true
                playerListener?.let { p.removeListener(it) }
                playerListener = null
                (application as PeachyStreamApp).container.livePreviewPlayerManager
                    .beginReturnToPreview(p, fullscreenPlayerView)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        persistVodProgress()
        if (!handedBackToPreview) {
            exoPlayer?.pause()
        }
    }

    override fun onDestroy() {
        if (pipReceiverRegistered) {
            runCatching { unregisterReceiver(pipActionReceiver) }
            pipReceiverRegistered = false
        }
        persistVodProgress()
        if (!isLiveStream && !isCatchupStream && simklHasScrobbledStart && !simklHasScrobbledStop) {
            val pos = (exoPlayer?.currentPosition ?: currentPositionMs).coerceAtLeast(0L)
            val dur = (exoPlayer?.duration ?: durationMs).coerceAtLeast(0L)
            if (dur > 0L && pos >= 3_000L) {
                simklHasScrobbledStop = true
                dispatchSimklScrobble("stop", pos, dur)
            }
        }
        playerListener?.let { listener ->
            exoPlayer?.removeListener(listener)
        }
        playerListener = null
        if (!handedBackToPreview) {
            fullscreenPlayerView?.player = null
            if (startedFromLivePreview) {
                (application as PeachyStreamApp).container.livePreviewPlayerManager
                    .onFullscreenReleased(exoPlayer)
            }
            exoPlayer?.release()
        }
        fullscreenPlayerView = null
        exoPlayer = null
        super.onDestroy()
    }

    private fun dispatchSimklScrobble(action: String, positionMs: Long, totalDurationMs: Long) {
        if (isLiveStream || isCatchupStream) return
        val title = mediaTitle
        if (title.isBlank()) return
        val year = mediaYear
        val isSeries = isSeriesVod
        val season = seasonNumber
        val episode = episodeNumber
        val dur = totalDurationMs.coerceAtLeast(durationMs).coerceAtLeast(0L)
        if (dur <= 0L) return
        val pos = positionMs.coerceAtLeast(0L)
        val simkl = (application as PeachyStreamApp).container.simklSyncManager
        scrobbleScope.launch {
            simkl.scrobblePlaybackEvent(
                action = action,
                rawTitle = title,
                yearHint = year,
                isSeries = isSeries,
                season = season,
                episode = episode,
                positionMs = pos,
                durationMs = dur
            )
        }
    }

    private fun maybeApplySimklCrossDeviceResume(player: ExoPlayer) {
        if (isLiveStream || isCatchupStream || startFromBeginningRequested) return
        val key = episodePlaybackKey
        if (simklResumeCheckedForKey == key) return
        val dur = player.duration.coerceAtLeast(0L)
        if (dur < 60_000L) return
        simklResumeCheckedForKey = key

        val title = mediaTitle
        val year = mediaYear
        val isSeries = isSeriesVod
        val season = seasonNumber
        val episode = episodeNumber
        val localPos = initialResumeMs
        val localTs = localLastWatchedAtMs
        val simkl = (application as PeachyStreamApp).container.simklSyncManager

        lifecycleScope.launch {
            val resolution = simkl.resolveLiveSimklResumeMs(
                isSeries = isSeries,
                mediaTitle = title,
                mediaYear = year,
                season = season,
                episode = episode,
                localPositionMs = localPos,
                localLastWatchedAtMs = localTs,
                actualDurationMs = dur
            )
            if (resolution.source == com.peachystream.iptv.data.simkl.SimklProgressResolution.Source.SIMKL &&
                resolution.resumePositionMs >= VodResumeHelper.MIN_RESUME_MS &&
                episodePlaybackKey == key
            ) {
                val activePlayer = exoPlayer ?: return@launch
                if (kotlin.math.abs(activePlayer.currentPosition - resolution.resumePositionMs) > 10_000L) {
                    activePlayer.seekTo(resolution.resumePositionMs)
                    currentPositionMs = resolution.resumePositionMs
                    resumedFromBannerMs = resolution.resumePositionMs
                    skipToastMessage = "Resumed from Simkl (${VodResumeHelper.formatTimestamp(resolution.resumePositionMs)})"
                }
            }
        }
    }

    private fun persistVodProgress() {
        if (isLiveStream) return
        val player = exoPlayer ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.coerceAtLeast(0L)
        if (pos < 3_000L) return
        val repo = (application as PeachyStreamApp).container.repository
        lifecycleScope.launch {
            if (episodeId > 0L && seriesId > 0L) {
                repo.saveEpisodeProgress(episodeId, seriesId, pos, dur)
            } else if (vodId > 0L) {
                repo.saveVodProgress(vodId, pos, dur)
            }
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    companion object {
        private const val ACTION_PIP_TOGGLE_PLAY = "com.peachystream.iptv.ACTION_PIP_TOGGLE_PLAY"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_STREAM_URL = "extra_stream_url"
        private const val EXTRA_FALLBACK_STREAM_URL = "extra_fallback_stream_url"
        private const val EXTRA_IS_LIVE = "extra_is_live"
        private const val EXTRA_IS_CATCHUP = "extra_is_catchup"
        private const val EXTRA_REUSE_LIVE_PREVIEW = "extra_reuse_live_preview"
        private const val EXTRA_CHANNEL_ID = "extra_channel_id"
        private const val EXTRA_CATEGORY_NAME = "extra_category_name"
        private const val EXTRA_VOD_ID = "extra_vod_id"
        private const val EXTRA_EPISODE_ID = "extra_episode_id"
        private const val EXTRA_SERIES_ID = "extra_series_id"
        private const val EXTRA_RESUME_MS = "extra_resume_ms"
        private const val EXTRA_START_FROM_BEGINNING = "extra_start_from_beginning"
        private const val EXTRA_USER_AGENT = "extra_user_agent"
        private const val EXTRA_REFERRER = "extra_referrer"
        private const val EXTRA_MEDIA_TITLE = "extra_media_title"
        private const val EXTRA_MEDIA_YEAR = "extra_media_year"
        private const val EXTRA_IS_SERIES = "extra_is_series"
        private const val EXTRA_SEASON_NUMBER = "extra_season_number"
        private const val EXTRA_EPISODE_NUMBER = "extra_episode_number"

        fun createLiveIntent(
            context: Context,
            channel: ChannelEntity,
            reuseLivePreview: Boolean = false,
            categoryName: String? = null
        ): Intent {
            return Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_TITLE, channel.name)
                putExtra(EXTRA_SUBTITLE, "${channel.groupTitle} • #${channel.channelNumber}")
                putExtra(EXTRA_STREAM_URL, channel.streamUrl)
                putExtra(EXTRA_IS_LIVE, true)
                putExtra(EXTRA_IS_CATCHUP, false)
                putExtra(EXTRA_REUSE_LIVE_PREVIEW, reuseLivePreview)
                putExtra(EXTRA_CHANNEL_ID, channel.id)
                if (!categoryName.isNullOrBlank()) {
                    putExtra(EXTRA_CATEGORY_NAME, categoryName)
                }
                putExtra(EXTRA_USER_AGENT, channel.userAgent)
                putExtra(EXTRA_REFERRER, channel.referrer)
            }
        }

        fun createCatchupIntent(
            context: Context,
            channel: ChannelEntity,
            programTitle: String,
            timeLabel: String,
            streamUrl: String,
            fallbackStreamUrl: String? = null
        ): Intent {
            return Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_TITLE, programTitle)
                putExtra(EXTRA_SUBTITLE, "${channel.name} • $timeLabel")
                putExtra(EXTRA_STREAM_URL, streamUrl)
                putExtra(EXTRA_FALLBACK_STREAM_URL, fallbackStreamUrl)
                putExtra(EXTRA_IS_LIVE, false)
                putExtra(EXTRA_IS_CATCHUP, true)
                putExtra(EXTRA_CHANNEL_ID, channel.id)
                putExtra(EXTRA_USER_AGENT, channel.userAgent)
                putExtra(EXTRA_REFERRER, channel.referrer)
            }
        }

        fun createVodIntent(
            context: Context,
            title: String,
            subtitle: String,
            streamUrl: String,
            vodId: Long,
            episodeId: Long = -1L,
            seriesId: Long = -1L,
            resumeMs: Long = 0L,
            startFromBeginning: Boolean = false,
            mediaTitle: String = title,
            mediaYear: String = "",
            isSeries: Boolean = seriesId > 0L,
            seasonNumber: Int = 0,
            episodeNumber: Int = 0
        ): Intent {
            return Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_STREAM_URL, streamUrl)
                putExtra(EXTRA_IS_LIVE, false)
                putExtra(EXTRA_IS_CATCHUP, false)
                putExtra(EXTRA_VOD_ID, vodId)
                putExtra(EXTRA_EPISODE_ID, episodeId)
                putExtra(EXTRA_SERIES_ID, seriesId)
                putExtra(EXTRA_RESUME_MS, if (startFromBeginning) 0L else resumeMs)
                putExtra(EXTRA_START_FROM_BEGINNING, startFromBeginning)
                putExtra(EXTRA_MEDIA_TITLE, mediaTitle)
                putExtra(EXTRA_MEDIA_YEAR, mediaYear)
                putExtra(EXTRA_IS_SERIES, isSeries)
                putExtra(EXTRA_SEASON_NUMBER, seasonNumber)
                putExtra(EXTRA_EPISODE_NUMBER, episodeNumber)
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayerScreenContent(
    player: ExoPlayer,
    title: String,
    subtitle: String,
    isLive: Boolean,
    isCatchup: Boolean = false,
    isInPip: Boolean,
    showControls: Boolean,
    showZapBanner: Boolean = false,
    hasTrackDialog: Boolean = false,
    isPlaying: Boolean,
    isBuffering: Boolean,
    errorText: String?,
    positionMs: Long,
    durationMs: Long,
    resizeModeIndex: Int,
    playbackSpeed: Float,
    hasLiveChannels: Boolean,
    showMiniEpg: Boolean,
    showChannelNumbers: Boolean = true,
    currentCategoryLabel: String = "Channels",
    activeChannel: ChannelEntity? = null,
    activeChannelNowNext: ChannelNowNext? = null,
    channels: List<ChannelEntity>,
    activeChannelIndex: Int,
    miniEpgNowNextMap: Map<Long, ChannelNowNext> = emptyMap(),
    activeSkipSegment: SkipSegment? = null,
    skipToastMessage: String? = null,
    resumedFromBannerMs: Long = 0L,
    nextEpisodeLabel: String? = null,
    autoPlayNextEpisode: Boolean = true,
    onSkipSegment: (SkipSegment) -> Unit = {},
    onDismissSkipSegment: (SkipSegment) -> Unit = {},
    onStartOver: () -> Unit = {},
    onDismissResumeBanner: () -> Unit = {},
    onPlayNextEpisode: () -> Unit = {},
    onToggleControls: () -> Unit,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekDelta: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onPrevChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onSelectChannel: (Int) -> Unit,
    onCloseMiniEpg: () -> Unit,
    onToggleChannelFavorite: (ChannelEntity) -> Unit = {},
    onOpenAudioDialog: () -> Unit,
    onOpenSubtitleDialog: () -> Unit,
    onCycleResizeMode: () -> Unit,
    onCycleSpeed: () -> Unit,
    onEnterPip: () -> Unit,
    onRetry: () -> Unit,
    onPlayerViewReady: (PlayerView) -> Unit = { it.player = player }
) {
    val resizeMode = when (resizeModeIndex) {
        1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }
    val playPauseFocusRequester = remember { FocusRequester() }
    val miniEpgListState = rememberLazyListState()
    val activeRowFocusRequester = remember { FocusRequester() }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }

    LaunchedEffect(showControls, showMiniEpg, hasTrackDialog) {
        if (showControls && !showMiniEpg && !hasTrackDialog) {
            delay(60L)
            runCatching { playPauseFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(showMiniEpg, activeChannelIndex, channels.size) {
        if (showMiniEpg && channels.isNotEmpty()) {
            val targetIdx = if (activeChannelIndex in channels.indices) activeChannelIndex else 0
            miniEpgListState.scrollToItem((targetIdx - 2).coerceAtLeast(0))
            delay(90L)
            runCatching { activeRowFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isInPip, showMiniEpg) {
                detectTapGestures {
                    if (!isInPip) {
                        if (showMiniEpg) onCloseMiniEpg() else onToggleControls()
                    }
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.resizeMode = resizeMode
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    setKeepContentOnPlayerReset(true)
                    onPlayerViewReady(this)
                }
            },
            update = { view ->
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && errorText == null) {
            CircularProgressIndicator(
                color = PeachyColors.PeachPrimary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (errorText != null && !isInPip) {
            Surface(
                color = PeachyColors.SurfaceDark.copy(alpha = 0.92f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(errorText, color = PeachyColors.TextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                    ) {
                        Text("Retry Stream", color = PeachyColors.PeachPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.78f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.84f)
                            )
                        )
                    )
            ) {
                // Top Bar (Categories button removed on Live TV — press Left for Mini EPG overlay)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.tvFocusHighlight(CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isLive) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(PeachyColors.LiveRed)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            } else if (isCatchup) {
                                Surface(
                                    color = PeachyColors.PeachPrimary.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "CATCH-UP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PeachyColors.PeachPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.PeachSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!isLive && !isCatchup) {
                        IconButton(
                            onClick = onStartOver,
                            modifier = Modifier.tvFocusHighlight(CircleShape)
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = "Start Over", tint = Color.White)
                        }
                        if (nextEpisodeLabel != null) {
                            IconButton(
                                onClick = onPlayNextEpisode,
                                modifier = Modifier.tvFocusHighlight(CircleShape)
                            ) {
                                Icon(Icons.Filled.SkipNext, contentDescription = "Next Episode ($nextEpisodeLabel)", tint = Color.White)
                            }
                        }
                    }
                    IconButton(
                        onClick = onOpenAudioDialog,
                        modifier = Modifier.tvFocusHighlight(CircleShape)
                    ) {
                        Icon(Icons.Filled.Audiotrack, contentDescription = "Audio Tracks", tint = Color.White)
                    }
                    IconButton(
                        onClick = onOpenSubtitleDialog,
                        modifier = Modifier.tvFocusHighlight(CircleShape)
                    ) {
                        Icon(Icons.Filled.ClosedCaption, contentDescription = "Subtitles", tint = Color.White)
                    }
                    IconButton(
                        onClick = onCycleResizeMode,
                        modifier = Modifier.tvFocusHighlight(CircleShape)
                    ) {
                        Icon(Icons.Filled.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White)
                    }
                    if (!isLive) {
                        IconButton(
                            onClick = onCycleSpeed,
                            modifier = Modifier.tvFocusHighlight(CircleShape)
                        ) {
                            Icon(Icons.Filled.Speed, contentDescription = "Playback Speed", tint = Color.White)
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        IconButton(
                            onClick = onEnterPip,
                            modifier = Modifier.tvFocusHighlight(CircleShape)
                        ) {
                            Icon(Icons.Filled.PictureInPictureAlt, contentDescription = "PiP", tint = PeachyColors.PeachPrimary)
                        }
                    }
                }

                // Center Playback Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isLive && hasLiveChannels) {
                        IconButton(
                            onClick = onPrevChannel,
                            modifier = Modifier.tvFocusHighlight(CircleShape)
                        ) {
                            Icon(
                                Icons.Filled.SkipPrevious,
                                contentDescription = "Previous Channel",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    } else if (!isLive) {
                        IconButton(
                            onClick = { onSeekDelta(-10_000L) },
                            modifier = Modifier.tvFocusHighlight(CircleShape)
                        ) {
                            Icon(
                                Icons.Filled.Replay10,
                                contentDescription = "Rewind 10s",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = PeachyColors.PeachPrimary,
                        modifier = Modifier
                            .size(64.dp)
                            .focusRequester(playPauseFocusRequester)
                            .tvFocusHighlight(CircleShape, focusedScale = 1.08f)
                            .clickable(onClick = onPlayPause)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = PeachyColors.ObsidianBg,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    if (isLive && hasLiveChannels) {
                        IconButton(
                            onClick = onNextChannel,
                            modifier = Modifier.tvFocusHighlight(CircleShape)
                        ) {
                            Icon(
                                Icons.Filled.SkipNext,
                                contentDescription = "Next Channel",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    } else if (!isLive) {
                        IconButton(
                            onClick = { onSeekDelta(10_000L) },
                            modifier = Modifier.tvFocusHighlight(CircleShape)
                        ) {
                            Icon(
                                Icons.Filled.Forward10,
                                contentDescription = "Forward 10s",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                // Bottom Seekbar / Live Indicator & Remote Legend
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    if (!isLive && durationMs > 0L) {
                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                            onValueChange = { onSeekTo(it.toLong()) },
                            valueRange = 0f..durationMs.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = PeachyColors.PeachPrimary,
                                activeTrackColor = PeachyColors.PeachPrimary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatMs(positionMs), color = Color.White, style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = "${playbackSpeed}x • ${formatMs(durationMs)}",
                                color = PeachyColors.PeachSoft,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    } else {
                        val currentProg = activeChannelNowNext?.current
                        if (currentProg != null) {
                            Text(
                                text = "${currentProg.title} (${timeFmt.format(Date(currentProg.startTimeMs))} – ${timeFmt.format(Date(currentProg.endTimeMs))})",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "● LIVE STREAM",
                                color = PeachyColors.LiveRed,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "▲▼ Channel • ◀ Mini Guide • ▶ Last Channel",
                                color = PeachyColors.PeachSoft.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (resizeModeIndex) {
                                    1 -> "Fill Screen"
                                    2 -> "Zoom"
                                    else -> "Fit Aspect"
                                },
                                color = PeachyColors.TextSecondary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // Non-focusable Channel Zap HUD Banner (shows briefly on Live launch & Up/Down/Right zaps)
        AnimatedVisibility(
            visible = showZapBanner && isLive && !isInPip && !showControls && !showMiniEpg,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            val ch = activeChannel
            val currentProg = activeChannelNowNext?.current
            val nowMs = System.currentTimeMillis()
            val progProgress = if (currentProg != null && currentProg.endTimeMs > currentProg.startTimeMs) {
                ((nowMs - currentProg.startTimeMs).toFloat() / (currentProg.endTimeMs - currentProg.startTimeMs).toFloat())
                    .coerceIn(0f, 1f)
            } else {
                0f
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xE816131A),
                border = BorderStroke(1.dp, PeachyColors.PeachPrimary.copy(alpha = 0.55f)),
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PeachyColors.SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!ch?.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = ch?.logoUrl,
                                contentDescription = title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(3.dp)
                            )
                        } else {
                            Text(
                                text = title.take(2).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = PeachyColors.PeachPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(PeachyColors.LiveRed)
                            )
                            Text(
                                text = if (ch != null && showChannelNumbers) "#${ch.channelNumber} $title" else title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (ch?.isFavorite == true) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = "Favorite",
                                    tint = PeachyColors.AmberStar,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (!ch?.groupTitle.isNullOrBlank()) {
                                Surface(
                                    color = PeachyColors.SurfaceElevated,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = ch!!.groupTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PeachyColors.PeachSoft,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (currentProg != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = currentProg.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = "${timeFmt.format(Date(currentProg.startTimeMs))} – ${timeFmt.format(Date(currentProg.endTimeMs))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PeachyColors.TextSecondary,
                                    maxLines = 1
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progProgress },
                                color = PeachyColors.PeachPrimary,
                                trackColor = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                        Text(
                            text = "▲▼ Zap • ◀ Guide • ▶ Last • OK Controls",
                            style = MaterialTheme.typography.labelSmall,
                            color = PeachyColors.PeachSoft.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Brief "Resumed at MM:SS • Start Over" pill when VOD auto-resumes from where user left off
        AnimatedVisibility(
            visible = resumedFromBannerMs >= VodResumeHelper.MIN_RESUME_MS && !isLive && !isCatchup && !isInPip && !showMiniEpg,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 24.dp, bottom = if (showControls) 104.dp else 28.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xE816131A),
                border = BorderStroke(1.2.dp, PeachyColors.PeachSoft.copy(alpha = 0.7f)),
                shadowElevation = 6.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
                ) {
                    Text(
                        text = "Resumed at ${formatMs(resumedFromBannerMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PeachyColors.PeachPrimary.copy(alpha = 0.22f),
                        modifier = Modifier
                            .tvFocusHighlight(RoundedCornerShape(10.dp))
                            .clickable(onClick = onStartOver)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = "Start Over",
                                tint = PeachyColors.PeachPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Start Over",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = PeachyColors.PeachPrimary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismissResumeBanner,
                        modifier = Modifier
                            .size(28.dp)
                            .tvFocusHighlight(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss",
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // SkipDB Floating Skip Button (Intro / Recap / Credits -> Next Episode / Preview)
        AnimatedVisibility(
            visible = activeSkipSegment != null && !isInPip && !showMiniEpg,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = if (showControls) 104.dp else 28.dp)
        ) {
            activeSkipSegment?.let { seg ->
                val isNextEpCreditsSkip = seg.type == SkipSegmentType.OUTRO &&
                    autoPlayNextEpisode &&
                    nextEpisodeLabel != null
                val buttonText = if (isNextEpCreditsSkip) {
                    "Next: $nextEpisodeLabel"
                } else {
                    seg.type.buttonLabel
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xE816131A),
                    border = BorderStroke(1.5.dp, PeachyColors.PeachPrimary),
                    shadowElevation = 8.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .tvFocusHighlight(RoundedCornerShape(10.dp))
                                .clickable { onSkipSegment(seg) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (isNextEpCreditsSkip) Icons.Filled.SkipNext else Icons.Filled.FastForward,
                                contentDescription = buttonText,
                                tint = PeachyColors.PeachPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = buttonText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "OK",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDismissSkipSegment(seg) },
                            modifier = Modifier
                                .size(32.dp)
                                .tvFocusHighlight(CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss skip",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Brief confirmation toast
        AnimatedVisibility(
            visible = skipToastMessage != null && !isInPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 24.dp)
        ) {
            skipToastMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PeachyColors.PeachPrimary.copy(alpha = 0.92f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FastForward,
                            contentDescription = null,
                            tint = PeachyColors.OnPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = PeachyColors.OnPrimary
                        )
                    }
                }
            }
        }

        // Left-Side Mini EPG List Overlay (press Left during live playback to browse current category)
        AnimatedVisibility(
            visible = showMiniEpg,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(360.dp)
        ) {
            Surface(
                color = PeachyColors.SurfaceDark.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, PeachyColors.BorderSubtle),
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxSize()
            ) {
                val nowMs = System.currentTimeMillis()
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentCategoryLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = PeachyColors.PeachSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${channels.size} channels • OK: Watch • Hold OK: Fav • ▶/Back: Close",
                                style = MaterialTheme.typography.labelSmall,
                                color = PeachyColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onCloseMiniEpg,
                            modifier = Modifier
                                .size(30.dp)
                                .tvFocusHighlight(CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close Mini Guide",
                                tint = PeachyColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyColumn(
                        state = miniEpgListState,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(channels, key = { _, ch -> ch.id }) { idx, ch ->
                            val selected = idx == activeChannelIndex
                            val nowNext = miniEpgNowNextMap[ch.id]
                            val currentProg = nowNext?.current
                            val nextProg = nowNext?.next
                            val progProgress = if (currentProg != null && currentProg.endTimeMs > currentProg.startTimeMs) {
                                ((nowMs - currentProg.startTimeMs).toFloat() / (currentProg.endTimeMs - currentProg.startTimeMs).toFloat())
                                    .coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) PeachyColors.PeachPrimary.copy(alpha = 0.22f) else PeachyColors.SurfaceElevated,
                                border = if (selected) BorderStroke(1.2.dp, PeachyColors.PeachPrimary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (selected || (activeChannelIndex !in channels.indices && idx == 0)) {
                                            Modifier.focusRequester(activeRowFocusRequester)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .tvFocusHighlight(RoundedCornerShape(10.dp))
                                    .peachyClickable(
                                        onClick = { onSelectChannel(idx) },
                                        onLongClick = { onToggleChannelFavorite(ch) }
                                    )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(PeachyColors.SurfaceDark),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!ch.logoUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = ch.logoUrl,
                                                contentDescription = ch.name,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize().padding(2.dp)
                                            )
                                        } else {
                                            Text(
                                                text = ch.name.take(2).uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PeachyColors.PeachPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            if (selected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(PeachyColors.LiveRed)
                                                )
                                            }
                                            Text(
                                                text = if (showChannelNumbers) "#${ch.channelNumber} ${ch.name}" else ch.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (selected) PeachyColors.PeachPrimary else PeachyColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (ch.isFavorite) {
                                                Icon(
                                                    imageVector = Icons.Filled.Star,
                                                    contentDescription = "Favorite",
                                                    tint = PeachyColors.AmberStar,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        if (currentProg != null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = currentProg.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = PeachyColors.TextPrimary.copy(alpha = 0.9f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                                                )
                                                Text(
                                                    text = timeFmt.format(Date(currentProg.endTimeMs)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PeachyColors.TextSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { progProgress },
                                                color = PeachyColors.PeachPrimary,
                                                trackColor = Color.White.copy(alpha = 0.16f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(2.5.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                            )
                                            if (nextProg != null) {
                                                Text(
                                                    text = "Next (${timeFmt.format(Date(nextProg.startTimeMs))}): ${nextProg.title}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PeachyColors.TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "Live stream",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PeachyColors.TextSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackSelectorDialog(
    title: String,
    options: List<TrackOption>,
    includeDisableOption: Boolean,
    isDisabled: Boolean,
    onDisable: () -> Unit,
    onSelect: (TrackOption) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PeachyColors.SurfaceDark,
        title = { Text(title, color = PeachyColors.TextPrimary) },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.heightIn(max = 360.dp)
            ) {
                if (includeDisableOption) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDisabled) PeachyColors.PeachPrimary.copy(alpha = 0.22f) else PeachyColors.SurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusHighlight(RoundedCornerShape(10.dp))
                                .clickable(onClick = onDisable)
                        ) {
                            Text(
                                text = "Off / Disabled",
                                color = if (isDisabled) PeachyColors.PeachPrimary else PeachyColors.TextPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                if (options.isEmpty()) {
                    item {
                        Text(
                            text = "No alternate tracks reported by this stream.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextSecondary
                        )
                    }
                } else {
                    items(options) { opt ->
                        val active = opt.isSelected && !isDisabled
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) PeachyColors.PeachPrimary.copy(alpha = 0.22f) else PeachyColors.SurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusHighlight(RoundedCornerShape(10.dp))
                                .clickable(enabled = opt.isSupported) { onSelect(opt) }
                        ) {
                            Text(
                                text = opt.label,
                                color = when {
                                    active -> PeachyColors.PeachPrimary
                                    !opt.isSupported -> PeachyColors.TextSecondary.copy(alpha = 0.55f)
                                    else -> PeachyColors.TextPrimary
                                },
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PeachyColors.PeachPrimary)
            }
        }
    )
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%02d:%02d".format(mins, secs)
}
