package com.peachystream.iptv

import com.peachystream.iptv.data.local.SeriesEpisodeEntity
import com.peachystream.iptv.data.remote.TmdbApiClient
import com.peachystream.iptv.data.remote.VodCastMember
import com.peachystream.iptv.data.remote.VodRichMetadata
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGame
import com.peachystream.iptv.data.sports.SportsHubOrganizer
import com.peachystream.iptv.data.sports.SportsLeague
import com.peachystream.iptv.data.sports.SportsTeamDirectory
import com.peachystream.iptv.ui.screens.VodSeasonOrganizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VodAndDirectoryTest {

    @Test
    fun teamDirectoryGroupsBySportAndLeagueAndMatchesNormalizedNames() {
        assertEquals(30, SportsTeamDirectory.teamsForLeague(SportsLeague.NBA).size)
        assertEquals(32, SportsTeamDirectory.teamsForLeague(SportsLeague.NFL).size)
        assertEquals(30, SportsTeamDirectory.teamsForLeague(SportsLeague.MLB).size)
        assertEquals(32, SportsTeamDirectory.teamsForLeague(SportsLeague.NHL).size)

        val soccerGroups = SportsTeamDirectory.buildGroupedTeams(selectedSport = "Soccer")
        assertEquals(4, soccerGroups.size)
        assertTrue(soccerGroups.all { it.sport == "Soccer" })

        val lakersSearch = SportsTeamDirectory.buildGroupedTeams(searchQuery = "Lakers")
        assertEquals(1, lakersSearch.size)
        assertEquals(SportsLeague.NBA, lakersSearch.first().league)
        assertTrue(lakersSearch.first().teams.contains("Los Angeles Lakers"))

        val clippersGame = SportGame(
            id = "nba-1",
            league = SportsLeague.NBA,
            title = "Los Angeles Clippers at Miami Heat",
            awayTeam = "Clippers",
            homeTeam = "Heat",
            awayAbbr = "LAC",
            homeAbbr = "MIA",
            awayFullName = "Los Angeles Clippers",
            homeFullName = "Miami Heat",
            status = GameStatus.UPCOMING,
            statusDetail = "Today • 7:00 PM",
            startTimeMs = 1_000_000L
        )
        assertTrue(SportsHubOrganizer.matchesFavoriteTeam(clippersGame, setOf("LA Clippers")))
        assertFalse(SportsHubOrganizer.matchesFavoriteTeam(clippersGame, setOf("Los Angeles Lakers")))
    }

    @Test
    fun groupsShowEpisodesBySeasonAndPicksRecentlyWatchedSeason() {
        val episodes = listOf(
            SeriesEpisodeEntity(id = 1, profileId = 1, seriesId = 10, seasonNumber = 2, episodeNumber = 2, title = "S02E02 - The Return", streamUrl = "u22", lastWatchedAt = 5000L, resumePositionMs = 120_000L),
            SeriesEpisodeEntity(id = 2, profileId = 1, seriesId = 10, seasonNumber = 1, episodeNumber = 2, title = "Episode Two", streamUrl = "u12"),
            SeriesEpisodeEntity(id = 3, profileId = 1, seriesId = 10, seasonNumber = 1, episodeNumber = 1, title = "S01E01 • Pilot", streamUrl = "u11", lastWatchedAt = 1000L),
            SeriesEpisodeEntity(id = 4, profileId = 1, seriesId = 10, seasonNumber = 0, episodeNumber = 1, title = "Behind the Scenes", streamUrl = "u01"),
            SeriesEpisodeEntity(id = 5, profileId = 1, seriesId = 10, seasonNumber = 2, episodeNumber = 1, title = "S02E01 - New Dawn", streamUrl = "u21")
        )

        val grouped = VodSeasonOrganizer.groupBySeason(episodes)
        assertEquals(listOf(1, 2, 0), grouped.keys.toList())
        assertEquals(listOf(1, 2), grouped[1]?.map { it.episodeNumber })
        assertEquals(listOf(1, 2), grouped[2]?.map { it.episodeNumber })
        assertEquals(2, VodSeasonOrganizer.resolveDefaultSeason(episodes))
        assertEquals("Season 2", VodSeasonOrganizer.seasonLabel(2))
        assertEquals("Specials", VodSeasonOrganizer.seasonLabel(0))
        assertEquals("Pilot", VodSeasonOrganizer.cleanEpisodeTitle(episodes[2]))
        assertEquals("The Return", VodSeasonOrganizer.cleanEpisodeTitle(episodes[0]))
    }

    @Test
    fun cleansNoisyIptvVodTitlesDetectsTmdbTokensAndMergesFallbackMetadata() {
        val (title1, year1) = TmdbApiClient.cleanSearchTitle("US | 4K | Dune: Part Two (2024) [HDR HEVC]")
        assertEquals("Dune: Part Two", title1)
        assertEquals("2024", year1)

        val (title2, year2) = TmdbApiClient.cleanSearchTitle("EN - Breaking Bad 2008 1080p MULTI")
        assertEquals("Breaking Bad", title2)
        assertEquals("2008", year2)

        assertFalse(TmdbApiClient.isV4ReadAccessToken("a1b2c3d4e5f60718293a4b5c6d7e8f90"))
        assertTrue(
            TmdbApiClient.isV4ReadAccessToken(
                "eyJhbGciOiJIUzI1NiJ9.eyJhdWQiOiIxMjM0NTY3ODkwIn0.abcdefghijklmnopqrstuvwxyz1234567890"
            )
        )

        val tmdb = VodRichMetadata(
            title = "Dune: Part Two",
            overview = "Paul Atreides unites with Chani and the Fremen.",
            directors = listOf("Denis Villeneuve"),
            cast = listOf(VodCastMember("Timothee Chalamet", "Paul Atreides")),
            rating = "8.3",
            sourceLabel = "TMDB"
        )
        val xtreamFallback = VodRichMetadata(
            title = "US | Dune Part Two",
            overview = "Old provider plot",
            runtimeMinutes = 166,
            genres = listOf("Sci-Fi", "Adventure"),
            sourceLabel = "Playlist"
        )
        val merged = tmdb.mergeWithFallback(xtreamFallback)
        assertEquals("Paul Atreides unites with Chani and the Fremen.", merged.overview)
        assertEquals(166, merged.runtimeMinutes)
        assertEquals(listOf("Sci-Fi", "Adventure"), merged.genres)
        assertEquals(listOf("Denis Villeneuve"), merged.directors)
    }
}
