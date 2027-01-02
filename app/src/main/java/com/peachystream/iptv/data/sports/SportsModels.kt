package com.peachystream.iptv.data.sports

import com.peachystream.iptv.data.local.ChannelEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Defines the Sports Hub calendar window:
 * - Yesterday (-1) for recent games & final scores
 * - Today (0)
 * - Next 3 days (+1..+3) for upcoming matchups
 */
object SportsDateWindow {
    const val MIN_DAY_OFFSET = -1
    const val MAX_DAY_OFFSET = 3
    val ALL_DAY_OFFSETS: List<Int> = (MIN_DAY_OFFSET..MAX_DAY_OFFSET).toList()

    fun dayStartMs(
        dayOffset: Int,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        return cal.timeInMillis
    }

    fun isWithinAllowedWindow(
        epochMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val start = dayStartMs(MIN_DAY_OFFSET, nowMs, timeZone)
        val endExclusive = dayStartMs(MAX_DAY_OFFSET + 1, nowMs, timeZone)
        return epochMs in start until endExclusive
    }

    fun dayOffsetForTimestamp(
        epochMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int? {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, MIN_DAY_OFFSET)
        }
        var rangeStart = cal.timeInMillis
        if (epochMs < rangeStart) return null

        for (offset in MIN_DAY_OFFSET..MAX_DAY_OFFSET) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val rangeEnd = cal.timeInMillis
            if (epochMs >= rangeStart && epochMs < rangeEnd) {
                return offset
            }
            rangeStart = rangeEnd
        }
        return null
    }

    /**
     * Builds the ESPN scoreboard `dates=YYYYMMDD-YYYYMMDD` query value with a 1-day buffer on each
     * side so UTC vs local midnight boundaries never drop a game; parsed results are then strictly
     * filtered back to [MIN_DAY_OFFSET]..[MAX_DAY_OFFSET] in the user's local timezone.
     */
    fun espnDateRangeParam(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { this.timeZone = timeZone }
        val startDate = fmt.format(java.util.Date(dayStartMs(MIN_DAY_OFFSET - 1, nowMs, timeZone)))
        val endDate = fmt.format(java.util.Date(dayStartMs(MAX_DAY_OFFSET + 1, nowMs, timeZone)))
        return "$startDate-$endDate"
    }

    /**
     * Builds the deduplicated, sorted list of single-day `YYYYMMDD` query values needed to cover
     * [MIN_DAY_OFFSET]..[MAX_DAY_OFFSET] in the user's [timeZone], including boundary dates in
     * `America/New_York` (ESPN US scoreboard day) and `UTC` so no games are missed across timezones.
     */
    fun espnSingleDateParams(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<String> {
        val localFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { this.timeZone = timeZone }
        val etFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            this.timeZone = TimeZone.getTimeZone("America/New_York")
        }
        val utcFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            this.timeZone = TimeZone.getTimeZone("UTC")
        }

        val dates = linkedSetOf<String>()
        for (offset in MIN_DAY_OFFSET..MAX_DAY_OFFSET) {
            dates.add(localFmt.format(java.util.Date(dayStartMs(offset, nowMs, timeZone))))
        }

        val windowStart = java.util.Date(dayStartMs(MIN_DAY_OFFSET, nowMs, timeZone))
        val windowEndInclusive = java.util.Date(dayStartMs(MAX_DAY_OFFSET + 1, nowMs, timeZone) - 1L)
        dates.add(etFmt.format(windowStart))
        dates.add(etFmt.format(windowEndInclusive))
        dates.add(utcFmt.format(windowStart))
        dates.add(utcFmt.format(windowEndInclusive))

        return dates.sorted()
    }
}

