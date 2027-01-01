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
    fun dateWindowAllowsPast3DaysThroughNext7DaysAndRejectsOutsideRange() {
        // Anchor: Dec 31, 2026 15:00 UTC (tests year rollover from 2026 -> 2027 too!)
        val nowMs = utcTime(2026, Calendar.DECEMBER, 31, 15, 0)

        // Past 3 days: Dec 28 (-3), Dec 29 (-2), Dec 30 (-1)
        assertEquals(-3, SportsDateWindow.dayOffsetForTimestamp(utcTime(2026, Calendar.DECEMBER, 28, 1, 0), nowMs, utc))
        assertEquals(-2, SportsDateWindow.dayOffsetForTimestamp(utcTime(2026, Calendar.DECEMBER, 29, 20, 0), nowMs, utc))
        assertEquals(-1, SportsDateWindow.dayOffsetForTimestamp(utcTime(2026, Calendar.DECEMBER, 30, 23, 59), nowMs, utc))

        // Today (0) & Next 7 days: Jan 1 (+1) .. Jan 7 (+7)
        assertEquals(0, SportsDateWindow.dayOffsetForTimestamp(utcTime(2026, Calendar.DECEMBER, 31, 19, 30), nowMs, utc))
        assertEquals(1, SportsDateWindow.dayOffsetForTimestamp(utcTime(2027, Calendar.JANUARY, 1, 18, 0), nowMs, utc))
        assertEquals(7, SportsDateWindow.dayOffsetForTimestamp(utcTime(2027, Calendar.JANUARY, 7, 23, 59), nowMs, utc))
        assertTrue(SportsDateWindow.isWithinAllowedWindow(utcTime(2027, Calendar.JANUARY, 7, 23, 59), nowMs, utc))

        // Outside bounds: 4 days ago (Dec 27) and 8+ days ahead (Jan 8, Jan 14)
        assertFalse(SportsDateWindow.isWithinAllowedWindow(utcTime(2026, Calendar.DECEMBER, 27, 23, 59), nowMs, utc))
        assertNull(SportsDateWindow.dayOffsetForTimestamp(utcTime(2026, Calendar.DECEMBER, 27, 23, 59), nowMs, utc))

        assertFalse(SportsDateWindow.isWithinAllowedWindow(utcTime(2027, Calendar.JANUARY, 8, 0, 0), nowMs, utc))
        assertNull(SportsDateWindow.dayOffsetForTimestamp(utcTime(2027, Calendar.JANUARY, 8, 0, 0), nowMs, utc))
        assertFalse(SportsDateWindow.isWithinAllowedWindow(utcTime(2027, Calendar.JANUARY, 14, 19, 0), nowMs, utc))

        // ESPN range param includes 1-day buffer on each side: Dec 27 .. Jan 8
        assertEquals("20261227-20270108", SportsDateWindow.espnDateRangeParam(nowMs, utc))
    }

    @Test
    fun filterAndSortGamesFiltersBySelectedDayAndDropsGamesOverOneWeekAway() {
        val nowMs = utcTime(2026, Calendar.DECEMBER, 31, 15, 0)
        val games = listOf(
            sampleGame("too_old", SportsLeague.NBA, "Nets", "Knicks", GameStatus.FINAL, utcTime(2026, Calendar.DECEMBER, 27, 19, 0)),
            sampleGame("past_3", SportsLeague.NBA, "Bulls", "Heat", GameStatus.FINAL, utcTime(2026, Calendar.DECEMBER, 28, 20, 0)),
            sampleGame("yest_live", SportsLeague.NBA, "Suns", "Lakers", GameStatus.LIVE, utcTime(2026, Calendar.DECEMBER, 30, 23, 30)),
            sampleGame("today_1", SportsLeague.NFL, "Bears", "Packers", GameStatus.UPCOMING, utcTime(2026, Calendar.DECEMBER, 31, 18, 0)),
            sampleGame("day_7", SportsLeague.NHL, "Bruins", "Rangers", GameStatus.UPCOMING, utcTime(2027, Calendar.JANUARY, 7, 19, 0)),
            sampleGame("day_8_too_far", SportsLeague.NHL, "Oilers", "Flames", GameStatus.UPCOMING, utcTime(2027, Calendar.JANUARY, 8, 19, 0)),
            sampleGame("hidden_mls", SportsLeague.MLS, "LAFC", "Galaxy", GameStatus.UPCOMING, utcTime(2027, Calendar.JANUARY, 7, 20, 0))
        )

        // All-days view strictly drops games >3 days old or >7 days ahead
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
        assertEquals(setOf("past_3", "yest_live", "today_1", "day_7"), allAllowed.map { it.game.id }.toSet())

        // Past 3 days (-3) shows completed score from 3 days ago
        val minus3 = SportsHubOrganizer.filterAndSortGames(
            games = games,
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            favoriteLeagues = emptySet(),
            favoriteTeams = emptySet(),
            selectedLeague = null,
            liveOnly = false,
            selectedDayOffset = -3,
            nowMs = nowMs,
            timeZone = utc
        )
        assertEquals(listOf("past_3"), minus3.map { it.game.id })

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

        // Day +7 shows non-hidden future games 1 week out
        val plus7 = SportsHubOrganizer.filterAndSortGames(
            games = games,
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            favoriteLeagues = emptySet(),
            favoriteTeams = emptySet(),
            selectedLeague = null,
            liveOnly = false,
            selectedDayOffset = 7,
            nowMs = nowMs,
            timeZone = utc
        )
        assertEquals(listOf("day_7"), plus7.map { it.game.id })

        // Per-day game counts respect hidden leagues and ignore out-of-window games
        val counts = SportsHubOrganizer.countGamesByDayOffset(
            games = games,
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            selectedLeague = null,
            nowMs = nowMs,
            timeZone = utc
        )
        assertEquals(1, counts[-3])
        assertEquals(1, counts[-1])
        assertEquals(1, counts[0])
        assertEquals(1, counts[7])
        assertNull(counts[8])
        assertNull(counts[-4])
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
