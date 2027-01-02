package com.peachystream.iptv.data.simkl

import com.peachystream.iptv.data.local.AppPreferences
import com.peachystream.iptv.data.local.PeachyDatabase
import com.peachystream.iptv.data.local.SimklPlaybackEntity
import com.peachystream.iptv.data.local.SimklPreferences
import com.peachystream.iptv.data.local.SimklWatchedEpisodeEntity
import com.peachystream.iptv.data.local.SimklWatchlistEntity
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.local.VodUserStateEntity
import com.peachystream.iptv.data.remote.TmdbApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

interface SimklSessionStore {
    val simklPreferences: Flow<SimklPreferences>
    suspend fun getPreferences(): SimklPreferences
    suspend fun saveAuth(accessToken: String, refreshToken: String, tokenExpiresAtMs: Long)
    suspend fun setUserProfile(username: String, accountType: String)
    suspend fun setScrobbleEnabled(enabled: Boolean)
    suspend fun setSyncState(activitiesSnapshotJson: String, lastSyncAtMs: Long)
    suspend fun clearSession()
}

class AppPreferencesSimklSessionStore(
    private val preferences: AppPreferences
) : SimklSessionStore {
    override val simklPreferences: Flow<SimklPreferences> = preferences.simklPreferences
    override suspend fun getPreferences(): SimklPreferences = preferences.simklPreferences.first()
    override suspend fun saveAuth(accessToken: String, refreshToken: String, tokenExpiresAtMs: Long) =
        preferences.saveSimklAuth(accessToken, refreshToken, tokenExpiresAtMs)
    override suspend fun setUserProfile(username: String, accountType: String) =
        preferences.setSimklUserProfile(username, accountType)
    override suspend fun setScrobbleEnabled(enabled: Boolean) =
        preferences.setSimklScrobbleEnabled(enabled)
    override suspend fun setSyncState(activitiesSnapshotJson: String, lastSyncAtMs: Long) =
        preferences.setSimklSyncState(activitiesSnapshotJson, lastSyncAtMs)
    override suspend fun clearSession() = preferences.clearSimklSession()
}

interface SimklCacheStore {
    fun observeWatchlist(): Flow<List<SimklWatchlistEntity>>
    fun observeAllWatchedEpisodes(): Flow<List<SimklWatchedEpisodeEntity>>
    fun observePlaybacks(): Flow<List<SimklPlaybackEntity>>
    suspend fun getWatchlistSnapshot(): List<SimklWatchlistEntity>
    suspend fun getAllWatchlistSimklIds(): List<Long>
    suspend fun upsertWatchlistItems(items: List<SimklWatchlistEntity>)
    suspend fun deleteWatchlistByIds(simklIds: List<Long>)
    suspend fun upsertWatchedEpisodes(episodes: List<SimklWatchedEpisodeEntity>)
    suspend fun upsertWatchedEpisode(episode: SimklWatchedEpisodeEntity)
    suspend fun deleteWatchedEpisode(simklShowId: Long, season: Int, episode: Int)
    suspend fun deleteWatchedEpisodesForShows(simklShowIds: List<Long>)
    suspend fun replacePlaybacks(mediaType: String, items: List<SimklPlaybackEntity>)
    suspend fun getPlaybacksSnapshot(): List<SimklPlaybackEntity>
    suspend fun clearAll()
}

