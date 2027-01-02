package com.peachystream.iptv.data.repository

import androidx.room.withTransaction
import com.peachystream.iptv.data.catchup.CatchupProgram
import com.peachystream.iptv.data.catchup.CatchupUrlBuilder
import com.peachystream.iptv.data.local.CategoryScope
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.EpgProgramEntity
import com.peachystream.iptv.data.local.HiddenCategoryEntity
import com.peachystream.iptv.data.local.ParentalPinHelper
import com.peachystream.iptv.data.local.PeachyDatabase
import com.peachystream.iptv.data.local.PlaylistProfileEntity
import com.peachystream.iptv.data.local.PlaylistSourceType
import com.peachystream.iptv.data.local.SeriesEpisodeEntity
import com.peachystream.iptv.data.local.SportsChannelPinEntity
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.local.VodUserStateEntity
import com.peachystream.iptv.data.parser.M3uParser
import com.peachystream.iptv.data.parser.ParsedM3uPlaylist
import com.peachystream.iptv.data.parser.ParsedM3uSeriesEpisode
import com.peachystream.iptv.data.parser.XmltvParser
import com.peachystream.iptv.data.remote.XtreamApiClient
import com.peachystream.iptv.ui.ChannelNowNext
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class IptvRepository(
    private val db: PeachyDatabase,
    private val okHttpClient: OkHttpClient,
    private val xtreamApiClient: XtreamApiClient
) {
    private val profileDao = db.profileDao()
    private val channelDao = db.channelDao()
    private val epgDao = db.epgDao()
    private val vodDao = db.vodDao()
    private val vodUserStateDao = db.vodUserStateDao()
    private val episodeDao = db.episodeDao()
    private val sportsPinDao = db.sportsPinDao()
    private val hiddenCategoryDao = db.hiddenCategoryDao()
    private val syncMutex = Mutex()

    fun observeProfiles(): Flow<List<PlaylistProfileEntity>> = profileDao.observeAllProfiles()
    fun observeActiveProfile(): Flow<PlaylistProfileEntity?> = profileDao.observeActiveProfile()
    fun observeSportsPins(profileId: Long): Flow<List<SportsChannelPinEntity>> = sportsPinDao.observePins(profileId)

    fun observeHiddenCategoryNames(profileId: Long, scope: CategoryScope): Flow<List<String>> =
        hiddenCategoryDao.observeHiddenCategoryNames(profileId, scope.name)

    fun observeAllChannelCategories(profileId: Long, hideAdult: Boolean): Flow<List<String>> =
        channelDao.observeAllCategories(profileId, hideAdult)

    fun observeChannelCategories(profileId: Long, hideAdult: Boolean): Flow<List<String>> =
        channelDao.observeVisibleCategories(profileId, hideAdult)

    fun observeCatchupChannelCount(profileId: Long, hideAdult: Boolean): Flow<Int> =
        channelDao.observeCatchupChannelCount(profileId, hideAdult)

    fun observeChannelsFiltered(
        profileId: Long,
        category: String,
        query: String,
        favoritesOnly: Boolean,
        hideAdult: Boolean,
        sortOrder: String = "CHANNEL_NUMBER",
        limit: Int
    ): Flow<List<ChannelEntity>> = channelDao.observeChannelsFiltered(
        profileId = profileId,
        category = category,
        query = query,
        favoritesOnly = favoritesOnly,
        hideAdult = hideAdult,
        sortOrder = sortOrder,
        limit = limit
    )

    fun countChannelsFiltered(
        profileId: Long,
        category: String,
        query: String,
        favoritesOnly: Boolean,
        hideAdult: Boolean
    ): Flow<Int> = channelDao.countChannelsFiltered(
        profileId = profileId,
        category = category,
        query = query,
        favoritesOnly = favoritesOnly,
        hideAdult = hideAdult
    )

    /**
     * Loads candidate channels (USA/Local/Sports-first) and window EPG programs in just 2 fast
     * single-pass SQLite queries (~100ms total even on 25,000+ channel playlists).
     */
    suspend fun loadSportsMatchingPoolFast(
        profileId: Long,
        pinnedChannelIds: List<Long>,
        hideAdult: Boolean,
        windowStartMs: Long,
        windowEndMs: Long
    ): Pair<List<ChannelEntity>, List<EpgProgramEntity>> = withContext(Dispatchers.IO) {
        val channelMap = LinkedHashMap<Long, ChannelEntity>(2048)

        // Always include user-pinned channels first
        for (pinId in pinnedChannelIds.distinct()) {
            channelDao.getChannelById(pinId)?.let { channelMap[it.id] = it }
        }

        // 1. Single-pass channel query (USA/Local/Sports ordered first)
        channelDao.getVisibleChannelsForSportsMatching(profileId, hideAdult, limit = 6000)
            .forEach { channelMap[it.id] = it }

        // 2. Single-pass indexed EPG window query
        val epgList = epgDao.getProgramsInWindowSnapshot(
            profileId = profileId,
            windowStartMs = windowStartMs,
            windowEndMs = windowEndMs,
            limit = 8000
        )

        channelMap.values.toList() to epgList
    }

    suspend fun searchChannels(profileId: Long, query: String, hideAdult: Boolean, limit: Int = 50): List<ChannelEntity> =
        withContext(Dispatchers.IO) {
            channelDao.searchChannelsSnapshot(profileId, query, hideAdult, limit)
        }

    suspend fun searchLiveChannelsWithEpg(
        profileId: Long,
        query: String,
        hideAdult: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 30
    ): List<com.peachystream.iptv.data.search.LiveChannelSearchHit> = withContext(Dispatchers.IO) {
        val directChannels = channelDao.searchChannelsSnapshot(profileId, query, hideAdult, limit)
        val matchingPrograms = epgDao.searchCurrentProgramsSnapshot(profileId, query, nowMs, limit = 50)

        val matchedTvgIds = matchingPrograms.map { it.channelTvgId }.filter { it.isNotBlank() }.distinct()
        val programMatchedChannels = if (matchedTvgIds.isNotEmpty()) {
            channelDao.getChannelsByTvgIdsSnapshot(profileId, matchedTvgIds, hideAdult, limit)
        } else {
            emptyList()
        }

        val allTvgIds = (directChannels + programMatchedChannels)
            .map { it.tvgId }
            .filter { it.isNotBlank() }
            .distinct()

        val programsByTvgId = linkedMapOf<String, EpgProgramEntity>()
        matchingPrograms.forEach { prog ->
            programsByTvgId.putIfAbsent(prog.channelTvgId, prog)
            programsByTvgId.putIfAbsent(prog.channelTvgId.lowercase(), prog)
        }
        if (allTvgIds.isNotEmpty()) {
            epgDao.getProgramsForTvgIds(profileId, allTvgIds, nowMs, nowMs).forEach { prog ->
                programsByTvgId.putIfAbsent(prog.channelTvgId, prog)
                programsByTvgId.putIfAbsent(prog.channelTvgId.lowercase(), prog)
            }
        }

        com.peachystream.iptv.data.search.UniversalSearchEngine.mergeLiveChannelHits(
            directChannels = directChannels,
            programMatchedChannels = programMatchedChannels,
            currentProgramsByTvgId = programsByTvgId,
            query = query,
            limit = limit
        )
    }

    suspend fun searchVod(
        profileId: Long,
        vodType: VodType,
        query: String,
        hideAdult: Boolean,
        limit: Int = 30
    ): List<VodItemEntity> = withContext(Dispatchers.IO) {
        vodDao.searchVodSnapshot(profileId, vodType.name, query, hideAdult, limit)
    }

    suspend fun getRelatedVodCandidates(
        profileId: Long,
        vodType: VodType,
        categoryName: String,
        excludeId: Long,
        hideAdult: Boolean,
        limit: Int = 240
    ): List<VodItemEntity> = withContext(Dispatchers.IO) {
        vodDao.getRelatedCandidates(profileId, vodType.name, categoryName, excludeId, hideAdult, limit)
    }

    suspend fun findVodByTitleFragment(
        profileId: Long,
        query: String,
        hideAdult: Boolean,
        limit: Int = 16
    ): List<VodItemEntity> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        vodDao.findVodByTitleFragment(profileId, clean, hideAdult, limit)
    }

    suspend fun searchVodByActorKeyword(
        profileId: Long,
        actorName: String,
        hideAdult: Boolean,
        limit: Int = 40
    ): List<VodItemEntity> = withContext(Dispatchers.IO) {
        val clean = actorName.trim()
        if (clean.length < 3) return@withContext emptyList()
        vodDao.searchVodByActorKeyword(profileId, clean, hideAdult, limit)
    }

    fun observeAllVodCategories(profileId: Long, vodType: VodType, hideAdult: Boolean): Flow<List<String>> =
        vodDao.observeAllCategories(profileId, vodType.name, hideAdult)

    fun observeVodCategories(profileId: Long, vodType: VodType, hideAdult: Boolean): Flow<List<String>> =
        vodDao.observeVisibleCategories(profileId, vodType.name, hideAdult)

    fun observeVodFiltered(
        profileId: Long,
        vodType: VodType,
        category: String,
        query: String,
        favoritesOnly: Boolean,
        hideAdult: Boolean,
        sortOrder: String = "NAME_ASC",
        limit: Int
    ): Flow<List<VodItemEntity>> = vodDao.observeVodFiltered(
        profileId = profileId,
        vodType = vodType.name,
        category = category,
        query = query,
        favoritesOnly = favoritesOnly,
        hideAdult = hideAdult,
        sortOrder = sortOrder,
        limit = limit
    )

    fun countVodFiltered(
        profileId: Long,
        vodType: VodType,
        category: String,
        query: String,
        favoritesOnly: Boolean,
        hideAdult: Boolean
    ): Flow<Int> = vodDao.countVodFiltered(
        profileId = profileId,
        vodType = vodType.name,
        category = category,
        query = query,
        favoritesOnly = favoritesOnly,
        hideAdult = hideAdult
    )

    fun observeRecentlyWatchedChannels(profileId: Long, hideAdult: Boolean, limit: Int = 10): Flow<List<ChannelEntity>> =
        channelDao.observeRecentlyWatchedChannels(profileId, hideAdult, limit)

    fun observeRecentlyWatched(profileId: Long, vodType: VodType, hideAdult: Boolean, limit: Int = 15): Flow<List<VodItemEntity>> =
        vodDao.observeRecentlyWatched(profileId, vodType.name, hideAdult, limit)

    fun observeRecentFavorites(profileId: Long, vodType: VodType, hideAdult: Boolean, limit: Int = 10): Flow<List<VodItemEntity>> =
        vodDao.observeRecentFavorites(profileId, vodType.name, hideAdult, limit)

    suspend fun findVodFormatVariants(
        profileId: Long,
        item: VodItemEntity,
        hideAdult: Boolean
    ): List<com.peachystream.iptv.data.vod.VodFormatVariant> = withContext(Dispatchers.IO) {
        val clean = com.peachystream.iptv.data.vod.VodTitleGrouper.cleanDisplayTitle(item.name)
        val tokens = clean.split(Regex("""[^A-Za-z0-9]+""")).filter { it.length >= 3 }
        val keyword = tokens.maxByOrNull { it.length } ?: clean.trim()
        if (keyword.isBlank()) {
            return@withContext listOf(com.peachystream.iptv.data.vod.VodTitleGrouper.extractFormatVariant(item))
        }
        val candidates = vodDao.findCandidateVariants(
            profileId = profileId,
            vodType = item.vodType,
            keyword = keyword,
            hideAdult = hideAdult
        )
        com.peachystream.iptv.data.vod.VodTitleGrouper.findVariantsFor(item, candidates)
    }

    fun observeEpgWindowCapped(
        profileId: Long,
        windowStartMs: Long,
        windowEndMs: Long
    ): Flow<List<EpgProgramEntity>> = epgDao.observeProgramsInWindowCapped(profileId, windowStartMs, windowEndMs)

    suspend fun getProgramsForTvgIds(
        profileId: Long,
        tvgIds: List<String>,
        windowStartMs: Long,
        windowEndMs: Long
    ): List<EpgProgramEntity> = withContext(Dispatchers.IO) {
        if (tvgIds.isEmpty()) return@withContext emptyList()
        val result = mutableListOf<EpgProgramEntity>()
        // Keep SQLite IN (...) clauses well under 999 bind params
        tvgIds.distinct().chunked(400).forEach { chunk ->
            result.addAll(epgDao.getProgramsForTvgIds(profileId, chunk, windowStartMs, windowEndMs))
        }
        result
    }

    suspend fun getChannelsForPlayer(
        profileId: Long,
        categoryName: String?,
        fallbackGroupTitle: String?,
        currentChannelId: Long = -1L,
        hideAdult: Boolean = false,
        sortOrder: String = "CHANNEL_NUMBER"
    ): Pair<String, List<ChannelEntity>> = withContext(Dispatchers.IO) {
        if (!categoryName.isNullOrBlank()) {
            val byCategory = channelDao.observeChannelsFiltered(
                profileId = profileId,
                category = categoryName,
                query = "",
                favoritesOnly = false,
                hideAdult = hideAdult,
                sortOrder = sortOrder,
                limit = 300
            ).first()
            if (byCategory.isNotEmpty() && (currentChannelId <= 0L || byCategory.any { it.id == currentChannelId })) {
                return@withContext categoryName to byCategory
            }
        }
        if (!fallbackGroupTitle.isNullOrBlank()) {
            val byGroup = channelDao.getChannelsForGroupSnapshot(profileId, fallbackGroupTitle, limit = 300)
            if (byGroup.isNotEmpty()) return@withContext fallbackGroupTitle to byGroup
        }
        "All" to channelDao.getChannelsPageSnapshot(profileId, limit = 300)
    }

    suspend fun getLastPlayedChannel(profileId: Long, excludeChannelId: Long): ChannelEntity? =
        withContext(Dispatchers.IO) {
            channelDao.getRecentlyWatchedSnapshot(profileId, limit = 10)
                .firstOrNull { it.id != excludeChannelId }
        }

    suspend fun getChannelNowNextSnapshot(
        profileId: Long,
        channels: List<ChannelEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): Map<Long, ChannelNowNext> = withContext(Dispatchers.IO) {
        if (channels.isEmpty()) return@withContext emptyMap()
        val tvgIds = channels.mapNotNull { it.tvgId.takeIf { id -> id.isNotBlank() } }.distinct()
        if (tvgIds.isEmpty()) return@withContext emptyMap()

        val progs = getProgramsForTvgIds(
            profileId = profileId,
            tvgIds = tvgIds,
            windowStartMs = nowMs - 3600_000L,
            windowEndMs = nowMs + 6L * 3600_000L
        )
        val byTvg = progs.groupBy { it.channelTvgId.lowercase() }
        buildMap(channels.size) {
            for (ch in channels) {
                val list = byTvg[ch.tvgId.lowercase()] ?: continue
                val current = list.firstOrNull { nowMs in it.startTimeMs..it.endTimeMs }
                val next = list.firstOrNull { it.startTimeMs > nowMs }
                if (current != null || next != null) {
                    put(ch.id, ChannelNowNext(current, next))
                }
            }
        }
    }

    suspend fun getChannelById(channelId: Long): ChannelEntity? =
        channelDao.getChannelById(channelId)

    suspend fun getVodById(vodId: Long): VodItemEntity? =
        vodDao.getVodById(vodId)

    suspend fun getEpisodeById(episodeId: Long): SeriesEpisodeEntity? =
        episodeDao.getEpisodeById(episodeId)

    suspend fun getActiveProfile(): PlaylistProfileEntity? =
        profileDao.getActiveProfile()

    suspend fun addM3uUrlProfile(
        name: String,
        m3uUrl: String,
        epgUrl: String?,
        avatarColorHex: String = "#FF8E6E",
        onProgress: (String) -> Unit = {},
        onInitialReady: (Long) -> Unit = {},
        onStageComplete: () -> Unit = {}
    ): Result<Long> = withContext(Dispatchers.IO) {
        val cleanUrl = m3uUrl.trim()
        val previousActiveId = profileDao.getActiveProfile()?.id
        var createdProfileId: Long? = null
        var enteredApp = false
        try {
            onProgress("Connecting to playlist URL...")
            val req = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "PeachyStream/1.0")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Playlist download failed: HTTP ${resp.code}")
                }
                val stream = resp.body?.byteStream()
                    ?: throw IllegalStateException("Empty M3U playlist response")

                val profileId = profileDao.insert(
                    PlaylistProfileEntity(
                        name = name.trim().ifBlank { "My M3U Playlist" },
                        sourceType = PlaylistSourceType.M3U_URL.name,
                        m3uUrl = cleanUrl,
                        epgUrl = epgUrl?.trim()?.takeIf { it.isNotBlank() },
                        avatarColorHex = avatarColorHex,
                        isActive = false
                    )
                )
                createdProfileId = profileId

                syncMutex.withLock {
                    streamInitialM3uIntoProfile(
                        profileId = profileId,
                        inputStream = stream,
                        initialEpgUrl = epgUrl?.trim()?.takeIf { it.isNotBlank() },
                        onProgress = onProgress,
                        onInitialReady = {
                            if (!enteredApp) {
                                enteredApp = true
                                profileDao.setActiveProfile(profileId)
                                onInitialReady(profileId)
                            }
                        }
                    )
                }
                onStageComplete()
                Result.success(profileId)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Throwable) {
            if (!enteredApp) {
                createdProfileId?.let { deleteProfileData(it) }
                if (previousActiveId != null) profileDao.setActiveProfile(previousActiveId)
                Result.failure(e)
            } else {
                // Already inside the app with initial channels loaded — preserve profile & partial data
                Result.success(createdProfileId!!)
            }
        }
    }

    suspend fun addLocalM3uProfile(
        name: String,
        rawM3uContent: String,
        epgUrl: String?,
        avatarColorHex: String = "#FFB088",
        onProgress: (String) -> Unit = {},
        onInitialReady: (Long) -> Unit = {},
        onStageComplete: () -> Unit = {}
    ): Result<Long> = withContext(Dispatchers.IO) {
        val previousActiveId = profileDao.getActiveProfile()?.id
        var createdProfileId: Long? = null
        var enteredApp = false
        try {
            val profileId = profileDao.insert(
                PlaylistProfileEntity(
                    name = name.trim().ifBlank { "Imported M3U" },
                    sourceType = PlaylistSourceType.M3U_LOCAL.name,
                    localM3uContent = rawM3uContent,
                    epgUrl = epgUrl?.trim()?.takeIf { it.isNotBlank() },
                    avatarColorHex = avatarColorHex,
                    isActive = false
                )
            )
            createdProfileId = profileId

            syncMutex.withLock {
                streamInitialM3uIntoProfile(
                    profileId = profileId,
                    inputStream = rawM3uContent.byteInputStream(Charsets.UTF_8),
                    initialEpgUrl = epgUrl?.trim()?.takeIf { it.isNotBlank() },
                    onProgress = onProgress,
                    onInitialReady = {
                        if (!enteredApp) {
                            enteredApp = true
                            profileDao.setActiveProfile(profileId)
                            onInitialReady(profileId)
                        }
                    }
                )
            }
            onStageComplete()
            Result.success(profileId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Throwable) {
            if (!enteredApp) {
                createdProfileId?.let { deleteProfileData(it) }
                if (previousActiveId != null) profileDao.setActiveProfile(previousActiveId)
                Result.failure(e)
            } else {
                Result.success(createdProfileId!!)
            }
        }
    }

    suspend fun addXtreamProfile(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        customEpgUrl: String?,
        avatarColorHex: String = "#FF6B5B",
        onProgress: (String) -> Unit = {},
        onInitialReady: (Long) -> Unit = {},
        onStageComplete: () -> Unit = {}
    ): Result<Long> = withContext(Dispatchers.IO) {
        val previousActiveId = profileDao.getActiveProfile()?.id
        var createdProfileId: Long? = null
        var enteredApp = false
        try {
            val cleanServer = xtreamApiClient.normalizeServerUrl(serverUrl)
            val cleanUser = username.trim()
            val cleanPass = password.trim()
            onProgress("Verifying Xtream credentials...")
            val authInfo = xtreamApiClient.authenticate(cleanServer, cleanUser, cleanPass)
            val resolvedEpg = customEpgUrl?.trim()?.takeIf { it.isNotBlank() }
                ?: xtreamApiClient.buildXmltvUrl(cleanServer, cleanUser, cleanPass)

            val profileId = profileDao.insert(
                PlaylistProfileEntity(
                    name = name.trim().ifBlank { authInfo.username },
                    sourceType = PlaylistSourceType.XTREAM.name,
                    xtreamServerUrl = cleanServer,
                    xtreamUsername = cleanUser,
                    xtreamPassword = cleanPass,
                    epgUrl = resolvedEpg,
                    avatarColorHex = avatarColorHex,
                    isActive = false,
                    expiryTimestamp = authInfo.expiryEpochSec?.times(1000L)
                )
            )
            createdProfileId = profileId

            val ctx = currentCoroutineContext()
            syncMutex.withLock {
                val stats = xtreamApiClient.syncLibraryProgressive(
                    profileId = profileId,
                    serverUrl = cleanServer,
                    username = cleanUser,
                    password = cleanPass,
                    preAuthenticatedAccount = authInfo,
                    firstBatchSize = XtreamApiClient.INITIAL_ENTRY_BATCH_SIZE,
                    onProgress = onProgress,
                    onInitialContentReady = {
                        ctx.ensureActive()
                        if (!enteredApp && profileDao.getById(profileId) != null) {
                            enteredApp = true
                            profileDao.setActiveProfile(profileId)
                            onInitialReady(profileId)
                        }
                    },
                    onLiveSyncFinished = { liveCount ->
                        profileDao.getById(profileId)?.let { cur ->
                            profileDao.update(cur.copy(channelCount = liveCount))
                        }
                        onStageComplete()
                    },
                    onMoviesSyncFinished = { movieCount ->
                        profileDao.getById(profileId)?.let { cur ->
                            profileDao.update(cur.copy(vodCount = movieCount))
                        }
                    },
                    onChannelBatch = { batch ->
                        ctx.ensureActive()
                        if (profileDao.getById(profileId) != null) {
                            channelDao.insertAll(batch)
                        }
                    },
                    onVodBatch = { batch ->
                        ctx.ensureActive()
                        if (profileDao.getById(profileId) != null) {
                            vodDao.insertAll(batch)
                        }
                    }
                )

                profileDao.getById(profileId)?.let { cur ->
                    profileDao.update(
                        cur.copy(
                            epgUrl = cur.epgUrl?.takeIf { it.isNotBlank() } ?: stats.xmltvUrl,
                            channelCount = stats.channelCount,
                            vodCount = stats.movieCount + stats.seriesCount,
                            expiryTimestamp = stats.accountInfo.expiryEpochSec?.times(1000L),
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
            onStageComplete()
            Result.success(profileId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Throwable) {
            if (!enteredApp) {
                createdProfileId?.let { deleteProfileData(it) }
                if (previousActiveId != null) profileDao.setActiveProfile(previousActiveId)
                Result.failure(e)
            } else {
                Result.success(createdProfileId!!)
            }
        }
    }

    private suspend fun streamInitialM3uIntoProfile(
        profileId: Long,
        inputStream: InputStream,
        initialEpgUrl: String?,
        onProgress: (String) -> Unit,
        onInitialReady: suspend () -> Unit
    ) {
        val ctx = currentCoroutineContext()
        val channelBatch = ArrayList<ChannelEntity>(500)
        val movieBatch = ArrayList<VodItemEntity>(500)
        val seriesByName = LinkedHashMap<String, MutableList<ParsedM3uSeriesEpisode>>()
        var detectedEpgUrl: String? = initialEpgUrl
        var channelCount = 0
        var movieCount = 0
        var entered = false
        var flushedFirstChannels = false
        var flushedFirstMovies = false

        suspend fun signalEnteredIfNeeded() {
            if (!entered) {
                entered = true
                onInitialReady()
            }
        }

        suspend fun flushChannels() {
            if (channelBatch.isEmpty()) return
            ctx.ensureActive()
            val toInsert = channelBatch.toList()
            channelBatch.clear()
            if (profileDao.getById(profileId) != null) {
                channelDao.insertAll(toInsert)
                signalEnteredIfNeeded()
            }
        }

        suspend fun flushMovies() {
            if (movieBatch.isEmpty()) return
            ctx.ensureActive()
            val toInsert = movieBatch.toList()
            movieBatch.clear()
            if (profileDao.getById(profileId) != null) {
                vodDao.insertAll(toInsert)
                signalEnteredIfNeeded()
            }
        }

        onProgress("Loading initial channels...")
        M3uParser.parseStreaming(
            inputStream = inputStream,
            onEpgUrl = { found ->
                if (detectedEpgUrl.isNullOrBlank()) detectedEpgUrl = found
            },
            onChannel = { ch ->
                channelCount++
                channelBatch.add(
                    ChannelEntity(
                        profileId = profileId,
                        name = ch.name,
                        normalizedName = ch.normalizedName,
                        streamUrl = ch.streamUrl,
                        logoUrl = ch.logoUrl,
                        groupTitle = ch.groupTitle,
                        tvgId = ch.tvgId,
                        tvgName = ch.tvgName,
                        channelNumber = ch.channelNumber,
                        userAgent = ch.userAgent,
                        referrer = ch.referrer,
                        isFavorite = false,
                        isAdult = ch.isAdult,
                        catchupDays = ch.catchupDays,
                        catchupType = ch.catchupType,
                        catchupSource = ch.catchupSource
                    )
                )
                val threshold = if (!flushedFirstChannels) XtreamApiClient.INITIAL_ENTRY_BATCH_SIZE else 500
                if (channelBatch.size >= threshold) {
                    flushedFirstChannels = true
                    runBlocking { flushChannels() }
                    if (channelCount % 1500 == 0 || channelCount == XtreamApiClient.INITIAL_ENTRY_BATCH_SIZE) {
                        onProgress("Syncing Live TV ($channelCount channels)...")
                    }
                }
            },
            onMovie = { m ->
                movieCount++
                movieBatch.add(
                    VodItemEntity(
                        profileId = profileId,
                        vodType = VodType.MOVIE.name,
                        name = m.name,
                        categoryName = m.categoryName,
                        posterUrl = m.posterUrl,
                        releaseYear = m.releaseYear,
                        streamUrl = m.streamUrl,
                        containerExtension = m.containerExtension,
                        isFavorite = false,
                        isAdult = m.isAdult
                    )
                )
                val threshold = if (!flushedFirstMovies && !entered) XtreamApiClient.INITIAL_ENTRY_BATCH_SIZE else 500
                if (movieBatch.size >= threshold) {
                    flushedFirstMovies = true
                    runBlocking { flushMovies() }
                    if (movieCount % 1500 == 0 || movieCount == XtreamApiClient.INITIAL_ENTRY_BATCH_SIZE) {
                        onProgress("Syncing Movies ($movieCount)...")
                    }
                }
            },
            onSeriesEpisode = { ep ->
                seriesByName.getOrPut(ep.seriesName) { mutableListOf() }.add(ep)
            }
        )

        flushChannels()
        flushMovies()

        var seriesCount = 0
        if (seriesByName.isNotEmpty() && profileDao.getById(profileId) != null) {
            onProgress("Syncing Shows (${seriesByName.size})...")
            for ((seriesName, episodes) in seriesByName) {
                ctx.ensureActive()
                val first = episodes.first()
                val syntheticUrl = "m3u://series/${seriesName.lowercase()}"
                val seriesIds = vodDao.insertAll(
                    listOf(
                        VodItemEntity(
                            profileId = profileId,
                            vodType = VodType.SERIES.name,
                            name = seriesName,
                            categoryName = first.categoryName,
                            posterUrl = first.posterUrl,
                            streamUrl = syntheticUrl,
                            isFavorite = false,
                            isAdult = first.isAdult
                        )
                    )
                )
                val seriesRowId = seriesIds.firstOrNull() ?: continue
                episodes.chunked(500).forEach { chunk ->
                    episodeDao.insertAll(
                        chunk.map { ep ->
                            SeriesEpisodeEntity(
                                profileId = profileId,
                                seriesId = seriesRowId,
                                seasonNumber = ep.seasonNumber,
                                episodeNumber = ep.episodeNumber,
                                title = ep.episodeTitle,
                                thumbnailUrl = ep.posterUrl,
                                streamUrl = ep.streamUrl
                            )
                        }
                    )
                }
                seriesCount++
                if (!entered && seriesCount >= 25) {
                    signalEnteredIfNeeded()
                }
            }
        }

        signalEnteredIfNeeded()

        profileDao.getById(profileId)?.let { cur ->
            profileDao.update(
                cur.copy(
                    epgUrl = detectedEpgUrl ?: cur.epgUrl,
                    channelCount = channelCount,
                    vodCount = movieCount + seriesCount,
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun switchProfile(profileId: Long) = withContext(Dispatchers.IO) {
        profileDao.setActiveProfile(profileId)
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        profileDao.clearActiveProfile()
    }

    suspend fun deleteProfile(profileId: Long) = withContext(Dispatchers.IO) {
        deleteProfileData(profileId)
        val remainingActive = profileDao.getActiveProfile()
        if (remainingActive == null) {
            profileDao.getFirstProfile()?.let { next ->
                profileDao.setActiveProfile(next.id)
            }
        }
    }

    private suspend fun deleteProfileData(profileId: Long) {
        val stagingId = -profileId
        channelDao.deleteForProfile(profileId)
        channelDao.deleteForProfile(stagingId)
        epgDao.deleteForProfile(profileId)
        vodDao.deleteForProfile(profileId)
        vodDao.deleteForProfile(stagingId)
        vodUserStateDao.deleteForProfile(profileId)
        episodeDao.deleteForProfile(profileId)
        sportsPinDao.deleteForProfile(profileId)
        hiddenCategoryDao.deleteForProfile(profileId)
        profileDao.deleteById(profileId)
    }

    suspend fun countVodByType(profileId: Long, vodType: VodType): Int = withContext(Dispatchers.IO) {
        vodDao.countByType(profileId, vodType.name)
    }

    /**
     * Copies any legacy/current favorites or watch history from `vod_items` into the persistent
     * `vod_user_state` table so they survive even if a sync fails or returns partial data.
     */
    private suspend fun snapshotVodUserState(profileId: Long) {
        val activeItems = vodDao.getUserActivitySnapshot(profileId)
        if (activeItems.isEmpty()) return
        val existingMap = vodUserStateDao.getAllForProfile(profileId)
            .associateBy { "${it.vodType}|${it.streamUrl}" }
        val toSave = ArrayList<VodUserStateEntity>(activeItems.size)
        for (item in activeItems) {
            if (item.streamUrl.isBlank()) continue
            val key = "${item.vodType}|${item.streamUrl}"
            val prev = existingMap[key]
            toSave.add(
                VodUserStateEntity(
                    profileId = profileId,
                    vodType = item.vodType,
                    streamUrl = item.streamUrl,
                    isFavorite = item.isFavorite || (prev?.isFavorite == true),
                    favoritedAt = maxOf(item.favoritedAt, prev?.favoritedAt ?: 0L),
                    lastWatchedAt = maxOf(item.lastWatchedAt, prev?.lastWatchedAt ?: 0L),
                    resumePositionMs = if (item.lastWatchedAt >= (prev?.lastWatchedAt ?: 0L)) {
                        item.resumePositionMs
                    } else {
                        prev?.resumePositionMs ?: item.resumePositionMs
                    },
                    durationMs = maxOf(item.durationMs, prev?.durationMs ?: 0L)
                )
            )
        }
        toSave.chunked(500).forEach { vodUserStateDao.upsertAll(it) }
    }

    private suspend fun restoreVodUserStateToItems(profileId: Long, vodTypeFilter: VodType? = null) {
        val states = if (vodTypeFilter == null) {
            vodUserStateDao.getAllForProfile(profileId)
        } else {
            vodUserStateDao.getAllForProfileByType(profileId, vodTypeFilter.name)
        }
        for (st in states) {
            if (st.streamUrl.isBlank()) continue
            if (!st.isFavorite && st.lastWatchedAt == 0L && st.resumePositionMs == 0L) continue
            vodDao.restoreUserActivityByStreamUrl(
                profileId = profileId,
                streamUrl = st.streamUrl,
                isFavorite = st.isFavorite,
                lastWatchedAt = st.lastWatchedAt,
                resumePositionMs = st.resumePositionMs,
                durationMs = st.durationMs,
                favoritedAt = st.favoritedAt
            )
        }
    }

    suspend fun setCategoryHidden(
        profileId: Long,
        scope: CategoryScope,
        categoryName: String,
        hidden: Boolean
    ) = withContext(Dispatchers.IO) {
        if (hidden) {
            hiddenCategoryDao.insert(
                HiddenCategoryEntity(
                    profileId = profileId,
                    scope = scope.name,
                    categoryName = categoryName
                )
            )
        } else {
            hiddenCategoryDao.delete(profileId, scope.name, categoryName)
        }
    }

    suspend fun hideCategories(
        profileId: Long,
        scope: CategoryScope,
        categories: List<String>
    ) = withContext(Dispatchers.IO) {
        val entities = categories.map { name ->
            HiddenCategoryEntity(
                profileId = profileId,
                scope = scope.name,
                categoryName = name
            )
        }
        // Single transaction => Room invalidates dependent queries exactly once.
        db.withTransaction {
            entities.chunked(500).forEach { hiddenCategoryDao.insertAll(it) }
        }
    }

    suspend fun unhideCategories(
        profileId: Long,
        scope: CategoryScope,
        categories: List<String>
    ) = withContext(Dispatchers.IO) {
        // Single transaction => one invalidation instead of one per deleted row.
        db.withTransaction {
            for (name in categories) {
                hiddenCategoryDao.delete(profileId, scope.name, name)
            }
        }
    }

    /**
     * Applies a batch of hide/show changes (e.g. from the Manage Categories dialog) in ONE
     * transaction so every channel/VOD/category query that joins `hidden_categories` is
     * invalidated and re-run only once, instead of once per toggle.
     */
    suspend fun applyHiddenCategoryChanges(
        profileId: Long,
        scope: CategoryScope,
        toHide: Collection<String>,
        toShow: Collection<String>
    ) = withContext(Dispatchers.IO) {
        if (toHide.isEmpty() && toShow.isEmpty()) return@withContext
        db.withTransaction {
            for (name in toShow) {
                hiddenCategoryDao.delete(profileId, scope.name, name)
            }
            if (toHide.isNotEmpty()) {
                toHide.map { name ->
                    HiddenCategoryEntity(profileId = profileId, scope = scope.name, categoryName = name)
                }.chunked(500).forEach { hiddenCategoryDao.insertAll(it) }
            }
        }
    }

    suspend fun unhideAllCategories(
        profileId: Long,
        scope: CategoryScope
    ) = withContext(Dispatchers.IO) {
        hiddenCategoryDao.deleteAllForScope(profileId, scope.name)
    }

    suspend fun syncProfile(
        profileId: Long,
        includeEpg: Boolean = true,
        onProgress: (String) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                val profile = profileDao.getById(profileId)
                    ?: throw IllegalStateException("Profile not found")

                // Persist any current VOD favorites/history into vod_user_state before touching vod_items
                snapshotVodUserState(profileId)
                val persistentVodStates = vodUserStateDao.getAllForProfile(profileId)
                val favVods = persistentVodStates
                    .filter { it.isFavorite && it.streamUrl.isNotBlank() }
                    .map { it.streamUrl }
                    .toSet()

                val favChannelEntities = channelDao.getFavoriteChannelsOrdered(profileId, hideAdult = false)
                val favChannels = favChannelEntities.map { it.streamUrl }.toSet()
                val favOrderByUrl = favChannelEntities
                    .filter { it.favoriteOrder > 0 && it.streamUrl.isNotBlank() }
                    .associate { it.streamUrl to it.favoriteOrder }
                val recentlyWatched = channelDao.getRecentlyWatchedSnapshot(profileId, limit = 100)
                    .associate { it.streamUrl to it.lastWatchedAt }

                var epgToFetch = profile.epgUrl
                var channelCount = 0
                var movieCount = 0
                var seriesCount = 0
                var expiryMs = profile.expiryTimestamp
                val stagingId = -profileId

                when (PlaylistSourceType.valueOf(profile.sourceType)) {
                    PlaylistSourceType.M3U_URL -> {
                        val url = profile.m3uUrl ?: throw IllegalStateException("Missing M3U URL")
                        onProgress("Downloading M3U playlist...")
                        val parsed = fetchAndParseM3u(url)
                        if (epgToFetch.isNullOrBlank() && !parsed.detectedEpgUrl.isNullOrBlank()) {
                            epgToFetch = parsed.detectedEpgUrl
                        }
                        onProgress("Saving ${parsed.liveChannels.size} channels...")
                        val counts = persistParsedM3u(profileId, parsed, favChannels, favVods)
                        channelCount = counts.first
                        movieCount = counts.second
                        seriesCount = counts.third
                        for ((chUrl, ts) in recentlyWatched) {
                            channelDao.updateLastWatchedByStreamUrl(profileId, chUrl, ts)
                        }
                        for ((chUrl, order) in favOrderByUrl) {
                            channelDao.updateFavoriteOrderByStreamUrl(profileId, chUrl, order)
                        }
                        restoreVodUserStateToItems(profileId)
                    }

                    PlaylistSourceType.M3U_LOCAL -> {
                        val content = profile.localM3uContent
                            ?: throw IllegalStateException("Missing local M3U content")
                        onProgress("Parsing local M3U...")
                        val parsed = M3uParser.parse(content)
                        if (epgToFetch.isNullOrBlank() && !parsed.detectedEpgUrl.isNullOrBlank()) {
                            epgToFetch = parsed.detectedEpgUrl
                        }
                        val counts = persistParsedM3u(profileId, parsed, favChannels, favVods)
                        channelCount = counts.first
                        movieCount = counts.second
                        seriesCount = counts.third
                        for ((chUrl, ts) in recentlyWatched) {
                            channelDao.updateLastWatchedByStreamUrl(profileId, chUrl, ts)
                        }
                        for ((chUrl, order) in favOrderByUrl) {
                            channelDao.updateFavoriteOrderByStreamUrl(profileId, chUrl, order)
                        }
                        restoreVodUserStateToItems(profileId)
                    }

                    PlaylistSourceType.XTREAM -> {
                        val server = profile.xtreamServerUrl ?: throw IllegalStateException("Missing server URL")
                        val user = profile.xtreamUsername ?: throw IllegalStateException("Missing username")
                        val pass = profile.xtreamPassword ?: throw IllegalStateException("Missing password")

                        // Stage into negative profileId so existing Live TV, Movies, Shows & Favorites
                        // remain 100% visible while downloading, then swap atomically inside a transaction.
                        channelDao.deleteForProfile(stagingId)
                        vodDao.deleteForProfile(stagingId)
                        try {
                            val stats = xtreamApiClient.syncLibraryStreaming(
                                profileId = stagingId,
                                serverUrl = server,
                                username = user,
                                password = pass,
                                favoriteChannelUrls = favChannels,
                                favoriteVodUrls = favVods,
                                onProgress = onProgress,
                                onChannelBatch = { batch -> channelDao.insertAll(batch) },
                                onVodBatch = { batch -> vodDao.insertAll(batch) }
                            )

                            val existingMovies = vodDao.countByType(profileId, VodType.MOVIE.name)
                            val existingSeries = vodDao.countByType(profileId, VodType.SERIES.name)

                            db.withTransaction {
                                if (stats.channelCount > 0) {
                                    channelDao.deleteForProfile(profileId)
                                    channelDao.promoteStagedForProfile(stagingId, profileId)
                                    for ((chUrl, ts) in recentlyWatched) {
                                        channelDao.updateLastWatchedByStreamUrl(profileId, chUrl, ts)
                                    }
                                    for ((chUrl, order) in favOrderByUrl) {
                                        channelDao.updateFavoriteOrderByStreamUrl(profileId, chUrl, order)
                                    }
                                } else {
                                    channelDao.deleteForProfile(stagingId)
                                }

                                if (stats.movieCount > 0 || existingMovies == 0) {
                                    vodDao.deleteForProfileByType(profileId, VodType.MOVIE.name)
                                    vodDao.promoteStagedForProfileByType(stagingId, profileId, VodType.MOVIE.name)
                                } else {
                                    vodDao.deleteForProfileByType(stagingId, VodType.MOVIE.name)
                                }

                                // Only replace Shows when the provider actually returned Shows (prevents
                                // transient rate-limits from wiping existing Shows and favorites)
                                if (stats.seriesCount > 0 || existingSeries == 0) {
                                    vodDao.deleteForProfileByType(profileId, VodType.SERIES.name)
                                    episodeDao.deleteForProfile(profileId)
                                    vodDao.promoteStagedForProfileByType(stagingId, profileId, VodType.SERIES.name)
                                } else {
                                    vodDao.deleteForProfileByType(stagingId, VodType.SERIES.name)
                                }

                                restoreVodUserStateToItems(profileId)
                            }

                            channelCount = if (stats.channelCount > 0) stats.channelCount else profile.channelCount
                            movieCount = if (stats.movieCount > 0) stats.movieCount else existingMovies
                            seriesCount = if (stats.seriesCount > 0) stats.seriesCount else existingSeries
                            expiryMs = stats.accountInfo.expiryEpochSec?.times(1000L)
                            if (epgToFetch.isNullOrBlank()) {
                                epgToFetch = stats.xmltvUrl
                            }
                        } finally {
                            channelDao.deleteForProfile(stagingId)
                            vodDao.deleteForProfile(stagingId)
                        }
                    }
                }

                val vodCount = movieCount + seriesCount
                profileDao.update(
                    profile.copy(
                        epgUrl = epgToFetch,
                        channelCount = channelCount,
                        vodCount = vodCount,
                        expiryTimestamp = expiryMs,
                        lastSyncedAt = System.currentTimeMillis()
                    )
                )

                var epgStatus = ""
                if (includeEpg && !epgToFetch.isNullOrBlank()) {
                    onProgress("Syncing TV guide EPG...")
                    val epgCount = syncXmltv(profileId, epgToFetch).getOrDefault(0)
                    epgStatus = if (epgCount > 0) " • $epgCount EPG programs" else ""
                }

                "Synced $channelCount channels, $movieCount movies & $seriesCount shows$epgStatus"
            }
        }
    }

    /**
     * Fast targeted sync of Shows/Series only (for Xtream profiles) or re-sync for M3U profiles,
     * staging into a separate ID so existing Shows & Favorites stay visible while syncing and
     * never disappear if the network fails.
     */
    suspend fun syncSeriesOnly(
        profileId: Long,
        onlyIfEmpty: Boolean = false,
        onProgress: (String) -> Unit = {}
    ): Result<Int> = withContext(Dispatchers.IO) {
        val preExisting = vodDao.countByType(profileId, VodType.SERIES.name)
        if (onlyIfEmpty && preExisting > 0) {
            return@withContext Result.success(preExisting)
        }
        val profile = profileDao.getById(profileId)
            ?: return@withContext Result.failure(IllegalStateException("Profile not found"))

        if (PlaylistSourceType.valueOf(profile.sourceType) != PlaylistSourceType.XTREAM) {
            return@withContext runCatching {
                syncProfile(profileId, includeEpg = false, onProgress = onProgress).getOrThrow()
                vodDao.countByType(profileId, VodType.SERIES.name)
            }
        }

        syncMutex.withLock {
            runCatching {
                val existingSeries = vodDao.countByType(profileId, VodType.SERIES.name)
                if (onlyIfEmpty && existingSeries > 0) {
                    return@runCatching existingSeries
                }

                val server = profile.xtreamServerUrl ?: throw IllegalStateException("Missing server URL")
                val user = profile.xtreamUsername ?: throw IllegalStateException("Missing username")
                val pass = profile.xtreamPassword ?: throw IllegalStateException("Missing password")

                snapshotVodUserState(profileId)
                val favSeries = vodUserStateDao.getAllForProfileByType(profileId, VodType.SERIES.name)
                    .filter { it.isFavorite && it.streamUrl.isNotBlank() }
                    .map { it.streamUrl }
                    .toSet()

                val stagingId = -profileId
                vodDao.deleteForProfileByType(stagingId, VodType.SERIES.name)
                try {
                    val seriesCount = xtreamApiClient.syncSeriesOnlyStreaming(
                        profileId = stagingId,
                        serverUrl = server,
                        username = user,
                        password = pass,
                        favoriteVodUrls = favSeries,
                        onProgress = onProgress,
                        onVodBatch = { batch -> vodDao.insertAll(batch) }
                    )

                    if (seriesCount > 0) {
                        db.withTransaction {
                            vodDao.deleteForProfileByType(profileId, VodType.SERIES.name)
                            episodeDao.deleteForProfile(profileId)
                            vodDao.promoteStagedForProfileByType(stagingId, profileId, VodType.SERIES.name)
                            restoreVodUserStateToItems(profileId, VodType.SERIES)
                        }
                        val movieCount = vodDao.countByType(profileId, VodType.MOVIE.name)
                        profileDao.update(
                            profile.copy(
                                vodCount = movieCount + seriesCount,
                                lastSyncedAt = System.currentTimeMillis()
                            )
                        )
                        seriesCount
                    } else {
                        existingSeries
                    }
                } finally {
                    vodDao.deleteForProfileByType(stagingId, VodType.SERIES.name)
                }
            }
        }
    }

    suspend fun syncXmltvForActiveProfile(profileId: Long): Result<Int> = withContext(Dispatchers.IO) {
        val profile = profileDao.getById(profileId)
            ?: return@withContext Result.failure(IllegalStateException("Profile not found"))
        val epgUrl = profile.epgUrl?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.success(0)
        syncXmltv(profileId, epgUrl)
    }

    suspend fun syncXmltv(profileId: Long, xmltvUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val allowedTvgIds = channelDao.getDistinctTvgIds(profileId).toHashSet()
            val maxCatchupDays = channelDao.getMaxCatchupDays(profileId).coerceIn(0, 7)
            val nowMs = System.currentTimeMillis()
            val keepFromMs = if (maxCatchupDays > 0) {
                nowMs - maxCatchupDays * 24L * 3600_000L
            } else {
                nowMs - 2L * 3600_000L
            }
            val maxPrograms = if (maxCatchupDays > 0) 120_000 else 60_000

            val req = Request.Builder()
                .url(xmltvUrl.trim())
                .header("User-Agent", "PeachyStream/1.0")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("EPG download failed: HTTP ${resp.code}")
                }
                val stream = resp.body?.byteStream()
                    ?: throw IllegalStateException("Empty EPG response")
                epgDao.deleteForProfile(profileId)
                XmltvParser.parseStreaming(
                    inputStream = stream,
                    profileId = profileId,
                    keepFromMs = keepFromMs,
                    keepUntilMs = nowMs + 24L * 3600_000L,
                    allowedChannelIds = allowedTvgIds.takeIf { it.isNotEmpty() },
                    batchSize = 500,
                    maxTotalPrograms = maxPrograms
                ) { batch ->
                    runBlocking { epgDao.insertAll(batch) }
                }
            }
        }
    }

    /**
     * Loads archived / catch-up programs for a channel that supports catch-up:
     * 1. Xtream Codes `get_simple_data_table` (exact server archive listings & timestamps).
     * 2. Local Room XMLTV `epg_programs` across the channel's catch-up window.
     * 3. Hourly fallback slots when the provider supports catch-up but provides no past EPG.
     */
    suspend fun loadCatchupPrograms(channel: ChannelEntity): List<CatchupProgram> = withContext(Dispatchers.IO) {
        if (channel.catchupDays <= 0) return@withContext emptyList()
        val nowMs = System.currentTimeMillis()
        val profile = profileDao.getById(channel.profileId)

        // 1. Primary for Xtream: provider's live archive table
        if (profile != null &&
            profile.sourceType == PlaylistSourceType.XTREAM.name &&
            !profile.xtreamServerUrl.isNullOrBlank() &&
            !profile.xtreamUsername.isNullOrBlank() &&
            !profile.xtreamPassword.isNullOrBlank() &&
            channel.streamId.isNotBlank()
        ) {
            val xtreamArchive = runCatching {
                xtreamApiClient.fetchChannelCatchupEpg(
                    serverUrl = profile.xtreamServerUrl,
                    username = profile.xtreamUsername,
                    password = profile.xtreamPassword,
                    streamId = channel.streamId,
                    catchupDays = channel.catchupDays,
                    nowMs = nowMs
                )
            }.getOrDefault(emptyList())
            if (xtreamArchive.isNotEmpty()) {
                return@withContext xtreamArchive
            }
        }

        // 2. Fallback: local synced XMLTV EPG programs in the catch-up window
        val lookupTvgId = channel.tvgId.takeIf { it.isNotBlank() } ?: channel.tvgName
        if (lookupTvgId.isNotBlank()) {
            val windowStartMs = nowMs - channel.catchupDays.coerceIn(1, 14) * 24L * 3600_000L
            val localProgs = epgDao.getCatchupProgramsForTvgId(
                profileId = channel.profileId,
                tvgId = lookupTvgId,
                windowStartMs = windowStartMs,
                windowEndMs = nowMs,
                limit = 500
            )
            if (localProgs.isNotEmpty()) {
                return@withContext localProgs.map { p ->
                    CatchupProgram(
                        id = "epg_${p.id}",
                        title = p.title,
                        description = p.description,
                        startTimeMs = p.startTimeMs,
                        endTimeMs = p.endTimeMs,
                        hasArchive = true,
                        isNowPlaying = nowMs in p.startTimeMs..p.endTimeMs
                    )
                }
            }
        }

        // 3. Final fallback: hourly catch-up slots so user can still timeshift even without EPG
        CatchupUrlBuilder.buildHourlyFallbackSlots(
            catchupDays = channel.catchupDays,
            nowMs = nowMs
        )
    }

    suspend fun loadSeriesEpisodesIfNeeded(series: VodItemEntity): List<SeriesEpisodeEntity> =
        withContext(Dispatchers.IO) {
            val cached = episodeDao.getEpisodesSnapshot(series.id)
            if (cached.isNotEmpty()) return@withContext cached

            val profile = profileDao.getById(series.profileId) ?: return@withContext emptyList()
            if (profile.sourceType == PlaylistSourceType.XTREAM.name &&
                !profile.xtreamServerUrl.isNullOrBlank() &&
                !profile.xtreamUsername.isNullOrBlank() &&
                !profile.xtreamPassword.isNullOrBlank() &&
                series.streamId.isNotBlank()
            ) {
                val fetched = runCatching {
                    xtreamApiClient.fetchSeriesEpisodes(
                        profileId = series.profileId,
                        seriesRowId = series.id,
                        seriesStreamId = series.streamId,
                        serverUrl = profile.xtreamServerUrl,
                        username = profile.xtreamUsername,
                        password = profile.xtreamPassword
                    )
                }.getOrDefault(emptyList())
                if (fetched.isNotEmpty()) {
                    episodeDao.deleteForSeries(series.id)
                    fetched.chunked(500).forEach { episodeDao.insertAll(it) }
                }
                return@withContext episodeDao.getEpisodesSnapshot(series.id)
            }
            emptyList()
        }

    suspend fun fetchXtreamVodMetadata(item: VodItemEntity): com.peachystream.iptv.data.remote.VodRichMetadata? =
        withContext(Dispatchers.IO) {
            val profile = profileDao.getById(item.profileId) ?: return@withContext null
            if (profile.sourceType != PlaylistSourceType.XTREAM.name ||
                profile.xtreamServerUrl.isNullOrBlank() ||
                profile.xtreamUsername.isNullOrBlank() ||
                profile.xtreamPassword.isNullOrBlank() ||
                item.streamId.isBlank()
            ) {
                return@withContext null
            }
            val vodType = runCatching { VodType.valueOf(item.vodType) }.getOrDefault(VodType.MOVIE)
            runCatching {
                xtreamApiClient.fetchVodInfoMetadata(
                    streamId = item.streamId,
                    vodType = vodType,
                    fallbackTitle = item.name,
                    serverUrl = profile.xtreamServerUrl,
                    username = profile.xtreamUsername,
                    password = profile.xtreamPassword
                )
            }.getOrNull()
        }

    suspend fun toggleChannelFavorite(channelId: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        val ch = channelDao.getChannelById(channelId)
        if (isFavorite && ch != null) {
            val nextOrder = if (ch.favoriteOrder > 0) ch.favoriteOrder else (channelDao.getMaxFavoriteOrder(ch.profileId) + 1)
            channelDao.setFavoriteWithOrder(channelId, true, nextOrder)
        } else {
            channelDao.setFavoriteWithOrder(channelId, false, 0)
        }
    }

    suspend fun getFavoriteChannelsOrdered(profileId: Long, hideAdult: Boolean): List<ChannelEntity> =
        withContext(Dispatchers.IO) {
            channelDao.getFavoriteChannelsOrdered(profileId, hideAdult)
        }

    suspend fun saveFavoriteChannelOrder(orderedChannelIds: List<Long>) = withContext(Dispatchers.IO) {
        db.withTransaction {
            orderedChannelIds.forEachIndexed { idx, channelId ->
                channelDao.updateFavoriteOrder(channelId, idx + 1)
            }
        }
    }

    suspend fun moveFavoriteChannel(
        profileId: Long,
        channelId: Long,
        delta: Int,
        hideAdult: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val ordered = channelDao.getFavoriteChannelsOrdered(profileId, hideAdult).toMutableList()
        val currentIdx = ordered.indexOfFirst { it.id == channelId }
        if (currentIdx < 0) return@withContext false
        val targetIdx = (currentIdx + delta).coerceIn(0, ordered.lastIndex)
        if (targetIdx == currentIdx) return@withContext false
        val moved = ordered.removeAt(currentIdx)
        ordered.add(targetIdx, moved)
        db.withTransaction {
            ordered.forEachIndexed { idx, ch ->
                channelDao.updateFavoriteOrder(ch.id, idx + 1)
            }
        }
        true
    }

    suspend fun markChannelWatched(channelId: Long) = withContext(Dispatchers.IO) {
        channelDao.markWatched(channelId, System.currentTimeMillis())
    }

    suspend fun toggleVodFavorite(vodId: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        val ts = if (isFavorite) System.currentTimeMillis() else 0L
        vodDao.setFavorite(vodId, isFavorite, ts)
        val item = vodDao.getVodById(vodId) ?: return@withContext
        if (item.profileId > 0L && item.streamUrl.isNotBlank()) {
            val prev = vodUserStateDao.getByKey(item.profileId, item.vodType, item.streamUrl)
            vodUserStateDao.upsert(
                VodUserStateEntity(
                    profileId = item.profileId,
                    vodType = item.vodType,
                    streamUrl = item.streamUrl,
                    isFavorite = isFavorite,
                    favoritedAt = ts,
                    lastWatchedAt = maxOf(item.lastWatchedAt, prev?.lastWatchedAt ?: 0L),
                    resumePositionMs = maxOf(item.resumePositionMs, prev?.resumePositionMs ?: 0L),
                    durationMs = maxOf(item.durationMs, prev?.durationMs ?: 0L)
                )
            )
        }
    }

    suspend fun markVodWatched(vodId: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        vodDao.markWatched(vodId, now)
        val item = vodDao.getVodById(vodId) ?: return@withContext
        if (item.profileId > 0L && item.streamUrl.isNotBlank()) {
            val prev = vodUserStateDao.getByKey(item.profileId, item.vodType, item.streamUrl)
            vodUserStateDao.upsert(
                VodUserStateEntity(
                    profileId = item.profileId,
                    vodType = item.vodType,
                    streamUrl = item.streamUrl,
                    isFavorite = item.isFavorite || (prev?.isFavorite == true),
                    favoritedAt = maxOf(item.favoritedAt, prev?.favoritedAt ?: 0L),
                    lastWatchedAt = now,
                    resumePositionMs = prev?.resumePositionMs ?: item.resumePositionMs,
                    durationMs = maxOf(item.durationMs, prev?.durationMs ?: 0L)
                )
            )
        }
    }

    suspend fun saveVodProgress(vodId: Long, positionMs: Long, durationMs: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        vodDao.updatePlaybackProgress(vodId, positionMs, durationMs, now)
        val item = vodDao.getVodById(vodId) ?: return@withContext
        if (item.profileId > 0L && item.streamUrl.isNotBlank()) {
            val prev = vodUserStateDao.getByKey(item.profileId, item.vodType, item.streamUrl)
            vodUserStateDao.upsert(
                VodUserStateEntity(
                    profileId = item.profileId,
                    vodType = item.vodType,
                    streamUrl = item.streamUrl,
                    isFavorite = item.isFavorite || (prev?.isFavorite == true),
                    favoritedAt = maxOf(item.favoritedAt, prev?.favoritedAt ?: 0L),
                    lastWatchedAt = now,
                    resumePositionMs = positionMs,
                    durationMs = if (durationMs > 0L) durationMs else maxOf(item.durationMs, prev?.durationMs ?: 0L)
                )
            )
        }
    }

    suspend fun saveEpisodeProgress(episodeId: Long, seriesId: Long, positionMs: Long, durationMs: Long) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            episodeDao.updateEpisodeProgress(episodeId, positionMs, durationMs, now)
            vodDao.updatePlaybackProgress(seriesId, positionMs, durationMs, now)
            val series = vodDao.getVodById(seriesId) ?: return@withContext
            if (series.profileId > 0L && series.streamUrl.isNotBlank()) {
                val prev = vodUserStateDao.getByKey(series.profileId, series.vodType, series.streamUrl)
                vodUserStateDao.upsert(
                    VodUserStateEntity(
                        profileId = series.profileId,
                        vodType = series.vodType,
                        streamUrl = series.streamUrl,
                        isFavorite = series.isFavorite || (prev?.isFavorite == true),
                        favoritedAt = maxOf(series.favoritedAt, prev?.favoritedAt ?: 0L),
                        lastWatchedAt = now,
                        resumePositionMs = positionMs,
                        durationMs = if (durationMs > 0L) durationMs else maxOf(series.durationMs, prev?.durationMs ?: 0L)
                    )
                )
            }
        }

    suspend fun updateParentalControls(
        profileId: Long,
        enabled: Boolean,
        newPin: String? = null,
        blockedCategories: Set<String>? = null
    ) = withContext(Dispatchers.IO) {
        val profile = profileDao.getById(profileId) ?: return@withContext
        val updated = profile.copy(
            parentalLockEnabled = enabled,
            parentalPinHash = if (!newPin.isNullOrBlank()) ParentalPinHelper.hashPin(newPin) else profile.parentalPinHash,
            blockedCategoriesCsv = blockedCategories?.joinToString(",") ?: profile.blockedCategoriesCsv
        )
        profileDao.update(updated)
    }

    suspend fun updateEpgUrlAndSync(profileId: Long, epgUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        val profile = profileDao.getById(profileId) ?: return@withContext Result.failure(IllegalStateException("No profile"))
        profileDao.update(profile.copy(epgUrl = epgUrl.trim()))
        syncXmltv(profileId, epgUrl.trim())
    }

    suspend fun pinSportsChannel(profileId: Long, matchKey: String, channelId: Long) = withContext(Dispatchers.IO) {
        sportsPinDao.upsertPin(
            SportsChannelPinEntity(
                profileId = profileId,
                matchKey = matchKey.lowercase().trim(),
                channelId = channelId
            )
        )
    }

    suspend fun unpinSportsChannel(profileId: Long, matchKey: String) = withContext(Dispatchers.IO) {
        sportsPinDao.deletePin(profileId, matchKey.lowercase().trim())
    }

    private fun fetchAndParseM3u(url: String): ParsedM3uPlaylist {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "PeachyStream/1.0")
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Playlist download failed: HTTP ${resp.code}")
            }
            val stream = resp.body?.byteStream()
                ?: throw IllegalStateException("Empty M3U playlist response")
            return M3uParser.parse(stream)
        }
    }

    private suspend fun persistParsedM3u(
        profileId: Long,
        parsed: ParsedM3uPlaylist,
        favChannels: Set<String>,
        favVods: Set<String>
    ): Triple<Int, Int, Int> {
        channelDao.deleteForProfile(profileId)
        vodDao.deleteForProfile(profileId)
        episodeDao.deleteForProfile(profileId)

        val channels = parsed.liveChannels.map { ch ->
            ChannelEntity(
                profileId = profileId,
                name = ch.name,
                normalizedName = ch.normalizedName,
                streamUrl = ch.streamUrl,
                logoUrl = ch.logoUrl,
                groupTitle = ch.groupTitle,
                tvgId = ch.tvgId,
                tvgName = ch.tvgName,
                channelNumber = ch.channelNumber,
                userAgent = ch.userAgent,
                referrer = ch.referrer,
                isFavorite = ch.streamUrl in favChannels,
                isAdult = ch.isAdult,
                catchupDays = ch.catchupDays,
                catchupType = ch.catchupType,
                catchupSource = ch.catchupSource
            )
        }
        channels.chunked(500).forEach { channelDao.insertAll(it) }

        val movies = parsed.vodMovies.map { m ->
            VodItemEntity(
                profileId = profileId,
                vodType = VodType.MOVIE.name,
                name = m.name,
                categoryName = m.categoryName,
                posterUrl = m.posterUrl,
                releaseYear = m.releaseYear,
                streamUrl = m.streamUrl,
                containerExtension = m.containerExtension,
                isFavorite = m.streamUrl in favVods,
                isAdult = m.isAdult
            )
        }
        movies.chunked(500).forEach { vodDao.insertAll(it) }

        val seriesGrouped = parsed.vodSeries.groupBy { it.seriesName }
        var seriesCount = 0
        for ((seriesName, episodes) in seriesGrouped) {
            val first = episodes.first()
            val syntheticUrl = "m3u://series/${seriesName.lowercase()}"
            val seriesIds = vodDao.insertAll(
                listOf(
                    VodItemEntity(
                        profileId = profileId,
                        vodType = VodType.SERIES.name,
                        name = seriesName,
                        categoryName = first.categoryName,
                        posterUrl = first.posterUrl,
                        streamUrl = syntheticUrl,
                        isFavorite = syntheticUrl in favVods,
                        isAdult = first.isAdult
                    )
                )
            )
            val seriesRowId = seriesIds.firstOrNull() ?: continue
            episodes.chunked(500).forEach { chunk ->
                episodeDao.insertAll(
                    chunk.map { ep ->
                        SeriesEpisodeEntity(
                            profileId = profileId,
                            seriesId = seriesRowId,
                            seasonNumber = ep.seasonNumber,
                            episodeNumber = ep.episodeNumber,
                            title = ep.episodeTitle,
                            thumbnailUrl = ep.posterUrl,
                            streamUrl = ep.streamUrl
                        )
                    }
                )
            }
            seriesCount++
        }

        return Triple(channels.size, movies.size, seriesCount)
    }
}
