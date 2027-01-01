package com.peachystream.iptv

import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGame
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsDateWindow
import com.peachystream.iptv.data.sports.SportsFeedClient
import com.peachystream.iptv.data.sports.SportsHubOrganizer
import com.peachystream.iptv.data.sports.SportsLeague
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SportsCalendarTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun utcTime(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int = 0): Long {
        return Calendar.getInstance(utc).apply {
            clear()
            set(year, monthZeroBased, day, hour, minute, 0)
        }.timeInMillis
    }

    private fun sampleGame(
        id: String,
        league: SportsLeague,
        away: String,
        home: String,
        status: GameStatus,
        startMs: Long
    ): SportGameWithChannels {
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
                statusDetail = if (status == GameStatus.FINAL) "Final" else "7:00 PM",
                startTimeMs = startMs
            ),
            matchedChannels = emptyList()
        )
    }

    @Test
    fun dateWindowAllowsYesterdayThroughNext3DaysAndRejectsOutsideRange() {
        // Anchor: Dec 31, 2026 15:00 UTC (tests year rollover from 2026 -> 2027 too)
        val nowMs = utcTime(2026, Calendar.DECEMBER, 31, 15, 0)

        assertEquals(listOf(-1, 0, 1, 2, 3), SportsDateWindow.ALL_DAY_OFFSETS)

        // Yesterday (-1), Today (0), Next 3 days (+1..+3)
        assertEquals(-1, SportsDateWindow.dayOffsetForTimestamp(utcTime(2026, Calendar.DECEMBER, 30, 23, 59), nowMs, utc))
        assertEquals(0, SportsDateWindow.dayOffsetForTimestamp(utcTime(2026, Calendar.DECEMBER, 31, 19, 30), nowMs, utc))
        assertEquals(1, SportsDateWindow.dayOffsetForTimestamp(utcTime(2027, Calendar.JANUARY, 1, 18, 0), nowMs, utc))
        assertEquals(2, SportsDateWindow.dayOffsetForTimestamp(utcTime(2027, Calendar.JANUARY, 2, 18, 0), nowMs, utc))
        assertEquals(3, SportsDateWindow.dayOffsetForTimestamp(utcTime(2027, Calendar.JANUARY, 3, 23, 59), nowMs, utc))
        assertTrue(SportsDateWindow.isWithinAllowedWindow(utcTime(2027, Calendar.JANUARY, 3, 23, 59), nowMs, utc))

        // Outside bounds: 2+ days ago (Dec 29) and 4+ days ahead (Jan 4, Jan 7)
        assertFalse(SportsDateWindow.isWithinAllowedWindow(utcTime(2026, Calendar.DECEMBER, 29, 23, 59), nowMs, utc))
        assertNull(SportsDateWindow.dayOffsetForTimestamp(utcTime(2026, Calendar.DECEMBER, 29, 23, 59), nowMs, utc))

        assertFalse(SportsDateWindow.isWithinAllowedWindow(utcTime(2027, Calendar.JANUARY, 4, 0, 0), nowMs, utc))
        assertNull(SportsDateWindow.dayOffsetForTimestamp(utcTime(2027, Calendar.JANUARY, 4, 0, 0), nowMs, utc))
        assertFalse(SportsDateWindow.isWithinAllowedWindow(utcTime(2027, Calendar.JANUARY, 7, 19, 0), nowMs, utc))

        // ESPN range param includes 1-day buffer on each side: Dec 29 .. Jan 4
        assertEquals("20261229-20270104", SportsDateWindow.espnDateRangeParam(nowMs, utc))
    }

    @Test
    fun filterAndSortGamesFiltersBySelectedDayAndDropsGamesOutside5DayWindow() {
        val nowMs = utcTime(2026, Calendar.DECEMBER, 31, 15, 0)
        val games = listOf(
            sampleGame("too_old", SportsLeague.NBA, "Nets", "Knicks", GameStatus.FINAL, utcTime(2026, Calendar.DECEMBER, 29, 19, 0)),
            sampleGame("yest_final", SportsLeague.NBA, "Bulls", "Heat", GameStatus.FINAL, utcTime(2026, Calendar.DECEMBER, 30, 20, 0)),
            sampleGame("yest_live", SportsLeague.NBA, "Suns", "Lakers", GameStatus.LIVE, utcTime(2026, Calendar.DECEMBER, 30, 23, 30)),
            sampleGame("today_1", SportsLeague.NFL, "Bears", "Packers", GameStatus.UPCOMING, utcTime(2026, Calendar.DECEMBER, 31, 18, 0)),
            sampleGame("day_3", SportsLeague.NHL, "Bruins", "Rangers", GameStatus.UPCOMING, utcTime(2027, Calendar.JANUARY, 3, 19, 0)),
            sampleGame("day_4_too_far", SportsLeague.NHL, "Oilers", "Flames", GameStatus.UPCOMING, utcTime(2027, Calendar.JANUARY, 4, 19, 0)),
            sampleGame("hidden_mls", SportsLeague.MLS, "LAFC", "Galaxy", GameStatus.UPCOMING, utcTime(2027, Calendar.JANUARY, 3, 20, 0))
        )

        // All-days view strictly drops games >1 day old or >3 days ahead
        val allAllowed = SportsHubOrganizer.filterAndSortGames(
            games = games,
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            favoriteLeagues = emptySet(),
            favoriteTeams = emptySet(),
            selectedLeague = null,
            liveOnly = false,
            selectedDayOffset = null,
            nowMs = nowMs,
            timeZone = utc
        )
        assertEquals(setOf("yest_final", "yest_live", "today_1", "day_3"), allAllowed.map { it.game.id }.toSet())

        // Yesterday (-1) shows yesterday's games
        val minus1 = SportsHubOrganizer.filterAndSortGames(
            games = games,
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            favoriteLeagues = emptySet(),
            favoriteTeams = emptySet(),
            selectedLeague = null,
            liveOnly = false,
            selectedDayOffset = -1,
            nowMs = nowMs,
            timeZone = utc
        )
        assertEquals(setOf("yest_final", "yest_live"), minus1.map { it.game.id }.toSet())

        // Today (0) includes today's games AND late-night LIVE games still in progress
        val today = SportsHubOrganizer.filterAndSortGames(
            games = games,
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            favoriteLeagues = emptySet(),
            favoriteTeams = emptySet(),
            selectedLeague = null,
            liveOnly = false,
            selectedDayOffset = 0,
            nowMs = nowMs,
            timeZone = utc
        )
        assertEquals(listOf("yest_live", "today_1"), today.map { it.game.id })

        // Day +3 shows non-hidden future games 3 days out
        val plus3 = SportsHubOrganizer.filterAndSortGames(
            games = games,
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            favoriteLeagues = emptySet(),
            favoriteTeams = emptySet(),
            selectedLeague = null,
            liveOnly = false,
            selectedDayOffset = 3,
            nowMs = nowMs,
            timeZone = utc
        )
        assertEquals(listOf("day_3"), plus3.map { it.game.id })

        // Per-day game counts respect hidden leagues and ignore out-of-window games
        val counts = SportsHubOrganizer.countGamesByDayOffset(
            games = games,
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            selectedLeague = null,
            nowMs = nowMs,
            timeZone = utc
        )
        assertEquals(2, counts[-1])
        assertEquals(1, counts[0])
        assertEquals(1, counts[3])
        assertNull(counts[4])
        assertNull(counts[-2])
    }

    @Test
    fun formatLocalGameTimeHandlesYesterdayTodayTomorrowAcrossYearBoundary() {
        val client = SportsFeedClient(OkHttpClient())
        val nowMs = utcTime(2026, Calendar.DECEMBER, 31, 15, 0)

        assertTrue(
            client.formatLocalGameTime(utcTime(2026, Calendar.DECEMBER, 30, 20, 0), nowMs, utc)
                .startsWith("Yesterday •")
        )
        assertTrue(
            client.formatLocalGameTime(utcTime(2026, Calendar.DECEMBER, 31, 20, 0), nowMs, utc)
                .startsWith("Today •")
        )
        assertTrue(
            client.formatLocalGameTime(utcTime(2027, Calendar.JANUARY, 1, 20, 0), nowMs, utc)
                .startsWith("Tomorrow •")
        )
    }
}
