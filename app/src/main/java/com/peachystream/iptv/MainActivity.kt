package com.peachystream.iptv

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.peachystream.iptv.data.local.CategoryScope
import com.peachystream.iptv.data.local.LiveSortOrder
import com.peachystream.iptv.data.local.VodSortOrder
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.local.isAndroidTv
import com.peachystream.iptv.player.LivePreviewPolicy
import com.peachystream.iptv.player.PlayerActivity
import com.peachystream.iptv.ui.MainDestination
import com.peachystream.iptv.ui.MainViewModel
import com.peachystream.iptv.data.update.AppUpdateState
import com.peachystream.iptv.ui.components.AppUpdateDialog
import com.peachystream.iptv.ui.components.ManageCategoriesDialog
import com.peachystream.iptv.ui.components.PeachyLogo
import com.peachystream.iptv.ui.screens.HomeScreen
import com.peachystream.iptv.ui.screens.LiveTvScreen
import com.peachystream.iptv.ui.screens.LoginScreen
import com.peachystream.iptv.ui.screens.ProfilesSettingsScreen
import com.peachystream.iptv.ui.screens.SportsHubScreen
import com.peachystream.iptv.ui.screens.UniversalSearchScreen
import com.peachystream.iptv.ui.screens.VodScreen
import com.peachystream.iptv.ui.theme.AppThemePreset
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.PeachyStreamTheme
import com.peachystream.iptv.ui.theme.tvFocusHighlight

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as PeachyStreamApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val playerSettings by viewModel.playerSettings.collectAsState()
            val preset = remember(playerSettings.themeId) { AppThemePreset.fromId(playerSettings.themeId) }

            LaunchedEffect(preset) {
                @Suppress("DEPRECATION")
                window.statusBarColor = preset.palette.background.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = preset.palette.surface.toArgb()
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = preset.palette.isLight
                insetsController.isAppearanceLightNavigationBars = preset.palette.isLight
            }

            PeachyStreamTheme(themeId = playerSettings.themeId) {
                PeachyStreamRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun PeachyStreamRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isTv = remember(context) { isAndroidTv(context) }
    val useRail = isTv || config.screenWidthDp >= 720
    val supportsLivePreview = remember(isTv, config.smallestScreenWidthDp) {
        LivePreviewPolicy.supportsLiveMiniPreview(
            isTv = isTv,
            smallestScreenWidthDp = config.smallestScreenWidthDp
        )
    }

    var currentDestination by rememberSaveable { mutableStateOf(MainDestination.HOME) }
    var previousNonSearchDestination by rememberSaveable { mutableStateOf(MainDestination.HOME) }
    var hasAppliedStartupDestination by rememberSaveable { mutableStateOf(false) }
    var manageCategoriesScope by remember { mutableStateOf<CategoryScope?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val isSessionLoaded by viewModel.isSessionLoaded.collectAsState()
    val initialStartupDestination by viewModel.initialStartupDestination.collectAsState()

    LaunchedEffect(isSessionLoaded, initialStartupDestination) {
        if (isSessionLoaded && !hasAppliedStartupDestination) {
            currentDestination = initialStartupDestination
            previousNonSearchDestination = initialStartupDestination
            hasAppliedStartupDestination = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onHostResumed()
                Lifecycle.Event.ON_STOP -> viewModel.livePreviewManager.onHostStopped()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(currentDestination, supportsLivePreview) {
        if (currentDestination != MainDestination.LIVE_TV || !supportsLivePreview) {
            viewModel.livePreviewManager.stopAndClearPreview()
        }
    }

    val navigateTo: (MainDestination) -> Unit = { target ->
        if (target != MainDestination.SEARCH) {
            previousNonSearchDestination = target
        }
        currentDestination = target
    }

    val mainMenuFocusRequester = remember { FocusRequester() }
    var isRailFocused by remember { mutableStateOf(false) }

    BackHandler(enabled = currentDestination == MainDestination.SEARCH) {
        currentDestination = previousNonSearchDestination
    }

    BackHandler(
        enabled = useRail && isTv && !isRailFocused && currentDestination != MainDestination.SEARCH
    ) {
        runCatching { mainMenuFocusRequester.requestFocus() }
    }

    val profiles by viewModel.profiles.collectAsState()
    val activeProfile by viewModel.activeProfile.collectAsState()
    val authError by viewModel.authError.collectAsState()

    val channels by viewModel.channels.collectAsState()
    val favoriteChannelsOrdered by viewModel.favoriteChannelsOrdered.collectAsState()
    val totalChannels by viewModel.totalFilteredChannels.collectAsState()
    val channelCategories by viewModel.channelCategories.collectAsState()
    val allChannelCategories by viewModel.allChannelCategories.collectAsState()
    val hiddenChannelCategories by viewModel.hiddenChannelCategories.collectAsState()
    val liveFilter by viewModel.liveFilter.collectAsState()
    val nowNextMap by viewModel.channelNowNextMap.collectAsState()
    val epgGridData by viewModel.epgGridData.collectAsState()
    val epgGridShiftHours by viewModel.epgGridShiftHours.collectAsState()
    val catchupChannel by viewModel.catchupChannel.collectAsState()
    val catchupPrograms by viewModel.catchupPrograms.collectAsState()
    val isLoadingCatchup by viewModel.isLoadingCatchup.collectAsState()
    val previewChannel by viewModel.previewChannel.collectAsState()
    val previewNowNext by viewModel.previewChannelNowNext.collectAsState()
    val previewIsBuffering by viewModel.previewIsBuffering.collectAsState()
    val previewIsMuted by viewModel.previewIsMuted.collectAsState()
    val previewErrorText by viewModel.previewErrorText.collectAsState()

    val sportsGames by viewModel.sportsGamesWithChannels.collectAsState()
    val sportsSearchResults by viewModel.sportsChannelSearchResults.collectAsState()
    val sportsPreferences by viewModel.sportsPreferences.collectAsState()
    val selectedLeague by viewModel.selectedLeague.collectAsState()
    val isRefreshingSports by viewModel.isRefreshingSports.collectAsState()
    val selectedGameDetails by viewModel.selectedGameDetails.collectAsState()
    val isLoadingGameDetails by viewModel.isLoadingGameDetails.collectAsState()
    val universalSearchQuery by viewModel.universalSearchQuery.collectAsState()
    val universalSearchResults by viewModel.universalSearchResults.collectAsState()

    val movies by viewModel.movies.collectAsState()
    val totalMovies by viewModel.totalFilteredMovies.collectAsState()
    val movieCategories by viewModel.movieCategories.collectAsState()
    val allMovieCategories by viewModel.allMovieCategories.collectAsState()
    val hiddenMovieCategories by viewModel.hiddenMovieCategories.collectAsState()
    val moviesFilter by viewModel.moviesFilter.collectAsState()

    val shows by viewModel.shows.collectAsState()
    val totalShows by viewModel.totalFilteredShows.collectAsState()
    val showCategories by viewModel.showCategories.collectAsState()
    val allShowCategories by viewModel.allShowCategories.collectAsState()
    val hiddenShowCategories by viewModel.hiddenShowCategories.collectAsState()
    val showsFilter by viewModel.showsFilter.collectAsState()

    val recentlyWatchedMovies by viewModel.recentlyWatchedMovies.collectAsState()
    val recentFavoriteMovies by viewModel.recentFavoriteMovies.collectAsState()
    val recentlyWatchedShows by viewModel.recentlyWatchedShows.collectAsState()
    val recentFavoriteShows by viewModel.recentFavoriteShows.collectAsState()
    val recentlyWatchedChannels by viewModel.recentlyWatchedChannels.collectAsState()
    val recentlyWatchedChannelNowNextMap by viewModel.recentlyWatchedChannelNowNextMap.collectAsState()
    val homeFavoriteMovies by viewModel.homeFavoriteMovies.collectAsState()
    val homeFavoriteShows by viewModel.homeFavoriteShows.collectAsState()
    val simklPreferences by viewModel.simklPreferences.collectAsState()
    val simklAuthState by viewModel.simklAuthState.collectAsState()
    val isSyncingSimkl by viewModel.isSyncingSimkl.collectAsState()
    val simklWatchlist by viewModel.simklWatchlist.collectAsState()
    val simklWatchedEpisodesByShowId by viewModel.simklWatchedEpisodesByShowId.collectAsState()
    val simklWatchlistMatched by viewModel.simklWatchlistMatched.collectAsState()
    val simklWatchlistMovies by viewModel.simklWatchlistMovies.collectAsState()
    val simklWatchlistShows by viewModel.simklWatchlistShows.collectAsState()
    val episodes by viewModel.selectedSeriesEpisodes.collectAsState()
    val isLoadingEpisodes by viewModel.isLoadingEpisodes.collectAsState()
    val selectedVodMetadata by viewModel.selectedVodMetadata.collectAsState()
    val isLoadingVodMetadata by viewModel.isLoadingVodMetadata.collectAsState()
    val vodMetadataError by viewModel.vodMetadataError.collectAsState()
    val relatedVodItems by viewModel.relatedVodItems.collectAsState()
    val selectedActorFilmography by viewModel.selectedActorFilmography.collectAsState()
    val isLoadingActorFilmography by viewModel.isLoadingActorFilmography.collectAsState()
    val actorFilmographyError by viewModel.actorFilmographyError.collectAsState()
    val playerSettings by viewModel.playerSettings.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val isSyncingShows by viewModel.isSyncingShows.collectAsState()
    val syncProgressText by viewModel.syncProgressText.collectAsState()
    val isBackgroundSyncing by viewModel.isBackgroundSyncing.collectAsState()
    val backgroundSyncText by viewModel.backgroundSyncText.collectAsState()
    val parentalUnlocked by viewModel.parentalUnlocked.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val appUpdateState by viewModel.appUpdateState.collectAsState()
    val updatePromptDismissed by viewModel.updatePromptDismissed.collectAsState()
    val isBackupBusy by viewModel.isBackupBusy.collectAsState()

    if (!isSessionLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PeachyColors.ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PeachyLogo(
                    size = 84.dp,
                    animated = true,
                    showBadgeBackground = true
                )
                Text(
                    text = "PeachyStream",
                    style = MaterialTheme.typography.headlineSmall,
                    color = PeachyColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                CircularProgressIndicator(
                    color = PeachyColors.PeachPrimary,
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp
                )
            }
        }
        return
    }

    // Show credential login screen at app open whenever no profile is actively signed in
    if (activeProfile == null) {
        LoginScreen(
            savedProfiles = profiles,
            isSyncing = isSyncing,
            syncProgressText = syncProgressText,
            isBackupBusy = isBackupBusy,
            authError = authError,
            onClearError = { viewModel.clearAuthError() },
            onLoginXtream = { name, server, user, pass, epg ->
                viewModel.addXtreamProfile(name, server, user, pass, epg)
            },
            onLoginM3uUrl = { name, url, epg ->
                viewModel.addM3uUrlProfile(name, url, epg)
            },
            onLoginLocalM3u = { name, rawContent, epg ->
                viewModel.addLocalM3uProfile(name, rawContent, epg)
            },
            onSelectSavedProfile = { id ->
                viewModel.switchProfile(id)
            },
            onImportBackupUri = { uri ->
                viewModel.importBackupFromUri(context, uri)
            },
            onImportBackupFallback = {
                viewModel.importBackupFromLocalFallback(context)
            }
        )
        return
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val bottomDestinations = remember {
        listOf(
            MainDestination.HOME to Icons.Filled.Home,
            MainDestination.LIVE_TV to Icons.Filled.LiveTv,
            MainDestination.SPORTS to Icons.Filled.EmojiEvents,
            MainDestination.MOVIES to Icons.Filled.Movie,
            MainDestination.SHOWS to Icons.Filled.Tv,
            MainDestination.SETTINGS to Icons.Filled.Settings
        )
    }

    val railDestinations = remember {
        listOf(
            MainDestination.HOME to Icons.Filled.Home,
            MainDestination.LIVE_TV to Icons.Filled.LiveTv,
            MainDestination.SPORTS to Icons.Filled.EmojiEvents,
            MainDestination.MOVIES to Icons.Filled.Movie,
            MainDestination.SHOWS to Icons.Filled.Tv,
            MainDestination.SEARCH to Icons.Filled.Search,
            MainDestination.SETTINGS to Icons.Filled.Settings
        )
    }

    val uiScope = rememberCoroutineScope()
    var pendingFormatPickerTitle by remember { mutableStateOf<String?>(null) }
    var pendingFormatPickerAction by remember { mutableStateOf("Choose format to play") }
    var pendingFormatVariants by remember { mutableStateOf<List<com.peachystream.iptv.data.vod.VodFormatVariant>>(emptyList()) }
    var pendingFormatOnSelect by remember { mutableStateOf<((com.peachystream.iptv.data.local.VodItemEntity) -> Unit)?>(null) }

    val launchMovieIntent: (com.peachystream.iptv.data.local.VodItemEntity, Boolean) -> Unit = { movie, fromStart ->
        val resumePosition = if (fromStart) {
            0L
        } else {
            com.peachystream.iptv.player.VodResumeHelper.effectiveResumeMs(movie.resumePositionMs, movie.durationMs)
        }
        context.startActivity(
            PlayerActivity.createVodIntent(
                context = context,
                title = movie.name,
                subtitle = listOf(movie.releaseYear, movie.categoryName)
                    .filter { it.isNotBlank() }
                    .joinToString(" • "),
                streamUrl = movie.streamUrl,
                vodId = movie.id,
                resumeMs = resumePosition,
                startFromBeginning = fromStart,
                mediaTitle = movie.name,
                mediaYear = movie.releaseYear,
                isSeries = false
            )
        )
    }

    val launchEpisodeIntent: (
        com.peachystream.iptv.data.local.VodItemEntity,
        com.peachystream.iptv.data.local.SeriesEpisodeEntity,
        Boolean
    ) -> Unit = { series, ep, fromStart ->
        val resumePosition = if (fromStart) {
            0L
        } else {
            com.peachystream.iptv.player.VodResumeHelper.effectiveResumeMs(ep.resumePositionMs, ep.durationMs)
        }
        context.startActivity(
            PlayerActivity.createVodIntent(
                context = context,
                title = "${series.name} • S%02dE%02d".format(ep.seasonNumber, ep.episodeNumber),
                subtitle = ep.title,
                streamUrl = ep.streamUrl,
                vodId = series.id,
                episodeId = ep.id,
                seriesId = series.id,
                resumeMs = resumePosition,
                startFromBeginning = fromStart,
                mediaTitle = series.name,
                mediaYear = series.releaseYear,
                isSeries = true,
                seasonNumber = ep.seasonNumber,
                episodeNumber = ep.episodeNumber
            )
        )
    }

    val playMovie: (com.peachystream.iptv.data.local.VodItemEntity, Boolean) -> Unit = { movie, fromStart ->
        uiScope.launch {
            val variants = viewModel.findVodFormatVariants(movie)
            if (variants.size > 1) {
                pendingFormatPickerTitle = com.peachystream.iptv.data.vod.VodTitleGrouper.cleanDisplayTitle(movie.name)
                pendingFormatPickerAction = if (fromStart) "Choose format to start over" else "Choose format to play"
                pendingFormatVariants = variants
                pendingFormatOnSelect = { chosen -> launchMovieIntent(chosen, fromStart) }
            } else {
                launchMovieIntent(movie, fromStart)
            }
        }
    }

    val playEpisode: (
        com.peachystream.iptv.data.local.VodItemEntity,
        com.peachystream.iptv.data.local.SeriesEpisodeEntity,
        Boolean
    ) -> Unit = { series, ep, fromStart ->
        uiScope.launch {
            val variants = viewModel.findVodFormatVariants(series)
            if (variants.size > 1) {
                pendingFormatPickerTitle = com.peachystream.iptv.data.vod.VodTitleGrouper.cleanDisplayTitle(series.name)
                pendingFormatPickerAction = "Choose format for S%02dE%02d".format(ep.seasonNumber, ep.episodeNumber)
                pendingFormatVariants = variants
                pendingFormatOnSelect = { chosenSeries ->
                    uiScope.launch {
                        val resolvedEp = viewModel.resolveEpisodeInSeriesVariant(chosenSeries, ep)
                        launchEpisodeIntent(chosenSeries, resolvedEp, fromStart)
                    }
                }
            } else {
                launchEpisodeIntent(series, ep, fromStart)
            }
        }
    }

    val contentBody: @Composable (Modifier) -> Unit = { mod ->
        when (currentDestination) {
            MainDestination.HOME -> HomeScreen(
                activeProfileName = activeProfile?.name.orEmpty(),
                isTv = isTv,
                showChannelNumbers = playerSettings.showChannelNumbers,
                sportsGames = sportsGames,
                sportsPreferences = sportsPreferences,
                sportsChannelSearchResults = sportsSearchResults,
                selectedGameDetails = selectedGameDetails,
                isLoadingGameDetails = isLoadingGameDetails,
                onLoadGameDetails = { viewModel.loadGameDetails(it) },
                onClearGameDetails = { viewModel.clearGameDetails() },
                recentlyWatchedMovies = recentlyWatchedMovies,
                recentlyWatchedShows = recentlyWatchedShows,
                recentlyWatchedChannels = recentlyWatchedChannels,
                recentChannelNowNextMap = recentlyWatchedChannelNowNextMap,
                favoriteMovies = homeFavoriteMovies,
                favoriteShows = homeFavoriteShows,
                simklConnected = simklPreferences.isConnected,
                simklWatchlistItems = simklWatchlist,
                simklWatchlistShelf = simklWatchlistMatched,
                simklWatchedEpisodesByShowId = simklWatchedEpisodesByShowId,
                selectedSeriesEpisodes = episodes,
                isLoadingEpisodes = isLoadingEpisodes,
                selectedVodMetadata = selectedVodMetadata,
                isLoadingVodMetadata = isLoadingVodMetadata,
                vodMetadataError = vodMetadataError,
                relatedVodItems = relatedVodItems,
                selectedActorFilmography = selectedActorFilmography,
                isLoadingActorFilmography = isLoadingActorFilmography,
                actorFilmographyError = actorFilmographyError,
                hasTmdbApiKey = playerSettings.tmdbApiKey.isNotBlank(),
                onLoadEpisodes = { viewModel.loadEpisodesForSeries(it) },
                onLoadVodMetadata = { viewModel.loadVodMetadata(it) },
                onClearVodMetadata = { viewModel.clearVodMetadata() },
                onLoadActorFilmography = { viewModel.loadActorFilmography(it) },
                onClearActorFilmography = { viewModel.clearActorFilmography() },
                onWatchChannel = { ch ->
                    context.startActivity(PlayerActivity.createLiveIntent(context, ch))
                },
                onOpenCatchup = { ch ->
                    navigateTo(MainDestination.LIVE_TV)
                    viewModel.openCatchupForChannel(ch)
                },
                onToggleChannelFavorite = { viewModel.toggleChannelFavorite(it, showFeedback = true) },
                onPlayMovie = playMovie,
                onPlayEpisode = playEpisode,
                onToggleVodFavorite = { viewModel.toggleVodFavorite(it, showFeedback = true) },
                onSetSimklWatchlistStatus = { vod, status -> viewModel.setSimklWatchlistStatus(vod, status) },
                onSetSimklMovieWatched = { vod, watched -> viewModel.setSimklMovieWatched(vod, watched) },
                onSetSimklEpisodeWatched = { series, ep, watched -> viewModel.setSimklEpisodeWatched(series, ep, watched) },
                onSearchSportsChannels = { viewModel.searchSportsPickerChannels(it) },
                onPinSportsChannel = { key, chId -> viewModel.pinSportsChannel(key, chId) },
                onToggleFavoriteSportsTeam = { team -> viewModel.toggleFavoriteSportsTeam(team) },
                onSetSportsLeagueFavorite = { league, fav -> viewModel.setSportsLeagueFavorite(league, fav) },
                onSetSportsLeagueHidden = { league, hidden -> viewModel.setSportsLeagueHidden(league, hidden) },
                onNavigateTo = navigateTo,
                onSearchInApp = { actorName ->
                    viewModel.updateUniversalSearchQuery(actorName)
                    navigateTo(MainDestination.SEARCH)
                },
                onOpenSettings = { navigateTo(MainDestination.SETTINGS) },
                modifier = mod
            )

            MainDestination.LIVE_TV -> LiveTvScreen(
                channels = channels,
                totalCount = totalChannels,
                categories = channelCategories,
                hiddenCategoryCount = hiddenChannelCategories.size,
                filterState = liveFilter,
                sortOrder = LiveSortOrder.fromKey(playerSettings.liveSortOrder),
                showChannelNumbers = playerSettings.showChannelNumbers,
                favoriteChannels = favoriteChannelsOrdered,
                onSelectSortOrder = { viewModel.setLiveSortOrder(it) },
                onSaveFavoriteOrder = { orderedIds -> viewModel.saveFavoriteChannelOrder(orderedIds) },
                onMoveFavoriteChannel = { chId, delta -> viewModel.moveFavoriteChannel(chId, delta) },
                nowNextMap = nowNextMap,
                liveViewMode = playerSettings.liveViewMode,
                epgGridProgramsByChannelId = epgGridData.programsByChannelId,
                epgGridWindowStartMs = epgGridData.windowStartMs,
                epgGridWindowEndMs = epgGridData.windowEndMs,
                epgGridShiftHours = epgGridShiftHours,
                catchupChannel = catchupChannel,
                catchupPrograms = catchupPrograms,
                isLoadingCatchup = isLoadingCatchup,
                isTv = isTv,
                supportsLivePreview = supportsLivePreview,
                previewChannel = previewChannel,
                previewNowNext = previewNowNext,
                previewIsBuffering = previewIsBuffering,
                previewIsMuted = previewIsMuted,
                previewErrorText = previewErrorText,
                onAttachPreviewView = { view -> viewModel.livePreviewManager.attachPreviewView(view) },
                onDetachPreviewView = { view -> viewModel.livePreviewManager.detachPreviewView(view) },
                onTogglePreviewMute = { viewModel.livePreviewManager.toggleMute() },
                onRetryPreview = { viewModel.livePreviewManager.retryPreview() },
                onClosePreview = { viewModel.livePreviewManager.stopAndClearPreview() },
                onStartPreview = { ch -> viewModel.livePreviewManager.startOrSwitchPreview(ch) },
                onOpenFullscreenFromPreview = { ch ->
                    val handoffReady = viewModel.livePreviewManager.beginHandoffToFullscreen(ch)
                    context.startActivity(
                        PlayerActivity.createLiveIntent(
                            context = context,
                            channel = ch,
                            reuseLivePreview = handoffReady,
                            categoryName = liveFilter.category
                        )
                    )
                    if (handoffReady &&
                        context is ComponentActivity &&
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                    ) {
                        @Suppress("DEPRECATION")
                        context.overridePendingTransition(0, 0)
                    }
                },
                onShiftEpgGridTimeline = { viewModel.shiftEpgGridTimeline(it) },
                onJumpEpgGridToNow = { viewModel.jumpEpgGridToNow() },
                onCategorySelect = { viewModel.updateLiveFilter(category = it) },
                onToggleFavoritesOnly = { viewModel.updateLiveFilter(favoritesOnly = it) },
                onManageCategories = { manageCategoriesScope = CategoryScope.LIVE },
                onHideCategory = { cat -> viewModel.setCategoryHidden(CategoryScope.LIVE, cat, true) },
                onFocusMainMenu = if (useRail) {
                    { runCatching { mainMenuFocusRequester.requestFocus() } }
                } else {
                    null
                },
                onLoadMore = { viewModel.loadMoreLiveChannels() },
                onChannelClick = { ch ->
                    context.startActivity(
                        PlayerActivity.createLiveIntent(
                            context = context,
                            channel = ch,
                            categoryName = liveFilter.category
                        )
                    )
                },
                onOpenCatchup = { ch -> viewModel.openCatchupForChannel(ch) },
                onDismissCatchup = { viewModel.dismissCatchup() },
                onPlayCatchupProgram = { ch, prog ->
                    val playback = viewModel.buildCatchupPlayback(ch, prog)
                    if (playback != null) {
                        val fmt = java.text.SimpleDateFormat("EEE h:mm a", java.util.Locale.US)
                        val timeLabel = fmt.format(java.util.Date(prog.startTimeMs))
                        viewModel.dismissCatchup()
                        context.startActivity(
                            PlayerActivity.createCatchupIntent(
                                context = context,
                                channel = ch,
                                programTitle = prog.title,
                                timeLabel = timeLabel,
                                streamUrl = playback.primaryUrl,
                                fallbackStreamUrl = playback.fallbackUrl
                            )
                        )
                    }
                },
                onToggleFavorite = { viewModel.toggleChannelFavorite(it, showFeedback = true) },
                modifier = mod
            )

            MainDestination.SPORTS -> SportsHubScreen(
                games = sportsGames,
                channelSearchResults = sportsSearchResults,
                sportsPreferences = sportsPreferences,
                selectedLeague = selectedLeague,
                isRefreshing = isRefreshingSports,
                isTv = isTv,
                selectedGameDetails = selectedGameDetails,
                isLoadingGameDetails = isLoadingGameDetails,
                onLoadGameDetails = { viewModel.loadGameDetails(it) },
                onClearGameDetails = { viewModel.clearGameDetails() },
                onSearchChannels = { viewModel.searchSportsPickerChannels(it) },
                onSelectLeague = { viewModel.selectLeagueFilter(it) },
                onSetLeagueHidden = { league, hidden -> viewModel.setSportsLeagueHidden(league, hidden) },
                onClearHiddenLeagues = { viewModel.clearHiddenSportsLeagues() },
                onSetLeagueFavorite = { league, fav -> viewModel.setSportsLeagueFavorite(league, fav) },
                onToggleFavoriteTeam = { team -> viewModel.toggleFavoriteSportsTeam(team) },
                onRefresh = { viewModel.refreshSportsFeeds() },
                onWatchChannel = { ch ->
                    context.startActivity(PlayerActivity.createLiveIntent(context, ch))
                },
                onPinChannel = { key, chId -> viewModel.pinSportsChannel(key, chId) },
                modifier = mod
            )

            MainDestination.MOVIES -> VodScreen(
                fixedVodType = VodType.MOVIE,
                vodItems = movies,
                totalCount = totalMovies,
                categories = movieCategories,
                hiddenCategoryCount = hiddenMovieCategories.size,
                filterState = moviesFilter,
                sortOrder = VodSortOrder.fromKey(playerSettings.moviesSortOrder),
                onSelectSortOrder = { viewModel.setMoviesSortOrder(it) },
                recentlyWatched = recentlyWatchedMovies,
                recentFavorites = recentFavoriteMovies,
                simklConnected = simklPreferences.isConnected,
                simklWatchlistItems = simklWatchlist,
                simklWatchlistShelf = simklWatchlistMovies,
                simklWatchedEpisodesByShowId = simklWatchedEpisodesByShowId,
                selectedSeriesEpisodes = episodes,
                isLoadingEpisodes = isLoadingEpisodes,
                selectedVodMetadata = selectedVodMetadata,
                isLoadingVodMetadata = isLoadingVodMetadata,
                vodMetadataError = vodMetadataError,
                relatedVodItems = relatedVodItems,
                selectedActorFilmography = selectedActorFilmography,
                isLoadingActorFilmography = isLoadingActorFilmography,
                actorFilmographyError = actorFilmographyError,
                hasTmdbApiKey = playerSettings.tmdbApiKey.isNotBlank(),
                isRefreshing = isSyncing || isBackgroundSyncing,
                syncProgressText = backgroundSyncText ?: syncProgressText,
                onLoadVodMetadata = { viewModel.loadVodMetadata(it) },
                onClearVodMetadata = { viewModel.clearVodMetadata() },
                onLoadActorFilmography = { viewModel.loadActorFilmography(it) },
                onClearActorFilmography = { viewModel.clearActorFilmography() },
                onSearchInApp = { searchTerm ->
                    viewModel.updateUniversalSearchQuery(searchTerm)
                    navigateTo(MainDestination.SEARCH)
                },
                onOpenSettings = { navigateTo(MainDestination.SETTINGS) },
                onCategorySelect = { viewModel.updateMoviesFilter(category = it) },
                onToggleFavoritesOnly = { viewModel.updateMoviesFilter(favoritesOnly = it) },
                onManageCategories = { manageCategoriesScope = CategoryScope.MOVIE },
                onHideCategory = { cat -> viewModel.setCategoryHidden(CategoryScope.MOVIE, cat, true) },
                onLoadMore = { viewModel.loadMoreMovies() },
                onLoadEpisodes = { viewModel.loadEpisodesForSeries(it) },
                onPlayMovie = playMovie,
                onPlayEpisode = playEpisode,
                onToggleFavorite = { viewModel.toggleVodFavorite(it, showFeedback = true) },
                onSetSimklWatchlistStatus = { vod, status -> viewModel.setSimklWatchlistStatus(vod, status) },
                onSetSimklMovieWatched = { vod, watched -> viewModel.setSimklMovieWatched(vod, watched) },
                onSetSimklEpisodeWatched = { series, ep, watched -> viewModel.setSimklEpisodeWatched(series, ep, watched) },
                modifier = mod
            )

            MainDestination.SHOWS -> VodScreen(
                fixedVodType = VodType.SERIES,
                vodItems = shows,
                totalCount = totalShows,
                categories = showCategories,
                hiddenCategoryCount = hiddenShowCategories.size,
                filterState = showsFilter,
                sortOrder = VodSortOrder.fromKey(playerSettings.showsSortOrder),
                onSelectSortOrder = { viewModel.setShowsSortOrder(it) },
                recentlyWatched = recentlyWatchedShows,
                recentFavorites = recentFavoriteShows,
                simklConnected = simklPreferences.isConnected,
                simklWatchlistItems = simklWatchlist,
                simklWatchlistShelf = simklWatchlistShows,
                simklWatchedEpisodesByShowId = simklWatchedEpisodesByShowId,
                selectedSeriesEpisodes = episodes,
                isLoadingEpisodes = isLoadingEpisodes,
                selectedVodMetadata = selectedVodMetadata,
                isLoadingVodMetadata = isLoadingVodMetadata,
                vodMetadataError = vodMetadataError,
                relatedVodItems = relatedVodItems,
                selectedActorFilmography = selectedActorFilmography,
                isLoadingActorFilmography = isLoadingActorFilmography,
                actorFilmographyError = actorFilmographyError,
                hasTmdbApiKey = playerSettings.tmdbApiKey.isNotBlank(),
                isRefreshing = isSyncingShows || isSyncing || isBackgroundSyncing,
                syncProgressText = backgroundSyncText ?: syncProgressText,
                onRefresh = { force -> viewModel.syncShowsOnly(force) },
                onLoadVodMetadata = { viewModel.loadVodMetadata(it) },
                onClearVodMetadata = { viewModel.clearVodMetadata() },
                onLoadActorFilmography = { viewModel.loadActorFilmography(it) },
                onClearActorFilmography = { viewModel.clearActorFilmography() },
                onSearchInApp = { searchTerm ->
                    viewModel.updateUniversalSearchQuery(searchTerm)
                    navigateTo(MainDestination.SEARCH)
                },
                onOpenSettings = { navigateTo(MainDestination.SETTINGS) },
                onCategorySelect = { viewModel.updateShowsFilter(category = it) },
                onToggleFavoritesOnly = { viewModel.updateShowsFilter(favoritesOnly = it) },
                onManageCategories = { manageCategoriesScope = CategoryScope.SERIES },
                onHideCategory = { cat -> viewModel.setCategoryHidden(CategoryScope.SERIES, cat, true) },
                onLoadMore = { viewModel.loadMoreShows() },
                onLoadEpisodes = { viewModel.loadEpisodesForSeries(it) },
                onPlayMovie = playMovie,
                onPlayEpisode = playEpisode,
                onToggleFavorite = { viewModel.toggleVodFavorite(it, showFeedback = true) },
                onSetSimklWatchlistStatus = { vod, status -> viewModel.setSimklWatchlistStatus(vod, status) },
                onSetSimklMovieWatched = { vod, watched -> viewModel.setSimklMovieWatched(vod, watched) },
                onSetSimklEpisodeWatched = { series, ep, watched -> viewModel.setSimklEpisodeWatched(series, ep, watched) },
                modifier = mod
            )

            MainDestination.SEARCH -> UniversalSearchScreen(
                query = universalSearchQuery,
                results = universalSearchResults,
                showBackButton = !useRail,
                sportsPreferences = sportsPreferences,
                sportsChannelSearchResults = sportsSearchResults,
                selectedSeriesEpisodes = episodes,
                isLoadingEpisodes = isLoadingEpisodes,
                selectedVodMetadata = selectedVodMetadata,
                isLoadingVodMetadata = isLoadingVodMetadata,
                vodMetadataError = vodMetadataError,
                relatedVodItems = relatedVodItems,
                selectedActorFilmography = selectedActorFilmography,
                isLoadingActorFilmography = isLoadingActorFilmography,
                actorFilmographyError = actorFilmographyError,
                hasTmdbApiKey = playerSettings.tmdbApiKey.isNotBlank(),
                onQueryChange = { viewModel.updateUniversalSearchQuery(it) },
                onBack = { currentDestination = previousNonSearchDestination },
                onEnsureSportsLoaded = {
                    if (sportsGames.isEmpty() && !isRefreshingSports) {
                        viewModel.refreshSportsFeeds()
                    }
                },
                onWatchChannel = { ch ->
                    context.startActivity(PlayerActivity.createLiveIntent(context, ch))
                },
                onOpenCatchup = { ch ->
                    navigateTo(MainDestination.LIVE_TV)
                    viewModel.openCatchupForChannel(ch)
                },
                onToggleChannelFavorite = { viewModel.toggleChannelFavorite(it, showFeedback = true) },
                onSearchSportsPickerChannels = { viewModel.searchSportsPickerChannels(it) },
                onPinSportsChannel = { key, chId -> viewModel.pinSportsChannel(key, chId) },
                onToggleFavoriteSportsTeam = { team -> viewModel.toggleFavoriteSportsTeam(team) },
                onSetSportsLeagueFavorite = { league, fav -> viewModel.setSportsLeagueFavorite(league, fav) },
                onSetSportsLeagueHidden = { league, hidden -> viewModel.setSportsLeagueHidden(league, hidden) },
                onLoadEpisodes = { viewModel.loadEpisodesForSeries(it) },
                onLoadVodMetadata = { viewModel.loadVodMetadata(it) },
                onClearVodMetadata = { viewModel.clearVodMetadata() },
                onLoadActorFilmography = { viewModel.loadActorFilmography(it) },
                onClearActorFilmography = { viewModel.clearActorFilmography() },
                onOpenSettings = { navigateTo(MainDestination.SETTINGS) },
                onPlayMovie = playMovie,
                onPlayEpisode = playEpisode,
                onToggleVodFavorite = { viewModel.toggleVodFavorite(it, showFeedback = true) },
                modifier = mod
            )

            MainDestination.SETTINGS -> ProfilesSettingsScreen(
                profiles = profiles,
                activeProfile = activeProfile,
                playerSettings = playerSettings,
                isSyncing = isSyncing || isBackgroundSyncing,
                isTv = isTv,
                syncProgressText = backgroundSyncText ?: syncProgressText,
                parentalUnlocked = parentalUnlocked,
                hiddenLiveCount = hiddenChannelCategories.size,
                hiddenMovieCount = hiddenMovieCategories.size,
                hiddenShowCount = hiddenShowCategories.size,
                simklPreferences = simklPreferences,
                simklAuthState = simklAuthState,
                isSyncingSimkl = isSyncingSimkl,
                simklWatchlistCount = simklWatchlist.size,
                appUpdateState = appUpdateState,
                isBackupBusy = isBackupBusy,
                defaultBackupFileName = viewModel.defaultBackupFileName(),
                onConnectSimkl = { viewModel.startSimklDeviceAuth() },
                onCancelSimklAuth = { viewModel.cancelSimklAuth() },
                onSyncSimklNow = { viewModel.syncSimklIfDue(force = true, silent = false) },
                onSetSimklScrobbleEnabled = { viewModel.setSimklScrobbleEnabled(it) },
                onDisconnectSimkl = { viewModel.disconnectSimkl() },
                onExportBackupUri = { uri -> viewModel.exportBackupToUri(context, uri) },
                onExportBackupFallback = { viewModel.exportBackupToLocalFallback(context) },
                onImportBackupUri = { uri -> viewModel.importBackupFromUri(context, uri) },
                onImportBackupFallback = { viewModel.importBackupFromLocalFallback(context) },
                onCheckForUpdates = { viewModel.checkForAppUpdates(silent = false) },
                onDownloadUpdate = { viewModel.downloadAppUpdate(it) },
                onInstallUpdate = { viewModel.installReadyUpdate(context) },
                onManageCategories = { scope -> manageCategoriesScope = scope },
                onSetShowChannelNumbers = { viewModel.setShowChannelNumbers(it) },
                onSwitchProfile = { viewModel.switchProfile(it) },
                onDeleteProfile = { viewModel.deleteProfile(it) },
                onSyncActive = { viewModel.syncActiveProfile() },
                onAddM3uUrl = { name, url, epg -> viewModel.addM3uUrlProfile(name, url, epg) },
                onAddLocalM3u = { name, content, epg -> viewModel.addLocalM3uProfile(name, content, epg) },
                onAddXtream = { name, server, user, pass, epg ->
                    viewModel.addXtreamProfile(name, server, user, pass, epg)
                },
                onSignOut = { viewModel.signOut() },
                onUpdateEpgUrl = { viewModel.updateEpgAndSync(it) },
                onConfigureParental = { enabled, pin, cats ->
                    viewModel.configureParentalLock(enabled, pin, cats)
                },
                onAttemptUnlockParental = { viewModel.attemptUnlockParental(it) },
                onRelockParental = { viewModel.relockParental() },
                onSetAutoPip = { viewModel.setAutoPip(it) },
                onSetResizeMode = { viewModel.setResizeMode(it) },
                onSetHardwareDecoder = { viewModel.setHardwareDecoder(it) },
                onSetLiveViewMode = { viewModel.setLiveViewMode(it) },
                onSetStartupDestination = { viewModel.setStartupDestination(it) },
                onSetSkipDbEnabled = { viewModel.setSkipDbEnabled(it) },
                onSetAutoSkipSegments = { viewModel.setAutoSkipSegments(it) },
                onSetAutoPlayNextEpisode = { viewModel.setAutoPlayNextEpisode(it) },
                onSelectTheme = { viewModel.setThemeId(it) },
                onSaveTmdbApiKey = { viewModel.setTmdbApiKey(it) },
                onSetAutoSyncPlaylist = { enabled, hrs -> viewModel.setAutoSyncPlaylist(enabled, hrs) },
                onSetAutoSyncEpg = { enabled, hrs -> viewModel.setAutoSyncEpg(enabled, hrs) },
                modifier = mod
            )
        }
    }

    Scaffold(
        containerColor = PeachyColors.ObsidianBg,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (!useRail && currentDestination != MainDestination.SEARCH) {
                FloatingActionButton(
                    onClick = { navigateTo(MainDestination.SEARCH) },
                    containerColor = PeachyColors.PeachPrimary,
                    contentColor = PeachyColors.OnPrimary,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Universal Search"
                    )
                }
            }
        },
        bottomBar = {
            if (!useRail) {
                NavigationBar(containerColor = PeachyColors.SurfaceDark) {
                    bottomDestinations.forEach { (dest, icon) ->
                        NavigationBarItem(
                            selected = currentDestination == dest,
                            onClick = { navigateTo(dest) },
                            icon = { Icon(icon, contentDescription = dest.label) },
                            label = {
                                Text(
                                    text = dest.label,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = PeachyColors.OnPrimary,
                                selectedTextColor = PeachyColors.PeachPrimary,
                                indicatorColor = PeachyColors.PeachPrimary,
                                unselectedIconColor = PeachyColors.TextSecondary,
                                unselectedTextColor = PeachyColors.TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val mainContentWithSyncBar: @Composable (Modifier) -> Unit = { mod ->
            Column(modifier = mod) {
                AnimatedVisibility(
                    visible = isBackgroundSyncing,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        color = PeachyColors.SurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            CircularProgressIndicator(
                                color = PeachyColors.PeachPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = backgroundSyncText ?: "Syncing remaining library in background...",
                                style = MaterialTheme.typography.labelMedium,
                                color = PeachyColors.PeachSoft,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                contentBody(Modifier.weight(1f))
            }
        }

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AdaptiveRail(
                    destinations = railDestinations,
                    currentDestination = currentDestination,
                    selectedItemFocusRequester = mainMenuFocusRequester,
                    onRailFocusChanged = { isRailFocused = it },
                    onSelect = { navigateTo(it) }
                )
                mainContentWithSyncBar(Modifier.weight(1f))
            }
        } else {
            mainContentWithSyncBar(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }

    manageCategoriesScope?.let { scope ->
        val (allCats, hiddenCats) = when (scope) {
            CategoryScope.LIVE -> allChannelCategories to hiddenChannelCategories
            CategoryScope.MOVIE -> allMovieCategories to hiddenMovieCategories
            CategoryScope.SERIES -> allShowCategories to hiddenShowCategories
        }
        ManageCategoriesDialog(
            scope = scope,
            allCategories = allCats,
            hiddenCategories = hiddenCats,
            onApplyChanges = { toHide, toShow -> viewModel.applyCategoryVisibilityChanges(scope, toHide, toShow) },
            onDismiss = { manageCategoriesScope = null }
        )
    }

    if (pendingFormatPickerTitle != null && pendingFormatVariants.isNotEmpty() && pendingFormatOnSelect != null) {
        com.peachystream.iptv.ui.components.VodFormatPickerDialog(
            title = pendingFormatPickerTitle.orEmpty(),
            variants = pendingFormatVariants,
            actionLabel = pendingFormatPickerAction,
            onSelectVariant = { chosen ->
                val callback = pendingFormatOnSelect
                pendingFormatPickerTitle = null
                pendingFormatVariants = emptyList()
                pendingFormatOnSelect = null
                callback?.invoke(chosen)
            },
            onDismiss = {
                pendingFormatPickerTitle = null
                pendingFormatVariants = emptyList()
                pendingFormatOnSelect = null
            }
        )
    }

    if (!updatePromptDismissed &&
        (appUpdateState is AppUpdateState.UpdateAvailable ||
            appUpdateState is AppUpdateState.Downloading ||
            appUpdateState is AppUpdateState.ReadyToInstall)
    ) {
        AppUpdateDialog(
            updateState = appUpdateState,
            onDownloadUpdate = { viewModel.downloadAppUpdate(it) },
            onInstallUpdate = { viewModel.installReadyUpdate(context) },
            onDismiss = { viewModel.dismissUpdatePrompt() }
        )
    }
}

@Composable
private fun AdaptiveRail(
    destinations: List<Pair<MainDestination, ImageVector>>,
    currentDestination: MainDestination,
    selectedItemFocusRequester: FocusRequester,
    onRailFocusChanged: (Boolean) -> Unit,
    onSelect: (MainDestination) -> Unit
) {
    NavigationRail(
        containerColor = PeachyColors.SurfaceDark,
        modifier = Modifier.onFocusChanged { onRailFocusChanged(it.hasFocus) },
        header = {
            Spacer(modifier = Modifier.height(6.dp))
            PeachyLogo(
                size = 36.dp,
                animated = true,
                showBadgeBackground = true
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            destinations.forEach { (dest, icon) ->
                val isSelected = currentDestination == dest
                NavigationRailItem(
                    selected = isSelected,
                    onClick = { onSelect(dest) },
                    icon = { Icon(icon, contentDescription = dest.label) },
                    label = { Text(dest.label, maxLines = 1) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = PeachyColors.OnPrimary,
                        selectedTextColor = PeachyColors.PeachPrimary,
                        indicatorColor = PeachyColors.PeachPrimary,
                        unselectedIconColor = PeachyColors.TextSecondary,
                        unselectedTextColor = PeachyColors.TextSecondary
                    ),
                    modifier = Modifier
                        .then(
                            if (isSelected) Modifier.focusRequester(selectedItemFocusRequester) else Modifier
                        )
                        .tvFocusHighlight(RoundedCornerShape(12.dp))
                )
            }
        }
    }
}
