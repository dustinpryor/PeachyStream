package com.peachystream.iptv.data.remote

import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.SeriesEpisodeEntity
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.parser.M3uParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

data class XtreamAccountInfo(
    val username: String,
    val status: String,
    val expiryEpochSec: Long?,
    val maxConnections: String,
    val activeConnections: String
)

data class XtreamStreamSyncStats(
    val accountInfo: XtreamAccountInfo,
    val channelCount: Int,
    val movieCount: Int,
    val seriesCount: Int,
    val xmltvUrl: String
) {
    val vodCount: Int get() = movieCount + seriesCount
}

class XtreamApiClient(private val okHttpClient: OkHttpClient) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun normalizeServerUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        // Strip accidental query strings or pasted Xtream/M3U PHP endpoints (e.g. /get.php?... or /player_api.php?...)
        val withoutQuery = withScheme.substringBefore('?').substringBefore('#').trimEnd('/')
        val cleaned = withoutQuery
            .replace(Regex("""/(?:player_api|panel_api|get|xmltv)\.php$""", RegexOption.IGNORE_CASE), "")
            .trimEnd('/')
        return cleaned.ifBlank { withoutQuery }
    }

    fun buildXmltvUrl(serverUrl: String, username: String, password: String): String {
        val base = normalizeServerUrl(serverUrl)
        return "$base/xmltv.php?username=${enc(username)}&password=${enc(password)}"
    }

    suspend fun authenticate(
        serverUrl: String,
        username: String,
        password: String
    ): XtreamAccountInfo = withContext(Dispatchers.IO) {
        val base = normalizeServerUrl(serverUrl)
        val url = "$base/player_api.php?username=${enc(username)}&password=${enc(password)}"
        val userInfo = fetchXtreamUserInfoStreaming(url)
            ?: throw IllegalStateException(
                "Invalid Xtream Codes response: missing user_info. Double-check the server URL (e.g. http://host:port) and credentials."
            )

        val authFlag = userInfo["auth"].orEmpty()
        if (authFlag == "0") {
            throw IllegalStateException("Xtream Codes authentication failed. Check username or password.")
        }

        XtreamAccountInfo(
            username = userInfo["username"].orEmpty().ifBlank { username },
            status = userInfo["status"].orEmpty().ifBlank { "Active" },
            expiryEpochSec = userInfo["exp_date"]?.toLongOrNull(),
            maxConnections = userInfo["max_connections"].orEmpty().ifBlank { "1" },
            activeConnections = userInfo["active_cons"].orEmpty().ifBlank { "0" }
        )
    }

    /**
     * Streams Live TV, Movies, and Series directly from OkHttp byte streams in 500-item batches
     * so huge 100k+ item Xtream playlists sync without OutOfMemoryError.
     */
    suspend fun syncLibraryStreaming(
        profileId: Long,
        serverUrl: String,
        username: String,
        password: String,
        favoriteChannelUrls: Set<String> = emptySet(),
        favoriteVodUrls: Set<String> = emptySet(),
        onProgress: (String) -> Unit = {},
        onChannelBatch: suspend (List<ChannelEntity>) -> Unit,
        onVodBatch: suspend (List<VodItemEntity>) -> Unit
    ): XtreamStreamSyncStats = withContext(Dispatchers.IO) {
        val base = normalizeServerUrl(serverUrl)
        onProgress("Authenticating with server...")
        val accountInfo = authenticate(base, username, password)

        onProgress("Loading categories...")
        val liveCatMap = fetchCategoryMapStreaming(base, username, password, "get_live_categories")
        val vodCatMap = fetchCategoryMapStreaming(base, username, password, "get_vod_categories")
        val seriesCatMap = fetchCategoryMapStreaming(base, username, password, "get_series_categories")

        onProgress("Syncing Live TV channels...")
        val channelCount = streamLiveChannels(
            base = base,
            username = username,
            password = password,
            profileId = profileId,
            categoryMap = liveCatMap,
            favoriteUrls = favoriteChannelUrls,
            onProgress = onProgress,
            onBatch = onChannelBatch
        )

        onProgress("Syncing Movies...")
        val movieCount = streamVodMovies(
            base = base,
            username = username,
            password = password,
            profileId = profileId,
            categoryMap = vodCatMap,
            favoriteUrls = favoriteVodUrls,
            onProgress = onProgress,
            onBatch = onVodBatch
        )

        onProgress("Syncing Shows...")
        val seriesCount = streamSeries(
            base = base,
            username = username,
            password = password,
            profileId = profileId,
            categoryMap = seriesCatMap,
            favoriteUrls = favoriteVodUrls,
            onProgress = onProgress,
            onBatch = onVodBatch
        )

        return@withContext XtreamStreamSyncStats(
            accountInfo = accountInfo,
            channelCount = channelCount,
            movieCount = movieCount,
            seriesCount = seriesCount,
            xmltvUrl = buildXmltvUrl(base, username, password)
        )
    }

    /**
     * Progressive initial login sync: fetches Live TV categories first and flushes the initial
     * [firstBatchSize] channels quickly so the user enters the app in ~1-2 seconds while the rest
     * of Live TV, Movies, and Shows continue streaming cleanly in the background.
     */
    suspend fun syncLibraryProgressive(
        profileId: Long,
        serverUrl: String,
        username: String,
        password: String,
        preAuthenticatedAccount: XtreamAccountInfo? = null,
        favoriteChannelUrls: Set<String> = emptySet(),
        favoriteVodUrls: Set<String> = emptySet(),
        firstBatchSize: Int = INITIAL_ENTRY_BATCH_SIZE,
        onProgress: (String) -> Unit = {},
        onInitialContentReady: suspend () -> Unit = {},
        onLiveSyncFinished: suspend (Int) -> Unit = {},
        onMoviesSyncFinished: suspend (Int) -> Unit = {},
        onChannelBatch: suspend (List<ChannelEntity>) -> Unit,
        onVodBatch: suspend (List<VodItemEntity>) -> Unit
    ): XtreamStreamSyncStats = withContext(Dispatchers.IO) {
        val base = normalizeServerUrl(serverUrl)
        val accountInfo = preAuthenticatedAccount ?: run {
            onProgress("Authenticating with server...")
            authenticate(base, username, password)
        }

        var signaledReady = false
        suspend fun signalInitialReadyIfNeeded() {
            if (!signaledReady) {
                signaledReady = true
                onInitialContentReady()
            }
        }

        onProgress("Loading Live TV channels...")
        val liveCatMap = fetchCategoryMapStreaming(base, username, password, "get_live_categories")
        val channelCount = streamLiveChannels(
            base = base,
            username = username,
            password = password,
            profileId = profileId,
            categoryMap = liveCatMap,
            favoriteUrls = favoriteChannelUrls,
            firstBatchSize = firstBatchSize,
            onProgress = onProgress,
            onBatch = { batch ->
                onChannelBatch(batch)
                signalInitialReadyIfNeeded()
            }
        )
        onLiveSyncFinished(channelCount)

        onProgress("Syncing Movies in background...")
        val vodCatMap = fetchCategoryMapStreaming(base, username, password, "get_vod_categories")
        val movieCount = streamVodMovies(
            base = base,
            username = username,
            password = password,
            profileId = profileId,
            categoryMap = vodCatMap,
            favoriteUrls = favoriteVodUrls,
            firstBatchSize = if (signaledReady) BATCH_SIZE else firstBatchSize,
            onProgress = onProgress,
            onBatch = { batch ->
                onVodBatch(batch)
                signalInitialReadyIfNeeded()
            }
        )
        onMoviesSyncFinished(movieCount)

        onProgress("Syncing Shows in background...")
        val seriesCatMap = fetchCategoryMapStreaming(base, username, password, "get_series_categories")
        val seriesCount = streamSeries(
            base = base,
            username = username,
            password = password,
            profileId = profileId,
            categoryMap = seriesCatMap,
            favoriteUrls = favoriteVodUrls,
            onProgress = onProgress,
            onBatch = { batch ->
                onVodBatch(batch)
                signalInitialReadyIfNeeded()
            }
        )

        // Ensure app opens even if the provider returned an empty library
        signalInitialReadyIfNeeded()

        XtreamStreamSyncStats(
            accountInfo = accountInfo,
            channelCount = channelCount,
            movieCount = movieCount,
            seriesCount = seriesCount,
            xmltvUrl = buildXmltvUrl(base, username, password)
        )
    }

    /**
     * Syncs only Shows / Series from an Xtream server (fast targeted refresh without re-syncing
     * Live TV channels or Movies).
     */
    suspend fun syncSeriesOnlyStreaming(
        profileId: Long,
        serverUrl: String,
        username: String,
        password: String,
        favoriteVodUrls: Set<String> = emptySet(),
        onProgress: (String) -> Unit = {},
        onVodBatch: suspend (List<VodItemEntity>) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val base = normalizeServerUrl(serverUrl)
        onProgress("Loading show categories...")
        val seriesCatMap = fetchCategoryMapStreaming(base, username, password, "get_series_categories")
        onProgress("Syncing Shows...")
        streamSeries(
            base = base,
            username = username,
            password = password,
            profileId = profileId,
            categoryMap = seriesCatMap,
            favoriteUrls = favoriteVodUrls,
            onProgress = onProgress,
            onBatch = onVodBatch
        )
    }

    suspend fun fetchSeriesEpisodes(
        profileId: Long,
        seriesRowId: Long,
        seriesStreamId: String,
        serverUrl: String,
        username: String,
        password: String
    ): List<SeriesEpisodeEntity> = withContext(Dispatchers.IO) {
        val base = normalizeServerUrl(serverUrl)
        val url = "$base/player_api.php?username=${enc(username)}&password=${enc(password)}" +
            "&action=get_series_info&series_id=${enc(seriesStreamId)}"
        val root = fetchSmallJsonObject(url)
        val episodesElem = root["episodes"] ?: return@withContext emptyList()

        val result = mutableListOf<SeriesEpisodeEntity>()
        val encUser = enc(username)
        val encPass = enc(password)

        fun appendEpisodeArray(seasonNum: Int, arr: JsonArray) {
            for (item in arr) {
                val obj = item as? JsonObject ?: continue
                val epId = obj["id"].asStringOrEmpty().ifBlank { obj["stream_id"].asStringOrEmpty() }
                if (epId.isBlank()) continue
                val epNum = obj["episode_num"].asStringOrEmpty().toIntOrNull()
                    ?: obj["num"].asStringOrEmpty().toIntOrNull()
                    ?: (result.size + 1)
                val title = obj["title"].asStringOrEmpty().ifBlank { "Episode $epNum" }
                val ext = obj["container_extension"].asStringOrEmpty().ifBlank { "mp4" }
                val info = obj["info"] as? JsonObject
                val plot = info?.get("plot").asStringOrEmpty()
                val thumb = info?.get("movie_image").asStringOrEmpty().takeIf { it.isNotBlank() }
                val durationSecs = info?.get("duration_secs").asStringOrEmpty().toLongOrNull() ?: 0L
                val streamUrl = "$base/series/$encUser/$encPass/$epId.$ext"

                result.add(
                    SeriesEpisodeEntity(
                        profileId = profileId,
                        seriesId = seriesRowId,
                        episodeStreamId = epId,
                        seasonNumber = seasonNum,
                        episodeNumber = epNum,
                        title = title,
                        plot = plot,
                        thumbnailUrl = thumb,
                        streamUrl = streamUrl,
                        durationMs = durationSecs * 1000L
                    )
                )
            }
        }

        when (episodesElem) {
            is JsonObject -> {
                for ((seasonKey, seasonValue) in episodesElem) {
                    val seasonNum = seasonKey.toIntOrNull() ?: 1
                    val arr = seasonValue as? JsonArray ?: continue
                    appendEpisodeArray(seasonNum, arr)
                }
            }
            is JsonArray -> {
                episodesElem.forEachIndexed { idx, entry ->
                    when (entry) {
                        is JsonArray -> appendEpisodeArray(idx + 1, entry)
                        is JsonObject -> appendEpisodeArray(
                            entry["season"].asStringOrEmpty().toIntOrNull() ?: 1,
                            JsonArray(listOf(entry))
                        )
                        else -> Unit
                    }
                }
            }
            else -> Unit
        }
        result.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
    }

    /**
     * Fetches plot/description, cast, director, genre, release date, runtime, and backdrop from
     * Xtream `get_vod_info` (movies) or `get_series_info` (shows) as a fallback/supplement to TMDB.
     */
    suspend fun fetchVodInfoMetadata(
        streamId: String,
        vodType: VodType,
        fallbackTitle: String,
        serverUrl: String,
        username: String,
        password: String
    ): VodRichMetadata? = withContext(Dispatchers.IO) {
        if (streamId.isBlank()) return@withContext null
        val base = normalizeServerUrl(serverUrl)
        val url = if (vodType == VodType.MOVIE) {
            "$base/player_api.php?username=${enc(username)}&password=${enc(password)}&action=get_vod_info&vod_id=${enc(streamId)}"
        } else {
            "$base/player_api.php?username=${enc(username)}&password=${enc(password)}&action=get_series_info&series_id=${enc(streamId)}"
        }
        val root = fetchSmallJsonObject(url)
        val info = root["info"] as? JsonObject ?: return@withContext null

        val title = info["name"].asStringOrEmpty()
            .ifBlank { info["o_name"].asStringOrEmpty() }
            .ifBlank { fallbackTitle }
        val overview = info["plot"].asStringOrEmpty()
            .ifBlank { info["description"].asStringOrEmpty() }
        val releaseYear = info["releasedate"].asStringOrEmpty()
            .ifBlank { info["releaseDate"].asStringOrEmpty() }
            .ifBlank { info["release_date"].asStringOrEmpty() }
            .take(4)
        val rating = info["rating"].asStringOrEmpty()
            .ifBlank { info["rating_5based"].asStringOrEmpty() }
        val durationSecs = info["duration_secs"].asStringOrEmpty().toIntOrNull() ?: 0
        val runtimeMins = if (durationSecs > 0) {
            durationSecs / 60
        } else {
            info["episode_run_time"].asStringOrEmpty().toIntOrNull() ?: 0
        }
        val genres = info["genre"].asStringOrEmpty()
            .split(",", "/", "|")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val directors = info["director"].asStringOrEmpty()
            .split(",", "/")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val cast = info["cast"].asStringOrEmpty()
            .ifBlank { info["actors"].asStringOrEmpty() }
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(12)
            .map { VodCastMember(name = it) }
        val backdrop = (info["backdrop_path"] as? JsonArray)
            ?.firstOrNull()?.asStringOrEmpty()?.takeIf { it.isNotBlank() }
            ?: info["backdrop_path"].asStringOrEmpty().takeIf { it.isNotBlank() }
        val poster = info["movie_image"].asStringOrEmpty().takeIf { it.isNotBlank() }
            ?: info["cover"].asStringOrEmpty().takeIf { it.isNotBlank() }

        VodRichMetadata(
            title = title,
            overview = overview,
            releaseYear = releaseYear,
            runtimeMinutes = runtimeMins,
            rating = rating,
            genres = genres,
            directors = if (vodType == VodType.MOVIE) directors else emptyList(),
            creators = if (vodType == VodType.SERIES) directors else emptyList(),
            cast = cast,
            posterUrl = poster,
            backdropUrl = backdrop,
            sourceLabel = "Playlist"
        )
    }

    /**
     * Fetches past & current archive EPG listings for a single Xtream live channel via
     * `action=get_simple_data_table&stream_id=...`. Titles and descriptions are Base64-decoded
     * safely when encoded by Xtream / XUI.ONE panels.
     */
    suspend fun fetchChannelCatchupEpg(
        serverUrl: String,
        username: String,
        password: String,
        streamId: String,
        catchupDays: Int,
        nowMs: Long = System.currentTimeMillis()
    ): List<com.peachystream.iptv.data.catchup.CatchupProgram> = withContext(Dispatchers.IO) {
        if (streamId.isBlank() || catchupDays <= 0) return@withContext emptyList()
        val base = normalizeServerUrl(serverUrl)
        val url = "$base/player_api.php?username=${enc(username)}&password=${enc(password)}" +
            "&action=get_simple_data_table&stream_id=${enc(streamId)}"
        val root = fetchSmallJsonObject(url)
        val listings = root["epg_listings"] as? JsonArray ?: return@withContext emptyList()
        parseSimpleDataTableListings(listings, catchupDays, nowMs)
    }

    internal fun parseSimpleDataTableListings(
        listings: JsonArray,
        catchupDays: Int,
        nowMs: Long = System.currentTimeMillis()
    ): List<com.peachystream.iptv.data.catchup.CatchupProgram> {
        val windowStartMs = nowMs - catchupDays.coerceIn(1, 14) * 24L * 3600_000L
        val utcDateFmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val result = ArrayList<com.peachystream.iptv.data.catchup.CatchupProgram>(listings.size)

        for (elem in listings) {
            val obj = elem as? JsonObject ?: continue
            val rawStart = obj["start"].asStringOrEmpty()
            val rawEnd = obj["end"].asStringOrEmpty().ifBlank { obj["stop"].asStringOrEmpty() }

            val startSec = obj["start_timestamp"].asStringOrEmpty().toLongOrNull()
            val stopSec = obj["stop_timestamp"].asStringOrEmpty().toLongOrNull()
            val startMs = when {
                startSec != null && startSec > 0L -> startSec * 1000L
                rawStart.isNotBlank() -> runCatching { utcDateFmt.parse(rawStart)?.time }.getOrNull() ?: 0L
                else -> 0L
            }
            val endMs = when {
                stopSec != null && stopSec > 0L -> stopSec * 1000L
                rawEnd.isNotBlank() -> runCatching { utcDateFmt.parse(rawEnd)?.time }.getOrNull() ?: 0L
                else -> 0L
            }
            if (startMs <= 0L) continue
            val effectiveEndMs = if (endMs > startMs) endMs else startMs + 3600_000L

            // Only keep programs that already started and fall inside the provider's catch-up window
            if (startMs > nowMs || effectiveEndMs < windowStartMs) continue

            val hasArchiveRaw = obj["has_archive"].asStringOrEmpty()
            val nowPlayingRaw = obj["now_playing"].asStringOrEmpty()
            val isNowPlaying = nowPlayingRaw == "1" || (nowMs in startMs..effectiveEndMs)
            val explicitlyNoArchive = hasArchiveRaw == "0" || hasArchiveRaw.equals("false", ignoreCase = true)
            if (explicitlyNoArchive && !isNowPlaying) continue

            val title = decodeBase64IfEncoded(obj["title"].asStringOrEmpty()).ifBlank { "Untitled Program" }
            val description = decodeBase64IfEncoded(obj["description"].asStringOrEmpty())
            val id = obj["id"].asStringOrEmpty().ifBlank { "xc_${startMs}_$effectiveEndMs" }

            result.add(
                com.peachystream.iptv.data.catchup.CatchupProgram(
                    id = id,
                    title = title,
                    description = description,
                    startTimeMs = startMs,
                    endTimeMs = effectiveEndMs,
                    serverStartRaw = rawStart.takeIf { it.isNotBlank() },
                    hasArchive = !explicitlyNoArchive,
                    isNowPlaying = isNowPlaying
                )
            )
        }
        return result.sortedByDescending { it.startTimeMs }
    }

    private fun fetchCategoryMapStreaming(
        base: String,
        username: String,
        password: String,
        action: String
    ): Map<String, String> {
        val map = HashMap<String, String>(256)
        val url = "$base/player_api.php?username=${enc(username)}&password=${enc(password)}&action=$action"
        runCatching {
            val req = buildRequest(url)
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val stream = resp.body?.byteStream() ?: return@use
                StreamingJsonArrayParser.parseObjectArray(stream) { obj ->
                    val id = obj["category_id"].orEmpty()
                    val name = obj["category_name"].orEmpty()
                    if (id.isNotBlank() && name.isNotBlank()) {
                        map[id] = name
                    }
                }
            }
        }
        return map
    }

    private fun streamLiveChannels(
        base: String,
        username: String,
        password: String,
        profileId: Long,
        categoryMap: Map<String, String>,
        favoriteUrls: Set<String>,
        firstBatchSize: Int = BATCH_SIZE,
        onProgress: (String) -> Unit,
        onBatch: suspend (List<ChannelEntity>) -> Unit
    ): Int {
        val encUser = enc(username)
        val encPass = enc(password)
        val url = "$base/player_api.php?username=$encUser&password=$encPass&action=get_live_streams"
        val batch = ArrayList<ChannelEntity>(BATCH_SIZE)
        var total = 0
        var flushedFirstBatch = false

        try {
            okHttpClient.newCall(buildRequest(url)).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val stream = resp.body?.byteStream() ?: return@use
                StreamingJsonArrayParser.parseObjectArray(stream) { obj ->
                    val streamId = obj["stream_id"].orEmpty()
                    val name = obj["name"].orEmpty()
                    if (streamId.isBlank() || name.isBlank()) return@parseObjectArray

                    total++
                    val catId = obj["category_id"].orEmpty().ifBlank { obj["category_ids_first"].orEmpty() }
                    val group = categoryMap[catId] ?: "Live TV"
                    val streamUrl = "$base/live/$encUser/$encPass/$streamId.m3u8"
                    val isAdult = obj["is_adult"] == "1" || isAdultLabel(group, name)
                    val tvgId = obj["epg_channel_id"].orEmpty()
                    val logo = obj["stream_icon"]?.takeIf { it.isNotBlank() }
                    val chNo = obj["num"]?.toIntOrNull() ?: total
                    val tvArchiveFlag = obj["tv_archive"]?.trim()
                    val rawArchiveDuration = obj["tv_archive_duration"]?.toIntOrNull() ?: 0
                    val catchupDays = when {
                        tvArchiveFlag == "0" || tvArchiveFlag.equals("false", ignoreCase = true) -> 0
                        tvArchiveFlag == "1" || tvArchiveFlag.equals("true", ignoreCase = true) ->
                            if (rawArchiveDuration > 0) rawArchiveDuration else 3
                        else -> rawArchiveDuration.coerceAtLeast(0)
                    }

                    batch.add(
                        ChannelEntity(
                            profileId = profileId,
                            streamId = streamId,
                            name = name,
                            normalizedName = M3uParser.normalizeChannelName(name),
                            streamUrl = streamUrl,
                            logoUrl = logo,
                            groupTitle = group,
                            tvgId = tvgId,
                            tvgName = name,
                            channelNumber = chNo,
                            isFavorite = streamUrl in favoriteUrls,
                            isAdult = isAdult,
                            catchupDays = catchupDays,
                            catchupType = if (catchupDays > 0) "xc" else ""
                        )
                    )

                    val threshold = if (!flushedFirstBatch) firstBatchSize.coerceAtLeast(1) else BATCH_SIZE
                    if (batch.size >= threshold) {
                        flushedFirstBatch = true
                        val toInsert = batch.toList()
                        batch.clear()
                        runBlocking { onBatch(toInsert) }
                        if (total % 1500 == 0 || total == firstBatchSize) {
                            onProgress("Syncing Live TV ($total channels)...")
                        }
                    }
                }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Keep any already-streamed channels if the connection drops mid-stream
        }

        if (batch.isNotEmpty()) {
            val toInsert = batch.toList()
            batch.clear()
            runBlocking { onBatch(toInsert) }
        }
        return total
    }

    private fun streamVodMovies(
        base: String,
        username: String,
        password: String,
        profileId: Long,
        categoryMap: Map<String, String>,
        favoriteUrls: Set<String>,
        firstBatchSize: Int = BATCH_SIZE,
        onProgress: (String) -> Unit,
        onBatch: suspend (List<VodItemEntity>) -> Unit
    ): Int {
        val encUser = enc(username)
        val encPass = enc(password)
        val url = "$base/player_api.php?username=$encUser&password=$encPass&action=get_vod_streams"
        val batch = ArrayList<VodItemEntity>(BATCH_SIZE)
        var total = 0
        var flushedFirstBatch = false

        try {
            okHttpClient.newCall(buildRequest(url)).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val stream = resp.body?.byteStream() ?: return@use
                StreamingJsonArrayParser.parseObjectArray(stream) { obj ->
                    val streamId = obj["stream_id"].orEmpty().ifBlank { obj["id"].orEmpty() }
                    val name = obj["name"].orEmpty().ifBlank { obj["title"].orEmpty() }
                    if (streamId.isBlank() || name.isBlank()) return@parseObjectArray

                    total++
                    val catId = obj["category_id"].orEmpty().ifBlank { obj["category_ids_first"].orEmpty() }
                    val category = categoryMap[catId] ?: "Movies"
                    val ext = obj["container_extension"].orEmpty().ifBlank { "mp4" }
                    val streamUrl = "$base/movie/$encUser/$encPass/$streamId.$ext"
                    val poster = obj["stream_icon"]?.takeIf { it.isNotBlank() }
                        ?: obj["cover"]?.takeIf { it.isNotBlank() }
                    val rating = obj["rating"].orEmpty()
                    val isAdult = obj["is_adult"] == "1" || isAdultLabel(category, name)

                    batch.add(
                        VodItemEntity(
                            profileId = profileId,
                            vodType = VodType.MOVIE.name,
                            streamId = streamId,
                            name = name,
                            categoryName = category,
                            posterUrl = poster,
                            rating = rating,
                            streamUrl = streamUrl,
                            containerExtension = ext,
                            isFavorite = streamUrl in favoriteUrls,
                            isAdult = isAdult
                        )
                    )

                    val threshold = if (!flushedFirstBatch) firstBatchSize.coerceAtLeast(1) else BATCH_SIZE
                    if (batch.size >= threshold) {
                        flushedFirstBatch = true
                        val toInsert = batch.toList()
                        batch.clear()
                        runBlocking { onBatch(toInsert) }
                        if (total % 1500 == 0 || total == firstBatchSize) {
                            onProgress("Syncing Movies ($total)...")
                        }
                    }
                }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Keep any already-streamed movies if the connection drops mid-stream
        }

        if (batch.isNotEmpty()) {
            val toInsert = batch.toList()
            batch.clear()
            runBlocking { onBatch(toInsert) }
        }
        return total
    }

    private fun streamSeries(
        base: String,
        username: String,
        password: String,
        profileId: Long,
        categoryMap: Map<String, String>,
        favoriteUrls: Set<String>,
        onProgress: (String) -> Unit,
        onBatch: suspend (List<VodItemEntity>) -> Unit
    ): Int {
        val encUser = enc(username)
        val encPass = enc(password)
        val baseUrl = "$base/player_api.php?username=$encUser&password=$encPass&action=get_series"
        val batch = ArrayList<VodItemEntity>(BATCH_SIZE)
        val seenSeriesIds = HashSet<String>(4096)
        var total = 0

        fun flushBatch() {
            if (batch.isNotEmpty()) {
                val toInsert = batch.toList()
                batch.clear()
                runBlocking { onBatch(toInsert) }
            }
        }

        fun consumeSeriesEndpoint(endpointUrl: String, fallbackCatName: String? = null) {
            runCatching {
                okHttpClient.newCall(buildRequest(endpointUrl)).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val stream = resp.body?.byteStream() ?: return@use
                    StreamingJsonArrayParser.parseObjectArray(stream) { obj ->
                        val seriesId = obj["series_id"].orEmpty()
                            .ifBlank { obj["stream_id"].orEmpty() }
                            .ifBlank { obj["id"].orEmpty() }
                        val name = obj["name"].orEmpty()
                            .ifBlank { obj["title"].orEmpty() }
                        if (seriesId.isBlank() || name.isBlank()) return@parseObjectArray
                        if (!seenSeriesIds.add(seriesId)) return@parseObjectArray

                        total++
                        val catId = obj["category_id"].orEmpty()
                            .ifBlank { obj["category_ids_first"].orEmpty() }
                        val category = categoryMap[catId] ?: fallbackCatName ?: "Shows"
                        val poster = obj["cover"]?.takeIf { it.isNotBlank() }
                            ?: obj["stream_icon"]?.takeIf { it.isNotBlank() }
                            ?: obj["poster"]?.takeIf { it.isNotBlank() }
                            ?: obj["backdrop_path_first"]?.takeIf { it.isNotBlank() }
                        val plot = obj["plot"].orEmpty().take(500)
                        val genre = obj["genre"].orEmpty()
                        val releaseDate = obj["releaseDate"].orEmpty()
                            .ifBlank { obj["release_date"].orEmpty() }
                            .ifBlank { obj["year"].orEmpty() }
                            .take(4)
                        val rating = obj["rating"].orEmpty()
                            .ifBlank { obj["rating_5based"].orEmpty() }
                        val syntheticUrl = "xtream://series/$seriesId"
                        val isAdult = obj["is_adult"] == "1" || isAdultLabel(category, name)

                        batch.add(
                            VodItemEntity(
                                profileId = profileId,
                                vodType = VodType.SERIES.name,
                                streamId = seriesId,
                                name = name,
                                categoryName = category,
                                posterUrl = poster,
                                plot = plot,
                                genre = genre,
                                releaseYear = releaseDate,
                                rating = rating,
                                streamUrl = syntheticUrl,
                                isFavorite = syntheticUrl in favoriteUrls,
                                isAdult = isAdult
                            )
                        )

                        if (batch.size >= BATCH_SIZE) {
                            flushBatch()
                            if (total % 1000 == 0) {
                                onProgress("Syncing Shows ($total)...")
                            }
                        }
                    }
                }
            }
        }

        // Primary: fetch full get_series catalog
        consumeSeriesEndpoint(baseUrl)

        // Retry once after brief pause in case the server rate-limited right after get_vod_streams
        if (total == 0) {
            runCatching { Thread.sleep(600L) }
            consumeSeriesEndpoint(baseUrl)
        }

        // Fallback: some Xtream / XUI.ONE panels disable unfiltered get_series and require category_id.
        // Fetch categories with 4 bounded concurrent workers so large panels complete ~4x faster.
        if (total == 0 && categoryMap.isNotEmpty()) {
            val catEntries = categoryMap.entries.toList()
            val catCount = catEntries.size
            val completed = java.util.concurrent.atomic.AtomicInteger(0)
            val totalAtomic = java.util.concurrent.atomic.AtomicInteger(0)
            val lock = Any()
            val pool = java.util.concurrent.Executors.newFixedThreadPool(4)
            try {
                val futures = catEntries.map { (catId, catName) ->
                    pool.submit {
                        val endpointUrl = "$baseUrl&category_id=${enc(catId)}"
                        val localItems = ArrayList<VodItemEntity>(128)
                        runCatching {
                            okHttpClient.newCall(buildRequest(endpointUrl)).execute().use { resp ->
                                if (!resp.isSuccessful) return@use
                                val stream = resp.body?.byteStream() ?: return@use
                                StreamingJsonArrayParser.parseObjectArray(stream) { obj ->
                                    val seriesId = obj["series_id"].orEmpty()
                                        .ifBlank { obj["stream_id"].orEmpty() }
                                        .ifBlank { obj["id"].orEmpty() }
                                    val name = obj["name"].orEmpty()
                                        .ifBlank { obj["title"].orEmpty() }
                                    if (seriesId.isBlank() || name.isBlank()) return@parseObjectArray
                                    val added = synchronized(lock) { seenSeriesIds.add(seriesId) }
                                    if (!added) return@parseObjectArray

                                    val resolvedCatId = obj["category_id"].orEmpty()
                                        .ifBlank { obj["category_ids_first"].orEmpty() }
                                    val category = categoryMap[resolvedCatId] ?: catName
                                    val poster = obj["cover"]?.takeIf { it.isNotBlank() }
                                        ?: obj["stream_icon"]?.takeIf { it.isNotBlank() }
                                        ?: obj["poster"]?.takeIf { it.isNotBlank() }
                                        ?: obj["backdrop_path_first"]?.takeIf { it.isNotBlank() }
                                    val plot = obj["plot"].orEmpty().take(500)
                                    val genre = obj["genre"].orEmpty()
                                    val releaseDate = obj["releaseDate"].orEmpty()
                                        .ifBlank { obj["release_date"].orEmpty() }
                                        .ifBlank { obj["year"].orEmpty() }
                                        .take(4)
                                    val rating = obj["rating"].orEmpty()
                                        .ifBlank { obj["rating_5based"].orEmpty() }
                                    val syntheticUrl = "xtream://series/$seriesId"
                                    val isAdult = obj["is_adult"] == "1" || isAdultLabel(category, name)

                                    localItems.add(
                                        VodItemEntity(
                                            profileId = profileId,
                                            vodType = VodType.SERIES.name,
                                            streamId = seriesId,
                                            name = name,
                                            categoryName = category,
                                            posterUrl = poster,
                                            plot = plot,
                                            genre = genre,
                                            releaseYear = releaseDate,
                                            rating = rating,
                                            streamUrl = syntheticUrl,
                                            isFavorite = syntheticUrl in favoriteUrls,
                                            isAdult = isAdult
                                        )
                                    )
                                }
                            }
                        }
                        if (localItems.isNotEmpty()) {
                            val newTotal = totalAtomic.addAndGet(localItems.size)
                            synchronized(lock) {
                                total = newTotal
                                batch.addAll(localItems)
                                if (batch.size >= BATCH_SIZE) {
                                    flushBatch()
                                }
                            }
                        }
                        val done = completed.incrementAndGet()
                        if (done == 1 || done % 5 == 0 || done == catCount) {
                            onProgress("Syncing Shows ($done/$catCount categories, ${totalAtomic.get()} found)...")
                        }
                    }
                }
                futures.forEach { runCatching { it.get() } }
            } finally {
                pool.shutdownNow()
            }
            total = totalAtomic.get()
        }

        flushBatch()
        return total
    }

    private fun fetchXtreamUserInfoStreaming(url: String): Map<String, String>? {
        val call = okHttpClient.newCall(buildRequest(url))
        call.execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Xtream request failed with HTTP ${resp.code}")
            }
            val rawStream = resp.body?.byteStream()
                ?: throw IllegalStateException("Empty Xtream server response")
            val buffered = java.io.BufferedInputStream(rawStream, 16 * 1024)
            buffered.mark(256)
            val probeBytes = ByteArray(128)
            val probeRead = buffered.read(probeBytes)
            buffered.reset()
            if (probeRead > 0) {
                val head = String(probeBytes, 0, probeRead, Charsets.UTF_8).trimStart('\uFEFF', ' ', '\t', '\r', '\n')
                if (head.startsWith("#EXTM3U", ignoreCase = true)) {
                    call.cancel()
                    throw IllegalStateException(
                        "Server returned an M3U playlist instead of Xtream API JSON. Use the M3U URL login tab or enter only the base Xtream server URL (e.g. http://host:port)."
                    )
                }
                if (head.startsWith("<html", ignoreCase = true) || head.startsWith("<!doctype", ignoreCase = true)) {
                    call.cancel()
                    throw IllegalStateException(
                        "Server returned an HTML webpage instead of Xtream API JSON. Verify the server URL and port."
                    )
                }
            }
            val result = StreamingJsonArrayParser.extractNamedFlatObject(buffered, "user_info")
            // Cancel immediately so we don't drain hundreds of megabytes if the panel appended extra catalog data
            call.cancel()
            return result
        }
    }

    private fun fetchSmallJsonObject(url: String, maxBytes: Int = MAX_SMALL_JSON_BYTES): JsonObject {
        val call = okHttpClient.newCall(buildRequest(url))
        call.execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Xtream request failed with HTTP ${resp.code}")
            }
            val stream = resp.body?.byteStream()
                ?: throw IllegalStateException("Empty Xtream response")
            val buffer = ByteArray(8 * 1024)
            val out = java.io.ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
            var total = 0
            while (true) {
                val n = stream.read(buffer)
                if (n <= 0) break
                total += n
                if (total > maxBytes) {
                    call.cancel()
                    throw IllegalStateException(
                        "Server response exceeded ${maxBytes / (1024 * 1024)} MB safety limit."
                    )
                }
                out.write(buffer, 0, n)
            }
            val body = out.toString(Charsets.UTF_8.name())
            return json.parseToJsonElement(body).jsonObject
        }
    }

    private fun buildRequest(url: String): Request {
        return Request.Builder()
            .url(url)
            .header("User-Agent", "PeachyStream/1.0")
            .build()
    }

    private fun isAdultLabel(category: String, name: String): Boolean {
        val combined = "$category $name".lowercase()
        return listOf("adult", "xxx", "18+", "nsfw", "porn").any { combined.contains(it) }
    }

    private fun JsonElement?.asStringOrEmpty(): String {
        return (this as? JsonPrimitive)?.contentOrNull?.takeUnless { it == "null" }.orEmpty()
    }

    internal fun decodeBase64IfEncoded(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.length < 4 || trimmed.length % 4 != 0) return trimmed
        // Reject strings with spaces or non-Base64 characters (plain text titles)
        for (ch in trimmed) {
            val valid = (ch in 'A'..'Z') || (ch in 'a'..'z') || (ch in '0'..'9') || ch == '+' || ch == '/' || ch == '='
            if (!valid) return trimmed
        }
        val decodedBytes = decodeBase64Strict(trimmed) ?: return trimmed
        val decoded = String(decodedBytes, Charsets.UTF_8)
        if (decoded.isBlank()) return trimmed
        // Ensure decoded text is printable UTF-8 (no replacement char or stray binary control chars)
        for (c in decoded) {
            if (c == '\uFFFD') return trimmed
            if (c.code < 0x20 && c != '\n' && c != '\r' && c != '\t') return trimmed
        }
        return decoded.trim()
    }

    private fun decodeBase64Strict(input: String): ByteArray? {
        val len = input.length
        if (len == 0 || len % 4 != 0) return null
        var padding = 0
        if (input[len - 1] == '=') padding++
        if (len >= 2 && input[len - 2] == '=') padding++
        val outLen = (len / 4) * 3 - padding
        if (outLen <= 0) return null
        val out = ByteArray(outLen)
        var outIdx = 0
        var i = 0
        while (i < len) {
            val c0 = base64CharValue(input[i])
            val c1 = base64CharValue(input[i + 1])
            val c2 = if (input[i + 2] == '=') -2 else base64CharValue(input[i + 2])
            val c3 = if (input[i + 3] == '=') -2 else base64CharValue(input[i + 3])
            if (c0 < 0 || c1 < 0 || c2 == -1 || c3 == -1) return null
            if (c2 == -2 && c3 != -2) return null
            val triple = (c0 shl 18) or (c1 shl 12) or ((if (c2 >= 0) c2 else 0) shl 6) or (if (c3 >= 0) c3 else 0)
            if (outIdx < outLen) out[outIdx++] = ((triple shr 16) and 0xFF).toByte()
            if (c2 >= 0 && outIdx < outLen) out[outIdx++] = ((triple shr 8) and 0xFF).toByte()
            if (c3 >= 0 && outIdx < outLen) out[outIdx++] = (triple and 0xFF).toByte()
            i += 4
        }
        return out
    }

    private fun base64CharValue(c: Char): Int = when (c) {
        in 'A'..'Z' -> c - 'A'
        in 'a'..'z' -> c - 'a' + 26
        in '0'..'9' -> c - '0' + 52
        '+' -> 62
        '/' -> 63
        else -> -1
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    companion object {
        private const val BATCH_SIZE = 1500
        const val INITIAL_ENTRY_BATCH_SIZE = 150
        private const val MAX_SMALL_JSON_BYTES = 12 * 1024 * 1024
    }
}
