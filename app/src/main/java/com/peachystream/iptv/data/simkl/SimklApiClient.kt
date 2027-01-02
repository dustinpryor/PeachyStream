package com.peachystream.iptv.data.simkl

import com.peachystream.iptv.BuildConfig
import com.peachystream.iptv.data.local.SimklPlaybackEntity
import com.peachystream.iptv.data.local.SimklWatchedEpisodeEntity
import com.peachystream.iptv.data.local.SimklWatchlistEntity
import com.peachystream.iptv.data.local.VodType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class SimklUnauthorizedException(message: String) : IOException(message)
class SimklMaxItemsException(message: String) : IOException(message)
class SimklRateLimitException(message: String) : IOException(message)

class SimklApiClient(
    private val okHttpClient: OkHttpClient,
    private val clientId: String = SimklConfig.CLIENT_ID,
    private val appName: String = SimklConfig.APP_NAME,
    private val appVersion: String = BuildConfig.VERSION_NAME,
    private val baseUrl: String = SimklConfig.API_BASE
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val userAgent = "$appName/$appVersion"

    // -------------------------------------------------------------------------
    // AUTH V2 — Device / PIN Flow, Refresh & Revoke (Public Client, No Secret)
    // -------------------------------------------------------------------------

    suspend fun requestDeviceCode(): SimklDeviceCodeResponse = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("client_id", clientId)
            put("scope", SimklConfig.OAUTH_SCOPES)
        }
        val root = executeJsonPost(
            path = "/oauth2/device",
            bodyJson = payload.toString(),
            accessToken = null
        )
        val userCode = root["user_code"].str()
        val verificationUri = root["verification_uri"].str().ifBlank { SimklConfig.VERIFICATION_BASE_URL }
        val verificationComplete = root["verification_uri_complete"].str()
            .ifBlank { "$verificationUri?user_code=$userCode" }
        SimklDeviceCodeResponse(
            deviceCode = root["device_code"].str(),
            userCode = userCode,
            verificationUri = verificationUri,
            verificationUriComplete = verificationComplete,
            expiresInSec = root["expires_in"].intOr(900),
            intervalSec = root["interval"].intOr(5).coerceAtLeast(3)
        )
    }

    suspend fun pollDeviceToken(deviceCode: String): SimklTokenPollResult = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
            put("client_id", clientId)
            put("device_code", deviceCode)
        }
        val url = buildUrl("/oauth2/token")
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        okHttpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
            if (resp.isSuccessful && obj != null) {
                val access = obj["access_token"].str()
                if (access.isNotBlank()) {
                    return@withContext SimklTokenPollResult.Approved(
                        SimklTokenResponse(
                            accessToken = access,
                            refreshToken = obj["refresh_token"].str(),
                            expiresInSec = obj["expires_in"].longOr(7L * 24L * 3600L),
                            scope = obj["scope"].str()
                        )
                    )
                }
            }
            val err = obj?.get("error").str().lowercase()
            when (err) {
                "authorization_pending" -> SimklTokenPollResult.Pending
                "slow_down" -> SimklTokenPollResult.SlowDown(5)
                "expired_token" -> SimklTokenPollResult.Expired
                "access_denied" -> SimklTokenPollResult.Denied
                else -> {
                    val desc = obj?.get("error_description").str().ifBlank { "HTTP ${resp.code}" }
                    SimklTokenPollResult.Error(desc)
                }
            }
        }
    }

    suspend fun refreshAccessToken(refreshToken: String): SimklTokenResponse = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("grant_type", "refresh_token")
            put("client_id", clientId)
            put("refresh_token", refreshToken)
        }
        val root = executeJsonPost(
            path = "/oauth2/token",
            bodyJson = payload.toString(),
            accessToken = null
        )
        val access = root["access_token"].str()
        if (access.isBlank()) {
            throw SimklUnauthorizedException("Simkl token refresh returned an empty access token")
        }
        SimklTokenResponse(
            accessToken = access,
            refreshToken = root["refresh_token"].str().ifBlank { refreshToken },
            expiresInSec = root["expires_in"].longOr(7L * 24L * 3600L),
            scope = root["scope"].str()
        )
    }

    suspend fun revokeToken(token: String) = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext
        val payload = buildJsonObject {
            put("token", token)
            put("client_id", clientId)
        }
        runCatching {
            executeJsonPost(
                path = "/oauth2/revoke",
                bodyJson = payload.toString(),
                accessToken = null
            )
        }
    }

    // -------------------------------------------------------------------------
    // User Settings & Activities Gate
    // -------------------------------------------------------------------------

    suspend fun getUserSettings(accessToken: String): SimklUserSettings = withContext(Dispatchers.IO) {
        val root = executeJsonGet("/users/settings", accessToken = accessToken)
        val userObj = root["user"] as? JsonObject
        val accountObj = root["account"] as? JsonObject
        SimklUserSettings(
            username = userObj?.get("name").str().ifBlank { "Simkl Member" },
            accountType = accountObj?.get("type").str(),
            accountId = accountObj?.get("id").longOr(0L)
        )
    }

    suspend fun getActivities(accessToken: String): SimklActivitiesSnapshot = withContext(Dispatchers.IO) {
        val raw = executeRawGet("/sync/activities", accessToken = accessToken)
        parseActivitiesSnapshot(raw)
    }

    fun parseActivitiesSnapshot(rawJson: String): SimklActivitiesSnapshot {
        if (rawJson.isBlank()) return SimklActivitiesSnapshot()
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return SimklActivitiesSnapshot()
        val settingsObj = root["settings"] as? JsonObject
        return SimklActivitiesSnapshot(
            all = root["all"].str(),
            settingsAll = settingsObj?.get("all").str(),
            tvShows = parseCategoryActivities(root["tv_shows"] as? JsonObject),
            anime = parseCategoryActivities(root["anime"] as? JsonObject),
            movies = parseCategoryActivities(root["movies"] as? JsonObject),
            rawJson = rawJson
        )
    }

    private fun parseCategoryActivities(obj: JsonObject?): SimklCategoryActivities {
        if (obj == null) return SimklCategoryActivities()
        return SimklCategoryActivities(
            all = obj["all"].str(),
            watching = obj["watching"].str(),
            plantowatch = obj["plantowatch"].str(),
            hold = obj["hold"].str(),
            completed = obj["completed"].str(),
            dropped = obj["dropped"].str(),
            removedFromList = obj["removed_from_list"].str(),
            ratedAt = obj["rated_at"].str(),
            playback = obj["playback"].str()
        )
    }

    // -------------------------------------------------------------------------
    // Sync All Items & Playback
    // -------------------------------------------------------------------------

    suspend fun getAllItems(
        accessToken: String,
        type: String? = null,
        status: String? = null,
        dateFrom: String? = null,
        extended: String = "full",
        episodeWatchedAt: Boolean = true,
        includeAllEpisodes: String? = "yes"
    ): SimklAllItemsPayload = withContext(Dispatchers.IO) {
        val path = buildString {
            append("/sync/all-items")
            if (!type.isNullOrBlank()) append("/$type")
            if (!status.isNullOrBlank()) append("/$status")
        }
        val query = linkedMapOf<String, String>()
        if (extended.isNotBlank()) query["extended"] = extended
        if (!dateFrom.isNullOrBlank()) query["date_from"] = dateFrom
        if (episodeWatchedAt && extended != "simkl_ids_only" && type != "movies") {
            query["episode_watched_at"] = "yes"
        }
        if (!includeAllEpisodes.isNullOrBlank() && extended != "simkl_ids_only" && type != "movies") {
            query["include_all_episodes"] = includeAllEpisodes
        }

        val raw = executeRawGet(path, queryParams = query, accessToken = accessToken)
        parseAllItemsPayload(raw)
    }

    suspend fun getAllActiveSimklIds(accessToken: String): Set<Long> = withContext(Dispatchers.IO) {
        val payload = getAllItems(
            accessToken = accessToken,
            type = null,
            extended = "simkl_ids_only",
            episodeWatchedAt = false,
            includeAllEpisodes = null
        )
        payload.activeSimklIds
    }

    suspend fun getPlayback(
        accessToken: String,
        type: String // "movies" or "episodes"
    ): List<SimklPlaybackEntity> = withContext(Dispatchers.IO) {
        val raw = executeRawGet("/sync/playback/$type", accessToken = accessToken)
        parsePlaybackList(raw, isMovies = type == "movies")
    }

    // -------------------------------------------------------------------------
    // Write Endpoints: Watchlist, History, Scrobble
    // -------------------------------------------------------------------------

    suspend fun addToList(
        accessToken: String,
        media: SimklMediaRef,
        status: SimklWatchlistStatus
    ): Boolean = withContext(Dispatchers.IO) {
        val listKey = if (media.vodType == VodType.MOVIE) "movies" else "shows"
        val payload = buildJsonObject {
            put(listKey, buildJsonArray {
                add(buildJsonObject {
                    put("to", status.apiKey)
                    put("title", media.title)
                    if (media.year > 0) put("year", media.year)
                    val ids = buildMediaIdsObject(media)
                    if (ids.isNotEmpty()) put("ids", ids)
                })
            })
        }
        executeJsonPost("/sync/add-to-list", payload.toString(), accessToken = accessToken)
        true
    }

    suspend fun markWatchedHistory(
        accessToken: String,
        media: SimklMediaRef,
        season: Int? = null,
        episode: Int? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val payload = buildHistoryPayload(media, season, episode)
        executeJsonPost("/sync/history", payload.toString(), accessToken = accessToken)
        true
    }

    suspend fun removeWatchedHistory(
        accessToken: String,
        media: SimklMediaRef,
        season: Int? = null,
        episode: Int? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val payload = buildHistoryPayload(media, season, episode)
        executeJsonPost("/sync/history/remove", payload.toString(), accessToken = accessToken)
        true
    }

    /**
     * Sends `/scrobble/start`, `/scrobble/pause`, or `/scrobble/stop`.
     * Per Simkl rules, HTTP 409 Conflict (`already_watched`) on stop is treated as a clean no-op success.
     */
    suspend fun scrobble(
        accessToken: String,
        action: String, // "start", "pause", "stop"
        media: SimklMediaRef,
        progressPercent: Double,
        season: Int? = null,
        episode: Int? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val clamped = progressPercent.coerceIn(0.0, 100.0)
        val payload = buildJsonObject {
            if (media.vodType == VodType.MOVIE) {
                put("movie", buildMediaObject(media))
            } else {
                put("show", buildMediaObject(media))
                put("episode", buildJsonObject {
                    if (season != null && season > 0) put("season", season)
                    if (episode != null && episode > 0) put("number", episode)
                })
            }
            put("progress", clamped)
        }
        executeJsonPost(
            path = "/scrobble/$action",
            bodyJson = payload.toString(),
            accessToken = accessToken,
            treatConflictAsSuccess = true
        )
        true
    }

    // -------------------------------------------------------------------------
    // Parsing Helpers
    // -------------------------------------------------------------------------

    internal fun parseAllItemsPayload(rawJson: String): SimklAllItemsPayload {
        if (rawJson.isBlank()) {
            return SimklAllItemsPayload(emptyList(), emptyList(), emptySet())
        }
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return SimklAllItemsPayload(emptyList(), emptyList(), emptySet())

        val watchlist = mutableListOf<SimklWatchlistEntity>()
        val watchedEpisodes = mutableListOf<SimklWatchedEpisodeEntity>()
        val activeIds = HashSet<Long>()

        fun parseBucket(arrayKey: String, itemKey: String, mediaType: String, simklType: String) {
            val arr = root[arrayKey] as? JsonArray ?: return
            arr.forEach { el ->
                val obj = el as? JsonObject ?: return@forEach
                val mediaObj = (obj[itemKey] as? JsonObject) ?: obj
                val idsObj = mediaObj["ids"] as? JsonObject
                val simklId = idsObj?.get("simkl").longOr(0L)
                    .takeIf { it > 0L }
                    ?: obj["simkl"].longOr(0L)
                    .takeIf { it > 0L }
                    ?: mediaObj["simkl"].longOr(0L)
                if (simklId <= 0L) return@forEach
                activeIds.add(simklId)

                val title = mediaObj["title"].str()
                val status = obj["status"].str().lowercase()
                if (title.isBlank() && status.isBlank()) {
                    // simkl_ids_only response — we only need the ID in activeIds
                    return@forEach
                }

                val year = mediaObj["year"].intOr(0)
                val slug = idsObj?.get("slug").str()
                val imdbId = idsObj?.get("imdb").str()
                val tmdbId = idsObj?.get("tmdb").str()
                val poster = mediaObj["poster"].str()
                val watchedCount = obj["watched_episodes_count"].intOr(0)
                val totalCount = obj["total_episodes_count"].intOr(0)
                val nextToWatch = obj["next_to_watch"].str()
                val lastWatchedAtMs = SimklTimestampParser.parseIsoUtcMs(obj["last_watched_at"].str())
                val updatedAtMs = maxOf(
                    lastWatchedAtMs,
                    SimklTimestampParser.parseIsoUtcMs(obj["added_to_watchlist_at"].str())
                )

                watchlist.add(
                    SimklWatchlistEntity(
                        simklId = simklId,
                        mediaType = mediaType,
                        simklType = simklType,
                        status = status.ifBlank { "plantowatch" },
                        title = title,
                        normalizedTitle = SimklLibraryMatcher.normalizeTitle(title),
                        year = year,
                        slug = slug,
                        imdbId = imdbId,
                        tmdbId = tmdbId,
                        posterPath = poster,
                        watchedEpisodesCount = watchedCount,
                        totalEpisodesCount = totalCount,
                        nextToWatch = nextToWatch,
                        lastWatchedAtMs = lastWatchedAtMs,
                        updatedAtMs = updatedAtMs
                    )
                )

                // Extract watched episodes for shows & anime
                val seasonsArr = obj["seasons"] as? JsonArray
                seasonsArr?.forEach { sEl ->
                    val sObj = sEl as? JsonObject ?: return@forEach
                    val seasonNum = sObj["number"].intOr(0)
                    val epsArr = sObj["episodes"] as? JsonArray ?: return@forEach
                    epsArr.forEach { eEl ->
                        val eObj = eEl as? JsonObject ?: return@forEach
                        val epNum = eObj["number"].intOr(0)
                        if (epNum <= 0) return@forEach
                        val watchedAt = SimklTimestampParser.parseIsoUtcMs(eObj["watched_at"].str())
                        watchedEpisodes.add(
                            SimklWatchedEpisodeEntity(
                                simklShowId = simklId,
                                season = if (seasonNum > 0) seasonNum else 1,
                                episode = epNum,
                                watchedAtMs = watchedAt
                            )
                        )
                    }
                }
            }
        }

        parseBucket("movies", "movie", VodType.MOVIE.name, "movie")
        parseBucket("shows", "show", VodType.SERIES.name, "show")
        parseBucket("anime", "show", VodType.SERIES.name, "anime")

        return SimklAllItemsPayload(
            watchlistItems = watchlist,
            watchedEpisodes = watchedEpisodes,
            activeSimklIds = activeIds
        )
    }

    internal fun parsePlaybackList(rawJson: String, isMovies: Boolean): List<SimklPlaybackEntity> {
        if (rawJson.isBlank()) return emptyList()
        val arr = runCatching { json.parseToJsonElement(rawJson) as? JsonArray }.getOrNull()
            ?: return emptyList()

        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val playbackId = obj["id"].longOr(0L)
            val progress = obj["progress"].doubleOr(0.0)
            val pausedAtMs = SimklTimestampParser.parseIsoUtcMs(obj["paused_at"].str())
            val typeStr = obj["type"].str().lowercase()
            val treatAsMovie = typeStr == "movie" || (typeStr.isBlank() && isMovies)

            if (treatAsMovie) {
                val movieObj = obj["movie"] as? JsonObject ?: return@mapNotNull null
                val ids = movieObj["ids"] as? JsonObject
                val simklId = ids?.get("simkl").longOr(0L)
                val title = movieObj["title"].str()
                if (title.isBlank() && simklId <= 0L) return@mapNotNull null
                val keyId = if (playbackId > 0L) playbackId else (simklId * 31L + 1L)
                SimklPlaybackEntity(
                    playbackId = keyId,
                    mediaType = "MOVIE",
                    simklId = simklId,
                    title = title,
                    normalizedTitle = SimklLibraryMatcher.normalizeTitle(title),
                    year = movieObj["year"].intOr(0),
                    imdbId = ids?.get("imdb").str(),
                    tmdbId = ids?.get("tmdb").str(),
                    season = 0,
                    episode = 0,
                    progressPercent = progress,
                    pausedAtMs = pausedAtMs
                )
            } else {
                val showObj = obj["show"] as? JsonObject ?: return@mapNotNull null
                val epObj = obj["episode"] as? JsonObject ?: return@mapNotNull null
                val ids = showObj["ids"] as? JsonObject
                val simklId = ids?.get("simkl").longOr(0L)
                val title = showObj["title"].str()
                val season = epObj["season"].intOr(1)
                val episode = epObj["episode"].intOr(epObj["number"].intOr(0))
                if ((title.isBlank() && simklId <= 0L) || episode <= 0) return@mapNotNull null
                val keyId = if (playbackId > 0L) playbackId else (simklId * 10000L + season * 100L + episode)
                SimklPlaybackEntity(
                    playbackId = keyId,
                    mediaType = "EPISODE",
                    simklId = simklId,
                    title = title,
                    normalizedTitle = SimklLibraryMatcher.normalizeTitle(title),
                    year = showObj["year"].intOr(0),
                    imdbId = ids?.get("imdb").str(),
                    tmdbId = ids?.get("tmdb").str(),
                    season = season,
                    episode = episode,
                    progressPercent = progress,
                    pausedAtMs = pausedAtMs
                )
            }
        }
    }

    private fun buildMediaIdsObject(media: SimklMediaRef): JsonObject = buildJsonObject {
        if (media.simklId > 0L) put("simkl", media.simklId)
        if (media.imdbId.isNotBlank()) put("imdb", media.imdbId.trim())
        val tmdbNum = media.tmdbId.trim().toLongOrNull()
        if (tmdbNum != null && tmdbNum > 0L) {
            put("tmdb", tmdbNum)
        } else if (media.tmdbId.isNotBlank()) {
            put("tmdb", media.tmdbId.trim())
        }
    }

    private fun buildMediaObject(media: SimklMediaRef): JsonObject = buildJsonObject {
        if (media.title.isNotBlank()) put("title", media.title)
        if (media.year > 0) put("year", media.year)
        val ids = buildMediaIdsObject(media)
        if (ids.isNotEmpty()) put("ids", ids)
    }

    private fun buildHistoryPayload(
        media: SimklMediaRef,
        season: Int?,
        episode: Int?
    ): JsonObject {
        return if (media.vodType == VodType.MOVIE) {
            buildJsonObject {
                put("movies", buildJsonArray {
                    add(buildMediaObject(media))
                })
            }
        } else {
            buildJsonObject {
                put("shows", buildJsonArray {
                    add(buildJsonObject {
                        if (media.title.isNotBlank()) put("title", media.title)
                        if (media.year > 0) put("year", media.year)
                        val ids = buildMediaIdsObject(media)
                        if (ids.isNotEmpty()) put("ids", ids)
                        if (season != null && season > 0 && episode != null && episode > 0) {
                            put("seasons", buildJsonArray {
                                add(buildJsonObject {
                                    put("number", season)
                                    put("episodes", buildJsonArray {
                                        add(buildJsonObject {
                                            put("number", episode)
                                        })
                                    })
                                })
                            })
                        }
                    })
                })
            }
        }
    }

    // -------------------------------------------------------------------------
    // Core HTTP Execution with Required Params, Headers & Backoff
    // -------------------------------------------------------------------------

    private fun buildUrl(path: String, queryParams: Map<String, String> = emptyMap()): String {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        val builder = "$cleanBase$cleanPath".toHttpUrl().newBuilder()
            .addQueryParameter("client_id", clientId)
            .addQueryParameter("app-name", appName)
            .addQueryParameter("app-version", appVersion)
        queryParams.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    private suspend fun executeRawGet(
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        accessToken: String?
    ): String {
        val url = buildUrl(path, queryParams)
        return executeWithBackoff {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .get()
            if (!accessToken.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $accessToken")
            }
            reqBuilder.build()
        }
    }

    private suspend fun executeJsonGet(
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        accessToken: String?
    ): JsonObject {
        val raw = executeRawGet(path, queryParams, accessToken)
        return json.parseToJsonElement(raw).jsonObject
    }

    private suspend fun executeJsonPost(
        path: String,
        bodyJson: String,
        accessToken: String?,
        treatConflictAsSuccess: Boolean = false
    ): JsonObject {
        val url = buildUrl(path)
        val raw = executeWithBackoff(treatConflictAsSuccess = treatConflictAsSuccess) {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .post(bodyJson.toRequestBody(jsonMediaType))
            if (!accessToken.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $accessToken")
            }
            reqBuilder.build()
        }
        return runCatching { json.parseToJsonElement(raw).jsonObject }.getOrElse { JsonObject(emptyMap()) }
    }

    private suspend fun executeWithBackoff(
        treatConflictAsSuccess: Boolean = false,
        requestFactory: () -> Request
    ): String {
        var attempt = 0
        var backoffMs = 800L
        while (true) {
            attempt++
            val request = requestFactory()
            try {
                okHttpClient.newCall(request).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) return raw
                    if (resp.code == 409 && treatConflictAsSuccess) return raw
                    if (resp.code == 401) {
                        throw SimklUnauthorizedException("Simkl returned HTTP 401: $raw")
                    }
                    if (resp.code == 400) {
                        if (raw.contains("max_items", ignoreCase = true)) {
                            throw SimklMaxItemsException("Simkl max_items limit reached")
                        }
                        if (raw.contains("rate_limit", ignoreCase = true)) {
                            if (attempt < MAX_RETRIES) {
                                delay(backoffMs)
                                backoffMs *= 2
                                return@use
                            }
                            throw SimklRateLimitException("Simkl write rate limit active")
                        }
                    }
                    if ((resp.code == 429 || resp.code in 500..599) && attempt < MAX_RETRIES) {
                        val retryAfterSec = resp.header("Retry-After")?.toLongOrNull()
                        val waitMs = if (retryAfterSec != null && retryAfterSec in 1..30) {
                            retryAfterSec * 1000L
                        } else {
                            backoffMs
                        }
                        delay(waitMs)
                        backoffMs *= 2
                        return@use
                    }
                    throw IOException("Simkl HTTP ${resp.code}: ${raw.take(240)}")
                }
            } catch (e: SimklUnauthorizedException) {
                throw e
            } catch (e: SimklMaxItemsException) {
                throw e
            } catch (e: IOException) {
                if (attempt >= MAX_RETRIES) throw e
                delay(backoffMs)
                backoffMs *= 2
            }
        }
    }

    private fun JsonElement?.str(): String =
        (this as? JsonPrimitive)?.contentOrNull?.takeUnless { it == "null" }.orEmpty()

    private fun JsonElement?.intOr(default: Int): Int =
        (this as? JsonPrimitive)?.intOrNull ?: str().toIntOrNull() ?: default

    private fun JsonElement?.longOr(default: Long): Long =
        (this as? JsonPrimitive)?.longOrNull ?: str().toLongOrNull() ?: default

    private fun JsonElement?.doubleOr(default: Double): Double =
        (this as? JsonPrimitive)?.doubleOrNull ?: str().toDoubleOrNull() ?: default

    companion object {
        private const val MAX_RETRIES = 3
    }
}
