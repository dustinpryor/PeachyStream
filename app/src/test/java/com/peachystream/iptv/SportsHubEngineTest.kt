package com.peachystream.iptv

import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.EpgProgramEntity
import com.peachystream.iptv.data.local.SportsChannelPinEntity
import com.peachystream.iptv.data.parser.M3uParser
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGame
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsChannelMatcher
import com.peachystream.iptv.data.sports.SportsFeedClient
import com.peachystream.iptv.data.sports.SportsHubOrganizer
import com.peachystream.iptv.data.sports.SportsLeague
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SportsHubEngineTest {

    private val espnSampleJson = """
        {
          "events": [
            {
              "id": "401704999",
              "date": "2026-12-30T01:00Z",
              "name": "Los Angeles Lakers at Boston Celtics",
              "competitions": [
                {
                  "venue": { "fullName": "TD Garden" },
                  "status": {
                    "type": {
                      "state": "in",
                      "shortDetail": "Q3 04:22"
                    }
                  },
                  "broadcasts": [
                    { "market": "national", "names": ["TNT", "truTV"] }
                  ],
                  "competitors": [
                    {
                      "homeAway": "home",
                      "score": "88",
                      "team": { "displayName": "Boston Celtics", "shortDisplayName": "Celtics", "location": "Boston", "abbreviation": "BOS" }
                    },
                    {
                      "homeAway": "away",
                      "score": "84",
                      "team": { "displayName": "Los Angeles Lakers", "shortDisplayName": "Lakers", "location": "Los Angeles", "abbreviation": "LAL" }
                    }
                  ]
                }
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun prioritizesUsaAndLocalChannelsAheadOfForeignChannels() {
        val client = SportsFeedClient(OkHttpClient())
        val games = client.parseEspnScoreboardJson(espnSampleJson, SportsLeague.NBA)

        assertEquals(1, games.size)
        val game = games[0]
        assertEquals("Boston Celtics", game.homeFullName)
        assertEquals("Boston", game.homeLocation)

        val channels = listOf(
            ChannelEntity(
                id = 1L,
                profileId = 1L,
                name = "AR | TNT Sports HD",
                normalizedName = M3uParser.normalizeChannelName("AR | TNT Sports HD"),
                streamUrl = "http://stream/ar_tnt.m3u8",
                groupTitle = "AR Sports"
            ),
            ChannelEntity(
                id = 2L,
                profileId = 1L,
                name = "UK | TNT Sports 1 FHD",
                normalizedName = M3uParser.normalizeChannelName("UK | TNT Sports 1 FHD"),
                streamUrl = "http://stream/uk_tnt.m3u8",
                groupTitle = "UK Sports"
            ),
            ChannelEntity(
                id = 3L,
                profileId = 1L,
                name = "US | TNT HD",
                normalizedName = M3uParser.normalizeChannelName("US | TNT HD"),
                streamUrl = "http://stream/us_tnt.m3u8",
                groupTitle = "USA Sports",
                tvgId = "tnt.us"
            ),
            ChannelEntity(
                id = 4L,
                profileId = 1L,
                name = "Custom Backup Feed 4K",
                normalizedName = M3uParser.normalizeChannelName("Custom Backup Feed 4K"),
                streamUrl = "http://stream/backup.m3u8",
                groupTitle = "Sports"
            )
        )

        val matched = SportsChannelMatcher.buildMatchedGames(
            publicGames = games,
            channels = channels,
            epgPrograms = emptyList(),
            pins = emptyList()
        )
        assertNotNull(matched.first().primaryChannel)
        // USA TNT must beat AR and UK TNT despite alphabetical order!
        assertEquals(3L, matched.first().primaryChannel?.channel?.id)
        assertTrue(matched.first().primaryChannel?.matchReason?.contains("USA") == true)

        // User pin still takes #1 priority
        val pinned = SportsChannelMatcher.buildMatchedGames(
            publicGames = games,
            channels = channels,
            epgPrograms = emptyList(),
            pins = listOf(SportsChannelPinEntity(profileId = 1L, matchKey = "tnt", channelId = 4L))
        )
        assertEquals(4L, pinned.first().primaryChannel?.channel?.id)
        assertTrue(pinned.first().primaryChannel?.isPinned == true)
    }

    @Test
    fun matchesByChannelNameMatchupAndProgramTitleWithLocalPriority() {
        val now = 1_767_060_000_000L
        val game = SportGame(
            id = "NFL_1",
            league = SportsLeague.NFL,
            title = "Kansas City Chiefs at Buffalo Bills",
            awayTeam = "Chiefs",
            homeTeam = "Bills",
            awayAbbr = "KC",
            homeAbbr = "BUF",
            awayFullName = "Kansas City Chiefs",
            homeFullName = "Buffalo Bills",
            awayLocation = "Kansas City",
            homeLocation = "Buffalo",
            status = GameStatus.LIVE,
            statusDetail = "Q2 08:15",
            startTimeMs = now - 1800_000L,
            broadcastNetworks = listOf("CBS")
        )

        val channels = listOf(
            ChannelEntity(
                id = 100L,
                profileId = 1L,
                name = "UK | Sky Sports NFL",
                normalizedName = "sky sports nfl",
                streamUrl = "http://stream/uk_nfl.m3u8",
                groupTitle = "UK Sports"
            ),
            ChannelEntity(
                id = 101L,
                profileId = 1L,
                name = "US LOCAL | CBS Buffalo (WIVB)",
                normalizedName = "cbs buffalo wivb",
                streamUrl = "http://stream/cbs_buf.m3u8",
                groupTitle = "USA Locals",
                tvgId = "wivb.us"
            ),
            ChannelEntity(
                id = 102L,
                profileId = 1L,
                name = "US | NFL 03: Chiefs vs Bills",
                normalizedName = "nfl 03 chiefs vs bills",
                streamUrl = "http://stream/nfl03.m3u8",
                groupTitle = "USA NFL"
            )
        )

        val epg = listOf(
            EpgProgramEntity(
                profileId = 1L,
                channelTvgId = "wivb.us",
                title = "NFL Football: Kansas City Chiefs at Buffalo Bills",
                category = "Sports",
                startTimeMs = now - 3600_000L,
                endTimeMs = now + 7200_000L
            )
        )

        val matched = SportsChannelMatcher.buildMatchedGames(
            publicGames = listOf(game),
            channels = channels,
            epgPrograms = epg,
            pins = emptyList(),
            nowMs = now
        )

        val topIds = matched.first().matchedChannels.take(2).map { it.channel.id }
        // Both USA Local CBS (matched by Program Title + Local) and USA NFL matchup channel should be top 2 ahead of UK
        assertTrue(101L in topIds && 102L in topIds)
        assertEquals(101L, topIds.first()) // USA Local with matching EPG program wins #1!
    }

    @Test
    fun sportsHubOrganizerHidesSportsAndSortsFavoriteTeamsAndLeaguesFirst() {
        val now = 1_767_060_000_000L
        val gNhl = SportGameWithChannels(
            SportGame("1", SportsLeague.NHL, "Bruins vs Rangers", "Bruins", "Rangers", "BOS", "NYR", status = GameStatus.LIVE, statusDetail = "P2", startTimeMs = now),
            emptyList()
        )
        val gNbaFavTeam = SportGameWithChannels(
            SportGame("2", SportsLeague.NBA, "Lakers vs Heat", "Lakers", "Heat", "LAL", "MIA", status = GameStatus.LIVE, statusDetail = "Q3", startTimeMs = now + 60_000),
            emptyList()
        )
        val gNflFavLeague = SportGameWithChannels(
            SportGame("3", SportsLeague.NFL, "Bears vs Packers", "Bears", "Packers", "CHI", "GB", status = GameStatus.LIVE, statusDetail = "Q1", startTimeMs = now + 30_000),
            emptyList()
        )
        val gMlsHidden = SportGameWithChannels(
            SportGame("4", SportsLeague.MLS, "LAFC vs Galaxy", "LAFC", "Galaxy", "LAFC", "LA", status = GameStatus.LIVE, statusDetail = "45'", startTimeMs = now),
            emptyList()
        )

        val result = SportsHubOrganizer.filterAndSortGames(
            games = listOf(gNhl, gMlsHidden, gNflFavLeague, gNbaFavTeam),
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            favoriteLeagues = setOf(SportsLeague.NFL.name),
            favoriteTeams = setOf("Lakers"),
            selectedLeague = null,
            liveOnly = false,
            nowMs = now
        )

        assertEquals(3, result.size) // MLS hidden
        assertEquals("2", result[0].game.id) // Favorite team (Lakers) first!
        assertEquals("3", result[1].game.id) // Favorite league (NFL) second!
        assertEquals("1", result[2].game.id) // Other live game third!

        val orderedLeagues = SportsHubOrganizer.visibleLeaguesOrdered(
            hiddenLeagues = setOf(SportsLeague.MLS.name),
            favoriteLeagues = setOf(SportsLeague.NFL.name)
        )
        assertTrue(SportsLeague.MLS !in orderedLeagues)
        assertEquals(SportsLeague.NFL, orderedLeagues.first())
    }

    @Test
    fun avoidsFalseForeignPenaltiesAndMatchesGluedAndRsnChannels() {
        val now = 1_767_060_000_000L
        val wizardsGame = SportGame(
            id = "NBA_WIZ",
            league = SportsLeague.NBA,
            title = "Washington Wizards at Toronto Raptors",
            awayTeam = "Wizards",
            homeTeam = "Raptors",
            awayAbbr = "WSH",
            homeAbbr = "TOR",
            awayFullName = "Washington Wizards",
            homeFullName = "Toronto Raptors",
            awayLocation = "Washington",
            homeLocation = "Toronto",
            status = GameStatus.LIVE,
            statusDetail = "Q2 05:00",
            startTimeMs = now,
            broadcastNetworks = listOf("NBA TV", "MNMT")
        )
        val pistonsGame = SportGame(
            id = "NBA_DET",
            league = SportsLeague.NBA,
            title = "New Orleans Pelicans at Detroit Pistons",
            awayTeam = "Pelicans",
            homeTeam = "Pistons",
            awayAbbr = "NO",
            homeAbbr = "DET",
            awayFullName = "New Orleans Pelicans",
            homeFullName = "Detroit Pistons",
            awayLocation = "New Orleans",
            homeLocation = "Detroit",
            status = GameStatus.LIVE,
            statusDetail = "Q1 09:00",
            startTimeMs = now,
            broadcastNetworks = listOf("FDSNDET", "NBA League Pass")
        )

        val channels = listOf(
            ChannelEntity(1L, 1L, name = "SportsNet LA", normalizedName = "sportsnet la", streamUrl = "http://1", groupTitle = "Regional Sports"),
            ChannelEntity(2L, 1L, name = "NBA 04: Lakers at Celtics", normalizedName = "nba 04 lakers at celtics", streamUrl = "http://2", groupTitle = "NBA PPV"),
            ChannelEntity(3L, 1L, name = "Monumental Sports Network HD", normalizedName = "monumental sports network", streamUrl = "http://3", groupTitle = "USA Sports"),
            ChannelEntity(4L, 1L, name = "US|FanDuel Sports Detroit HD", normalizedName = "fanduel sports detroit", streamUrl = "http://4", groupTitle = "USA Regional")
        )

        // Ensure "LA" and "at" are NOT misclassified as foreign, and RSNs classify as USA_RSN!
        assertTrue(SportsChannelMatcher.classifyRegion(channels[0]) == SportsChannelMatcher.RegionTier.USA_RSN)
        assertTrue(SportsChannelMatcher.classifyRegion(channels[1]) != SportsChannelMatcher.RegionTier.INTERNATIONAL)

        val matched = SportsChannelMatcher.buildMatchedGames(
            publicGames = listOf(wizardsGame, pistonsGame),
            channels = channels,
            epgPrograms = emptyList(),
            pins = emptyList(),
            nowMs = now
        )
        assertEquals(3L, matched.first { it.game.id == "NBA_WIZ" }.primaryChannel?.channel?.id)
        assertEquals(4L, matched.first { it.game.id == "NBA_DET" }.primaryChannel?.channel?.id)
    }

    @Test
    fun prefersBroadcastAndRegionalCableForBasketballAndBaseballAndLocalsForFootball() {
        val now = 1_767_060_000_000L

        // 1. NBA game on ESPN & ABC: preferred ESPN broadcast must beat local Boston ABC/CBS channels
        val nbaEspnGame = SportGame(
            id = "NBA_ESPN",
            league = SportsLeague.NBA,
            title = "Los Angeles Lakers at Boston Celtics",
            awayTeam = "Lakers",
            homeTeam = "Celtics",
            awayAbbr = "LAL",
            homeAbbr = "BOS",
            awayFullName = "Los Angeles Lakers",
            homeFullName = "Boston Celtics",
            awayLocation = "Los Angeles",
            homeLocation = "Boston",
            status = GameStatus.LIVE,
            statusDetail = "Q2 06:00",
            startTimeMs = now,
            broadcastNetworks = listOf("ESPN", "ABC")
        )

        // 2. NBA regional game on FDSNDET: FanDuel Sports Detroit must beat FanDuel Florida and local CBS Detroit
        val nbaRsnGame = SportGame(
            id = "NBA_RSN",
            league = SportsLeague.NBA,
            title = "Miami Heat at Detroit Pistons",
            awayTeam = "Heat",
            homeTeam = "Pistons",
            awayAbbr = "MIA",
            homeAbbr = "DET",
            awayFullName = "Miami Heat",
            homeFullName = "Detroit Pistons",
            awayLocation = "Miami",
            homeLocation = "Detroit",
            status = GameStatus.LIVE,
            statusDetail = "Q1 04:00",
            startTimeMs = now,
            broadcastNetworks = listOf("FDSNDET", "NBA League Pass")
        )

        // 3. MLB game without explicit RSN in broadcast list: regional cable (YES / NESN) must beat local CBS NY
        val mlbGame = SportGame(
            id = "MLB_RSN",
            league = SportsLeague.MLB,
            title = "Boston Red Sox at New York Yankees",
            awayTeam = "Red Sox",
            homeTeam = "Yankees",
            awayAbbr = "BOS",
            homeAbbr = "NYY",
            awayFullName = "Boston Red Sox",
            homeFullName = "New York Yankees",
            awayLocation = "Boston",
            homeLocation = "New York",
            status = GameStatus.LIVE,
            statusDetail = "Top 5th",
            startTimeMs = now,
            broadcastNetworks = listOf("MLB.TV")
        )

        // 4. NFL game on CBS: local CBS Buffalo affiliate should win #1
        val nflGame = SportGame(
            id = "NFL_CBS",
            league = SportsLeague.NFL,
            title = "Kansas City Chiefs at Buffalo Bills",
            awayTeam = "Chiefs",
            homeTeam = "Bills",
            awayAbbr = "KC",
            homeAbbr = "BUF",
            awayFullName = "Kansas City Chiefs",
            homeFullName = "Buffalo Bills",
            awayLocation = "Kansas City",
            homeLocation = "Buffalo",
            status = GameStatus.LIVE,
            statusDetail = "Q3 10:00",
            startTimeMs = now,
            broadcastNetworks = listOf("CBS")
        )

        val channels = listOf(
            ChannelEntity(10L, 1L, name = "US LOCAL | CBS Boston (WBZ)", normalizedName = "cbs boston wbz", streamUrl = "http://10", groupTitle = "USA Locals"),
            ChannelEntity(11L, 1L, name = "US LOCAL | ABC 5 Boston", normalizedName = "abc 5 boston", streamUrl = "http://11", groupTitle = "USA Locals"),
            ChannelEntity(12L, 1L, name = "US | ESPN HD", normalizedName = "espn", streamUrl = "http://12", groupTitle = "USA Sports", tvgId = "espn.us"),
            ChannelEntity(13L, 1L, name = "US LOCAL | CBS Detroit", normalizedName = "cbs detroit", streamUrl = "http://13", groupTitle = "USA Locals"),
            ChannelEntity(14L, 1L, name = "US | FanDuel Sports Florida HD", normalizedName = "fanduel sports florida", streamUrl = "http://14", groupTitle = "USA Regional Sports"),
            ChannelEntity(15L, 1L, name = "US | FanDuel Sports Detroit HD", normalizedName = "fanduel sports detroit", streamUrl = "http://15", groupTitle = "USA Regional Sports"),
            ChannelEntity(16L, 1L, name = "US LOCAL | CBS 2 New York", normalizedName = "cbs 2 new york", streamUrl = "http://16", groupTitle = "USA Locals"),
            ChannelEntity(17L, 1L, name = "US | YES Network HD", normalizedName = "yes network", streamUrl = "http://17", groupTitle = "USA Regional Sports"),
            ChannelEntity(18L, 1L, name = "US LOCAL | CBS Buffalo (WIVB)", normalizedName = "cbs buffalo wivb", streamUrl = "http://18", groupTitle = "USA Locals"),
            ChannelEntity(19L, 1L, name = "US LOCAL | CBS Miami (WFOR)", normalizedName = "cbs miami wfor", streamUrl = "http://19", groupTitle = "USA Locals")
        )

        val results = SportsChannelMatcher.buildMatchedGames(
            publicGames = listOf(nbaEspnGame, nbaRsnGame, mlbGame, nflGame),
            channels = channels,
            epgPrograms = emptyList(),
            pins = emptyList(),
            nowMs = now
        ).associateBy { it.game.id }

        // NBA on ESPN+ABC -> ESPN beats local ABC & never falsely picks local CBS Boston
        assertEquals(12L, results["NBA_ESPN"]?.primaryChannel?.channel?.id)
        assertTrue(results["NBA_ESPN"]?.matchedChannels?.none { it.channel.id == 10L } == true)

        // NBA on FDSNDET -> FanDuel Sports Detroit beats FanDuel Florida & local CBS Detroit
        assertEquals(15L, results["NBA_RSN"]?.primaryChannel?.channel?.id)
        assertTrue(results["NBA_RSN"]?.matchedChannels?.none { it.channel.id == 13L } == true)

        // MLB -> YES Network regional cable wins over local CBS New York
        assertEquals(17L, results["MLB_RSN"]?.primaryChannel?.channel?.id)

        // NFL on CBS -> Local CBS Buffalo wins #1 over CBS Miami
        assertEquals(18L, results["NFL_CBS"]?.primaryChannel?.channel?.id)
    }

    @Test
    fun formatsUpcomingTimesInLocalTimezoneAndNeverInjectsEpgTvShows() {
        val client = SportsFeedClient(OkHttpClient())
        // 2026-12-31T01:00:00Z = Dec 30 5:00 PM PST / Dec 30 8:00 PM EST
        val gameUtcMs = 1_798_678_800_000L
        val nowUtcMs = gameUtcMs - 2L * 3600_000L
        val pst = java.util.TimeZone.getTimeZone("America/Los_Angeles")
        val est = java.util.TimeZone.getTimeZone("America/New_York")

        val pstLabel = client.formatLocalGameTime(gameUtcMs, nowUtcMs, pst)
        val estLabel = client.formatLocalGameTime(gameUtcMs, nowUtcMs, est)
        assertTrue("Expected Today • 5:00 PM in PST, got $pstLabel", pstLabel.contains("5:00 PM"))
        assertTrue("Expected Today • 8:00 PM in EST, got $estLabel", estLabel.contains("8:00 PM"))

        // Verify EPG talk shows / news are NEVER injected as fake sports events
        val channels = listOf(
            ChannelEntity(1L, 1L, name = "US | ESPN HD", normalizedName = "espn", streamUrl = "http://1", groupTitle = "USA Sports", tvgId = "espn.us"),
            ChannelEntity(2L, 1L, name = "US LOCAL | NBC 4", normalizedName = "nbc 4", streamUrl = "http://2", groupTitle = "USA Locals", tvgId = "nbc4.us")
        )
        val nonSportsEpg = listOf(
            EpgProgramEntity(profileId = 1L, channelTvgId = "espn.us", title = "SportsCenter Live", category = "Sports", startTimeMs = nowUtcMs - 1000, endTimeMs = nowUtcMs + 3600_000),
            EpgProgramEntity(profileId = 1L, channelTvgId = "nbc4.us", title = "NBC Nightly News Live", category = "News", startTimeMs = nowUtcMs - 1000, endTimeMs = nowUtcMs + 3600_000)
        )
        val matched = SportsChannelMatcher.buildMatchedGames(
            publicGames = emptyList(),
            channels = channels,
            epgPrograms = nonSportsEpg,
            pins = emptyList(),
            nowMs = nowUtcMs
        )
        assertEquals(0, matched.size)
    }

    @Test
    fun matchesSixtyFiveGamesAgainstFiveThousandChannelsQuickly() {
        val now = 1_767_060_000_000L
        val games = (1..65).map { i ->
            SportGame(
                id = "G_$i",
                league = SportsLeague.NBA,
                title = "Los Angeles Lakers at Boston Celtics",
                awayTeam = "Lakers",
                homeTeam = "Celtics",
                awayAbbr = "LAL",
                homeAbbr = "BOS",
                status = GameStatus.LIVE,
                statusDetail = "Q3 02:10",
                startTimeMs = now,
                broadcastNetworks = listOf("ESPN", "TNT")
            )
        }
        val channels = (1..5000).map { i ->
            ChannelEntity(
                id = i.toLong(),
                profileId = 1L,
                name = if (i == 4999) "US | ESPN HD" else "US | Channel $i HD",
                normalizedName = if (i == 4999) "espn" else "channel $i",
                streamUrl = "http://stream/$i",
                groupTitle = "USA Sports"
            )
        }

        val startNs = System.nanoTime()
        val matched = SportsChannelMatcher.buildMatchedGames(games, channels, emptyList(), emptyList(), now)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        assertEquals(65, matched.size)
        assertEquals(4999L, matched.first().primaryChannel?.channel?.id)
        assertTrue("Expected < 1500ms for 65x5000 matching, took ${elapsedMs}ms", elapsedMs < 1500L)
    }

    @Test
    fun showsSpectrumSportsNetBeforeLeaguePassAndCapsGenericPackageFeeds() {
        val now = 1_767_060_000_000L
        val lakersGame = SportGame(
            id = "NBA_LAL_DEN",
            league = SportsLeague.NBA,
            title = "Denver Nuggets at Los Angeles Lakers",
            awayTeam = "Nuggets",
            homeTeam = "Lakers",
            awayAbbr = "DEN",
            homeAbbr = "LAL",
            awayFullName = "Denver Nuggets",
            homeFullName = "Los Angeles Lakers",
            awayLocation = "Denver",
            homeLocation = "Los Angeles",
            status = GameStatus.LIVE,
            statusDetail = "Q2 08:00",
            startTimeMs = now,
            broadcastNetworks = listOf("NBA League Pass", "Spectrum SportsNet", "Altitude")
        )

        // Case 1: 12 generic numbered NBA League Pass feeds + Spectrum SportsNet + Altitude
        val genericLeaguePassChannels = (1..12).map { i ->
            ChannelEntity(
                id = i.toLong(),
                profileId = 1L,
                name = "US | NBA League Pass %02d HD".format(i),
                normalizedName = "nba league pass %02d".format(i),
                streamUrl = "http://stream/lp_$i",
                groupTitle = "USA NBA"
            )
        }
        val spectrumCh = ChannelEntity(
            id = 50L,
            profileId = 1L,
            name = "US | Spectrum SportsNet HD",
            normalizedName = "spectrum sportsnet",
            streamUrl = "http://stream/spectrum",
            groupTitle = "USA Regional Sports"
        )
        val altitudeCh = ChannelEntity(
            id = 51L,
            profileId = 1L,
            name = "US | Altitude Sports HD",
            normalizedName = "altitude sports",
            streamUrl = "http://stream/altitude",
            groupTitle = "USA Regional Sports"
        )

        val matchedGeneric = SportsChannelMatcher.buildMatchedGames(
            publicGames = listOf(lakersGame),
            channels = genericLeaguePassChannels + listOf(spectrumCh, altitudeCh),
            epgPrograms = emptyList(),
            pins = emptyList(),
            nowMs = now
        ).first().matchedChannels

        // Spectrum SportsNet & Altitude MUST appear FIRST before generic NBA League Pass feeds!
        val topTwoIds = matchedGeneric.take(2).map { it.channel.id }.toSet()
        assertEquals(setOf(50L, 51L), topTwoIds)
        // Generic NBA League Pass channels must be capped (max 2), NOT 10!
        val leaguePassCount = matchedGeneric.count { it.channel.name.contains("NBA League Pass") }
        assertTrue("Expected at most 2 generic NBA League Pass feeds, got $leaguePassCount", leaguePassCount in 1..2)
        // And generic NBA League Pass must appear AFTER Spectrum SportsNet & Altitude
        assertTrue(matchedGeneric.indexOfFirst { it.channel.id == 50L } < matchedGeneric.indexOfFirst { it.channel.name.contains("NBA League Pass") })

        // Case 2: One NBA League Pass channel specifically carries "Nuggets vs Lakers"
        val exactLeaguePassCh = ChannelEntity(
            id = 99L,
            profileId = 1L,
            name = "US | NBA League Pass 07: Nuggets vs Lakers",
            normalizedName = "nba league pass 07 nuggets vs lakers",
            streamUrl = "http://stream/lp_exact",
            groupTitle = "USA NBA"
        )
        val matchedExact = SportsChannelMatcher.buildMatchedGames(
            publicGames = listOf(lakersGame),
            channels = genericLeaguePassChannels + listOf(spectrumCh, altitudeCh, exactLeaguePassCh),
            epgPrograms = emptyList(),
            pins = emptyList(),
            nowMs = now
        ).first().matchedChannels

        // Exact NBA League Pass feed + Spectrum SportsNet + Altitude are shown, and ZERO wrong generic League Pass feeds!
        assertEquals(setOf(99L, 50L, 51L), matchedExact.map { it.channel.id }.toSet())
    }
}
