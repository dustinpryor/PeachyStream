package com.peachystream.iptv.data.simkl

import com.peachystream.iptv.data.local.SimklPlaybackEntity
import com.peachystream.iptv.data.local.SimklPreferences
import com.peachystream.iptv.data.local.SimklWatchedEpisodeEntity
import com.peachystream.iptv.data.local.SimklWatchlistEntity
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class SimklClientAndSyncTest {

    private class InMemorySessionStore(initial: SimklPreferences = SimklPreferences()) : SimklSessionStore {
        private val state = MutableStateFlow(initial)
        override val simklPreferences: Flow<SimklPreferences> = state
        override suspend fun getPreferences(): SimklPreferences = state.value
        override suspend fun saveAuth(accessToken: String, refreshToken: String, tokenExpiresAtMs: Long) {
            state.value = state.value.copy(
                accessToken = accessToken,
                refreshToken = if (refreshToken.isNotBlank()) refreshToken else state.value.refreshToken,
                tokenExpiresAtMs = tokenExpiresAtMs
            )
        }
        override suspend fun setUserProfile(username: String, accountType: String) {
            state.value = state.value.copy(username = username, accountType = accountType)
        }
        override suspend fun setScrobbleEnabled(enabled: Boolean) {
            state.value = state.value.copy(scrobbleEnabled = enabled)
        }
        override suspend fun setSyncState(activitiesSnapshotJson: String, lastSyncAtMs: Long) {
            state.value = state.value.copy(
                activitiesSnapshotJson = activitiesSnapshotJson,
                lastSyncAtMs = lastSyncAtMs
            )
        }
        override suspend fun clearSession() {
            state.value = SimklPreferences(scrobbleEnabled = state.value.scrobbleEnabled)
        }
    }

    private class InMemoryCacheStore : SimklCacheStore {
        private val watchlist = MutableStateFlow<List<SimklWatchlistEntity>>(emptyList())
        private val episodes = MutableStateFlow<List<SimklWatchedEpisodeEntity>>(emptyList())
        private val playbacks = MutableStateFlow<List<SimklPlaybackEntity>>(emptyList())

        override fun observeWatchlist(): Flow<List<SimklWatchlistEntity>> = watchlist
        override fun observeAllWatchedEpisodes(): Flow<List<SimklWatchedEpisodeEntity>> = episodes
        override fun observePlaybacks(): Flow<List<SimklPlaybackEntity>> = playbacks
        override suspend fun getWatchlistSnapshot(): List<SimklWatchlistEntity> = watchlist.value
        override suspend fun getAllWatchlistSimklIds(): List<Long> = watchlist.value.map { it.simklId }
        override suspend fun upsertWatchlistItems(items: List<SimklWatchlistEntity>) {
            val map = watchlist.value.associateBy { it.simklId }.toMutableMap()
            items.forEach { map[it.simklId] = it }
            watchlist.value = map.values.toList()
        }
        override suspend fun deleteWatchlistByIds(simklIds: List<Long>) {
            val toRemove = simklIds.toSet()
            watchlist.value = watchlist.value.filterNot { it.simklId in toRemove }
            episodes.value = episodes.value.filterNot { it.simklShowId in toRemove }
        }
        override suspend fun upsertWatchedEpisodes(eps: List<SimklWatchedEpisodeEntity>) {
            val map = episodes.value.associateBy { Triple(it.simklShowId, it.season, it.episode) }.toMutableMap()
            eps.forEach { map[Triple(it.simklShowId, it.season, it.episode)] = it }
            episodes.value = map.values.toList()
        }
        override suspend fun upsertWatchedEpisode(episode: SimklWatchedEpisodeEntity) =
            upsertWatchedEpisodes(listOf(episode))
        override suspend fun deleteWatchedEpisode(simklShowId: Long, season: Int, episode: Int) {
            episodes.value = episodes.value.filterNot {
                it.simklShowId == simklShowId && it.season == season && it.episode == episode
            }
        }
        override suspend fun deleteWatchedEpisodesForShows(simklShowIds: List<Long>) {
            val toRemove = simklShowIds.toSet()
            episodes.value = episodes.value.filterNot { it.simklShowId in toRemove }
        }
        override suspend fun replacePlaybacks(mediaType: String, items: List<SimklPlaybackEntity>) {
            playbacks.value = playbacks.value.filterNot { it.mediaType == mediaType } + items
        }
        override suspend fun getPlaybacksSnapshot(): List<SimklPlaybackEntity> = playbacks.value
        override suspend fun clearAll() {
            watchlist.value = emptyList()
            episodes.value = emptyList()
            playbacks.value = emptyList()
        }
    }

    private fun mockOkHttp(handler: (Request) -> Pair<Int, String>): Pair<OkHttpClient, CopyOnWriteArrayList<Request>> {
        val captured = CopyOnWriteArrayList<Request>()
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                captured.add(req)
                val (code, body) = handler(req)
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code in 200..299) "OK" else "ERR")
                    .body(body.toResponseBody("application/json; charset=utf-8".toMediaType()))
                    .build()
            })
            .build()
        return client to captured
    }

    @Test
    fun deviceAuthFlow_sendsRequiredParamsHeadersAndSavesTokens() = runBlocking {
        var pollCount = 0
        val (http, requests) = mockOkHttp { req ->
            when {
                req.url.encodedPath == "/oauth2/device" -> 200 to """
                    {
                      "device_code": "dev-123",
                      "user_code": "ABCD-EFGH",
                      "verification_uri": "https://simkl.com/pin",
                      "verification_uri_complete": "https://simkl.com/pin?user_code=ABCD-EFGH",
                      "expires_in": 900,
                      "interval": 5
                    }
                """.trimIndent()
                req.url.encodedPath == "/oauth2/token" -> {
                    pollCount++
                    if (pollCount == 1) {
                        400 to """{"error":"authorization_pending"}"""
                    } else {
                        200 to """{"access_token":"tok-abc","refresh_token":"ref-xyz","expires_in":604800,"scope":"media:read media:write"}"""
                    }
                }
                req.url.encodedPath == "/users/settings" -> 200 to """
                    {"user":{"name":"PeachFan"},"account":{"id":42,"type":"vip"}}
                """.trimIndent()
                else -> 404 to "{}"
            }
        }

        val api = SimklApiClient(http, clientId = "test-cid", appVersion = "1.0.22")
        val session = InMemorySessionStore()
        val cache = InMemoryCacheStore()
        val manager = SimklSyncManager(api, session, cache, clockMs = { 1_000_000L })

        val device = manager.startDeviceAuth().getOrThrow()
        assertEquals("ABCD-EFGH", device.userCode)
        assertEquals("https://simkl.com/pin?user_code=ABCD-EFGH", device.verificationUriComplete)

        assertTrue(manager.pollDeviceAuth("dev-123") is SimklTokenPollResult.Pending)
        val approved = manager.pollDeviceAuth("dev-123")
        assertTrue(approved is SimklTokenPollResult.Approved)

        val saved = session.getPreferences()
        assertTrue(saved.isConnected)
        assertEquals("tok-abc", saved.accessToken)
        assertEquals("ref-xyz", saved.refreshToken)
        assertEquals("PeachFan", saved.username)

        // Verify required Simkl query params and User-Agent on EVERY request
        assertTrue(requests.isNotEmpty())
        requests.forEach { req ->
            assertEquals("test-cid", req.url.queryParameter("client_id"))
            assertEquals("peachystream", req.url.queryParameter("app-name"))
            assertEquals("1.0.22", req.url.queryParameter("app-version"))
            assertEquals("peachystream/1.0.22", req.header("User-Agent"))
        }
    }

    @Test
    fun twoPhaseSync_initialThenNoOpThenDeltaAndRemovalDiff() = runBlocking {
        var activitiesAll = "2027-01-01T10:00:00Z"
        var moviesCompleted = "2027-01-01T10:00:00Z"
        var showsRemoved = ""
        val (http, requests) = mockOkHttp { req ->
            val path = req.url.encodedPath
            val extended = req.url.queryParameter("extended")
            val dateFrom = req.url.queryParameter("date_from")
            when {
                path == "/sync/activities" -> 200 to """
                    {
                      "all": "$activitiesAll",
                      "settings": {"all": "2027-01-01T09:00:00Z"},
                      "tv_shows": {"all": "2027-01-01T10:00:00Z", "watching": "2027-01-01T10:00:00Z", "removed_from_list": "$showsRemoved", "playback": "2027-01-01T09:50:00Z"},
                      "anime": {"all": "2027-01-01T09:00:00Z"},
                      "movies": {"all": "$moviesCompleted", "completed": "$moviesCompleted", "playback": "2027-01-01T09:55:00Z"}
                    }
                """.trimIndent()
                path == "/sync/all-items/shows" -> 200 to """
                    {
                      "shows": [
                        {
                          "status": "watching",
                          "last_watched_at": "2027-01-01T09:40:00Z",
                          "watched_episodes_count": 2,
                          "total_episodes_count": 10,
                          "next_to_watch": "S01E03",
                          "show": {"title": "Severance", "year": 2022, "ids": {"simkl": 101, "slug": "severance", "imdb": "tt11280740", "tmdb": "95396"}},
                          "seasons": [{"number": 1, "episodes": [{"number": 1, "watched_at": "2027-01-01T08:00:00Z"}, {"number": 2, "watched_at": "2027-01-01T09:40:00Z"}]}]
                        }
                      ]
                    }
                """.trimIndent()
                path == "/sync/all-items/movies" -> 200 to """
                    {
                      "movies": [
                        {
                          "status": "plantowatch",
                          "added_to_watchlist_at": "2027-01-01T07:00:00Z",
                          "movie": {"title": "Dune: Part Two", "year": 2024, "ids": {"simkl": 202, "slug": "dune-part-two", "imdb": "tt15239678", "tmdb": "693134"}}
                        }
                      ]
                    }
                """.trimIndent()
                path == "/sync/all-items/anime" -> 200 to """{"anime": []}"""
                path == "/sync/playback/movies" -> 200 to """
                    [{"id": 9001, "progress": 42.5, "paused_at": "2027-01-01T09:55:00Z", "type": "movie", "movie": {"title": "Dune: Part Two", "year": 2024, "ids": {"simkl": 202}}}]
                """.trimIndent()
                path == "/sync/playback/episodes" -> 200 to "[]"
                path == "/sync/all-items" && extended == "simkl_ids_only" -> 200 to """
                    {"movies": [{"movie": {"ids": {"simkl": 202}}}], "shows": []}
                """.trimIndent()
                path == "/sync/all-items" && !dateFrom.isNullOrBlank() -> 200 to """
                    {
                      "movies": [
                        {
                          "status": "completed",
                          "last_watched_at": "2027-01-01T11:00:00Z",
                          "movie": {"title": "Dune: Part Two", "year": 2024, "ids": {"simkl": 202, "slug": "dune-part-two", "imdb": "tt15239678", "tmdb": "693134"}}
                        }
                      ]
                    }
                """.trimIndent()
                else -> 404 to "{}"
            }
        }

        var nowMs = 10_000_000L
        val session = InMemorySessionStore(
            SimklPreferences(
                accessToken = "tok-1",
                refreshToken = "ref-1",
                tokenExpiresAtMs = nowMs + 86_400_000L,
                username = "PeachFan"
            )
        )
        val cache = InMemoryCacheStore()
        val manager = SimklSyncManager(SimklApiClient(http), session, cache, clockMs = { nowMs })

        // Phase 1: Initial full sync
        val first = manager.syncIfDue(force = true).getOrThrow()
        assertTrue(first.synced)
        assertFalse(first.skippedBecauseUpToDate)
        assertEquals(2, first.watchlistCount)
        assertEquals(1, first.playbackCount)

        // Phase 2a: Unchanged activities -> only /sync/activities called (0 follow-up requests!)
        requests.clear()
        val second = manager.syncIfDue(force = true).getOrThrow()
        assertTrue(second.skippedBecauseUpToDate)
        assertEquals(1, requests.size)
        assertEquals("/sync/activities", requests.first().url.encodedPath)

        // Phase 2b: Movie completed + show removed -> delta fetch with date_from + simkl_ids_only deletion diff
        requests.clear()
        activitiesAll = "2027-01-01T11:00:00Z"
        moviesCompleted = "2027-01-01T11:00:00Z"
        showsRemoved = "2027-01-01T11:00:00Z"
        val third = manager.syncIfDue(force = true).getOrThrow()
        assertTrue(third.synced)
        assertFalse(third.skippedBecauseUpToDate)
        // Show 101 was pruned, Movie 202 updated to completed
        val finalItems = cache.getWatchlistSnapshot()
        assertEquals(1, finalItems.size)
        assertEquals(202L, finalItems.first().simklId)
        assertEquals("completed", finalItems.first().status)
        assertTrue(requests.any { it.url.queryParameter("date_from") == "2027-01-01T10:00:00Z" })
        assertTrue(requests.any { it.url.queryParameter("extended") == "simkl_ids_only" })
    }

    @Test
    fun tokenRefreshOn401AndScrobble409TreatedAsSuccess() = runBlocking {
        var firstCall = true
        val (http, requests) = mockOkHttp { req ->
            when (req.url.encodedPath) {
                "/oauth2/token" -> 200 to """{"access_token":"tok-new","refresh_token":"ref-new","expires_in":604800}"""
                "/scrobble/stop" -> {
                    if (firstCall && req.header("Authorization") == "Bearer tok-old") {
                        firstCall = false
                        401 to """{"error":"invalid_token"}"""
                    } else {
                        409 to """{"error":"already_watched"}"""
                    }
                }
                else -> 200 to "{}"
            }
        }
        val session = InMemorySessionStore(
            SimklPreferences(
                accessToken = "tok-old",
                refreshToken = "ref-old",
                tokenExpiresAtMs = Long.MAX_VALUE,
                scrobbleEnabled = true
            )
        )
        val manager = SimklSyncManager(SimklApiClient(http), session, InMemoryCacheStore())
        val ok = manager.scrobblePlaybackEvent(
            action = "stop",
            rawTitle = "US | Dune: Part Two (2024) [4K]",
            yearHint = "2024",
            isSeries = false,
            season = 0,
            episode = 0,
            positionMs = 90_000L,
            durationMs = 100_000L
        )
        assertTrue(ok)
        assertEquals("tok-new", session.getPreferences().accessToken)
        assertEquals("ref-new", session.getPreferences().refreshToken)
        assertTrue(requests.any { it.url.encodedPath == "/oauth2/token" })
    }

    @Test
    fun scrobbleIsNoOpWhenDisconnectedOrDisabled() = runBlocking {
        val (http, requests) = mockOkHttp { 200 to "{}" }
        val disconnected = SimklSyncManager(SimklApiClient(http), InMemorySessionStore(), InMemoryCacheStore())
        assertFalse(
            disconnected.scrobblePlaybackEvent("start", "Inception", "2010", false, 0, 0, 5_000L, 100_000L)
        )
        assertTrue(requests.isEmpty())

        val disabledSession = InMemorySessionStore(
            SimklPreferences(accessToken = "tok", scrobbleEnabled = false)
        )
        val disabled = SimklSyncManager(SimklApiClient(http), disabledSession, InMemoryCacheStore())
        assertFalse(
            disabled.scrobblePlaybackEvent("start", "Inception", "2010", false, 0, 0, 5_000L, 100_000L)
        )
        assertTrue(requests.isEmpty())
    }

    @Test
    fun libraryMatcher_matchesNoisyIptvTitleAndEnforcesNewestProgressWins() {
        val watchlist = listOf(
            SimklWatchlistEntity(
                simklId = 202L,
                mediaType = VodType.MOVIE.name,
                simklType = "movie",
                status = "plantowatch",
                title = "Dune: Part Two",
                normalizedTitle = SimklLibraryMatcher.normalizeTitle("Dune: Part Two"),
                year = 2024,
                imdbId = "tt15239678",
                tmdbId = "693134"
            ),
            SimklWatchlistEntity(
                simklId = 303L,
                mediaType = VodType.SERIES.name,
                simklType = "show",
                status = "watching",
                title = "Severance",
                normalizedTitle = SimklLibraryMatcher.normalizeTitle("Severance"),
                year = 2022,
                watchedEpisodesCount = 10,
                totalEpisodesCount = 10,
                nextToWatch = ""
            )
        )

        val noisyMovie = VodItemEntity(
            id = 5,
            profileId = 1,
            vodType = VodType.MOVIE.name,
            name = "US | 4K | Dune: Part Two (2024) [HDR]",
            releaseYear = "2024"
        )
        val matched = SimklLibraryMatcher.matchVodToWatchlist(noisyMovie, watchlist)
        assertNotNull(matched)
        assertEquals(202L, matched?.simklId)

        // Caught-up show (watching with nextToWatch == "" and watched == total) should be hidden from active shelf
        assertTrue(SimklLibraryMatcher.isActiveShelfEntry(watchlist[0]))
        assertFalse(SimklLibraryMatcher.isActiveShelfEntry(watchlist[1]))

        // Newest progress wins: Simkl newer -> picks Simkl (50% of 100m = 50m)
        val simklWins = SimklLibraryMatcher.resolveNewestProgress(
            localPositionMs = 10 * 60_000L,
            localDurationMs = 100 * 60_000L,
            localLastWatchedAtMs = 1_000L,
            simklProgressPercent = 50.0,
            simklPausedAtMs = 2_000L
        )
        assertEquals(SimklProgressResolution.Source.SIMKL, simklWins.source)
        assertEquals(50 * 60_000L, simklWins.resumePositionMs)

        // Newest progress wins: Local newer -> keeps local (35m)
        val localWins = SimklLibraryMatcher.resolveNewestProgress(
            localPositionMs = 35 * 60_000L,
            localDurationMs = 100 * 60_000L,
            localLastWatchedAtMs = 5_000L,
            simklProgressPercent = 50.0,
            simklPausedAtMs = 2_000L
        )
        assertEquals(SimklProgressResolution.Source.LOCAL, localWins.source)
        assertEquals(35 * 60_000L, localWins.resumePositionMs)

        // Simkl attribution URL builder
        assertEquals("https://simkl.com/movies/202/dune-part-two", SimklConfig.simklWebUrl("movie", 202L, "dune-part-two"))
        assertEquals("https://simkl.com/tv/101/severance", SimklConfig.simklWebUrl("show", 101L, "severance"))
        assertEquals("https://simkl.com/anime/99/frieren", SimklConfig.simklWebUrl("anime", 99L, "frieren"))
    }

    @Test
    fun disconnectRevokesTokenAndClearsSimklCache() = runBlocking {
        val (http, requests) = mockOkHttp { 200 to "{}" }
        val session = InMemorySessionStore(
            SimklPreferences(accessToken = "tok-1", refreshToken = "ref-1", username = "PeachFan")
        )
        val cache = InMemoryCacheStore()
        cache.upsertWatchlistItems(
            listOf(
                SimklWatchlistEntity(
                    simklId = 202L,
                    mediaType = VodType.MOVIE.name,
                    simklType = "movie",
                    status = "plantowatch",
                    title = "Dune: Part Two",
                    normalizedTitle = "dune part two"
                )
            )
        )
        val manager = SimklSyncManager(SimklApiClient(http), session, cache)
        manager.disconnect().getOrThrow()

        assertFalse(session.getPreferences().isConnected)
        assertTrue(cache.getWatchlistSnapshot().isEmpty())
        assertTrue(requests.any { it.url.encodedPath == "/oauth2/revoke" })
        assertNull(SimklLibraryMatcher.matchVodToWatchlist(
            VodItemEntity(profileId = 1, vodType = VodType.MOVIE.name, name = "Dune: Part Two"),
            cache.getWatchlistSnapshot()
        ))
    }
}
