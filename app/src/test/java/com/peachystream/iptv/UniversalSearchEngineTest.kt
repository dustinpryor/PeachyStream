package com.peachystream.iptv

import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.EpgProgramEntity
import com.peachystream.iptv.data.search.UniversalSearchEngine
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.MatchedChannelCandidate
import com.peachystream.iptv.data.sports.SportGame
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsLeague
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class UniversalSearchEngineTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun utcTime(year: Int, monthZeroBased: Int, day: Int, hour: Int): Long {
        return Calendar.getInstance(utc).apply {
            clear()
            set(year, monthZeroBased, day, hour, 0, 0)
        }.timeInMillis
    }

    @Test
    fun filterSportsGamesMatchesTeamsLeaguesNetworksAndRespectsWindow() {
        val nowMs = utcTime(2026, Calendar.DECEMBER, 31, 15)
        val espnChannel = ChannelEntity(
            id = 10L,
            profileId = 1L,
            name = "US | ESPN HD",
            normalizedName = "espn",
            streamUrl = "http://stream/espn.m3u8"
        )
        val lakersLive = SportGameWithChannels(
            game = SportGame(
                id = "NBA_1",
                league = SportsLeague.NBA,
                title = "Los Angeles Lakers at Boston Celtics",
                awayTeam = "Lakers",
                homeTeam = "Celtics",
                awayAbbr = "LAL",
                homeAbbr = "BOS",
                awayFullName = "Los Angeles Lakers",
                homeFullName = "Boston Celtics",
                status = GameStatus.LIVE,
                statusDetail = "Q3 04:10",
                startTimeMs = nowMs - 3600_000L,
                broadcastNetworks = listOf("ESPN", "Spectrum SportsNet")
            ),
            matchedChannels = listOf(MatchedChannelCandidate(espnChannel, 100, "Broadcast"))
        )
        val nflFutureTooFar = SportGameWithChannels(
            game = SportGame(
                id = "NFL_FAR",
                league = SportsLeague.NFL,
                title = "Los Angeles Rams at Seattle Seahawks",
                awayTeam = "Rams",
                homeTeam = "Seahawks",
                awayAbbr = "LAR",
                homeAbbr = "SEA",
                status = GameStatus.UPCOMING,
                statusDetail = "Jan 5",
                startTimeMs = utcTime(2027, Calendar.JANUARY, 5, 18),
                broadcastNetworks = listOf("FOX")
            ),
            matchedChannels = emptyList()
        )
        val hiddenMls = SportGameWithChannels(
            game = SportGame(
                id = "MLS_1",
                league = SportsLeague.MLS,
                title = "LAFC at LA Galaxy",
                awayTeam = "LAFC",
                homeTeam = "Galaxy",
                awayAbbr = "LAFC",
                homeAbbr = "LA",
                status = GameStatus.UPCOMING,
                statusDetail = "Today",
                startTimeMs = nowMs + 3600_000L
            ),
            matchedChannels = emptyList()
        )

        // Multi-token match across league + broadcast network
        val nbaEspn = UniversalSearchEngine.filterSportsGames(
            games = listOf(lakersLive, nflFutureTooFar, hiddenMls),
            query = "nba espn",
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            favoriteLeagues = emptySet(),
            favoriteTeams = emptySet(),
            nowMs = nowMs,
            timeZone = utc
        )
        assertEquals(listOf("NBA_1"), nbaEspn.map { it.game.id })

        // Out-of-window (+5 days) and hidden leagues are never returned
        val losAngeles = UniversalSearchEngine.filterSportsGames(
            games = listOf(lakersLive, nflFutureTooFar, hiddenMls),
            query = "Los Angeles",
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            favoriteLeagues = emptySet(),
            favoriteTeams = emptySet(),
            nowMs = nowMs,
            timeZone = utc
        )
        assertEquals(listOf("NBA_1"), losAngeles.map { it.game.id })
    }

    @Test
    fun mergeLiveChannelHitsDeduplicatesRanksDirectMatchesFirstAndTagsProgramMatches() {
        val directPrefix = ChannelEntity(
            id = 1L,
            profileId = 1L,
            name = "ESPN HD",
            normalizedName = "espn",
            streamUrl = "http://stream/1",
            tvgId = "espn.us",
            channelNumber = 50
        )
        val directSubstring = ChannelEntity(
            id = 2L,
            profileId = 1L,
            name = "US | Super ESPN 2",
            normalizedName = "super espn 2",
            streamUrl = "http://stream/2",
            tvgId = "espn2.us",
            channelNumber = 51
        )
        val programOnly = ChannelEntity(
            id = 3L,
            profileId = 1L,
            name = "US | ABC Local",
            normalizedName = "abc local",
            streamUrl = "http://stream/3",
            tvgId = "abc.us",
            channelNumber = 5
        )

        val epgMap = mapOf(
            "espn.us" to EpgProgramEntity(profileId = 1L, channelTvgId = "espn.us", title = "SportsCenter", startTimeMs = 0L, endTimeMs = 1000L),
            "abc.us" to EpgProgramEntity(profileId = 1L, channelTvgId = "abc.us", title = "ESPN on ABC: NBA Countdown", startTimeMs = 0L, endTimeMs = 1000L)
        )

        val hits = UniversalSearchEngine.mergeLiveChannelHits(
            directChannels = listOf(directSubstring, directPrefix),
            programMatchedChannels = listOf(directPrefix, programOnly), // directPrefix duplicated intentionally
            currentProgramsByTvgId = epgMap,
            query = "espn"
        )

        assertEquals(listOf(1L, 2L, 3L), hits.map { it.channel.id })
        assertFalse(hits[0].matchedByProgram)
        assertEquals("SportsCenter", hits[0].currentProgram?.title)
        assertTrue(hits[2].matchedByProgram)
        assertEquals("ESPN on ABC: NBA Countdown", hits[2].currentProgram?.title)
    }
}
