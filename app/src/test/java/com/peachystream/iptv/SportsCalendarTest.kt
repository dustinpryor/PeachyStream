package com.peachystream.iptv

import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGame
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsDateWindow
import com.peachystream.iptv.data.sports.SportsFeedClient
import com.peachystream.iptv.data.sports.SportsHubOrganizer
import com.peachystream.iptv.data.sports.SportsLeague
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.CopyOnWriteArrayList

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

    @Test
    fun espnSingleDateParamsCoversWindowAcrossTimezonesAndYearRollover() {
        val nowMs = utcTime(2026, Calendar.DECEMBER, 31, 15, 0)

        // UTC across Dec 31 -> Jan 1 (includes 20261229 because 2026-12-30T00:00Z is 2026-12-29 19:00 EST)
        val utcDates = SportsDateWindow.espnSingleDateParams(nowMs, utc)
        assertEquals(listOf("20261229", "20261230", "20261231", "20270101", "20270102", "20270103"), utcDates)
        assertTrue(utcDates.all { !it.contains("-") && it.length == 8 })

        // America/Los_Angeles (UTC-8): Dec 31 07:00 PST; window ends Jan 3 23:59:59 PST = Jan 4 07:59 UTC
        val laTz = TimeZone.getTimeZone("America/Los_Angeles")
        val laDates = SportsDateWindow.espnSingleDateParams(nowMs, laTz)
        assertEquals(laDates.distinct().sorted(), laDates)
        assertTrue(laDates.containsAll(listOf("20261230", "20261231", "20270101", "20270102", "20270103", "20270104")))
        assertTrue(laDates.all { !it.contains("-") })

        // Asia/Tokyo (UTC+9): Jan 1 00:00 JST; window starts Dec 31 00:00 JST = Dec 30 15:00 UTC / 10:00 EST
        val tokyoTz = TimeZone.getTimeZone("Asia/Tokyo")
        val tokyoDates = SportsDateWindow.espnSingleDateParams(nowMs, tokyoTz)
        assertEquals(tokyoDates.distinct().sorted(), tokyoDates)
        assertTrue(tokyoDates.containsAll(listOf("20261230", "20261231", "20270101", "20270102", "20270103", "20270104")))
        assertTrue(tokyoDates.all { !it.contains("-") })
    }

    @Test
    fun fetchLeagueScoreboardQueriesSingleDaysMergesAndDeduplicates() = runBlocking {
        val nowMs = utcTime(2026, Calendar.DECEMBER, 31, 15, 0)
        val requestedDates = CopyOnWriteArrayList<String>()

        fun eventJson(id: String, dateIso: String, state: String, away: String, home: String): String = """
            {
              "id": "$id",
              "name": "$away at $home",
              "date": "$dateIso",
              "competitions": [{
                "competitors": [
                  { "homeAway": "away", "score": "101", "team": { "shortDisplayName": "$away", "abbreviation": "${away.take(3).uppercase()}" } },
                  { "homeAway": "home", "score": "99", "team": { "shortDisplayName": "$home", "abbreviation": "${home.take(3).uppercase()}" } }
                ],
                "status": { "type": { "state": "$state", "shortDetail": "Q3 5:12" } }
              }]
            }
        """.trimIndent()

        val responsesByDate = mapOf(
            "20261230" to """{"events":[${eventJson("100", "2026-12-29T23:00:00Z", "post", "Nets", "Knicks")},${eventJson("101", "2026-12-30T20:00:00Z", "post", "Bulls", "Heat")},${eventJson("102", "2026-12-31T01:00:00Z", "pre", "Suns", "Lakers")}]}""",
            "20261231" to """{"events":[${eventJson("102", "2026-12-31T01:00:00Z", "in", "Suns", "Lakers")},${eventJson("103", "2026-12-31T20:00:00Z", "pre", "Celtics", "Bucks")}]}""",
            "20270101" to """{"events":[${eventJson("104", "2027-01-01T19:00:00Z", "pre", "Warriors", "Nuggets")}]}""",
            "20270102" to """{"events":[${eventJson("105", "2027-01-02T20:00:00Z", "pre", "Spurs", "Mavs")}]}""",
            "20270103" to """{"events":[${eventJson("106", "2027-01-03T21:00:00Z", "pre", "Clippers", "Kings")},${eventJson("107", "2027-01-04T02:00:00Z", "pre", "Hawks", "Magic")}]}"""
        )

        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val datesParam = req.url.queryParameter("dates").orEmpty()
                requestedDates.add(datesParam)
                assertFalse("Range query should never be used: $datesParam", datesParam.contains("-"))
                val body = responsesByDate[datesParam] ?: """{"events":[]}"""
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val feedClient = SportsFeedClient(mockClient)
        val result = feedClient.fetchLeagueScoreboard(SportsLeague.NBA, nowMs, utc)

        assertEquals(
            setOf("20261229", "20261230", "20261231", "20270101", "20270102", "20270103"),
            requestedDates.toSet()
        )
        // Out-of-window IDs 100 (Dec 29) and 107 (Jan 4) must be excluded; all 5 window days included
        assertEquals(
            setOf("NBA_101", "NBA_102", "NBA_103", "NBA_104", "NBA_105", "NBA_106"),
            result.map { it.id }.toSet()
        )
        assertEquals(6, result.size)
        // Duplicate event 102 must prefer LIVE over UPCOMING
        assertEquals(GameStatus.LIVE, result.first { it.id == "NBA_102" }.status)
    }
}
