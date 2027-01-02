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

    private data class CachedStandings(
        val fetchedAtMs: Long,
        val groups: List<SportStandingGroup>
    )

    private val standingsCache = java.util.concurrent.ConcurrentHashMap<SportsLeague, CachedStandings>()

    suspend fun fetchGameDetails(game: SportGame): SportGameDetails = withContext(Dispatchers.IO) {
        val path = game.league.espnPath
        val eventId = game.espnEventId()
        coroutineScope {
            val summaryDeferred = async {
                if (path != null && eventId != null) {
                    val url = "https://site.api.espn.com/apis/site/v2/sports/$path/summary?event=$eventId"
                    fetchRawJson(url)?.let { parseEspnSummaryJson(it, game) }
                } else {
                    null
                }
            }
            val standingsDeferred = async {
                fetchLeagueStandings(game.league)
            }
            val summary = summaryDeferred.await()
            val standings = standingsDeferred.await()
            (summary ?: SportGameDetails(
                gameId = game.id,
                league = game.league,
                venue = game.venue
            )).copy(standings = standings)
        }
    }

    suspend fun fetchLeagueStandings(league: SportsLeague): List<SportStandingGroup> = withContext(Dispatchers.IO) {
        val path = league.espnPath ?: return@withContext emptyList()
        if (league == SportsLeague.UFC) return@withContext emptyList()
        val now = System.currentTimeMillis()
        standingsCache[league]?.let { cached ->
            if (now - cached.fetchedAtMs < 10 * 60_000L && cached.groups.isNotEmpty()) {
                return@withContext cached.groups
            }
        }
        val url = "https://site.api.espn.com/apis/v2/sports/$path/standings"
        val parsed = fetchRawJson(url)?.let { parseEspnStandingsJson(it, league) }.orEmpty()
        if (parsed.isNotEmpty()) {
            standingsCache[league] = CachedStandings(now, parsed)
        }
        parsed
    }

    private fun fetchRawJson(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "PeachyStream/1.0 (Android)")
            .build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    fun parseEspnSummaryJson(rawJson: String, game: SportGame): SportGameDetails {
        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return SportGameDetails(gameId = game.id, league = game.league, venue = game.venue)

        val header = root["header"] as? JsonObject
        val comp = (header?.get("competitions") as? JsonArray)?.firstOrNull() as? JsonObject
        val competitors = (comp?.get("competitors") as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val awayComp = competitors.firstOrNull { it["homeAway"].str().equals("away", ignoreCase = true) }
            ?: competitors.getOrNull(1)
        val homeComp = competitors.firstOrNull { it["homeAway"].str().equals("home", ignoreCase = true) }
            ?: competitors.getOrNull(0)

        fun extractRecord(c: JsonObject?): String {
            val recs = (c?.get("record") as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            return recs.firstOrNull { it["type"].str().equals("total", ignoreCase = true) }?.get("summary").str()
                .ifBlank { recs.firstOrNull()?.get("summary").str() }
        }

        val awayRecord = extractRecord(awayComp)
        val homeRecord = extractRecord(homeComp)

        // Period linescores
        val awayLine = (awayComp?.get("linescores") as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.get("displayValue").str().takeIf { v -> v.isNotBlank() } }
            .orEmpty()
        val homeLine = (homeComp?.get("linescores") as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.get("displayValue").str().takeIf { v -> v.isNotBlank() } }
            .orEmpty()
        val periodCount = maxOf(awayLine.size, homeLine.size)
        val lineScore = if (periodCount > 0) {
            val labels = (1..periodCount).map { idx ->
                when (game.league) {
                    SportsLeague.NBA, SportsLeague.NFL -> if (idx <= 4) "Q$idx" else "OT${idx - 4}"
                    SportsLeague.NHL -> if (idx <= 3) "P$idx" else "OT"
                    SportsLeague.MLB -> idx.toString()
                    else -> if (idx <= 2) "H$idx" else "ET"
                }
            }
            SportLineScore(
                periodLabels = labels,
                awayValues = (0 until periodCount).map { awayLine.getOrElse(it) { "-" } },
                homeValues = (0 until periodCount).map { homeLine.getOrElse(it) { "-" } }
            )
        } else {
            null
        }

        // Venue & attendance
        val gameInfo = root["gameInfo"] as? JsonObject
        val venueObj = gameInfo?.get("venue") as? JsonObject
        val venueName = venueObj?.get("fullName").str().ifBlank { game.venue }
        val attendanceNum = gameInfo?.get("attendance").str()
        val attendance = attendanceNum.toLongOrNull()?.takeIf { it > 0L }?.let {
            String.format(Locale.US, "%,d", it)
        }.orEmpty()

        val headline = ((root["article"] as? JsonObject)?.get("headline").str())
            .ifBlank {
                ((comp?.get("notes") as? JsonArray)?.firstOrNull() as? JsonObject)?.get("headline").str()
            }

        // Team boxscore comparison stats
        val boxscore = root["boxscore"] as? JsonObject
        val boxTeams = (boxscore?.get("teams") as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val awayBox = boxTeams.firstOrNull { it["homeAway"].str().equals("away", ignoreCase = true) }
            ?: boxTeams.firstOrNull { ((it["team"] as? JsonObject)?.get("abbreviation").str()).equals(game.awayAbbr, ignoreCase = true) }
            ?: boxTeams.getOrNull(0)
        val homeBox = boxTeams.firstOrNull { it["homeAway"].str().equals("home", ignoreCase = true) }
            ?: boxTeams.firstOrNull { ((it["team"] as? JsonObject)?.get("abbreviation").str()).equals(game.homeAbbr, ignoreCase = true) }
            ?: boxTeams.getOrNull(1)

        val teamStats = mutableListOf<SportStatComparison>()
        if (awayBox != null && homeBox != null) {
            val awayStatMap = linkedMapOf<String, Pair<String, String>>()
            (awayBox["statistics"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.forEach { st ->
                val key = st["name"].str().ifBlank { st["label"].str() }
                val label = st["label"].str().ifBlank { key }
                val value = st["displayValue"].str()
                if (key.isNotBlank() && value.isNotBlank()) {
                    awayStatMap[key] = label to value
                }
            }
            val homeStatMap = linkedMapOf<String, String>()
            (homeBox["statistics"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.forEach { st ->
                val key = st["name"].str().ifBlank { st["label"].str() }
                val value = st["displayValue"].str()
                if (key.isNotBlank() && value.isNotBlank()) {
                    homeStatMap[key] = value
                }
            }
            for ((key, labelAndAway) in awayStatMap) {
                val homeVal = homeStatMap[key] ?: continue
                val (label, awayVal) = labelAndAway
                teamStats.add(
                    SportStatComparison(
                        label = label,
                        awayDisplay = awayVal,
                        homeDisplay = homeVal,
                        awayNumeric = parseStatNumber(awayVal),
                        homeNumeric = parseStatNumber(homeVal)
                    )
                )
                if (teamStats.size >= 14) break
            }
        }

        // Top player leaders
        val leaders = mutableListOf<SportPlayerLeader>()
        (root["leaders"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.forEach { teamLeaderGroup ->
            val teamAbbr = (teamLeaderGroup["team"] as? JsonObject)?.get("abbreviation").str()
            (teamLeaderGroup["leaders"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.forEach { catObj ->
                val catName = catObj["displayName"].str().ifBlank { catObj["name"].str() }
                val top = (catObj["leaders"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return@forEach
                val athlete = top["athlete"] as? JsonObject
                val playerName = athlete?.get("shortName").str().ifBlank { athlete?.get("displayName").str() }
                val statDisplay = top["displayValue"].str()
                val headshot = (athlete?.get("headshot") as? JsonObject)?.get("href").str().takeIf { it.isNotBlank() }
                if (playerName.isNotBlank() && statDisplay.isNotBlank()) {
                    leaders.add(
                        SportPlayerLeader(
                            category = catName,
                            teamAbbr = teamAbbr,
                            playerName = playerName,
                            statDisplay = statDisplay,
                            headshotUrl = headshot
                        )
                    )
                }
            }
        }

        return SportGameDetails(
            gameId = game.id,
            league = game.league,
            awayRecord = awayRecord,
            homeRecord = homeRecord,
            venue = venueName,
            attendance = attendance,
            headline = headline,
            lineScore = lineScore,
            teamStats = teamStats,
            leaders = leaders.take(10)
        )
    }

    fun parseEspnStandingsJson(rawJson: String, league: SportsLeague): List<SportStandingGroup> {
        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return emptyList()

        val isPointsSport = league in setOf(
            SportsLeague.NHL,
            SportsLeague.PREMIER_LEAGUE,
            SportsLeague.CHAMPIONS_LEAGUE,
            SportsLeague.LA_LIGA,
            SportsLeague.MLS
        )

        val groups = mutableListOf<SportStandingGroup>()

        fun parseStandingsNode(groupName: String, standingsObj: JsonObject?) {
            val entries = (standingsObj?.get("entries") as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            if (entries.isEmpty()) return
            val rows = entries.mapIndexedNotNull { idx, entry ->
                val teamObj = entry["team"] as? JsonObject ?: return@mapIndexedNotNull null
                val teamName = teamObj["shortDisplayName"].str()
                    .ifBlank { teamObj["displayName"].str() }
                    .ifBlank { teamObj["name"].str() }
                if (teamName.isBlank()) return@mapIndexedNotNull null
                val abbr = teamObj["abbreviation"].str().ifBlank { teamName.take(3).uppercase() }
                val logo = ((teamObj["logos"] as? JsonArray)?.firstOrNull() as? JsonObject)
                    ?.get("href").str().takeIf { it.isNotBlank() }

                val stats = (entry["stats"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
                fun stat(vararg names: String): String {
                    for (n in names) {
                        val hit = stats.firstOrNull {
                            it["name"].str().equals(n, ignoreCase = true) ||
                                it["abbreviation"].str().equals(n, ignoreCase = true)
                        }
                        val dv = hit?.get("displayValue").str()
                        if (!dv.isNullOrBlank()) return dv
                    }
                    return ""
                }

                val rankVal = stat("playoffSeed", "rank", "seed").toIntOrNull() ?: (idx + 1)
                val wins = stat("wins", "W")
                val losses = stat("losses", "L")
                val tiesOrOtl = stat("ties", "otLosses", "OTL", "D", "T")
                val pctOrPts = if (isPointsSport) {
                    stat("points", "PTS", "winPercent", "PCT")
                } else {
                    stat("winPercent", "PCT", "points", "PTS")
                }
                val gbOrDiff = if (isPointsSport) {
                    stat("pointDifferential", "GD", "differential", "DIFF", "gamesBehind", "GB")
                } else {
                    stat("gamesBehind", "GB", "differential", "DIFF")
                }
                val streak = stat("streak", "STRK")

                SportStandingRow(
                    rank = rankVal,
                    teamName = teamName,
                    teamAbbr = abbr,
                    logoUrl = logo,
                    wins = wins,
                    losses = losses,
                    tiesOrOtl = tiesOrOtl,
                    pctOrPts = pctOrPts,
                    gamesBehindOrDiff = gbOrDiff,
                    streak = streak
                )
            }.sortedBy { it.rank }

            if (rows.isNotEmpty()) {
                groups.add(
                    SportStandingGroup(
                        name = groupName.ifBlank { league.displayName },
                        rows = rows,
                        usesPointsTable = isPointsSport
                    )
                )
            }
        }

        val children = (root["children"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        if (children.isNotEmpty()) {
            for (child in children) {
                val childName = child["name"].str().ifBlank { child["shortName"].str() }
                val directStandings = child["standings"] as? JsonObject
                if (directStandings != null) {
                    parseStandingsNode(childName, directStandings)
                } else {
                    val subChildren = (child["children"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
                    for (sub in subChildren) {
                        val subName = sub["name"].str().ifBlank { sub["shortName"].str() }
                        val combinedName = listOf(childName, subName).filter { it.isNotBlank() }.joinToString(" • ")
                        parseStandingsNode(combinedName, sub["standings"] as? JsonObject)
                    }
                }
            }
        } else {
            parseStandingsNode(root["name"].str().ifBlank { league.displayName }, root["standings"] as? JsonObject)
        }

        return groups
    }

    private fun parseStatNumber(display: String): Float? {
        val cleaned = display.trim().removeSuffix("%")
        cleaned.toFloatOrNull()?.let { return it }
        val firstPart = cleaned.substringBefore('-').substringBefore('/').trim()
        return firstPart.toFloatOrNull()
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
