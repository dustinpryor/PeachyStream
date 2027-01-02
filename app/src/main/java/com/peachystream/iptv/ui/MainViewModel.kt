package com.peachystream.iptv.ui

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.peachystream.iptv.AppContainer
import com.peachystream.iptv.BuildConfig
import com.peachystream.iptv.data.catchup.CatchupPlaybackRequest
import com.peachystream.iptv.data.catchup.CatchupProgram
import com.peachystream.iptv.data.catchup.CatchupUrlBuilder
import com.peachystream.iptv.data.local.CategoryScope
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.EpgProgramEntity
import com.peachystream.iptv.data.local.LiveSortOrder
import com.peachystream.iptv.data.local.ParentalPinHelper
import com.peachystream.iptv.data.local.PlayerSettings
import com.peachystream.iptv.data.local.PlaylistProfileEntity
import com.peachystream.iptv.data.local.SeriesEpisodeEntity
import com.peachystream.iptv.data.local.SimklPlaybackEntity
import com.peachystream.iptv.data.local.SimklPreferences
import com.peachystream.iptv.data.local.SimklWatchlistEntity
import com.peachystream.iptv.data.local.SportsChannelPinEntity
import com.peachystream.iptv.data.local.SportsHubPreferences
import com.peachystream.iptv.data.local.StartupDestinationKeys
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodSortOrder
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.remote.ActorFilmography
import com.peachystream.iptv.data.remote.LinkedActorFilmography
import com.peachystream.iptv.data.remote.TmdbApiClient
import com.peachystream.iptv.data.remote.VodCastMember
import com.peachystream.iptv.data.remote.VodDiscoveryMatcher
import com.peachystream.iptv.data.remote.VodRichMetadata
import com.peachystream.iptv.data.search.UniversalSearchEngine
import com.peachystream.iptv.data.search.UniversalSearchResults
import com.peachystream.iptv.data.simkl.SimklLibraryMatcher
import com.peachystream.iptv.data.simkl.SimklMatchedVod
import com.peachystream.iptv.data.simkl.SimklTokenPollResult
import com.peachystream.iptv.data.simkl.SimklWatchlistStatus
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGame
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsChannelMatcher
import com.peachystream.iptv.data.sports.SportsLeague
import com.peachystream.iptv.data.update.AppUpdateInfo
import com.peachystream.iptv.data.update.AppUpdateState
import com.peachystream.iptv.data.update.InstallLaunchResult
import com.peachystream.iptv.ui.components.EpgGridTimelineHelper
import com.peachystream.iptv.ui.components.SimklAuthUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainDestination(val label: String) {
    HOME("Home"),
    LIVE_TV("Live TV"),
    SPORTS("Sports"),
    MOVIES("Movies"),
    SHOWS("Shows"),
    SEARCH("Search"),
    SETTINGS("Settings");

    companion object {
        val startupChoices: List<MainDestination> = listOf(HOME, LIVE_TV, SPORTS, MOVIES, SHOWS, SETTINGS)

        fun fromStartupKey(key: String?): MainDestination {
            val normalized = StartupDestinationKeys.normalize(key)
            return startupChoices.firstOrNull { it.name == normalized } ?: HOME
        }
    }
}

data class ChannelNowNext(
    val current: EpgProgramEntity?,
    val next: EpgProgramEntity?
)

data class LiveEpgGridData(
    val windowStartMs: Long = 0L,
    val windowEndMs: Long = 0L,
    val programsByChannelId: Map<Long, List<EpgProgramEntity>> = emptyMap()
)