class RoomSimklCacheStore(
    private val database: PeachyDatabase
) : SimklCacheStore {
    private val dao = database.simklDao()
    override fun observeWatchlist(): Flow<List<SimklWatchlistEntity>> = dao.observeWatchlist()
    override fun observeAllWatchedEpisodes(): Flow<List<SimklWatchedEpisodeEntity>> = dao.observeAllWatchedEpisodes()
    override fun observePlaybacks(): Flow<List<SimklPlaybackEntity>> = dao.observePlaybacks()
    override suspend fun getWatchlistSnapshot(): List<SimklWatchlistEntity> = dao.getWatchlistSnapshot()
    override suspend fun getAllWatchlistSimklIds(): List<Long> = dao.getAllWatchlistSimklIds()
    override suspend fun upsertWatchlistItems(items: List<SimklWatchlistEntity>) {
        if (items.isNotEmpty()) dao.upsertWatchlistItems(items)
    }
    override suspend fun deleteWatchlistByIds(simklIds: List<Long>) {
        if (simklIds.isNotEmpty()) {
            simklIds.chunked(400).forEach { chunk ->
                dao.deleteWatchlistByIds(chunk)
                dao.deleteWatchedEpisodesForShows(chunk)
            }
        }
    }
    override suspend fun upsertWatchedEpisodes(episodes: List<SimklWatchedEpisodeEntity>) {
        if (episodes.isNotEmpty()) {
            episodes.chunked(400).forEach { dao.upsertWatchedEpisodes(it) }
        }
    }
    override suspend fun upsertWatchedEpisode(episode: SimklWatchedEpisodeEntity) =
        dao.upsertWatchedEpisode(episode)
    override suspend fun deleteWatchedEpisode(simklShowId: Long, season: Int, episode: Int) =
        dao.deleteWatchedEpisode(simklShowId, season, episode)
    override suspend fun deleteWatchedEpisodesForShows(simklShowIds: List<Long>) {
        if (simklShowIds.isNotEmpty()) {
            simklShowIds.chunked(400).forEach { dao.deleteWatchedEpisodesForShows(it) }
        }
    }
    override suspend fun replacePlaybacks(mediaType: String, items: List<SimklPlaybackEntity>) {
        dao.clearPlaybacksByType(mediaType)
        if (items.isNotEmpty()) dao.upsertPlaybacks(items)
    }
    override suspend fun getPlaybacksSnapshot(): List<SimklPlaybackEntity> = dao.getPlaybacksSnapshot()
    override suspend fun clearAll() {
        dao.clearWatchlist()
        dao.clearWatchedEpisodes()
        dao.clearPlaybacks()
    }
}

