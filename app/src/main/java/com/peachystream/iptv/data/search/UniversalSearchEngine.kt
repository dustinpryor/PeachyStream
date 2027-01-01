package com.peachystream.iptv.data.search

import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.EpgProgramEntity
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsHubOrganizer
import java.util.TimeZone

enum class UniversalSearchFilter(val label: String) {
    ALL("All"),
    SPORTS("Sports"),
    LIVE_TV("Live TV"),
    MOVIES("Movies"),
    SHOWS("Shows")
}

data class LiveChannelSearchHit(
    val channel: ChannelEntity,
    val currentProgram: EpgProgramEntity? = null,
    val matchedByProgram: Boolean = false
)

data class UniversalSearchResults(
    val query: String = "",
    val isSearching: Boolean = false,
    val sportsGames: List<SportGameWithChannels> = emptyList(),
    val liveChannels: List<LiveChannelSearchHit> = emptyList(),
    val movies: List<VodItemEntity> = emptyList(),
    val shows: List<VodItemEntity> = emptyList()
) {
    val totalCount: Int
        get() = sportsGames.size + liveChannels.size + movies.size + shows.size

    val isEmpty: Boolean
        get() = totalCount == 0
}

/**
 * Pure-Kotlin matching & ranking helpers for Universal Search across Sports, Live TV + EPG,
 * Movies, and TV Shows.
 */
object UniversalSearchEngine {

    fun filterSportsGames(
        games: List<SportGameWithChannels>,
        query: String,
        hiddenLeagues: Set<String>,
        favoriteLeagues: Set<String>,
        favoriteTeams: Set<String>,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<SportGameWithChannels> {
        val tokens = query.trim().lowercase()
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()

        val allowed = SportsHubOrganizer.filterAndSortGames(
            games = games,
            hiddenLeagues = hiddenLeagues,
            favoriteLeagues = favoriteLeagues,
            favoriteTeams = favoriteTeams,
            selectedLeague = null,
            liveOnly = false,
            selectedDayOffset = null,
            nowMs = nowMs,
            timeZone = timeZone
        )

        return allowed.filter { item ->
            val game = item.game
            val searchableText = buildString {
                append(game.title).append(' ')
                append(game.awayTeam).append(' ')
                append(game.homeTeam).append(' ')
                append(game.awayFullName).append(' ')
                append(game.homeFullName).append(' ')
                append(game.awayAbbr).append(' ')
                append(game.homeAbbr).append(' ')
                append(game.awayLocation).append(' ')
                append(game.homeLocation).append(' ')
                append(game.league.displayName).append(' ')
                append(game.league.shortLabel).append(' ')
                append(game.league.sportCategory).append(' ')
                append(game.venue).append(' ')
                game.broadcastNetworks.forEach { append(it).append(' ') }
                item.matchedChannels.take(4).forEach { append(it.channel.name).append(' ') }
            }.lowercase()

            tokens.all { token -> searchableText.contains(token) }
        }
    }

    fun mergeLiveChannelHits(
        directChannels: List<ChannelEntity>,
        programMatchedChannels: List<ChannelEntity>,
        currentProgramsByTvgId: Map<String, EpgProgramEntity>,
        query: String,
        limit: Int = 30
    ): List<LiveChannelSearchHit> {
        val cleanQuery = query.trim().lowercase()
        val directIds = directChannels.map { it.id }.toSet()
        val seenIds = hashSetOf<Long>()
        val combined = mutableListOf<LiveChannelSearchHit>()

        for (channel in directChannels) {
            if (!seenIds.add(channel.id)) continue
            val current = channel.tvgId.takeIf { it.isNotBlank() }?.let {
                currentProgramsByTvgId[it] ?: currentProgramsByTvgId[it.lowercase()]
            }
            combined.add(
                LiveChannelSearchHit(
                    channel = channel,
                    currentProgram = current,
                    matchedByProgram = false
                )
            )
        }

        for (channel in programMatchedChannels) {
            if (!seenIds.add(channel.id)) continue
            val current = channel.tvgId.takeIf { it.isNotBlank() }?.let {
                currentProgramsByTvgId[it] ?: currentProgramsByTvgId[it.lowercase()]
            }
            combined.add(
                LiveChannelSearchHit(
                    channel = channel,
                    currentProgram = current,
                    matchedByProgram = channel.id !in directIds
                )
            )
        }

        return combined
            .sortedWith(
                compareBy<LiveChannelSearchHit>(
                    { hit ->
                        val lowerName = hit.channel.name.lowercase()
                        when {
                            !hit.matchedByProgram && lowerName.startsWith(cleanQuery) -> 0
                            !hit.matchedByProgram && lowerName.contains(cleanQuery) -> 1
                            !hit.matchedByProgram -> 2
                            else -> 3
                        }
                    },
                    { if (it.channel.isFavorite) 0 else 1 },
                    { it.channel.channelNumber },
                    { it.channel.name.lowercase() }
                )
            )
            .take(limit)
    }
}
