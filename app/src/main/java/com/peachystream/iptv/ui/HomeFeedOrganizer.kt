package com.peachystream.iptv.ui

import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.SportsHubPreferences
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsDateWindow
import com.peachystream.iptv.data.sports.SportsHubOrganizer
import java.util.TimeZone

data class HomeSportCardItem(
    val gameWithChannels: SportGameWithChannels,
    val dayOffset: Int,
    val isFavoriteTeam: Boolean,
    val isFavoriteLeague: Boolean
)

/**
 * Pure JVM-testable filtering & ordering logic for the Home screen shelves.
 */
object HomeFeedOrganizer {
    const val MAX_RECENT_CHANNELS = 10
    const val MAX_RECENT_VOD = 20
    const val MAX_HOME_SPORTS = 24

    /**
     * Selects games for Today (offset 0, including LIVE games) and Tomorrow (offset 1).
     * When the user follows specific leagues or teams, only matching games are shown.
     * Otherwise, all non-hidden leagues for Today/Tomorrow are shown so the shelf stays useful.
     * Followed teams always sort strictly to the top.
     */
    fun filterSportsForHome(
        games: List<SportGameWithChannels>,
        preferences: SportsHubPreferences,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        limit: Int = MAX_HOME_SPORTS
    ): List<HomeSportCardItem> {
        if (games.isEmpty() || limit <= 0) return emptyList()

        val hasExplicitFollows = preferences.favoriteLeagues.isNotEmpty() || preferences.favoriteTeams.isNotEmpty()

        return games.mapNotNull { item ->
            val offset = SportsDateWindow.dayOffsetForTimestamp(item.game.startTimeMs, nowMs, timeZone)
                ?: if (item.game.status == GameStatus.LIVE) 0 else return@mapNotNull null
            if (offset != 0 && offset != 1) return@mapNotNull null

            val isFavTeam = SportsHubOrganizer.matchesFavoriteTeam(item.game, preferences.favoriteTeams)
            val isFavLeague = item.game.league.name in preferences.favoriteLeagues
            val isHiddenLeague = item.game.league.name in preferences.hiddenLeagues

            val included = if (hasExplicitFollows) {
                isFavTeam || (!isHiddenLeague && isFavLeague)
            } else {
                !isHiddenLeague
            }
            if (!included) return@mapNotNull null

            HomeSportCardItem(
                gameWithChannels = item,
                dayOffset = offset,
                isFavoriteTeam = isFavTeam,
                isFavoriteLeague = isFavLeague
            )
        }
            .sortedWith(
                compareBy<HomeSportCardItem>(
                    { if (it.isFavoriteTeam) 0 else 1 },
                    { it.dayOffset },
                    {
                        when (it.gameWithChannels.game.status) {
                            GameStatus.LIVE -> 0
                            GameStatus.UPCOMING -> 1
                            GameStatus.FINAL -> 2
                        }
                    },
                    { if (it.isFavoriteLeague) 0 else 1 },
                    { it.gameWithChannels.game.startTimeMs }
                )
            )
            .take(limit)
    }

    fun mergeRecentlyWatchedVod(
        movies: List<VodItemEntity>,
        shows: List<VodItemEntity>,
        limit: Int = MAX_RECENT_VOD
    ): List<VodItemEntity> {
        if (limit <= 0) return emptyList()
        return (movies + shows)
            .asSequence()
            .filter { it.lastWatchedAt > 0L }
            .sortedByDescending { it.lastWatchedAt }
            .distinctBy { it.id }
            .take(limit)
            .toList()
    }

    fun capRecentChannels(
        channels: List<ChannelEntity>,
        limit: Int = MAX_RECENT_CHANNELS
    ): List<ChannelEntity> {
        if (limit <= 0) return emptyList()
        return channels
            .asSequence()
            .filter { it.lastWatchedAt > 0L }
            .sortedByDescending { it.lastWatchedAt }
            .distinctBy { it.id }
            .take(limit)
            .toList()
    }
}