class SimklSyncManager(
    private val apiClient: SimklApiClient,
    private val sessionStore: SimklSessionStore,
    private val cacheStore: SimklCacheStore,
    private val database: PeachyDatabase? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val tokenMutex = Mutex()
    private val syncMutex = Mutex()
    private val writeMutex = Mutex()

    val simklPreferences: Flow<SimklPreferences> = sessionStore.simklPreferences
    val watchlistFlow: Flow<List<SimklWatchlistEntity>> = cacheStore.observeWatchlist()
    val watchedEpisodesFlow: Flow<List<SimklWatchedEpisodeEntity>> = cacheStore.observeAllWatchedEpisodes()
    val playbacksFlow: Flow<List<SimklPlaybackEntity>> = cacheStore.observePlaybacks()

    // -------------------------------------------------------------------------
    // Device / PIN Authentication & Session Management
    // -------------------------------------------------------------------------

    suspend fun startDeviceAuth(): Result<SimklDeviceCodeResponse> = runCatching {
        apiClient.requestDeviceCode()
    }

    suspend fun pollDeviceAuth(deviceCode: String): SimklTokenPollResult {
        val result = runCatching { apiClient.pollDeviceToken(deviceCode) }
            .getOrElse { SimklTokenPollResult.Error(it.message ?: "Connection failed") }

        if (result is SimklTokenPollResult.Approved) {
            val now = clockMs()
            val expiresAt = now + (result.token.expiresInSec.coerceAtLeast(3600L) * 1000L)
            sessionStore.saveAuth(
                accessToken = result.token.accessToken,
                refreshToken = result.token.refreshToken,
                tokenExpiresAtMs = expiresAt
            )
            runCatching {
                val user = apiClient.getUserSettings(result.token.accessToken)
                sessionStore.setUserProfile(user.username, user.accountType)
            }
        }
        return result
    }

    suspend fun setScrobbleEnabled(enabled: Boolean) {
        sessionStore.setScrobbleEnabled(enabled)
    }

    suspend fun disconnect(): Result<Unit> = runCatching {
        val prefs = sessionStore.getPreferences()
        if (prefs.refreshToken.isNotBlank()) {
            apiClient.revokeToken(prefs.refreshToken)
        } else if (prefs.accessToken.isNotBlank()) {
            apiClient.revokeToken(prefs.accessToken)
        }
        sessionStore.clearSession()
        cacheStore.clearAll()
    }

    // -------------------------------------------------------------------------
    // Two-Phase Activities-Gated Sync (Strict Simkl Rate Limit Compliance)
    // -------------------------------------------------------------------------

    suspend fun syncIfDue(
        force: Boolean = false,
        activeProfileId: Long? = null,
        hideAdult: Boolean = false
    ): Result<SimklSyncOutcome> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                val prefs = sessionStore.getPreferences()
                if (!prefs.isConnected) {
                    return@runCatching SimklSyncOutcome(
                        synced = false,
                        skippedBecauseUpToDate = true,
                        message = "Simkl is not connected"
                    )
                }

                val now = clockMs()
                if (!force &&
                    prefs.activitiesSnapshotJson.isNotBlank() &&
                    prefs.lastSyncAtMs > 0L &&
                    (now - prefs.lastSyncAtMs) < MIN_AUTO_SYNC_INTERVAL_MS
                ) {
                    return@runCatching SimklSyncOutcome(
                        synced = false,
                        skippedBecauseUpToDate = true,
                        message = "Simkl already synced recently"
                    )
                }

                // Step 1: Always gate with GET /sync/activities first!
                val remoteActivities = withAuthRetry { token -> apiClient.getActivities(token) }
                val previousSnapshot = apiClient.parseActivitiesSnapshot(prefs.activitiesSnapshotJson)
                val isInitialSync = prefs.activitiesSnapshotJson.isBlank() || previousSnapshot.all.isBlank()

                if (!isInitialSync &&
                    remoteActivities.all.isNotBlank() &&
                    remoteActivities.all == previousSnapshot.all &&
                    prefs.username.isNotBlank()
                ) {
                    sessionStore.setSyncState(prefs.activitiesSnapshotJson, now)
                    return@runCatching SimklSyncOutcome(
                        synced = true,
                        skippedBecauseUpToDate = true,
                        watchlistCount = cacheStore.getWatchlistSnapshot().size,
                        playbackCount = cacheStore.getPlaybacksSnapshot().size,
                        message = "Simkl is up to date"
                    )
                }

                if (isInitialSync) {
                    // Phase 1: Full initial sync — sequential per-type calls (never parallel)
                    val showsPayload = fetchAllItemsWithFallback(type = "shows")
                    val moviesPayload = fetchAllItemsWithFallback(type = "movies")
                    val animePayload = fetchAllItemsWithFallback(type = "anime")
                    val moviePlaybacks = withAuthRetry { token -> apiClient.getPlayback(token, "movies") }
                    val episodePlaybacks = withAuthRetry { token -> apiClient.getPlayback(token, "episodes") }

                    if (prefs.username.isBlank()) {
                        runCatching {
                            val user = withAuthRetry { token -> apiClient.getUserSettings(token) }
                            sessionStore.setUserProfile(user.username, user.accountType)
                        }
                    }

                    val allWatchlist = showsPayload.watchlistItems + moviesPayload.watchlistItems + animePayload.watchlistItems
                    val allEpisodes = showsPayload.watchedEpisodes + animePayload.watchedEpisodes

                    cacheStore.clearAll()
                    cacheStore.upsertWatchlistItems(allWatchlist)
                    cacheStore.upsertWatchedEpisodes(allEpisodes)
                    cacheStore.replacePlaybacks("MOVIE", moviePlaybacks)
                    cacheStore.replacePlaybacks("EPISODE", episodePlaybacks)
                } else {
                    // Phase 2: Incremental delta sync
                    val listsChanged = remoteActivities.tvShows.listChangedSince(previousSnapshot.tvShows) ||
                        remoteActivities.movies.listChangedSince(previousSnapshot.movies) ||
                        remoteActivities.anime.listChangedSince(previousSnapshot.anime)

                    if (listsChanged && previousSnapshot.all.isNotBlank()) {
                        val deltaPayload = withAuthRetry { token ->
                            apiClient.getAllItems(
                                accessToken = token,
                                type = null,
                                dateFrom = previousSnapshot.all,
                                extended = "full",
                                episodeWatchedAt = true,
                                includeAllEpisodes = "yes"
                            )
                        }
                        cacheStore.upsertWatchlistItems(deltaPayload.watchlistItems)
                        cacheStore.upsertWatchedEpisodes(deltaPayload.watchedEpisodes)
                    }

                    val removalsChanged = remoteActivities.tvShows.removedChangedSince(previousSnapshot.tvShows) ||
                        remoteActivities.movies.removedChangedSince(previousSnapshot.movies) ||
                        remoteActivities.anime.removedChangedSince(previousSnapshot.anime)

                    if (removalsChanged) {
                        val remoteActiveIds = withAuthRetry { token -> apiClient.getAllActiveSimklIds(token) }
                        val localIds = cacheStore.getAllWatchlistSimklIds()
                        val deletedIds = localIds.filter { it !in remoteActiveIds }
                        if (deletedIds.isNotEmpty()) {
                            cacheStore.deleteWatchlistByIds(deletedIds)
                        }
                    }

                    if (remoteActivities.movies.playbackChangedSince(previousSnapshot.movies)) {
                        val moviePlaybacks = withAuthRetry { token -> apiClient.getPlayback(token, "movies") }
                        cacheStore.replacePlaybacks("MOVIE", moviePlaybacks)
                    }
                    if (remoteActivities.tvShows.playbackChangedSince(previousSnapshot.tvShows) ||
                        remoteActivities.anime.playbackChangedSince(previousSnapshot.anime)
                    ) {
                        val episodePlaybacks = withAuthRetry { token -> apiClient.getPlayback(token, "episodes") }
                        cacheStore.replacePlaybacks("EPISODE", episodePlaybacks)
                    }

                    if (prefs.username.isBlank() ||
                        (remoteActivities.settingsAll.isNotBlank() && remoteActivities.settingsAll != previousSnapshot.settingsAll)
                    ) {
                        runCatching {
                            val user = withAuthRetry { token -> apiClient.getUserSettings(token) }
                            sessionStore.setUserProfile(user.username, user.accountType)
                        }
                    }
                }

                // Only save the new activities snapshot AFTER every fetch succeeded!
                sessionStore.setSyncState(remoteActivities.rawJson, clockMs())

                // Apply newest-progress-wins merge into local IPTV library for active profile
                val mergedCount = if (activeProfileId != null && activeProfileId > 0L) {
                    applySimklProgressToLocalLibrary(activeProfileId, hideAdult)
                } else {
                    0
                }

                val totalWatchlist = cacheStore.getWatchlistSnapshot().size
                val totalPlaybacks = cacheStore.getPlaybacksSnapshot().size
                SimklSyncOutcome(
                    synced = true,
                    skippedBecauseUpToDate = false,
                    watchlistCount = totalWatchlist,
                    playbackCount = totalPlaybacks,
                    mergedLocalProgressCount = mergedCount,
                    message = "Synced $totalWatchlist Simkl titles"
                )
            }
        }
    }

    private suspend fun fetchAllItemsWithFallback(type: String): SimklAllItemsPayload {
        return try {
            withAuthRetry { token ->
                apiClient.getAllItems(
                    accessToken = token,
                    type = type,
                    extended = "full",
                    episodeWatchedAt = type != "movies",
                    includeAllEpisodes = if (type == "movies") null else "yes"
                )
            }
        } catch (_: SimklMaxItemsException) {
            // Fallback for massive libraries: fetch with include_all_episodes=original
            withAuthRetry { token ->
                apiClient.getAllItems(
                    accessToken = token,
                    type = type,
                    extended = "full",
                    episodeWatchedAt = type != "movies",
                    includeAllEpisodes = if (type == "movies") null else "original"
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Two-Way Newest-Progress-Wins Merge into Local Library
    // -------------------------------------------------------------------------

    suspend fun applySimklProgressToLocalLibrary(
        profileId: Long,
        hideAdult: Boolean
    ): Int = withContext(Dispatchers.IO) {
        val db = database ?: return@withContext 0
        val playbacks = cacheStore.getPlaybacksSnapshot()
        if (playbacks.isEmpty()) return@withContext 0

        val vodDao = db.vodDao()
        val vodUserStateDao = db.vodUserStateDao()
        val episodeDao = db.episodeDao()
        var merged = 0

        for (pb in playbacks) {
            if (pb.progressPercent < 1.0 || pb.pausedAtMs <= 0L) continue
            val vodType = if (pb.mediaType == "MOVIE") VodType.MOVIE.name else VodType.SERIES.name
            val fragment = SimklLibraryMatcher.buildSqlSearchFragment(pb.title)
            if (fragment.length < 2) continue

            val candidates = vodDao.findVodByTypeAndTitleFragment(
                profileId = profileId,
                vodType = vodType,
                query = fragment,
                hideAdult = hideAdult,
                limit = 10
            )
            val matchedVod = candidates.firstOrNull { vod ->
                SimklLibraryMatcher.isTitleAndYearMatch(
                    vodNormalized = SimklLibraryMatcher.normalizeTitle(vod.name),
                    vodYear = SimklLibraryMatcher.extractYear(vod.name, vod.releaseYear),
                    simklNormalized = pb.normalizedTitle,
                    simklYear = pb.year
                )
            } ?: continue

            if (pb.mediaType == "MOVIE") {
                val dur = matchedVod.durationMs
                if (dur > 0L) {
                    val resolution = SimklLibraryMatcher.resolveNewestProgress(
                        localPositionMs = matchedVod.resumePositionMs,
                        localDurationMs = dur,
                        localLastWatchedAtMs = matchedVod.lastWatchedAt,
                        simklProgressPercent = pb.progressPercent,
                        simklPausedAtMs = pb.pausedAtMs
                    )
                    if (resolution.source == SimklProgressResolution.Source.SIMKL) {
                        vodDao.updatePlaybackProgress(
                            vodId = matchedVod.id,
                            positionMs = resolution.resumePositionMs,
                            durationMs = dur,
                            timestampMs = resolution.lastWatchedAtMs
                        )
                        if (matchedVod.streamUrl.isNotBlank()) {
                            val prev = vodUserStateDao.getByKey(profileId, matchedVod.vodType, matchedVod.streamUrl)
                            vodUserStateDao.upsert(
                                VodUserStateEntity(
                                    profileId = profileId,
                                    vodType = matchedVod.vodType,
                                    streamUrl = matchedVod.streamUrl,
                                    isFavorite = matchedVod.isFavorite || (prev?.isFavorite == true),
                                    favoritedAt = maxOf(matchedVod.favoritedAt, prev?.favoritedAt ?: 0L),
                                    lastWatchedAt = resolution.lastWatchedAtMs,
                                    resumePositionMs = resolution.resumePositionMs,
                                    durationMs = dur
                                )
                            )
                        }
                        merged++
                    }
                }
            } else if (pb.season > 0 && pb.episode > 0) {
                val episodes = episodeDao.getEpisodesSnapshot(matchedVod.id)
                val targetEp = episodes.firstOrNull {
                    it.seasonNumber == pb.season && it.episodeNumber == pb.episode
                } ?: continue
                val dur = targetEp.durationMs
                if (dur > 0L) {
                    val resolution = SimklLibraryMatcher.resolveNewestProgress(
                        localPositionMs = targetEp.resumePositionMs,
                        localDurationMs = dur,
                        localLastWatchedAtMs = targetEp.lastWatchedAt,
                        simklProgressPercent = pb.progressPercent,
                        simklPausedAtMs = pb.pausedAtMs
                    )
                    if (resolution.source == SimklProgressResolution.Source.SIMKL) {
                        episodeDao.updateEpisodeProgress(
                            episodeId = targetEp.id,
                            positionMs = resolution.resumePositionMs,
                            durationMs = dur,
                            timestampMs = resolution.lastWatchedAtMs
                        )
                        if (resolution.lastWatchedAtMs > matchedVod.lastWatchedAt) {
                            vodDao.updatePlaybackProgress(
                                vodId = matchedVod.id,
                                positionMs = resolution.resumePositionMs,
                                durationMs = dur,
                                timestampMs = resolution.lastWatchedAtMs
                            )
                        }
                        merged++
                    }
                }
            }
        }
        merged
    }

    /**
     * Resolves a Simkl cross-device resume position right when playback becomes READY (once actual
     * stream duration is known), so even movies/episodes whose duration wasn't yet stored locally
     * still resume accurately from Simkl when Simkl's timestamp is newer!
     */
    suspend fun resolveLiveSimklResumeMs(
        isSeries: Boolean,
        mediaTitle: String,
        mediaYear: String,
        season: Int,
        episode: Int,
        localPositionMs: Long,
        localLastWatchedAtMs: Long,
        actualDurationMs: Long
    ): SimklProgressResolution = withContext(Dispatchers.IO) {
        val prefs = sessionStore.getPreferences()
        if (!prefs.isConnected || actualDurationMs < 60_000L) {
            return@withContext SimklProgressResolution(
                resumePositionMs = localPositionMs,
                lastWatchedAtMs = localLastWatchedAtMs,
                source = if (localPositionMs > 0L) SimklProgressResolution.Source.LOCAL else SimklProgressResolution.Source.NONE
            )
        }
        val playbacks = cacheStore.getPlaybacksSnapshot()
        val matched = if (isSeries) {
            SimklLibraryMatcher.matchPlaybackForEpisode(
                seriesTitle = mediaTitle,
                seriesYearHint = mediaYear,
                season = season,
                episode = episode,
                playbacks = playbacks
            )
        } else {
            val stub = VodItemEntity(
                profileId = 0L,
                vodType = VodType.MOVIE.name,
                name = mediaTitle,
                releaseYear = mediaYear
            )
            SimklLibraryMatcher.matchPlaybackForMovie(stub, playbacks)
        }

        SimklLibraryMatcher.resolveNewestProgress(
            localPositionMs = localPositionMs,
            localDurationMs = actualDurationMs,
            localLastWatchedAtMs = localLastWatchedAtMs,
            simklProgressPercent = matched?.progressPercent,
            simklPausedAtMs = matched?.pausedAtMs ?: 0L
        )
    }

    // -------------------------------------------------------------------------
    // Real-Time Scrobbling & User Watchlist / Watched Mutations
    // -------------------------------------------------------------------------

    suspend fun scrobblePlaybackEvent(
        action: String, // "start", "pause", "stop"
        rawTitle: String,
        yearHint: String,
        isSeries: Boolean,
        season: Int,
        episode: Int,
        positionMs: Long,
        durationMs: Long
    ): Boolean = withContext(Dispatchers.IO) {
        val prefs = sessionStore.getPreferences()
        if (!prefs.isConnected || !prefs.scrobbleEnabled) return@withContext false
        if (rawTitle.isBlank()) return@withContext false

        val progress = SimklLibraryMatcher.computeProgressPercent(positionMs, durationMs)
        val media = buildMediaRef(rawTitle, yearHint, if (isSeries) VodType.SERIES else VodType.MOVIE)

        writeMutex.withLock {
            runCatching {
                withAuthRetry { token ->
                    apiClient.scrobble(
                        accessToken = token,
                        action = action,
                        media = media,
                        progressPercent = progress,
                        season = if (isSeries) season else null,
                        episode = if (isSeries) episode else null
                    )
                }
                // Optimistically update local Simkl cache when stopping >= 80%
                if (action == "stop" && progress >= 80.0) {
                    val now = clockMs()
                    val existing = findCachedWatchlistItem(media)
                    if (existing != null) {
                        if (isSeries && season > 0 && episode > 0) {
                            cacheStore.upsertWatchedEpisode(
                                SimklWatchedEpisodeEntity(
                                    simklShowId = existing.simklId,
                                    season = season,
                                    episode = episode,
                                    watchedAtMs = now
                                )
                            )
                        } else if (!isSeries) {
                            cacheStore.upsertWatchlistItems(
                                listOf(existing.copy(status = SimklWatchlistStatus.COMPLETED.apiKey, lastWatchedAtMs = now))
                            )
                        }
                    }
                }
                true
            }.getOrDefault(false)
        }
    }

    suspend fun setWatchlistStatus(
        vod: VodItemEntity,
        status: SimklWatchlistStatus,
        imdbIdHint: String = "",
        tmdbIdHint: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                val prefs = sessionStore.getPreferences()
                if (!prefs.isConnected) throw IllegalStateException("Connect Simkl in Settings first")
                val vodType = if (vod.vodType == VodType.MOVIE.name) VodType.MOVIE else VodType.SERIES
                val media = buildMediaRef(vod.name, vod.releaseYear, vodType, imdbIdHint, tmdbIdHint)
                withAuthRetry { token -> apiClient.addToList(token, media, status) }

                // Optimistically update cached entry if already matched, then delta-sync shortly after
                val existing = findCachedWatchlistItem(media)
                if (existing != null) {
                    cacheStore.upsertWatchlistItems(
                        listOf(existing.copy(status = status.apiKey, updatedAtMs = clockMs()))
                    )
                }
            }
        }
    }

    suspend fun setMovieWatched(
        vod: VodItemEntity,
        watched: Boolean,
        imdbIdHint: String = "",
        tmdbIdHint: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                val prefs = sessionStore.getPreferences()
                if (!prefs.isConnected) throw IllegalStateException("Connect Simkl in Settings first")
                val media = buildMediaRef(vod.name, vod.releaseYear, VodType.MOVIE, imdbIdHint, tmdbIdHint)
                withAuthRetry { token ->
                    if (watched) {
                        apiClient.markWatchedHistory(token, media)
                    } else {
                        apiClient.removeWatchedHistory(token, media)
                    }
                }
                val existing = findCachedWatchlistItem(media)
                if (existing != null) {
                    if (watched) {
                        cacheStore.upsertWatchlistItems(
                            listOf(
                                existing.copy(
                                    status = SimklWatchlistStatus.COMPLETED.apiKey,
                                    lastWatchedAtMs = clockMs()
                                )
                            )
                        )
                    } else {
                        cacheStore.deleteWatchlistByIds(listOf(existing.simklId))
                    }
                }
            }
        }
    }

    suspend fun setEpisodeWatched(
        series: VodItemEntity,
        season: Int,
        episode: Int,
        watched: Boolean,
        imdbIdHint: String = "",
        tmdbIdHint: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                val prefs = sessionStore.getPreferences()
                if (!prefs.isConnected) throw IllegalStateException("Connect Simkl in Settings first")
                val media = buildMediaRef(series.name, series.releaseYear, VodType.SERIES, imdbIdHint, tmdbIdHint)
                withAuthRetry { token ->
                    if (watched) {
                        apiClient.markWatchedHistory(token, media, season = season, episode = episode)
                    } else {
                        apiClient.removeWatchedHistory(token, media, season = season, episode = episode)
                    }
                }
                val existing = findCachedWatchlistItem(media)
                if (existing != null && season > 0 && episode > 0) {
                    if (watched) {
                        cacheStore.upsertWatchedEpisode(
                            SimklWatchedEpisodeEntity(
                                simklShowId = existing.simklId,
                                season = season,
                                episode = episode,
                                watchedAtMs = clockMs()
                            )
                        )
                    } else {
                        cacheStore.deleteWatchedEpisode(existing.simklId, season, episode)
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Token Lifecycle (Serialized Refresh with Mutex)
    // -------------------------------------------------------------------------

    private suspend fun <T> withAuthRetry(block: suspend (accessToken: String) -> T): T {
        val token = ensureValidAccessToken(forceRefresh = false)
        return try {
            block(token)
        } catch (_: SimklUnauthorizedException) {
            val refreshed = ensureValidAccessToken(forceRefresh = true)
            block(refreshed)
        }
    }

    internal suspend fun ensureValidAccessToken(forceRefresh: Boolean): String = tokenMutex.withLock {
        val prefs = sessionStore.getPreferences()
        if (!prefs.isConnected) {
            throw SimklUnauthorizedException("Simkl account is not connected")
        }
        val now = clockMs()
        val needsRefresh = forceRefresh ||
            prefs.accessToken.isBlank() ||
            (prefs.tokenExpiresAtMs > 0L && now >= prefs.tokenExpiresAtMs - TOKEN_REFRESH_LEAD_MS)

        if (!needsRefresh) {
            return@withLock prefs.accessToken
        }
        if (prefs.refreshToken.isBlank()) {
            throw SimklUnauthorizedException("Simkl session expired. Please reconnect in Settings.")
        }

        val refreshed = apiClient.refreshAccessToken(prefs.refreshToken)
        val expiresAt = clockMs() + (refreshed.expiresInSec.coerceAtLeast(3600L) * 1000L)
        sessionStore.saveAuth(
            accessToken = refreshed.accessToken,
            refreshToken = refreshed.refreshToken,
            tokenExpiresAtMs = expiresAt
        )
        refreshed.accessToken
    }

    private suspend fun buildMediaRef(
        rawTitle: String,
        yearHint: String,
        vodType: VodType,
        imdbIdHint: String = "",
        tmdbIdHint: String = ""
    ): SimklMediaRef {
        val (cleanedTitle, parsedYear) = TmdbApiClient.cleanSearchTitle(rawTitle)
        val title = cleanedTitle.ifBlank { rawTitle.trim() }
        val year = yearHint.trim().take(4).toIntOrNull()
            ?: parsedYear?.toIntOrNull()
            ?: 0
        val stub = VodItemEntity(
            profileId = 0L,
            vodType = vodType.name,
            name = rawTitle,
            releaseYear = yearHint
        )
        val cached = SimklLibraryMatcher.matchVodToWatchlist(
            vod = stub,
            watchlist = cacheStore.getWatchlistSnapshot(),
            imdbIdHint = imdbIdHint,
            tmdbIdHint = tmdbIdHint
        )
        return SimklMediaRef(
            title = cached?.title?.ifBlank { title } ?: title,
            year = cached?.year?.takeIf { it > 0 } ?: year,
            vodType = vodType,
            simklId = cached?.simklId ?: 0L,
            simklType = cached?.simklType ?: if (vodType == VodType.MOVIE) "movie" else "show",
            imdbId = cached?.imdbId?.ifBlank { imdbIdHint } ?: imdbIdHint,
            tmdbId = cached?.tmdbId?.ifBlank { tmdbIdHint } ?: tmdbIdHint
        )
    }

    private suspend fun findCachedWatchlistItem(media: SimklMediaRef): SimklWatchlistEntity? {
        val all = cacheStore.getWatchlistSnapshot()
        if (media.simklId > 0L) {
            all.firstOrNull { it.simklId == media.simklId }?.let { return it }
        }
        val stub = VodItemEntity(
            profileId = 0L,
            vodType = media.vodType.name,
            name = media.title,
            releaseYear = if (media.year > 0) media.year.toString() else ""
        )
        return SimklLibraryMatcher.matchVodToWatchlist(
            vod = stub,
            watchlist = all,
            imdbIdHint = media.imdbId,
            tmdbIdHint = media.tmdbId
        )
    }

    companion object {
        const val MIN_AUTO_SYNC_INTERVAL_MS = 15L * 60_000L
        const val TOKEN_REFRESH_LEAD_MS = 10L * 60_000L
    }
}
