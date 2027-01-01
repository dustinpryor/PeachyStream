package com.peachystream.iptv.data.sports

import com.peachystream.iptv.data.local.ChannelEntity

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

    fun filterAndSortGames(
        games: List<SportGameWithChannels>,
        hiddenLeagues: Set<String>,
        favoriteLeagues: Set<String>,
        favoriteTeams: Set<String>,
        selectedLeague: SportsLeague?,
        liveOnly: Boolean
    ): List<SportGameWithChannels> {
        return games
            .filter { item ->
                val notHidden = item.game.league.name !in hiddenLeagues
                val leagueOk = selectedLeague == null || item.game.league == selectedLeague
                val liveOk = !liveOnly || item.game.status == GameStatus.LIVE
                notHidden && leagueOk && liveOk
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
