package com.peachystream.iptv

import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.SportsHubPreferences
import com.peachystream.iptv.data.local.StartupDestinationKeys
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGame
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsDateWindow
import com.peachystream.iptv.data.sports.SportsLeague
import com.peachystream.iptv.ui.HomeFeedOrganizer
import com.peachystream.iptv.ui.MainDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HomeFeedOrganizerTest {

    private val tz: TimeZone = TimeZone.getTimeZone("America/Los_Angeles")
    private val nowMs: Long = Calendar.getInstance(tz).apply {
        set(2027, Calendar.JANUARY, 1, 14, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun game(
        id: String,
        league: SportsLeague,
        away: String,
        home: String,
        dayOffset: Int,
        hourOfDay: Int = 18,
        status: GameStatus = GameStatus.UPCOMING
    ): SportGameWithChannels {
        val startMs = SportsDateWindow.dayStartMs(dayOffset, nowMs, tz) + hourOfDay * 3_600_000L
        return SportGameWithChannels(
            game = SportGame(
                id = id,
                league = league,
                title = "$away at $home",
                awayTeam = away,
                homeTeam = home,
                awayAbbr = away.take(3).uppercase(),
                homeAbbr = home.take(3).uppercase(),
                status = status,
                statusDetail = "",
                startTimeMs = startMs
            ),
            matchedChannels = emptyList()
        )
    }

    @Test
    fun startupDestinationKeysNormalizeAndMapToMainDestination() {
        assertEquals(StartupDestinationKeys.HOME, StartupDestinationKeys.normalize(null))
        assertEquals(StartupDestinationKeys.HOME, StartupDestinationKeys.normalize("  "))
        assertEquals(StartupDestinationKeys.HOME, StartupDestinationKeys.normalize("SEARCH"))
        assertEquals(StartupDestinationKeys.HOME, StartupDestinationKeys.normalize("UNKNOWN"))
        assertEquals(StartupDestinationKeys.LIVE_TV, StartupDestinationKeys.normalize("live_tv"))
        assertEquals(StartupDestinationKeys.SPORTS, StartupDestinationKeys.normalize("SPORTS"))
        assertEquals(StartupDestinationKeys.MOVIES, StartupDestinationKeys.normalize("MOVIES"))
        assertEquals(StartupDestinationKeys.SHOWS, StartupDestinationKeys.normalize("SHOWS"))
        assertEquals(StartupDestinationKeys.SETTINGS, StartupDestinationKeys.normalize("settings"))

        assertEquals(MainDestination.HOME, MainDestination.fromStartupKey(null))
        assertEquals(MainDestination.HOME, MainDestination.fromStartupKey("SEARCH"))
        assertEquals(MainDestination.LIVE_TV, MainDestination.fromStartupKey("LIVE_TV"))
        assertEquals(MainDestination.SPORTS, MainDestination.fromStartupKey("SPORTS"))
        assertEquals(MainDestination.MOVIES, MainDestination.fromStartupKey("MOVIES"))
        assertEquals(MainDestination.SHOWS, MainDestination.fromStartupKey("SHOWS"))
        assertEquals(MainDestination.SETTINGS, MainDestination.fromStartupKey("SETTINGS"))
        assertEquals("Settings", MainDestination.SETTINGS.label)
    }

    @Test
    fun filterSportsForHomePutsFollowedTeamsFirstAndRestrictsToTodayAndTomorrow() {
        val games = listOf(
            game("yest", SportsLeague.NBA, "Lakers", "Suns", dayOffset = -1, status = GameStatus.FINAL),
            game("day2", SportsLeague.NBA, "Lakers", "Nuggets", dayOffset = 2),
            game("today_nba_live", SportsLeague.NBA, "Celtics", "Heat", dayOffset = 0, hourOfDay = 13, status = GameStatus.LIVE),
            game("tomorrow_fav_team", SportsLeague.NFL, "Cowboys", "Falcons", dayOffset = 1, hourOfDay = 10),
            game("today_fav_team", SportsLeague.NBA, "Lakers", "Warriors", dayOffset = 0, hourOfDay = 19),
            game("today_nhl_hidden", SportsLeague.NHL, "Sharks", "Kings", dayOffset = 0, hourOfDay = 17),
            game("today_mlb_unfollowed", SportsLeague.MLB, "Dodgers", "Padres", dayOffset = 0, hourOfDay = 16)
        )

        val prefs = SportsHubPreferences(
            hiddenLeagues = setOf(SportsLeague.NHL.name),
            favoriteLeagues = setOf(SportsLeague.NBA.name),
            favoriteTeams = setOf("Lakers", "Falcons")
        )

        val result = HomeFeedOrganizer.filterSportsForHome(games, prefs, nowMs = nowMs, timeZone = tz)
        assertEquals(
            listOf("today_fav_team", "tomorrow_fav_team", "today_nba_live"),
            result.map { it.gameWithChannels.game.id }
        )
        assertTrue(result[0].isFavoriteTeam)
        assertTrue(result[1].isFavoriteTeam)
        assertEquals(0, result[0].dayOffset)
        assertEquals(1, result[1].dayOffset)
        assertEquals(0, result[2].dayOffset)
    }

    @Test
    fun filterSportsForHomeFallsBackToUnhiddenWhenNoFollowsAndReturnsEmptyOutsideTodayTomorrow() {
        val futureOnly = listOf(
            game("yest", SportsLeague.NBA, "Lakers", "Bulls", dayOffset = -1, status = GameStatus.FINAL),
            game("day2", SportsLeague.NBA, "Lakers", "Heat", dayOffset = 2)
        )
        assertTrue(
            HomeFeedOrganizer.filterSportsForHome(
                futureOnly,
                SportsHubPreferences(),
                nowMs = nowMs,
                timeZone = tz
            ).isEmpty()
        )

        val mixed = listOf(
            game("nhl_hidden", SportsLeague.NHL, "Bruins", "Rangers", dayOffset = 0),
            game("nba_today", SportsLeague.NBA, "Lakers", "Spurs", dayOffset = 0),
            game("nfl_tomorrow", SportsLeague.NFL, "Eagles", "Giants", dayOffset = 1)
        )
        val result = HomeFeedOrganizer.filterSportsForHome(
            mixed,
            SportsHubPreferences(hiddenLeagues = setOf(SportsLeague.NHL.name)),
            nowMs = nowMs,
            timeZone = tz
        )
        assertEquals(listOf("nba_today", "nfl_tomorrow"), result.map { it.gameWithChannels.game.id })
    }

    @Test
    fun mergeRecentlyWatchedVodCombinesMoviesAndShowsNewestFirst() {
        val movies = listOf(
            vod(1L, "Movie Unwatched", VodType.MOVIE, lastWatchedAt = 0L),
            vod(2L, "Movie Old", VodType.MOVIE, lastWatchedAt = 100L),
            vod(3L, "Movie New", VodType.MOVIE, lastWatchedAt = 300L)
        )
        val shows = listOf(
            vod(4L, "Show Mid", VodType.SERIES, lastWatchedAt = 200L),
            vod(5L, "Show Newest", VodType.SERIES, lastWatchedAt = 400L)
        )

        val merged = HomeFeedOrganizer.mergeRecentlyWatchedVod(movies, shows)
        assertEquals(listOf(5L, 3L, 4L, 2L), merged.map { it.id })
    }

    @Test
    fun capRecentChannelsReturnsAtMostTenOrderedNewestFirst() {
        val channels = (1L..15L).map { id ->
            ChannelEntity(
                id = id,
                profileId = 1L,
                name = "Channel $id",
                normalizedName = "channel $id",
                groupTitle = "General",
                streamUrl = "http://example.com/$id.ts",
                lastWatchedAt = id * 1000L
            )
        } + ChannelEntity(
            id = 99L,
            profileId = 1L,
            name = "Unwatched",
            normalizedName = "unwatched",
            groupTitle = "General",
            streamUrl = "http://example.com/99.ts",
            lastWatchedAt = 0L
        )

        val capped = HomeFeedOrganizer.capRecentChannels(channels)
        assertEquals(10, capped.size)
        assertEquals((15L downTo 6L).toList(), capped.map { it.id })
    }

    private fun vod(
        id: Long,
        name: String,
        type: VodType,
        lastWatchedAt: Long
    ) = VodItemEntity(
        id = id,
        profileId = 1L,
        vodType = type.name,
        name = name,
        categoryName = "Action",
        streamUrl = "http://example.com/$id.mkv",
        lastWatchedAt = lastWatchedAt
    )
}