enum class SportsLeague(
    val displayName: String,
    val shortLabel: String,
    val sportCategory: String,
    val espnPath: String?,
    val leagueKeywords: List<String>
) {
    NBA("NBA", "NBA", "Basketball", "basketball/nba", listOf("nba", "basketball")),
    NFL("NFL", "NFL", "Football", "football/nfl", listOf("nfl", "football", "redzone")),
    MLB("MLB", "MLB", "Baseball", "baseball/mlb", listOf("mlb", "baseball")),
    NHL("NHL", "NHL", "Hockey", "hockey/nhl", listOf("nhl", "hockey")),
    PREMIER_LEAGUE("Premier League", "EPL", "Soccer", "soccer/eng.1", listOf("premier league", "epl", "sky sports", "nbc", "peacock", "usa network")),
    CHAMPIONS_LEAGUE("Champions League", "UCL", "Soccer", "soccer/uefa.champions", listOf("champions league", "ucl", "cbs", "paramount", "tnt sports")),
    LA_LIGA("La Liga", "LaLiga", "Soccer", "soccer/esp.1", listOf("la liga", "laliga", "espn", "bein")),
    MLS("MLS", "MLS", "Soccer", "soccer/usa.1", listOf("mls", "apple tv", "fox sports")),
    UFC("UFC / MMA", "UFC", "MMA", "mma/ufc", listOf("ufc", "mma", "ppv", "espn", "fight night"))
}

enum class GameStatus {
    LIVE,
    UPCOMING,
    FINAL
}

enum class SportEventSource {
    PUBLIC_FEED,
    EPG_DETECTED
}

data class SportGame(
    val id: String,
    val league: SportsLeague,
    val title: String,
    val awayTeam: String,
    val homeTeam: String,
    val awayAbbr: String,
    val homeAbbr: String,
    val awayFullName: String = awayTeam,
    val homeFullName: String = homeTeam,
    val awayLocation: String = "",
    val homeLocation: String = "",
    val awayLogoUrl: String? = null,
    val homeLogoUrl: String? = null,
    val awayScore: String = "",
    val homeScore: String = "",
    val status: GameStatus,
    val statusDetail: String,
    val startTimeMs: Long,
    val venue: String = "",
    val broadcastNetworks: List<String> = emptyList(),
    val source: SportEventSource = SportEventSource.PUBLIC_FEED,
    val directChannelId: Long? = null
)

data class MatchedChannelCandidate(
    val channel: ChannelEntity,
    val score: Int,
    val matchReason: String,
    val matchedNetworkKey: String? = null,
    val isPinned: Boolean = false
)

data class SportGameWithChannels(
    val game: SportGame,
    val matchedChannels: List<MatchedChannelCandidate>
) {
    val primaryChannel: MatchedChannelCandidate?
        get() = matchedChannels.firstOrNull()
}

object SportsHubOrganizer {

    private fun normalizeTeamToken(raw: String): String {
        return raw.lowercase()
            .replace(Regex("""\blos angeles\b"""), "la")
            .replace(Regex("""\b(fc|cf|sc|ac)\b"""), "")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
    }

    fun matchesFavoriteTeam(game: SportGame, favoriteTeams: Set<String>): Boolean {
        if (favoriteTeams.isEmpty()) return false
        val rawHaystacks = listOf(
            game.awayTeam,
            game.homeTeam,
            game.awayFullName,
            game.homeFullName,
            game.awayAbbr,
            game.homeAbbr,
            game.awayLocation,
            game.homeLocation,
            game.title
        ).map { it.lowercase() }
        val normalizedHaystacks = listOf(
            game.awayTeam,
            game.homeTeam,
            game.awayFullName,
            game.homeFullName,
            game.title
        ).map { normalizeTeamToken(it) }.filter { it.isNotBlank() }

        return favoriteTeams.any { fav ->
            val clean = fav.trim().lowercase()
            if (clean.length < 2) return@any false
            val directHit = rawHaystacks.any { h ->
                if (clean.length <= 3) h == clean else h.contains(clean)
            }
            if (directHit) return@any true

            val normFav = normalizeTeamToken(clean)
            if (normFav.length < 3) return@any false
            normalizedHaystacks.any { h -> h == normFav || h.contains(normFav) }
        }
    }

    fun visibleLeaguesOrdered(
        hiddenLeagues: Set<String>,
        favoriteLeagues: Set<String>
    ): List<SportsLeague> {
        return SportsLeague.entries
            .filter { it.name !in hiddenLeagues }
            .sortedBy { if (it.name in favoriteLeagues) 0 else 1 }
    }

