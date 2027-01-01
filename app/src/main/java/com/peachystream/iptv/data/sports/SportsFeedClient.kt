package com.peachystream.iptv.data.sports

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Fetches live & scheduled sporting events along with their TV/streaming broadcast networks
 * from public ESPN scoreboard JSON feeds across major leagues.
 */
class SportsFeedClient(private val okHttpClient: OkHttpClient) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun fetchAllLeagues(
        leagues: List<SportsLeague> = SportsLeague.entries.filter { it.espnPath != null }
    ): List<SportGame> = withContext(Dispatchers.IO) {
        coroutineScope {
            leagues.map { league ->
                async {
                    runCatching { fetchLeagueScoreboard(league) }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }
    }

    suspend fun fetchLeagueScoreboard(
        league: SportsLeague,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<SportGame> = withContext(Dispatchers.IO) {
        val path = league.espnPath ?: return@withContext emptyList()
        val baseUrl = "https://site.api.espn.com/apis/site/v2/sports/$path/scoreboard"
        val singleDates = SportsDateWindow.espnSingleDateParams(nowMs, timeZone)

        val perDayGames = coroutineScope {
            singleDates.map { dateStr ->
                async {
                    fetchAndParseUrl("$baseUrl?dates=$dateStr", league, nowMs, timeZone)
                }
            }.awaitAll().flatten()
        }
        val rawGames = if (perDayGames.isNotEmpty()) {
            perDayGames
        } else {
            fetchAndParseUrl(baseUrl, league, nowMs, timeZone)
        }

        rawGames
            .filter { game ->
                SportsDateWindow.isWithinAllowedWindow(game.startTimeMs, nowMs, timeZone) ||
                    game.status == GameStatus.LIVE
            }
            .sortedBy {
                when (it.status) {
                    GameStatus.LIVE -> 0
                    GameStatus.FINAL -> 1
                    GameStatus.UPCOMING -> 2
                }
            }
            .distinctBy { it.id }
    }

    private fun fetchAndParseUrl(
        url: String,
        league: SportsLeague,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<SportGame> {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "PeachyStream/1.0 (Android)")
            .build()

        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return emptyList()
                parseEspnScoreboardJson(body, league, nowMs, timeZone)
            }
        }.getOrDefault(emptyList())
    }

    fun parseEspnScoreboardJson(
        rawJson: String,
        league: SportsLeague,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<SportGame> {
        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return emptyList()
        val events = root["events"] as? JsonArray ?: return emptyList()

        val games = mutableListOf<SportGame>()
        for (eventEl in events) {
            val eventObj = eventEl as? JsonObject ?: continue
            val eventId = eventObj["id"].str()
            val eventName = eventObj["name"].str()
            val eventDateMs = parseIsoDate(eventObj["date"].str())

            val competitions = eventObj["competitions"] as? JsonArray ?: continue
            val comp = competitions.firstOrNull() as? JsonObject ?: continue

            val competitors = comp["competitors"] as? JsonArray ?: emptyList<JsonElement>()
            val homeComp = competitors.mapNotNull { it as? JsonObject }
                .firstOrNull { it["homeAway"].str().equals("home", ignoreCase = true) }
                ?: competitors.getOrNull(0) as? JsonObject
            val awayComp = competitors.mapNotNull { it as? JsonObject }
                .firstOrNull { it["homeAway"].str().equals("away", ignoreCase = true) }
                ?: competitors.getOrNull(1) as? JsonObject

            val homeTeamObj = homeComp?.get("team") as? JsonObject
            val awayTeamObj = awayComp?.get("team") as? JsonObject

            val homeName = homeTeamObj?.get("shortDisplayName").str()
                .ifBlank { homeTeamObj?.get("displayName").str() }
                .ifBlank { eventName.substringAfter(" at ", "").ifBlank { eventName } }
            val awayName = awayTeamObj?.get("shortDisplayName").str()
                .ifBlank { awayTeamObj?.get("displayName").str() }
                .ifBlank { eventName.substringBefore(" at ", "") }

            val homeFullName = homeTeamObj?.get("displayName").str().ifBlank { homeName }
            val awayFullName = awayTeamObj?.get("displayName").str().ifBlank { awayName }
            val homeLocation = homeTeamObj?.get("location").str()
            val awayLocation = awayTeamObj?.get("location").str()

            val homeAbbr = homeTeamObj?.get("abbreviation").str().ifBlank { homeName.take(3).uppercase() }
            val awayAbbr = awayTeamObj?.get("abbreviation").str().ifBlank { awayName.take(3).uppercase() }

            val homeLogo = homeTeamObj?.get("logo").str().takeIf { it.isNotBlank() }
            val awayLogo = awayTeamObj?.get("logo").str().takeIf { it.isNotBlank() }

            val homeScore = homeComp?.get("score").str()
            val awayScore = awayComp?.get("score").str()

            val statusObj = (comp["status"] as? JsonObject) ?: (eventObj["status"] as? JsonObject)
            val statusType = statusObj?.get("type") as? JsonObject
            val stateStr = statusType?.get("state").str().lowercase()
            val statusDetail = statusType?.get("shortDetail").str()
                .ifBlank { statusType?.get("detail").str() }
                .ifBlank { statusType?.get("description").str() }

            val status = when (stateStr) {
                "in" -> GameStatus.LIVE
                "post" -> GameStatus.FINAL
                else -> GameStatus.UPCOMING
            }

            // ESPN's shortDetail hardcodes EST for scheduled games; format UPCOMING games in user's local timezone!
            val resolvedStatusDetail = when (status) {
                GameStatus.UPCOMING -> formatLocalGameTime(eventDateMs, nowMs, timeZone)
                GameStatus.LIVE -> statusDetail.ifBlank { "LIVE" }
                GameStatus.FINAL -> statusDetail.ifBlank { "Final" }
            }

            val venueObj = comp["venue"] as? JsonObject
            val venue = venueObj?.get("fullName").str()

            val broadcasts = extractBroadcastNetworks(comp)

            games.add(
                SportGame(
                    id = "${league.name}_$eventId",
                    league = league,
                    title = eventName.ifBlank { "$awayName vs $homeName" },
                    awayTeam = awayName.ifBlank { eventName },
                    homeTeam = homeName,
                    awayAbbr = awayAbbr,
                    homeAbbr = homeAbbr,
                    awayFullName = awayFullName,
                    homeFullName = homeFullName,
                    awayLocation = awayLocation,
                    homeLocation = homeLocation,
                    awayLogoUrl = awayLogo,
                    homeLogoUrl = homeLogo,
                    awayScore = if (status == GameStatus.UPCOMING) "" else awayScore,
                    homeScore = if (status == GameStatus.UPCOMING) "" else homeScore,
                    status = status,
                    statusDetail = resolvedStatusDetail,
                    startTimeMs = eventDateMs,
                    venue = venue,
                    broadcastNetworks = broadcasts,
                    source = SportEventSource.PUBLIC_FEED
                )
            )
        }
        return games
    }

    fun formatLocalGameTime(
        epochMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val timeFmt = SimpleDateFormat("h:mm a", Locale.US).apply { this.timeZone = timeZone }
        val timePart = timeFmt.format(java.util.Date(epochMs))

        return when (SportsDateWindow.dayOffsetForTimestamp(epochMs, nowMs, timeZone)) {
            -1 -> "Yesterday • $timePart"
            0 -> "Today • $timePart"
            1 -> "Tomorrow • $timePart"
            else -> {
                val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.US).apply { this.timeZone = timeZone }
                "${dateFmt.format(java.util.Date(epochMs))} • $timePart"
            }
        }
    }

    private fun extractBroadcastNetworks(comp: JsonObject): List<String> {
        val networks = linkedSetOf<String>()

        // Standard broadcasts array: [{ "market": "national", "names": ["ESPN", "ABC"] }]
        (comp["broadcasts"] as? JsonArray)?.forEach { bEl ->
            val bObj = bEl as? JsonObject ?: return@forEach
            (bObj["names"] as? JsonArray)?.forEach { nameEl ->
                val name = nameEl.str().trim()
                if (name.isNotBlank()) networks.add(name)
            }
        }

        // geoBroadcasts array: [{ "media": { "shortName": "TNT" } }]
        (comp["geoBroadcasts"] as? JsonArray)?.forEach { gEl ->
            val gObj = gEl as? JsonObject ?: return@forEach
            val media = gObj["media"] as? JsonObject
            val shortName = media?.get("shortName").str().trim()
            if (shortName.isNotBlank()) networks.add(shortName)
        }

        // Single string summary fallback: "ESPN/ABC"
        val broadcastText = comp["broadcast"].str()
        if (broadcastText.isNotBlank()) {
            broadcastText.split("/", ",", "•").map { it.trim() }
                .filter { it.isNotBlank() }
                .forEach { networks.add(it) }
        }

        return networks.toList()
    }

    private fun parseIsoDate(raw: String): Long {
        if (raw.isBlank()) return System.currentTimeMillis()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"
        )
        for (fmt in formats) {
            try {
                val sdf = SimpleDateFormat(fmt, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(raw)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next
            }
        }
        return System.currentTimeMillis()
    }

    private fun JsonElement?.str(): String {
        return (this as? JsonPrimitive)?.contentOrNull?.takeUnless { it == "null" }.orEmpty()
    }
}