data class ListFilterState(
    val category: String = "All",
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val limit: Int = PAGE_SIZE
) {
    companion object {
        const val PAGE_SIZE = 150
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val sportsClient = container.sportsFeedClient
    private val tmdbClient = container.tmdbApiClient
    private val prefs = container.preferences
    private val updateManager = container.appUpdateManager
    private val backupManager = container.appBackupManager
    private val simklManager = container.simklSyncManager
    val livePreviewManager = container.livePreviewPlayerManager

    val previewChannel: StateFlow<ChannelEntity?> = livePreviewManager.previewChannel
    val previewIsPlaying: StateFlow<Boolean> = livePreviewManager.isPlaying
    val previewIsBuffering: StateFlow<Boolean> = livePreviewManager.isBuffering
    val previewIsMuted: StateFlow<Boolean> = livePreviewManager.isMuted
    val previewErrorText: StateFlow<String?> = livePreviewManager.errorText

    private val _isBackupBusy = MutableStateFlow(false)
    val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

    val simklPreferences: StateFlow<SimklPreferences> = simklManager.simklPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SimklPreferences())

    private val _simklAuthState = MutableStateFlow<SimklAuthUiState>(SimklAuthUiState.Idle)
    val simklAuthState: StateFlow<SimklAuthUiState> = _simklAuthState.asStateFlow()

    private val _isSyncingSimkl = MutableStateFlow(false)
    val isSyncingSimkl: StateFlow<Boolean> = _isSyncingSimkl.asStateFlow()
    private var simklAuthPollJob: Job? = null

    val simklWatchlist: StateFlow<List<SimklWatchlistEntity>> = simklManager.watchlistFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val simklWatchedEpisodesByShowId: StateFlow<Map<Long, Set<Pair<Int, Int>>>> = simklManager.watchedEpisodesFlow
        .map { list ->
            list.groupBy { it.simklShowId }
                .mapValues { (_, eps) -> eps.map { it.season to it.episode }.toSet() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val simklPlaybacks: StateFlow<List<SimklPlaybackEntity>> = simklManager.playbacksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val profiles: StateFlow<List<PlaylistProfileEntity>> = repo.observeProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeProfile: StateFlow<PlaylistProfileEntity?> = repo.observeActiveProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val playerSettings: StateFlow<PlayerSettings> = prefs.playerSettings
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            PlayerSettings(liveViewMode = prefs.defaultLiveViewMode)
        )

    val sportsPreferences: StateFlow<SportsHubPreferences> = prefs.sportsPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SportsHubPreferences())

    private val _parentalUnlocked = MutableStateFlow(false)
    val parentalUnlocked: StateFlow<Boolean> = _parentalUnlocked.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncProgressText = MutableStateFlow<String?>(null)
    val syncProgressText: StateFlow<String?> = _syncProgressText.asStateFlow()

    private val _isBackgroundSyncing = MutableStateFlow(false)
    val isBackgroundSyncing: StateFlow<Boolean> = _isBackgroundSyncing.asStateFlow()

    private val _backgroundSyncText = MutableStateFlow<String?>(null)
    val backgroundSyncText: StateFlow<String?> = _backgroundSyncText.asStateFlow()

    private var initialSyncJob: Job? = null

    private val _isRefreshingSports = MutableStateFlow(false)
    val isRefreshingSports: StateFlow<Boolean> = _isRefreshingSports.asStateFlow()

    private val _isSyncingShows = MutableStateFlow(false)
    val isSyncingShows: StateFlow<Boolean> = _isSyncingShows.asStateFlow()
    private val autoSyncedShowsProfileIds = HashSet<Long>()

    private val _publicSportsGames = MutableStateFlow<List<SportGame>>(emptyList())
    private val _selectedLeague = MutableStateFlow<SportsLeague?>(null)
    val selectedLeague: StateFlow<SportsLeague?> = _selectedLeague.asStateFlow()

    // Per-tab SQL filter & pagination state so 100k+ item libraries never load into memory at once
    private val _liveFilter = MutableStateFlow(ListFilterState(category = "Favorites"))
    val liveFilter: StateFlow<ListFilterState> = _liveFilter.asStateFlow()

    private val _moviesFilter = MutableStateFlow(ListFilterState())
    val moviesFilter: StateFlow<ListFilterState> = _moviesFilter.asStateFlow()

    private val _showsFilter = MutableStateFlow(ListFilterState())
    val showsFilter: StateFlow<ListFilterState> = _showsFilter.asStateFlow()

    private val _sportsChannelSearchResults = MutableStateFlow<List<ChannelEntity>>(emptyList())
    val sportsChannelSearchResults: StateFlow<List<ChannelEntity>> = _sportsChannelSearchResults.asStateFlow()

    private data class ProfileAccess(
        val profile: PlaylistProfileEntity?,
        val hideAdult: Boolean,
        val blockedCategories: Set<String>
    )

    private val profileAccess: Flow<ProfileAccess> = combine(activeProfile, parentalUnlocked) { profile, unlocked ->
        val lockActive = profile != null && profile.parentalLockEnabled && !unlocked
        val blocked = if (lockActive) {
            profile?.blockedCategoriesCsv.orEmpty()
                .split(",")
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .toSet()
        } else {
            emptySet()
        }
        ProfileAccess(profile = profile, hideAdult = lockActive, blockedCategories = blocked)
    }

    // --- LIVE TV (SQL-backed categories, filtering & pagination) ---
    val allChannelCategories: StateFlow<List<String>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeAllChannelCategories(p.id, access.hideAdult).map { cats ->
                cats.filter { it.lowercase() !in access.blockedCategories }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hiddenChannelCategories: StateFlow<Set<String>> = activeProfile
        .flatMapLatest { p ->
            if (p == null) flowOf(emptySet())
            else repo.observeHiddenCategoryNames(p.id, CategoryScope.LIVE).map { it.toSet() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val hasCatchupSupport: StateFlow<Boolean> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(false)
            repo.observeCatchupChannelCount(p.id, access.hideAdult).map { it > 0 }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val channelCategories: StateFlow<List<String>> = combine(
        profileAccess.flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeChannelCategories(p.id, access.hideAdult).map { cats ->
                cats.filter {
                    it.lowercase() !in access.blockedCategories &&
                        !it.equals("Favorites", ignoreCase = true) &&
                        !it.equals("Recently Watched", ignoreCase = true) &&
                        !it.equals("Catch-Up", ignoreCase = true) &&
                        !it.equals("All", ignoreCase = true)
                }
            }
        },
        hasCatchupSupport
    ) { cats, catchupAvailable ->
        val smartCategories = buildList {
            add("Favorites")
            add("Recently Watched")
            if (catchupAvailable) add("Catch-Up")
            add("All")
        }
        smartCategories + cats
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), listOf("Favorites", "Recently Watched", "All"))

    val channels: StateFlow<List<ChannelEntity>> = combine(
        profileAccess,
        _liveFilter,
        playerSettings.map { it.liveSortOrder }.distinctUntilChanged()
    ) { access, filter, sortOrder ->
        Triple(access, filter, sortOrder)
    }.flatMapLatest { (access, filter, sortOrder) ->
        val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
        repo.observeChannelsFiltered(
            profileId = p.id,
            category = filter.category,
            query = filter.query.trim(),
            favoritesOnly = filter.favoritesOnly,
            hideAdult = access.hideAdult,
            sortOrder = sortOrder,
            limit = filter.limit
        ).map { list ->
            if (access.blockedCategories.isEmpty()) list
            else list.filter { it.groupTitle.lowercase() !in access.blockedCategories }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteChannelsOrdered: StateFlow<List<ChannelEntity>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeChannelsFiltered(
                profileId = p.id,
                category = "Favorites",
                query = "",
                favoritesOnly = false,
                hideAdult = access.hideAdult,
                sortOrder = LiveSortOrder.CHANNEL_NUMBER.key,
                limit = 500
            ).map { list ->
                if (access.blockedCategories.isEmpty()) list
                else list.filter { it.groupTitle.lowercase() !in access.blockedCategories }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalFilteredChannels: StateFlow<Int> = combine(profileAccess, _liveFilter) { access, filter ->
        access to filter
    }.flatMapLatest { (access, filter) ->
        val p = access.profile ?: return@flatMapLatest flowOf(0)
        repo.countChannelsFiltered(
            profileId = p.id,
            category = filter.category,
            query = filter.query.trim(),
            favoritesOnly = filter.favoritesOnly,
            hideAdult = access.hideAdult
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    // --- MOVIES (SQL-backed categories, filtering & pagination) ---
    val allMovieCategories: StateFlow<List<String>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeAllVodCategories(p.id, VodType.MOVIE, access.hideAdult)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hiddenMovieCategories: StateFlow<Set<String>> = activeProfile
        .flatMapLatest { p ->
            if (p == null) flowOf(emptySet())
            else repo.observeHiddenCategoryNames(p.id, CategoryScope.MOVIE).map { it.toSet() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val movieCategories: StateFlow<List<String>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeVodCategories(p.id, VodType.MOVIE, access.hideAdult).map { listOf("All") + it }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), listOf("All"))

    val movies: StateFlow<List<VodItemEntity>> = combine(
        profileAccess,
        _moviesFilter,
        playerSettings.map { it.moviesSortOrder }.distinctUntilChanged()
    ) { access, filter, sortOrder ->
        Triple(access, filter, sortOrder)
    }.flatMapLatest { (access, filter, sortOrder) ->
        val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
        repo.observeVodFiltered(
            profileId = p.id,
            vodType = VodType.MOVIE,
            category = filter.category,
            query = filter.query.trim(),
            favoritesOnly = filter.favoritesOnly,
            hideAdult = access.hideAdult,
            sortOrder = sortOrder,
            limit = filter.limit
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalFilteredMovies: StateFlow<Int> = combine(profileAccess, _moviesFilter) { access, filter ->
        access to filter
    }.flatMapLatest { (access, filter) ->
        val p = access.profile ?: return@flatMapLatest flowOf(0)
        repo.countVodFiltered(
            profileId = p.id,
            vodType = VodType.MOVIE,
            category = filter.category,
            query = filter.query.trim(),
            favoritesOnly = filter.favoritesOnly,
            hideAdult = access.hideAdult
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    // --- SHOWS / SERIES (SQL-backed categories, filtering & pagination) ---
    val allShowCategories: StateFlow<List<String>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeAllVodCategories(p.id, VodType.SERIES, access.hideAdult)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hiddenShowCategories: StateFlow<Set<String>> = activeProfile
        .flatMapLatest { p ->
            if (p == null) flowOf(emptySet())
            else repo.observeHiddenCategoryNames(p.id, CategoryScope.SERIES).map { it.toSet() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val showCategories: StateFlow<List<String>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeVodCategories(p.id, VodType.SERIES, access.hideAdult).map { listOf("All") + it }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), listOf("All"))

    val shows: StateFlow<List<VodItemEntity>> = combine(
        profileAccess,
        _showsFilter,
        playerSettings.map { it.showsSortOrder }.distinctUntilChanged()
    ) { access, filter, sortOrder ->
        Triple(access, filter, sortOrder)
    }.flatMapLatest { (access, filter, sortOrder) ->
        val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
        repo.observeVodFiltered(
            profileId = p.id,
            vodType = VodType.SERIES,
            category = filter.category,
            query = filter.query.trim(),
            favoritesOnly = filter.favoritesOnly,
            hideAdult = access.hideAdult,
            sortOrder = sortOrder,
            limit = filter.limit
        )
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalFilteredShows: StateFlow<Int> = combine(profileAccess, _showsFilter) { access, filter ->
        access to filter
    }.flatMapLatest { (access, filter) ->
        val p = access.profile ?: return@flatMapLatest flowOf(0)
        repo.countVodFiltered(
            profileId = p.id,
            vodType = VodType.SERIES,
            category = filter.category,
            query = filter.query.trim(),
            favoritesOnly = filter.favoritesOnly,
            hideAdult = access.hideAdult
        )
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val recentlyWatchedMovies: StateFlow<List<VodItemEntity>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeRecentlyWatched(p.id, VodType.MOVIE, access.hideAdult, limit = 15)
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentFavoriteMovies: StateFlow<List<VodItemEntity>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeRecentFavorites(p.id, VodType.MOVIE, access.hideAdult, limit = 10)
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyWatchedShows: StateFlow<List<VodItemEntity>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeRecentlyWatched(p.id, VodType.SERIES, access.hideAdult, limit = 15)
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentFavoriteShows: StateFlow<List<VodItemEntity>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeRecentFavorites(p.id, VodType.SERIES, access.hideAdult, limit = 10)
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // --- SIMKL WATCHLIST SHELVES (separate from local Favorites; empty when Simkl is disconnected) ---
    val simklWatchlistMatched: StateFlow<List<SimklMatchedVod>> = combine(
        profileAccess,
        simklPreferences.map { it.isConnected }.distinctUntilChanged(),
        simklWatchlist
    ) { access, connected, watchlist ->
        Triple(access, connected, watchlist)
    }.transformLatest { (access, connected, watchlist) ->
        val profile = access.profile
        if (!connected || profile == null || watchlist.isEmpty()) {
            emit(emptyList())
            return@transformLatest
        }
        val activeEntries = watchlist
            .filter { SimklLibraryMatcher.isActiveShelfEntry(it) }
            .take(80)
        if (activeEntries.isEmpty()) {
            emit(emptyList())
            return@transformLatest
        }
        val vodDao = container.database.vodDao()
        val matched = mutableListOf<SimklMatchedVod>()
        val seenVodIds = HashSet<Long>()
        for (entry in activeEntries) {
            val fragment = SimklLibraryMatcher.buildSqlSearchFragment(entry.title)
            if (fragment.length < 2) continue
            val candidates = vodDao.findVodByTypeAndTitleFragment(
                profileId = profile.id,
                vodType = entry.mediaType,
                query = fragment,
                hideAdult = access.hideAdult,
                limit = 12
            )
            val best = SimklLibraryMatcher.pickBestVodCandidateForWatchlist(entry, candidates)
            if (best != null && seenVodIds.add(best.id)) {
                matched.add(SimklMatchedVod(vod = best, watchlist = entry))
            }
            if (matched.size >= 30) break
        }
        emit(matched)
    }
        .flowOn(Dispatchers.IO)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val simklWatchlistMovies: StateFlow<List<SimklMatchedVod>> = simklWatchlistMatched
        .map { list -> list.filter { it.vod.vodType == VodType.MOVIE.name }.take(20) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val simklWatchlistShows: StateFlow<List<SimklMatchedVod>> = simklWatchlistMatched
        .map { list -> list.filter { it.vod.vodType == VodType.SERIES.name }.take(20) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // --- HOME SCREEN SHELVES (reactive & capped so startup stays instant) ---
    val recentlyWatchedChannels: StateFlow<List<ChannelEntity>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeRecentlyWatchedChannels(p.id, access.hideAdult, limit = HomeFeedOrganizer.MAX_RECENT_CHANNELS)
                .map { list ->
                    if (access.blockedCategories.isEmpty()) list
                    else list.filter { it.groupTitle.lowercase() !in access.blockedCategories }
                }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyWatchedChannelNowNextMap: StateFlow<Map<Long, ChannelNowNext>> = combine(
        activeProfile,
        recentlyWatchedChannels
    ) { profile, recent ->
        profile to recent
    }.map { (profile, recent) ->
        if (profile == null || recent.isEmpty()) return@map emptyMap()
        val tvgIds = recent.mapNotNull { it.tvgId.takeIf { id -> id.isNotBlank() } }.distinct()
        if (tvgIds.isEmpty()) return@map emptyMap()

        val now = System.currentTimeMillis()
        val progs = repo.getProgramsForTvgIds(
            profileId = profile.id,
            tvgIds = tvgIds,
            windowStartMs = now - 3600_000L,
            windowEndMs = now + 8L * 3600_000L
        )
        val byTvg = progs.groupBy { it.channelTvgId.lowercase() }
        buildMap(recent.size) {
            for (ch in recent) {
                val list = byTvg[ch.tvgId.lowercase()] ?: continue
                val current = list.firstOrNull { now in it.startTimeMs..it.endTimeMs }
                val next = list.firstOrNull { it.startTimeMs > now }
                if (current != null || next != null) {
                    put(ch.id, ChannelNowNext(current, next))
                }
            }
        }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val homeFavoriteMovies: StateFlow<List<VodItemEntity>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeRecentFavorites(p.id, VodType.MOVIE, access.hideAdult, limit = 40)
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val homeFavoriteShows: StateFlow<List<VodItemEntity>> = profileAccess
        .flatMapLatest { access ->
            val p = access.profile ?: return@flatMapLatest flowOf(emptyList())
            repo.observeRecentFavorites(p.id, VodType.SERIES, access.hideAdult, limit = 40)
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // --- TARGETED NOW & NEXT EPG FOR VISIBLE CHANNELS ONLY (O(visible) on Dispatchers.IO) ---
    val channelNowNextMap: StateFlow<Map<Long, ChannelNowNext>> = combine(activeProfile, channels) { profile, visible ->
        profile to visible
    }.map { (profile, visible) ->
        if (profile == null || visible.isEmpty()) return@map emptyMap()
        val tvgIds = visible.mapNotNull { it.tvgId.takeIf { id -> id.isNotBlank() } }.distinct()
        if (tvgIds.isEmpty()) return@map emptyMap()

        val now = System.currentTimeMillis()
        val progs = repo.getProgramsForTvgIds(
            profileId = profile.id,
            tvgIds = tvgIds,
            windowStartMs = now - 3600_000L,
            windowEndMs = now + 8L * 3600_000L
        )
        val byTvg = progs.groupBy { it.channelTvgId.lowercase() }
        buildMap(visible.size) {
            for (ch in visible) {
                val list = byTvg[ch.tvgId.lowercase()] ?: continue
                val current = list.firstOrNull { now in it.startTimeMs..it.endTimeMs }
                val next = list.firstOrNull { it.startTimeMs > now }
                if (current != null || next != null) {
                    put(ch.id, ChannelNowNext(current, next))
                }
            }
        }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    // --- DEDICATED NOW & NEXT EPG FOR THE ACTIVE MINI-PREVIEW CHANNEL ---
    val previewChannelNowNext: StateFlow<ChannelNowNext?> = combine(activeProfile, previewChannel) { profile, ch ->
        profile to ch
    }.map { (profile, ch) ->
        if (profile == null || ch == null || ch.tvgId.isBlank()) return@map null
        val now = System.currentTimeMillis()
        val progs = repo.getProgramsForTvgIds(
            profileId = profile.id,
            tvgIds = listOf(ch.tvgId),
            windowStartMs = now - 3600_000L,
            windowEndMs = now + 8L * 3600_000L
        ).sortedBy { it.startTimeMs }
        val current = progs.firstOrNull { now in it.startTimeMs..it.endTimeMs }
        val next = progs.firstOrNull { it.startTimeMs > now }
        if (current != null || next != null) ChannelNowNext(current, next) else null
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // --- LIVE EPG GRID TIMELINE (PAST + FUTURE) FOR VISIBLE CHANNELS WHEN IN GRID MODE ---
    private val _epgGridShiftHours = MutableStateFlow(0)
    val epgGridShiftHours: StateFlow<Int> = _epgGridShiftHours.asStateFlow()

    val epgGridData: StateFlow<LiveEpgGridData> = combine(
        activeProfile,
        channels,
        playerSettings.map { it.liveViewMode }.distinctUntilChanged(),
        _epgGridShiftHours
    ) { profile, visible, viewMode, shiftHours ->
        Triple(profile, visible, viewMode to shiftHours)
    }.map { (profile, visible, modeAndShift) ->
        val (viewMode, shiftHours) = modeAndShift
        val now = System.currentTimeMillis()
        val (windowStartMs, windowEndMs) = EpgGridTimelineHelper.computeWindowBounds(now, shiftHours)
        if (!viewMode.equals("GRID", ignoreCase = true) || profile == null || visible.isEmpty()) {
            return@map LiveEpgGridData(windowStartMs = windowStartMs, windowEndMs = windowEndMs)
        }

        val tvgIds = visible.mapNotNull { it.tvgId.takeIf { id -> id.isNotBlank() } }.distinct()
        if (tvgIds.isEmpty()) {
            return@map LiveEpgGridData(windowStartMs = windowStartMs, windowEndMs = windowEndMs)
        }

        val progs = repo.getProgramsForTvgIds(
            profileId = profile.id,
            tvgIds = tvgIds,
            windowStartMs = windowStartMs,
            windowEndMs = windowEndMs
        )
        val byTvg = progs.groupBy { it.channelTvgId.lowercase() }
        val byChannelId = buildMap<Long, List<EpgProgramEntity>>(visible.size) {
            for (ch in visible) {
                val list = byTvg[ch.tvgId.lowercase()]
                if (!list.isNullOrEmpty()) {
                    put(ch.id, list)
                }
            }
        }
        LiveEpgGridData(
            windowStartMs = windowStartMs,
            windowEndMs = windowEndMs,
            programsByChannelId = byChannelId
        )
    }
        .flowOn(Dispatchers.IO)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            EpgGridTimelineHelper.computeWindowBounds(System.currentTimeMillis(), 0)
                .let { (s, e) -> LiveEpgGridData(windowStartMs = s, windowEndMs = e) }
        )

    // --- SPORTS HUB (Direct SQL search across 100% of channels & EPG program titles + O(N+M) matching) ---
    private val _sportsMatchTick = MutableStateFlow(0)

    private val sportsPins: StateFlow<List<SportsChannelPinEntity>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList()) else repo.observeSportsPins(profile.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sportsGamesWithChannels: StateFlow<List<SportGameWithChannels>> = combine(
        profileAccess,
        _publicSportsGames,
        sportsPins,
        hiddenChannelCategories,
        _sportsMatchTick
    ) { access, publicGames, pins, _, _ ->
        Triple(access, publicGames, pins)
    }.transformLatest { (access, publicGames, pins) ->
        // Always emit fetched games IMMEDIATELY (0ms) so Sports Hub is never blank while matching
        emit(
            publicGames.sortedWith(
                compareBy<SportGame>(
                    {
                        when (it.status) {
                            GameStatus.LIVE -> 0
                            GameStatus.UPCOMING -> 1
                            GameStatus.FINAL -> 2
                        }
                    },
                    { it.startTimeMs }
                )
            ).map { SportGameWithChannels(it, emptyList()) }
        )

        val profile = access.profile ?: return@transformLatest
        if (publicGames.isEmpty()) return@transformLatest

        val matched = runCatching {
            val now = System.currentTimeMillis()
            val (candidateChannels, candidateEpg) = repo.loadSportsMatchingPoolFast(
                profileId = profile.id,
                pinnedChannelIds = pins.map { it.channelId },
                hideAdult = access.hideAdult,
                windowStartMs = now - 2L * 3600_000L,
                windowEndMs = now + 72L * 3600_000L
            )
            val filteredChannels = if (access.blockedCategories.isEmpty()) {
                candidateChannels
            } else {
                candidateChannels.filter { it.groupTitle.lowercase() !in access.blockedCategories }
            }
            SportsChannelMatcher.buildMatchedGames(
                publicGames = publicGames,
                channels = filteredChannels,
                epgPrograms = candidateEpg,
                pins = pins,
                nowMs = now
            )
        }.getOrNull()

        if (matched != null) {
            emit(matched)
        }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _universalSearchQuery = MutableStateFlow("")
    val universalSearchQuery: StateFlow<String> = _universalSearchQuery.asStateFlow()
    private val _universalSearchRefreshTick = MutableStateFlow(0)

    val universalSearchResults: StateFlow<UniversalSearchResults> = combine(
        profileAccess,
        _universalSearchQuery,
        sportsGamesWithChannels,
        sportsPreferences,
        _universalSearchRefreshTick
    ) { access, rawQuery, sportsGames, sPrefs, _ ->
        Quadruple(access, rawQuery, sportsGames, sPrefs)
    }.transformLatest { (access, rawQuery, sportsGames, sPrefs) ->
        val profile = access.profile
        val cleanQuery = rawQuery.trim()
        if (profile == null || cleanQuery.length < 2) {
            emit(UniversalSearchResults(query = rawQuery, isSearching = false))
            return@transformLatest
        }

        val nowMs = System.currentTimeMillis()
        val matchedSports = UniversalSearchEngine.filterSportsGames(
            games = sportsGames,
            query = cleanQuery,
            hiddenLeagues = sPrefs.hiddenLeagues,
            favoriteLeagues = sPrefs.favoriteLeagues,
            favoriteTeams = sPrefs.favoriteTeams,
            nowMs = nowMs
        )

        emit(
            UniversalSearchResults(
                query = rawQuery,
                isSearching = true,
                sportsGames = matchedSports
            )
        )

        delay(160L)

        val (liveHits, movieHits, showHits) = coroutineScope {
            val liveDeferred = async {
                repo.searchLiveChannelsWithEpg(
                    profileId = profile.id,
                    query = cleanQuery,
                    hideAdult = access.hideAdult,
                    nowMs = nowMs,
                    limit = 30
                ).filter { hit ->
                    access.blockedCategories.isEmpty() ||
                        hit.channel.groupTitle.lowercase() !in access.blockedCategories
                }
            }
            val moviesDeferred = async {
                repo.searchVod(
                    profileId = profile.id,
                    vodType = VodType.MOVIE,
                    query = cleanQuery,
                    hideAdult = access.hideAdult,
                    limit = 30
                ).filter { item ->
                    access.blockedCategories.isEmpty() ||
                        item.categoryName.lowercase() !in access.blockedCategories
                }
            }
            val showsDeferred = async {
                repo.searchVod(
                    profileId = profile.id,
                    vodType = VodType.SERIES,
                    query = cleanQuery,
                    hideAdult = access.hideAdult,
                    limit = 30
                ).filter { item ->
                    access.blockedCategories.isEmpty() ||
                        item.categoryName.lowercase() !in access.blockedCategories
                }
            }
            Triple(liveDeferred.await(), moviesDeferred.await(), showsDeferred.await())
        }

        emit(
            UniversalSearchResults(
                query = rawQuery,
                isSearching = false,
                sportsGames = matchedSports,
                liveChannels = liveHits,
                movies = movieHits,
                shows = showHits
            )
        )
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UniversalSearchResults())

    fun updateUniversalSearchQuery(query: String) {
        _universalSearchQuery.value = query
    }

    fun clearUniversalSearch() {
        _universalSearchQuery.value = ""
    }

    private data class Quadruple<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private val _selectedSeriesEpisodes = MutableStateFlow<List<SeriesEpisodeEntity>>(emptyList())
    val selectedSeriesEpisodes: StateFlow<List<SeriesEpisodeEntity>> = _selectedSeriesEpisodes.asStateFlow()

    private val _isLoadingEpisodes = MutableStateFlow(false)
    val isLoadingEpisodes: StateFlow<Boolean> = _isLoadingEpisodes.asStateFlow()

    private val _selectedVodMetadata = MutableStateFlow<VodRichMetadata?>(null)
    val selectedVodMetadata: StateFlow<VodRichMetadata?> = _selectedVodMetadata.asStateFlow()

    private val _isLoadingVodMetadata = MutableStateFlow(false)
    val isLoadingVodMetadata: StateFlow<Boolean> = _isLoadingVodMetadata.asStateFlow()

    private val _vodMetadataError = MutableStateFlow<String?>(null)
    val vodMetadataError: StateFlow<String?> = _vodMetadataError.asStateFlow()

    private val _relatedVodItems = MutableStateFlow<List<VodItemEntity>>(emptyList())
    val relatedVodItems: StateFlow<List<VodItemEntity>> = _relatedVodItems.asStateFlow()

    private val _selectedActorFilmography = MutableStateFlow<LinkedActorFilmography?>(null)
    val selectedActorFilmography: StateFlow<LinkedActorFilmography?> = _selectedActorFilmography.asStateFlow()

    private val _isLoadingActorFilmography = MutableStateFlow(false)
    val isLoadingActorFilmography: StateFlow<Boolean> = _isLoadingActorFilmography.asStateFlow()

    private val _actorFilmographyError = MutableStateFlow<String?>(null)
    val actorFilmographyError: StateFlow<String?> = _actorFilmographyError.asStateFlow()

    private var vodMetadataJob: Job? = null
    private var actorFilmographyJob: Job? = null

    private val _catchupChannel = MutableStateFlow<ChannelEntity?>(null)
    val catchupChannel: StateFlow<ChannelEntity?> = _catchupChannel.asStateFlow()

    private val _selectedGameDetails = MutableStateFlow<com.peachystream.iptv.data.sports.SportGameDetails?>(null)
    val selectedGameDetails: StateFlow<com.peachystream.iptv.data.sports.SportGameDetails?> = _selectedGameDetails.asStateFlow()

    private val _isLoadingGameDetails = MutableStateFlow(false)
    val isLoadingGameDetails: StateFlow<Boolean> = _isLoadingGameDetails.asStateFlow()

    private var gameDetailsJob: Job? = null

    private val _catchupPrograms = MutableStateFlow<List<CatchupProgram>>(emptyList())
    val catchupPrograms: StateFlow<List<CatchupProgram>> = _catchupPrograms.asStateFlow()

    private val _isLoadingCatchup = MutableStateFlow(false)
    val isLoadingCatchup: StateFlow<Boolean> = _isLoadingCatchup.asStateFlow()

    private var catchupJob: Job? = null

    private val _appUpdateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val appUpdateState: StateFlow<AppUpdateState> = _appUpdateState.asStateFlow()

    private val _updatePromptDismissed = MutableStateFlow(false)
    val updatePromptDismissed: StateFlow<Boolean> = _updatePromptDismissed.asStateFlow()

    private var updateJob: Job? = null

    private val _isSessionLoaded = MutableStateFlow(false)
    val isSessionLoaded: StateFlow<Boolean> = _isSessionLoaded.asStateFlow()

    private val _initialStartupDestination = MutableStateFlow(MainDestination.HOME)
    val initialStartupDestination: StateFlow<MainDestination> = _initialStartupDestination.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    init {
        viewModelScope.launch {
            val savedSettings = runCatching { prefs.playerSettings.first() }.getOrNull()
            _initialStartupDestination.value = MainDestination.fromStartupKey(savedSettings?.startupDestination)
            repo.getActiveProfile()
            _isSessionLoaded.value = true
        }
        refreshSportsFeeds()
        checkForAppUpdates(silent = true)
    }

    fun checkForAppUpdates(silent: Boolean = false) {
        if (_appUpdateState.value is AppUpdateState.Downloading) return
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            if (!silent) {
                _appUpdateState.value = AppUpdateState.Checking
            }
            val result = updateManager.checkForUpdate(BuildConfig.VERSION_NAME)
            result.fold(
                onSuccess = { info ->
                    if (info != null) {
                        _updatePromptDismissed.value = false
                        _appUpdateState.value = AppUpdateState.UpdateAvailable(info)
                    } else if (!silent) {
                        _appUpdateState.value = AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
                        _statusBanner.value = "You're on the latest version (v${BuildConfig.VERSION_NAME})"
                    }
                },
                onFailure = { err ->
                    if (!silent) {
                        val msg = err.message ?: "Unable to reach GitHub Releases"
                        _appUpdateState.value = AppUpdateState.Error(msg)
                        _statusBanner.value = "Update check failed: $msg"
                    }
                }
            )
        }
    }

    fun downloadAppUpdate(info: AppUpdateInfo) {
        if (_appUpdateState.value is AppUpdateState.Downloading) return
        updateJob?.cancel()
        _updatePromptDismissed.value = false
        updateJob = viewModelScope.launch {
            _appUpdateState.value = AppUpdateState.Downloading(
                info = info,
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = info.apkSizeBytes
            )
            val result = updateManager.downloadUpdateApk(container.appContext, info) { progress, downloaded, total ->
                _appUpdateState.value = AppUpdateState.Downloading(
                    info = info,
                    progress = progress,
                    downloadedBytes = downloaded,
                    totalBytes = total
                )
            }
            result.fold(
                onSuccess = { apkFile ->
                    _appUpdateState.value = AppUpdateState.ReadyToInstall(info, apkFile.absolutePath)
                    installReadyUpdate(container.appContext)
                },
                onFailure = { err ->
                    val msg = err.message ?: "APK download failed"
                    _appUpdateState.value = AppUpdateState.Error(msg)
                    _statusBanner.value = "Update download failed: $msg"
                }
            )
        }
    }

    fun installReadyUpdate(context: Context) {
        val ready = _appUpdateState.value as? AppUpdateState.ReadyToInstall ?: return
        when (updateManager.launchApkInstaller(context, File(ready.apkFilePath))) {
            InstallLaunchResult.LAUNCHED_INSTALLER -> Unit
            InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION -> {
                _statusBanner.value = "Allow 'Install unknown apps' for PeachyStream, then tap Install Update again."
            }
            InstallLaunchResult.FILE_MISSING -> {
                _appUpdateState.value = AppUpdateState.UpdateAvailable(ready.info)
                _statusBanner.value = "Downloaded APK expired — tap Download & Install to retry."
            }
            InstallLaunchResult.FAILED -> {
                _statusBanner.value = "Could not open Android package installer on this device."
            }
        }
    }

    fun dismissUpdatePrompt() {
        _updatePromptDismissed.value = true
    }

    fun openCatchupForChannel(channel: ChannelEntity) {
        if (channel.catchupDays <= 0) return
        catchupJob?.cancel()
        _catchupChannel.value = channel
        _catchupPrograms.value = emptyList()
        _isLoadingCatchup.value = true
        catchupJob = viewModelScope.launch {
            val programs = runCatching { repo.loadCatchupPrograms(channel) }
                .getOrElse { CatchupUrlBuilder.buildHourlyFallbackSlots(channel.catchupDays) }
            if (_catchupChannel.value?.id == channel.id) {
                _catchupPrograms.value = programs
                _isLoadingCatchup.value = false
            }
        }
    }

    fun dismissCatchup() {
        catchupJob?.cancel()
        _catchupChannel.value = null
        _catchupPrograms.value = emptyList()
        _isLoadingCatchup.value = false
    }

    fun buildCatchupPlayback(channel: ChannelEntity, program: CatchupProgram): CatchupPlaybackRequest? {
        return CatchupUrlBuilder.buildPlaybackRequest(
            channel = channel,
            profile = activeProfile.value,
            program = program
        )
    }

    // --- Filter & Pagination Updates ---
    fun updateLiveFilter(category: String? = null, query: String? = null, favoritesOnly: Boolean? = null) {
        val cur = _liveFilter.value
        _liveFilter.value = cur.copy(
            category = category ?: cur.category,
            query = query ?: cur.query,
            favoritesOnly = favoritesOnly ?: cur.favoritesOnly,
            limit = ListFilterState.PAGE_SIZE
        )
    }

    fun loadMoreLiveChannels() {
        val cur = _liveFilter.value
        _liveFilter.value = cur.copy(limit = cur.limit + ListFilterState.PAGE_SIZE)
    }

    fun updateMoviesFilter(category: String? = null, query: String? = null, favoritesOnly: Boolean? = null) {
        val cur = _moviesFilter.value
        _moviesFilter.value = cur.copy(
            category = category ?: cur.category,
            query = query ?: cur.query,
            favoritesOnly = favoritesOnly ?: cur.favoritesOnly,
            limit = ListFilterState.PAGE_SIZE
        )
    }

    fun loadMoreMovies() {
        val cur = _moviesFilter.value
        _moviesFilter.value = cur.copy(limit = cur.limit + ListFilterState.PAGE_SIZE)
    }

    fun updateShowsFilter(category: String? = null, query: String? = null, favoritesOnly: Boolean? = null) {
        val cur = _showsFilter.value
        _showsFilter.value = cur.copy(
            category = category ?: cur.category,
            query = query ?: cur.query,
            favoritesOnly = favoritesOnly ?: cur.favoritesOnly,
            limit = ListFilterState.PAGE_SIZE
        )
    }

    fun loadMoreShows() {
        val cur = _showsFilter.value
        _showsFilter.value = cur.copy(limit = cur.limit + ListFilterState.PAGE_SIZE)
    }

    fun searchSportsPickerChannels(query: String) {
        val p = activeProfile.value ?: return
        val hideAdult = p.parentalLockEnabled && !_parentalUnlocked.value
        viewModelScope.launch {
            if (query.isBlank()) {
                _sportsChannelSearchResults.value = emptyList()
            } else {
                _sportsChannelSearchResults.value = repo.searchChannels(p.id, query.trim(), hideAdult, limit = 50)
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun selectLeagueFilter(league: SportsLeague?) {
        _selectedLeague.value = league
    }

    fun refreshSportsFeeds() {
        if (_isRefreshingSports.value) return
        viewModelScope.launch {
            _isRefreshingSports.value = true
            try {
                val fetched = sportsClient.fetchAllLeagues()
                _publicSportsGames.value = fetched
            } catch (_: Exception) {
                // EPG-discovered sports events still remain available offline
            } finally {
                _sportsMatchTick.value++
                _isRefreshingSports.value = false
            }
        }
    }

    fun pinSportsChannel(matchKey: String, channelId: Long) {
        val profileId = activeProfile.value?.id ?: return
        viewModelScope.launch {
            repo.pinSportsChannel(profileId, matchKey, channelId)
            _statusBanner.value = "Pinned channel for ${matchKey.uppercase()}"
        }
    }

    fun toggleChannelFavorite(channel: ChannelEntity, showFeedback: Boolean = false) {
        val nextFavorite = !channel.isFavorite
        livePreviewManager.updatePreviewChannelFavorite(channel.id, nextFavorite)
        viewModelScope.launch {
            repo.toggleChannelFavorite(channel.id, nextFavorite)
            _universalSearchRefreshTick.value++
            if (showFeedback) {
                _statusBanner.value = if (nextFavorite) {
                    "Added ${channel.name} to Favorites"
                } else {
                    "Removed ${channel.name} from Favorites"
                }
            }
        }
    }

    fun saveFavoriteChannelOrder(orderedChannelIds: List<Long>) {
        viewModelScope.launch {
            repo.saveFavoriteChannelOrder(orderedChannelIds)
            _statusBanner.value = "Saved custom Favorites order"
        }
    }

    fun moveFavoriteChannel(channelId: Long, delta: Int) {
        val profileId = activeProfile.value?.id ?: return
        val hideAdult = activeProfile.value?.parentalLockEnabled == true && !_parentalUnlocked.value
        viewModelScope.launch {
            repo.moveFavoriteChannel(profileId, channelId, delta, hideAdult)
        }
    }

    fun loadGameDetails(game: com.peachystream.iptv.data.sports.SportGame) {
        gameDetailsJob?.cancel()
        _isLoadingGameDetails.value = true
        if (_selectedGameDetails.value?.gameId != game.id) {
            _selectedGameDetails.value = null
        }
        gameDetailsJob = viewModelScope.launch {
            try {
                val fetched = runCatching { sportsClient.fetchGameDetails(game) }.getOrNull()
                if (fetched != null) {
                    _selectedGameDetails.value = fetched
                }
            } finally {
                _isLoadingGameDetails.value = false
            }
        }
    }

    fun clearGameDetails() {
        gameDetailsJob?.cancel()
        _selectedGameDetails.value = null
        _isLoadingGameDetails.value = false
    }

    suspend fun findVodFormatVariants(item: VodItemEntity): List<com.peachystream.iptv.data.vod.VodFormatVariant> {
        val profileId = activeProfile.value?.id ?: item.profileId
        val hideAdult = activeProfile.value?.parentalLockEnabled == true && !_parentalUnlocked.value
        return repo.findVodFormatVariants(profileId, item, hideAdult)
    }

    suspend fun resolveEpisodeInSeriesVariant(
        targetSeries: VodItemEntity,
        fallbackEpisode: SeriesEpisodeEntity
    ): SeriesEpisodeEntity {
        if (targetSeries.id == fallbackEpisode.seriesId) return fallbackEpisode
        val episodes = runCatching { repo.loadSeriesEpisodesIfNeeded(targetSeries) }.getOrDefault(emptyList())
        return episodes.firstOrNull {
            it.seasonNumber == fallbackEpisode.seasonNumber &&
                it.episodeNumber == fallbackEpisode.episodeNumber
        } ?: fallbackEpisode
    }

    fun toggleVodFavorite(item: VodItemEntity, showFeedback: Boolean = false) {
        val nextFavorite = !item.isFavorite
        _relatedVodItems.value = _relatedVodItems.value.map { rel ->
            if (rel.id == item.id) rel.copy(isFavorite = nextFavorite) else rel
        }
        _selectedActorFilmography.value = _selectedActorFilmography.value?.let { film ->
            film.copy(
                movies = film.movies.map { credit ->
                    if (credit.matchedItem?.id == item.id) {
                        credit.copy(matchedItem = credit.matchedItem.copy(isFavorite = nextFavorite))
                    } else {
                        credit
                    }
                },
                shows = film.shows.map { credit ->
                    if (credit.matchedItem?.id == item.id) {
                        credit.copy(matchedItem = credit.matchedItem.copy(isFavorite = nextFavorite))
                    } else {
                        credit
                    }
                }
            )
        }
        viewModelScope.launch {
            repo.toggleVodFavorite(item.id, nextFavorite)
            _universalSearchRefreshTick.value++
            if (showFeedback) {
                _statusBanner.value = if (nextFavorite) {
                    "Added ${item.name} to Favorites"
                } else {
                    "Removed ${item.name} from Favorites"
                }
            }
        }
    }

    fun loadEpisodesForSeries(series: VodItemEntity) {
        viewModelScope.launch {
            _isLoadingEpisodes.value = true
            _selectedSeriesEpisodes.value = emptyList()
            val loaded = repo.loadSeriesEpisodesIfNeeded(series)
            backupManager.applyPendingEpisodeRestore(series.profileId)
            _selectedSeriesEpisodes.value = if (loaded.isNotEmpty()) {
                repo.loadSeriesEpisodesIfNeeded(series)
            } else {
                loaded
            }
            _isLoadingEpisodes.value = false
        }
    }

    private fun launchProgressiveProfileAdd(
        displayName: String,
        initialProgressText: String,
        errorPrefix: String,
        block: suspend (
            onProgress: (String) -> Unit,
            onInitialReady: (Long) -> Unit,
            onStageComplete: () -> Unit
        ) -> Result<Long>
    ) {
        initialSyncJob?.cancel()
        _isBackgroundSyncing.value = false
        _backgroundSyncText.value = null
        initialSyncJob = viewModelScope.launch {
            _isSyncing.value = true
            _syncProgressText.value = initialProgressText
            _authError.value = null
            var enteredApp = false
            try {
                val res = block(
                    { msg ->
                        if (enteredApp) {
                            _backgroundSyncText.value = msg
                        } else {
                            _syncProgressText.value = msg
                        }
                    },
                    { _ ->
                        if (!enteredApp) {
                            enteredApp = true
                            // Brand-new profile has 0 favorites yet: open on All so newly arriving channels appear immediately
                            _liveFilter.value = ListFilterState(category = "All")
                            _moviesFilter.value = ListFilterState()
                            _showsFilter.value = ListFilterState()
                            _isSyncing.value = false
                            _syncProgressText.value = null
                            _isBackgroundSyncing.value = true
                            _backgroundSyncText.value = "Syncing rest of library in background..."
                            _sportsMatchTick.value++
                        }
                    },
                    {
                        _sportsMatchTick.value++
                        _universalSearchRefreshTick.value++
                    }
                )

                res.fold(
                    onSuccess = { profileId ->
                        if (!enteredApp) {
                            _liveFilter.value = ListFilterState(category = "All")
                            _moviesFilter.value = ListFilterState()
                            _showsFilter.value = ListFilterState()
                            _isSyncing.value = false
                            _syncProgressText.value = null
                        }
                        _isBackgroundSyncing.value = true
                        _backgroundSyncText.value = "Syncing TV guide EPG in background..."
                        runCatching { repo.syncXmltvForActiveProfile(profileId) }
                        _sportsMatchTick.value++
                        _universalSearchRefreshTick.value++
                        _isBackgroundSyncing.value = false
                        _backgroundSyncText.value = null
                        _statusBanner.value = "Finished syncing '$displayName'!"
                    },
                    onFailure = { err ->
                        _isSyncing.value = false
                        _syncProgressText.value = null
                        _isBackgroundSyncing.value = false
                        _backgroundSyncText.value = null
                        val msg = "$errorPrefix: ${err.message}"
                        _authError.value = msg
                        _statusBanner.value = msg
                    }
                )
            } finally {
                _isSyncing.value = false
                _syncProgressText.value = null
                _isBackgroundSyncing.value = false
                _backgroundSyncText.value = null
            }
        }
    }

    fun addM3uUrlProfile(name: String, url: String, epgUrl: String?) {
        launchProgressiveProfileAdd(
            displayName = name.ifBlank { "My M3U Playlist" },
            initialProgressText = "Connecting to M3U playlist...",
            errorPrefix = "Failed to load M3U"
        ) { onProgress, onInitialReady, onStageComplete ->
            repo.addM3uUrlProfile(
                name = name,
                m3uUrl = url,
                epgUrl = epgUrl,
                onProgress = onProgress,
                onInitialReady = onInitialReady,
                onStageComplete = onStageComplete
            )
        }
    }

    fun addLocalM3uProfile(name: String, rawContent: String, epgUrl: String?) {
        launchProgressiveProfileAdd(
            displayName = name.ifBlank { "Imported M3U" },
            initialProgressText = "Loading initial channels...",
            errorPrefix = "Import failed"
        ) { onProgress, onInitialReady, onStageComplete ->
            repo.addLocalM3uProfile(
                name = name,
                rawM3uContent = rawContent,
                epgUrl = epgUrl,
                onProgress = onProgress,
                onInitialReady = onInitialReady,
                onStageComplete = onStageComplete
            )
        }
    }

    fun addXtreamProfile(name: String, server: String, username: String, password: String, epgUrl: String?) {
        launchProgressiveProfileAdd(
            displayName = name.ifBlank { username.trim() },
            initialProgressText = "Connecting to Xtream server...",
            errorPrefix = "Login failed"
        ) { onProgress, onInitialReady, onStageComplete ->
            repo.addXtreamProfile(
                name = name,
                serverUrl = server,
                username = username,
                password = password,
                customEpgUrl = epgUrl,
                onProgress = onProgress,
                onInitialReady = onInitialReady,
                onStageComplete = onStageComplete
            )
        }
    }

    private fun resetTabFilters() {
        _liveFilter.value = ListFilterState(category = "Favorites")
        _moviesFilter.value = ListFilterState()
        _showsFilter.value = ListFilterState()
    }

    fun switchProfile(profileId: Long) {
        initialSyncJob?.cancel()
        _isBackgroundSyncing.value = false
        _backgroundSyncText.value = null
        viewModelScope.launch {
            livePreviewManager.releaseAll()
            _parentalUnlocked.value = false
            _authError.value = null
            resetTabFilters()
            repo.switchProfile(profileId)
        }
    }

    fun signOut() {
        initialSyncJob?.cancel()
        _isBackgroundSyncing.value = false
        _backgroundSyncText.value = null
        viewModelScope.launch {
            livePreviewManager.releaseAll()
            _parentalUnlocked.value = false
            _authError.value = null
            resetTabFilters()
            repo.signOut()
        }
    }

    fun deleteProfile(profileId: Long) {
        initialSyncJob?.cancel()
        _isBackgroundSyncing.value = false
        _backgroundSyncText.value = null
        viewModelScope.launch {
            livePreviewManager.releaseAll()
            resetTabFilters()
            repo.deleteProfile(profileId)
            _statusBanner.value = "Profile removed"
        }
    }

    fun syncActiveProfile() {
        val id = activeProfile.value?.id ?: return
        syncProfileById(id)
    }

    private fun syncProfileById(id: Long) {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncProgressText.value = "Starting playlist sync..."
            val res = repo.syncProfile(id, includeEpg = true) { msg ->
                _syncProgressText.value = msg
            }
            if (res.isSuccess) {
                backupManager.applyPendingChannelAndPinRestore(id)
                _sportsMatchTick.value++
                _universalSearchRefreshTick.value++
            }
            _isSyncing.value = false
            _syncProgressText.value = null
            _statusBanner.value = res.fold(
                onSuccess = { it },
                onFailure = { "Sync error: ${it.message}" }
            )
        }
    }

    fun setLiveViewMode(mode: String) {
        viewModelScope.launch {
            prefs.setLiveViewMode(mode)
        }
    }

    fun shiftEpgGridTimeline(deltaHours: Int) {
        _epgGridShiftHours.value = (_epgGridShiftHours.value + deltaHours).coerceIn(-168, 72)
    }

    fun jumpEpgGridToNow() {
        _epgGridShiftHours.value = 0
    }

    fun syncShowsOnly(force: Boolean = false) {
        val id = activeProfile.value?.id ?: return
        if (_isSyncing.value || _isSyncingShows.value || _isBackgroundSyncing.value) return
        if (!force && id in autoSyncedShowsProfileIds) return
        autoSyncedShowsProfileIds.add(id)

        viewModelScope.launch {
            // Avoid flashing a sync spinner or re-syncing if Shows are already loaded in Room
            if (!force && repo.countVodByType(id, VodType.SERIES) > 0) {
                return@launch
            }
            _isSyncingShows.value = true
            _syncProgressText.value = "Syncing Shows..."
            val res = repo.syncSeriesOnly(id, onlyIfEmpty = !force) { msg ->
                _syncProgressText.value = msg
            }
            _isSyncingShows.value = false
            _syncProgressText.value = null
            res.fold(
                onSuccess = { count ->
                    if (force || count > 0) {
                        _statusBanner.value = if (count > 0) {
                            "Synced $count shows!"
                        } else {
                            "No shows returned by your playlist provider."
                        }
                    }
                },
                onFailure = { err ->
                    if (force) {
                        _statusBanner.value = "Shows sync failed: ${err.message}"
                    }
                }
            )
        }
    }

    fun updateEpgAndSync(epgUrl: String) {
        val id = activeProfile.value?.id ?: return
        viewModelScope.launch {
            _isSyncing.value = true
            _syncProgressText.value = "Downloading XMLTV EPG..."
            val res = repo.updateEpgUrlAndSync(id, epgUrl)
            _isSyncing.value = false
            _syncProgressText.value = null
            _statusBanner.value = res.fold(
                onSuccess = { "Synced $it EPG programs" },
                onFailure = { "EPG sync failed: ${it.message}" }
            )
        }
    }

    fun configureParentalLock(enabled: Boolean, newPin: String?, blockedCategories: Set<String>?) {
        val id = activeProfile.value?.id ?: return
        viewModelScope.launch {
            repo.updateParentalControls(id, enabled, newPin, blockedCategories)
            if (enabled) _parentalUnlocked.value = false
            _statusBanner.value = if (enabled) "Parental controls enabled" else "Parental controls disabled"
        }
    }

    fun attemptUnlockParental(pin: String): Boolean {
        val profile = activeProfile.value ?: return false
        val ok = ParentalPinHelper.verifyPin(pin, profile.parentalPinHash)
        if (ok) {
            _parentalUnlocked.value = true
            _statusBanner.value = "Parental lock unlocked for this session"
        }
        return ok
    }

    fun relockParental() {
        _parentalUnlocked.value = false
        _statusBanner.value = "Parental lock re-engaged"
    }

    fun setAutoPip(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoPip(enabled) }
    }

    fun setShowChannelNumbers(show: Boolean) {
        viewModelScope.launch { prefs.setShowChannelNumbers(show) }
    }

    fun setResizeMode(mode: Int) {
        viewModelScope.launch { prefs.setResizeMode(mode) }
    }

    fun setHardwareDecoder(enabled: Boolean) {
        viewModelScope.launch { prefs.setHardwareDecoder(enabled) }
    }

    fun setSkipDbEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setSkipDbEnabled(enabled) }
    }

    fun setAutoSkipSegments(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoSkipSegments(enabled) }
    }

    fun setAutoPlayNextEpisode(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoPlayNextEpisode(enabled) }
    }

    fun setCategoryHidden(scope: CategoryScope, categoryName: String, hidden: Boolean) {
        val id = activeProfile.value?.id ?: return
        viewModelScope.launch {
            repo.setCategoryHidden(id, scope, categoryName, hidden)
            if (hidden) resetSelectedCategoryIfMatches(scope, setOf(categoryName))
        }
    }

    fun hideCategories(scope: CategoryScope, categories: List<String>) {
        val id = activeProfile.value?.id ?: return
        if (categories.isEmpty()) return
        viewModelScope.launch {
            repo.hideCategories(id, scope, categories)
            resetSelectedCategoryIfMatches(scope, categories.toSet())
            _statusBanner.value = "Hidden ${categories.size} ${scope.label} categories"
        }
    }

    fun unhideCategories(scope: CategoryScope, categories: List<String>) {
        val id = activeProfile.value?.id ?: return
        if (categories.isEmpty()) return
        viewModelScope.launch {
            repo.unhideCategories(id, scope, categories)
            _statusBanner.value = "Restored ${categories.size} ${scope.label} categories"
        }
    }

    fun unhideAllCategories(scope: CategoryScope) {
        val id = activeProfile.value?.id ?: return
        viewModelScope.launch {
            repo.unhideAllCategories(id, scope)
            _statusBanner.value = "All ${scope.label} categories visible"
        }
    }

    /**
     * Commits every hide/show toggle made in the Manage Categories dialog in one batched
     * transaction (the dialog updates instantly from local state, so no per-toggle DB work).
     */
    fun applyCategoryVisibilityChanges(scope: CategoryScope, toHide: Set<String>, toShow: Set<String>) {
        val id = activeProfile.value?.id ?: return
        if (toHide.isEmpty() && toShow.isEmpty()) return
        viewModelScope.launch {
            repo.applyHiddenCategoryChanges(id, scope, toHide, toShow)
            if (toHide.isNotEmpty()) resetSelectedCategoryIfMatches(scope, toHide)
            _statusBanner.value = buildList {
                if (toHide.isNotEmpty()) add("Hidden ${toHide.size}")
                if (toShow.isNotEmpty()) add("restored ${toShow.size}")
            }.joinToString(", ").replaceFirstChar { it.uppercase() } + " ${scope.label} categories"
        }
    }

    private fun resetSelectedCategoryIfMatches(scope: CategoryScope, hiddenNames: Set<String>) {
        when (scope) {
            CategoryScope.LIVE -> if (_liveFilter.value.category in hiddenNames) {
                _liveFilter.value = _liveFilter.value.copy(category = "All", limit = ListFilterState.PAGE_SIZE)
            }
            CategoryScope.MOVIE -> if (_moviesFilter.value.category in hiddenNames) {
                _moviesFilter.value = _moviesFilter.value.copy(category = "All", limit = ListFilterState.PAGE_SIZE)
            }
            CategoryScope.SERIES -> if (_showsFilter.value.category in hiddenNames) {
                _showsFilter.value = _showsFilter.value.copy(category = "All", limit = ListFilterState.PAGE_SIZE)
            }
        }
    }

    fun setSportsLeagueHidden(league: SportsLeague, hidden: Boolean) {
        viewModelScope.launch {
            prefs.setLeagueHidden(league.name, hidden)
            if (hidden && _selectedLeague.value == league) {
                _selectedLeague.value = null
            }
        }
    }

    fun clearHiddenSportsLeagues() {
        viewModelScope.launch { prefs.clearHiddenLeagues() }
    }

    fun setSportsLeagueFavorite(league: SportsLeague, favorite: Boolean) {
        viewModelScope.launch { prefs.setLeagueFavorite(league.name, favorite) }
    }

    fun toggleFavoriteSportsTeam(teamName: String) {
        viewModelScope.launch { prefs.toggleFavoriteTeam(teamName) }
    }

    fun setThemeId(themeId: String) {
        viewModelScope.launch { prefs.setThemeId(themeId) }
    }

    fun setTmdbApiKey(apiKey: String) {
        viewModelScope.launch {
            val cleaned = apiKey.trim()
            prefs.setTmdbApiKey(cleaned)
            tmdbClient.clearCache()
            _statusBanner.value = if (cleaned.isNotBlank()) {
                "TMDB API key saved! Movies & Shows will show full cast, directors & info."
            } else {
                "TMDB API key cleared."
            }
        }
    }

    fun setAutoSyncPlaylist(enabled: Boolean, intervalHours: Int) {
        viewModelScope.launch {
            val safeHours = intervalHours.coerceIn(1, 168)
            prefs.setAutoSyncPlaylist(enabled, safeHours)
            com.peachystream.iptv.data.sync.BackgroundSyncScheduler.schedulePlaylistSync(
                context = container.appContext,
                enabled = enabled,
                intervalHours = safeHours
            )
            _statusBanner.value = if (enabled) {
                "Playlist auto-sync scheduled every ${safeHours}h in background"
            } else {
                "Playlist background auto-sync turned off"
            }
        }
    }

    fun setAutoSyncEpg(enabled: Boolean, intervalHours: Int) {
        viewModelScope.launch {
            val safeHours = intervalHours.coerceIn(1, 168)
            prefs.setAutoSyncEpg(enabled, safeHours)
            com.peachystream.iptv.data.sync.BackgroundSyncScheduler.scheduleEpgSync(
                context = container.appContext,
                enabled = enabled,
                intervalHours = safeHours
            )
            _statusBanner.value = if (enabled) {
                "EPG auto-sync scheduled every ${safeHours}h in background"
            } else {
                "EPG background auto-sync turned off"
            }
        }
    }

    fun loadVodMetadata(item: VodItemEntity) {
        vodMetadataJob?.cancel()
        _selectedVodMetadata.value = null
        _vodMetadataError.value = null
        _relatedVodItems.value = emptyList()
        vodMetadataJob = viewModelScope.launch {
            _isLoadingVodMetadata.value = true
            try {
                val vodType = runCatching { VodType.valueOf(item.vodType) }.getOrDefault(VodType.MOVIE)
                val apiKey = playerSettings.value.tmdbApiKey.trim()

                var tmdbMeta: VodRichMetadata? = null
                if (apiKey.isNotBlank()) {
                    val res = tmdbClient.fetchVodDetails(
                        rawTitle = item.name,
                        yearHint = item.releaseYear,
                        vodType = vodType,
                        apiKey = apiKey
                    )
                    res.fold(
                        onSuccess = { tmdbMeta = it },
                        onFailure = { err -> _vodMetadataError.value = err.message }
                    )
                }

                // Fetch Xtream VOD/Series metadata when TMDB isn't configured or returned incomplete fields
                val needFallback = tmdbMeta == null ||
                    tmdbMeta!!.overview.isBlank() ||
                    tmdbMeta!!.cast.isEmpty()
                val xtreamMeta = if (needFallback) {
                    repo.fetchXtreamVodMetadata(item)
                } else {
                    null
                }

                val mergedMeta = when {
                    tmdbMeta != null -> tmdbMeta!!.mergeWithFallback(xtreamMeta)
                    else -> xtreamMeta
                }
                _selectedVodMetadata.value = mergedMeta

                // Populate clickable Related Titles from user's IPTV library (TMDB hints first + smart local fallback)
                val profile = activeProfile.value
                if (profile != null) {
                    val lockActive = profile.parentalLockEnabled && !_parentalUnlocked.value
                    val blockedCats = if (lockActive) {
                        profile.blockedCategoriesCsv
                            .split(",")
                            .map { it.trim().lowercase(Locale.US) }
                            .filter { it.isNotBlank() }
                            .toSet()
                    } else {
                        emptySet()
                    }

                    val matched = mutableListOf<VodItemEntity>()
                    val matchedIds = HashSet<Long>().apply { add(item.id) }
                    val matchedNorms = HashSet<String>().apply {
                        VodDiscoveryMatcher.normalizeTitle(item.name).takeIf { it.isNotBlank() }?.let { add(it) }
                    }

                    val hints = mergedMeta?.relatedTitles.orEmpty().take(18)
                    for (hint in hints) {
                        if (matched.size >= 14) break
                        val cleanHint = TmdbApiClient.cleanSearchTitle(hint.title).first.ifBlank { hint.title }.trim()
                        if (cleanHint.length < 2) continue
                        val pool = repo.findVodByTitleFragment(
                            profileId = profile.id,
                            query = cleanHint,
                            hideAdult = lockActive,
                            limit = 12
                        ).filter { cand ->
                            blockedCats.isEmpty() || cand.categoryName.lowercase(Locale.US) !in blockedCats
                        }
                        val best = VodDiscoveryMatcher.matchLibraryItem(
                            targetTitle = hint.title,
                            targetYear = hint.releaseYear,
                            targetType = hint.vodType,
                            candidates = pool,
                            excludeId = item.id
                        )
                        if (best != null && matchedIds.add(best.id)) {
                            val norm = VodDiscoveryMatcher.normalizeTitle(best.name)
                            if (norm.isBlank() || matchedNorms.add(norm)) {
                                matched.add(best)
                            }
                        }
                    }

                    if (matched.size < 12) {
                        val localCandidates = repo.getRelatedVodCandidates(
                            profileId = profile.id,
                            vodType = vodType,
                            categoryName = item.categoryName,
                            excludeId = item.id,
                            hideAdult = lockActive,
                            limit = 240
                        ).filter { cand ->
                            blockedCats.isEmpty() || cand.categoryName.lowercase(Locale.US) !in blockedCats
                        }
                        val localRanked = VodDiscoveryMatcher.rankLocalRelated(
                            source = item,
                            sourceGenres = mergedMeta?.genres.orEmpty(),
                            candidates = localCandidates,
                            alreadyIncludedIds = matchedIds,
                            limit = (14 - matched.size).coerceAtLeast(0)
                        )
                        for (cand in localRanked) {
                            val norm = VodDiscoveryMatcher.normalizeTitle(cand.name)
                            if (matchedIds.add(cand.id) && (norm.isBlank() || matchedNorms.add(norm))) {
                                matched.add(cand)
                            }
                        }
                    }

                    _relatedVodItems.value = com.peachystream.iptv.data.vod.VodTitleGrouper
                        .groupItems(matched)
                        .map { it.primaryItem }
                        .take(14)
                }
            } finally {
                _isLoadingVodMetadata.value = false
            }
        }
    }

    fun loadActorFilmography(actor: VodCastMember) {
        actorFilmographyJob?.cancel()
        _selectedActorFilmography.value = null
        _actorFilmographyError.value = null
        _isLoadingActorFilmography.value = true
        actorFilmographyJob = viewModelScope.launch {
            try {
                val apiKey = playerSettings.value.tmdbApiKey.trim()
                var tmdbFilmography: ActorFilmography? = null
                if (apiKey.isNotBlank()) {
                    val res = tmdbClient.fetchActorFilmography(
                        personId = actor.personId,
                        actorName = actor.name,
                        profileUrlHint = actor.profileUrl,
                        apiKey = apiKey
                    )
                    res.fold(
                        onSuccess = { tmdbFilmography = it },
                        onFailure = { err -> _actorFilmographyError.value = err.message }
                    )
                }

                val profile = activeProfile.value
                val libraryMatchesByTitle = HashMap<String, List<VodItemEntity>>()
                var localFallbackItems: List<VodItemEntity> = emptyList()

                if (profile != null) {
                    val lockActive = profile.parentalLockEnabled && !_parentalUnlocked.value
                    val blockedCats = if (lockActive) {
                        profile.blockedCategoriesCsv
                            .split(",")
                            .map { it.trim().lowercase(Locale.US) }
                            .filter { it.isNotBlank() }
                            .toSet()
                    } else {
                        emptySet()
                    }

                    val creditsToMatch = buildList {
                        tmdbFilmography?.movies?.take(22)?.let { addAll(it) }
                        tmdbFilmography?.shows?.take(22)?.let { addAll(it) }
                    }

                    for (credit in creditsToMatch) {
                        val norm = VodDiscoveryMatcher.normalizeTitle(credit.title)
                        if (norm.length < 2 || libraryMatchesByTitle.containsKey(norm)) continue
                        val cleanQuery = TmdbApiClient.cleanSearchTitle(credit.title).first.ifBlank { credit.title }.trim()
                        if (cleanQuery.length < 2) continue
                        val pool = repo.findVodByTitleFragment(
                            profileId = profile.id,
                            query = cleanQuery,
                            hideAdult = lockActive,
                            limit = 8
                        ).filter { cand ->
                            blockedCats.isEmpty() || cand.categoryName.lowercase(Locale.US) !in blockedCats
                        }
                        if (pool.isNotEmpty()) {
                            libraryMatchesByTitle[norm] = pool
                        }
                    }

                    localFallbackItems = repo.searchVodByActorKeyword(
                        profileId = profile.id,
                        actorName = actor.name,
                        hideAdult = lockActive,
                        limit = 40
                    ).filter { cand ->
                        blockedCats.isEmpty() || cand.categoryName.lowercase(Locale.US) !in blockedCats
                    }
                }

                _selectedActorFilmography.value = VodDiscoveryMatcher.buildLinkedFilmography(
                    actor = actor,
                    tmdbFilmography = tmdbFilmography,
                    libraryMatchesByTitle = libraryMatchesByTitle,
                    localFallbackItems = localFallbackItems
                )
            } finally {
                _isLoadingActorFilmography.value = false
            }
        }
    }

    fun clearActorFilmography() {
        actorFilmographyJob?.cancel()
        _selectedActorFilmography.value = null
        _actorFilmographyError.value = null
        _isLoadingActorFilmography.value = false
    }

    fun clearVodMetadata() {
        vodMetadataJob?.cancel()
        clearActorFilmography()
        _selectedVodMetadata.value = null
        _vodMetadataError.value = null
        _relatedVodItems.value = emptyList()
        _isLoadingVodMetadata.value = false
    }

    fun setLiveSortOrder(order: LiveSortOrder) {
        viewModelScope.launch {
            prefs.setLiveSortOrder(order)
        }
    }

    fun setMoviesSortOrder(order: VodSortOrder) {
        viewModelScope.launch {
            prefs.setMoviesSortOrder(order)
        }
    }

    fun setShowsSortOrder(order: VodSortOrder) {
        viewModelScope.launch {
            prefs.setShowsSortOrder(order)
        }
    }

    fun setStartupDestination(destination: MainDestination) {
        viewModelScope.launch {
            prefs.setStartupDestination(destination.name)
        }
    }

    fun defaultBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "PeachyStream-Backup-$stamp.json"
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        if (_isBackupBusy.value) return
        viewModelScope.launch {
            _isBackupBusy.value = true
            try {
                val json = backupManager.exportFullBackupJson().getOrThrow()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Could not open selected destination file for writing.")
                }
                _statusBanner.value = "Full PeachyStream backup exported!"
            } catch (e: Exception) {
                _statusBanner.value = "Backup export failed: ${e.message ?: "Unknown error"}"
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    fun exportBackupToLocalFallback(context: Context) {
        if (_isBackupBusy.value) return
        viewModelScope.launch {
            _isBackupBusy.value = true
            try {
                val json = backupManager.exportFullBackupJson().getOrThrow()
                val savedFile = withContext(Dispatchers.IO) {
                    val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                        ?: context.filesDir
                    if (!dir.exists()) dir.mkdirs()
                    val file = File(dir, defaultBackupFileName())
                    file.writeText(json, Charsets.UTF_8)
                    file
                }
                _statusBanner.value = "Backup saved to ${savedFile.absolutePath}"
            } catch (e: Exception) {
                _statusBanner.value = "Backup export failed: ${e.message ?: "Unknown error"}"
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    fun importBackupFromUri(context: Context, uri: Uri) {
        if (_isBackupBusy.value) return
        viewModelScope.launch {
            _isBackupBusy.value = true
            _authError.value = null
            try {
                val rawJson = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Could not read selected backup file.")
                }
                performBackupImport(rawJson)
            } catch (e: Exception) {
                val msg = "Backup import failed: ${e.message ?: "Invalid backup file"}"
                _authError.value = msg
                _statusBanner.value = msg
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    fun importBackupFromLocalFallback(context: Context) {
        if (_isBackupBusy.value) return
        viewModelScope.launch {
            _isBackupBusy.value = true
            _authError.value = null
            try {
                val latestFile = withContext(Dispatchers.IO) {
                    val dirs = listOfNotNull(
                        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                        context.filesDir
                    )
                    dirs.flatMap { dir ->
                        dir.listFiles { f ->
                            f.isFile && f.name.startsWith("PeachyStream-Backup") && f.name.endsWith(".json")
                        }?.toList().orEmpty()
                    }.maxByOrNull { it.lastModified() }
                } ?: error("No PeachyStream-Backup-*.json found in app Downloads folder.")

                val rawJson = withContext(Dispatchers.IO) {
                    latestFile.readText(Charsets.UTF_8)
                }
                performBackupImport(rawJson)
            } catch (e: Exception) {
                val msg = "Backup import failed: ${e.message ?: "Could not load local backup"}"
                _authError.value = msg
                _statusBanner.value = msg
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    private suspend fun performBackupImport(rawJson: String) {
        val summary = backupManager.importFullBackupJson(rawJson).getOrThrow()
        val updatedSettings = prefs.playerSettings.first()
        com.peachystream.iptv.data.sync.BackgroundSyncScheduler.applySettings(
            container.appContext,
            updatedSettings
        )
        tmdbClient.clearCache()
        resetTabFilters()
        _sportsMatchTick.value++
        _universalSearchRefreshTick.value++

        val details = buildList {
            if (summary.profileCount > 0) add("${summary.profileCount} profile(s)")
            if (summary.hiddenCategoryCount > 0) add("${summary.hiddenCategoryCount} hidden categories")
            val favHistCount = summary.channelActivityCount + summary.vodStateCount + summary.episodeProgressCount
            if (favHistCount > 0) add("$favHistCount favorites/history items")
        }.joinToString(", ")

        _statusBanner.value = if (summary.activeProfileIdToSync != null) {
            "Backup restored ($details)! Syncing playlist now..."
        } else {
            "Full backup restored${if (details.isNotBlank()) " ($details)" else ""}!"
        }

        summary.activeProfileIdToSync?.let { profileId ->
            syncProfileById(profileId)
        }
    }

    // -------------------------------------------------------------------------
    // Simkl Integration (AUTH V2 Device/PIN, Delta Sync, Watchlist & Watched)
    // -------------------------------------------------------------------------

    fun onHostResumed() {
        livePreviewManager.onHostResumed()
        syncSimklIfDue(force = false, silent = true)
    }

    fun startSimklDeviceAuth() {
        simklAuthPollJob?.cancel()
        _simklAuthState.value = SimklAuthUiState.Loading
        simklAuthPollJob = viewModelScope.launch {
            val deviceResp = simklManager.startDeviceAuth().getOrElse { err ->
                _simklAuthState.value = SimklAuthUiState.Error(
                    err.message ?: "Unable to reach Simkl. Check your internet connection."
                )
                return@launch
            }
            val expiresAtMs = System.currentTimeMillis() + (deviceResp.expiresInSec * 1000L)
            _simklAuthState.value = SimklAuthUiState.AwaitingApproval(
                userCode = deviceResp.userCode,
                verificationUri = deviceResp.verificationUri,
                verificationUriComplete = deviceResp.verificationUriComplete,
                expiresAtMs = expiresAtMs
            )

            var pollIntervalMs = deviceResp.intervalSec.coerceAtLeast(3) * 1000L
            while (System.currentTimeMillis() < expiresAtMs) {
                delay(pollIntervalMs)
                when (val poll = simklManager.pollDeviceAuth(deviceResp.deviceCode)) {
                    is SimklTokenPollResult.Pending -> Unit
                    is SimklTokenPollResult.SlowDown -> {
                        pollIntervalMs = (pollIntervalMs + poll.extraDelaySec * 1000L).coerceAtMost(20_000L)
                    }
                    is SimklTokenPollResult.Approved -> {
                        val prefsNow = simklManager.simklPreferences.first()
                        val user = prefsNow.username.ifBlank { "Simkl Member" }
                        _simklAuthState.value = SimklAuthUiState.Connected(user)
                        _statusBanner.value = "Connected to Simkl as $user!"
                        syncSimklIfDue(force = true, silent = true)
                        return@launch
                    }
                    is SimklTokenPollResult.Expired -> {
                        _simklAuthState.value = SimklAuthUiState.Expired()
                        return@launch
                    }
                    is SimklTokenPollResult.Denied -> {
                        _simklAuthState.value = SimklAuthUiState.Error("Simkl authorization was declined.")
                        return@launch
                    }
                    is SimklTokenPollResult.Error -> {
                        _simklAuthState.value = SimklAuthUiState.Error(poll.message)
                        return@launch
                    }
                }
            }
            _simklAuthState.value = SimklAuthUiState.Expired()
        }
    }

    fun cancelSimklAuth() {
        simklAuthPollJob?.cancel()
        simklAuthPollJob = null
        _simklAuthState.value = SimklAuthUiState.Idle
    }

    fun syncSimklIfDue(force: Boolean = false, silent: Boolean = false) {
        if (_isSyncingSimkl.value) return
        viewModelScope.launch {
            val prefsNow = simklManager.simklPreferences.first()
            if (!prefsNow.isConnected) return@launch
            _isSyncingSimkl.value = true
            try {
                val access = profileAccess.first()
                val res = simklManager.syncIfDue(
                    force = force,
                    activeProfileId = access.profile?.id,
                    hideAdult = access.hideAdult
                )
                res.onSuccess { outcome ->
                    if (!silent) {
                        _statusBanner.value = if (outcome.skippedBecauseUpToDate) {
                            "Simkl is already up to date (${outcome.watchlistCount} titles)."
                        } else if (outcome.mergedLocalProgressCount > 0) {
                            "Synced ${outcome.watchlistCount} Simkl titles & ${outcome.mergedLocalProgressCount} resume point(s)."
                        } else {
                            "Synced ${outcome.watchlistCount} Simkl titles."
                        }
                    }
                }.onFailure { err ->
                    if (!silent) {
                        _statusBanner.value = "Simkl sync failed: ${err.message ?: "Unknown error"}"
                    }
                }
            } finally {
                _isSyncingSimkl.value = false
            }
        }
    }

    fun setSimklScrobbleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            simklManager.setScrobbleEnabled(enabled)
            _statusBanner.value = if (enabled) {
                "Simkl auto-scrobbling enabled."
            } else {
                "Simkl auto-scrobbling paused (manual watchlist sync still available)."
            }
        }
    }

    fun disconnectSimkl() {
        viewModelScope.launch {
            simklAuthPollJob?.cancel()
            simklAuthPollJob = null
            _simklAuthState.value = SimklAuthUiState.Idle
            simklManager.disconnect()
            _statusBanner.value = "Disconnected from Simkl. Local Favorites & watch history preserved."
        }
    }

    fun setSimklWatchlistStatus(vod: VodItemEntity, status: SimklWatchlistStatus) {
        viewModelScope.launch {
            val res = simklManager.setWatchlistStatus(vod, status)
            res.onSuccess {
                _statusBanner.value = "${vod.name} → Simkl ${status.label}"
                syncSimklIfDue(force = true, silent = true)
            }.onFailure { err ->
                _statusBanner.value = "Simkl update failed: ${err.message ?: "Unable to update"}"
            }
        }
    }

    fun setSimklMovieWatched(vod: VodItemEntity, watched: Boolean) {
        viewModelScope.launch {
            val res = simklManager.setMovieWatched(vod, watched)
            res.onSuccess {
                _statusBanner.value = if (watched) {
                    "Marked \"${vod.name}\" watched on Simkl."
                } else {
                    "Removed \"${vod.name}\" from Simkl watched history."
                }
                syncSimklIfDue(force = true, silent = true)
            }.onFailure { err ->
                _statusBanner.value = "Simkl update failed: ${err.message ?: "Unable to update"}"
            }
        }
    }

    fun setSimklEpisodeWatched(series: VodItemEntity, episode: SeriesEpisodeEntity, watched: Boolean) {
        viewModelScope.launch {
            val code = "S%02dE%02d".format(episode.seasonNumber, episode.episodeNumber)
            val res = simklManager.setEpisodeWatched(
                series = series,
                season = episode.seasonNumber,
                episode = episode.episodeNumber,
                watched = watched
            )
            res.onSuccess {
                _statusBanner.value = if (watched) {
                    "Marked $code watched on Simkl."
                } else {
                    "Removed $code from Simkl watched history."
                }
                syncSimklIfDue(force = true, silent = true)
            }.onFailure { err ->
                _statusBanner.value = "Simkl update failed: ${err.message ?: "Unable to update"}"
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