    fun countGamesByDayOffset(
        games: List<SportGameWithChannels>,
        hiddenLeagues: Set<String>,
        selectedLeague: SportsLeague?,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Map<Int, Int> {
        val counts = mutableMapOf<Int, Int>()
        for (item in games) {
            if (item.game.league.name in hiddenLeagues) continue
            if (selectedLeague != null && item.game.league != selectedLeague) continue
            val offset = SportsDateWindow.dayOffsetForTimestamp(item.game.startTimeMs, nowMs, timeZone)
                ?: if (item.game.status == GameStatus.LIVE) 0 else continue
            counts[offset] = (counts[offset] ?: 0) + 1
        }
        return counts
    }

    fun filterAndSortGames(
        games: List<SportGameWithChannels>,
        hiddenLeagues: Set<String>,
        favoriteLeagues: Set<String>,
        favoriteTeams: Set<String>,
        selectedLeague: SportsLeague?,
        liveOnly: Boolean,
        selectedDayOffset: Int? = null,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<SportGameWithChannels> {
        return games
            .filter { item ->
                val notHidden = item.game.league.name !in hiddenLeagues
                val leagueOk = selectedLeague == null || item.game.league == selectedLeague
                val liveOk = !liveOnly || item.game.status == GameStatus.LIVE
                val inWindow = SportsDateWindow.isWithinAllowedWindow(
                    item.game.startTimeMs,
                    nowMs,
                    timeZone
                ) || item.game.status == GameStatus.LIVE
                val dayOk = when {
                    liveOnly || selectedDayOffset == null -> true
                    selectedDayOffset == 0 && item.game.status == GameStatus.LIVE -> true
                    else -> SportsDateWindow.dayOffsetForTimestamp(
                        item.game.startTimeMs,
                        nowMs,
                        timeZone
                    ) == selectedDayOffset
                }
                notHidden && leagueOk && liveOk && inWindow && dayOk
            }
            .sortedWith(
                compareBy<SportGameWithChannels>(
                    {
                        when (it.game.status) {
                            GameStatus.LIVE -> 0
                            GameStatus.UPCOMING -> 1
                            GameStatus.FINAL -> 2
                        }
                    },
                    { if (matchesFavoriteTeam(it.game, favoriteTeams)) 0 else 1 },
                    { if (it.game.league.name in favoriteLeagues) 0 else 1 },
                    { it.game.startTimeMs }
                )
            )
    }
}

fun SportGame.espnEventId(): String? {
    val prefix = "${league.name}_"
    if (!id.startsWith(prefix)) return null
    val raw = id.removePrefix(prefix).trim()
    return raw.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
}

data class SportLineScore(
    val periodLabels: List<String>,
    val awayValues: List<String>,
    val homeValues: List<String>
)

data class SportStatComparison(
    val label: String,
    val awayDisplay: String,
    val homeDisplay: String,
    val awayNumeric: Float? = null,
    val homeNumeric: Float? = null
)

data class SportPlayerLeader(
    val category: String,
    val teamAbbr: String,
    val playerName: String,
    val statDisplay: String,
    val headshotUrl: String? = null
)

data class SportStandingRow(
    val rank: Int,
    val teamName: String,
    val teamAbbr: String,
    val logoUrl: String? = null,
    val wins: String = "",
    val losses: String = "",
    val tiesOrOtl: String = "",
    val pctOrPts: String = "",
    val gamesBehindOrDiff: String = "",
    val streak: String = ""
)

data class SportStandingGroup(
    val name: String,
    val rows: List<SportStandingRow>,
    val usesPointsTable: Boolean = false
)

data class SportGameDetails(
    val gameId: String,
    val league: SportsLeague,
    val awayRecord: String = "",
    val homeRecord: String = "",
    val venue: String = "",
    val attendance: String = "",
    val headline: String = "",
    val lineScore: SportLineScore? = null,
    val teamStats: List<SportStatComparison> = emptyList(),
    val leaders: List<SportPlayerLeader> = emptyList(),
    val standings: List<SportStandingGroup> = emptyList()
)

