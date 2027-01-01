package com.peachystream.iptv.data.sports

import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.EpgProgramEntity
import com.peachystream.iptv.data.local.SportsChannelPinEntity

/**
 * High-speed, zero-regex-in-inner-loop matcher linking live & upcoming sporting events to the
 * user's loaded IPTV channels based on:
 * 1. User-pinned channel preferences (always #1)
 * 2. Exact both-teams matchup in Channel Name OR EPG Program Title (using team nicknames, never bare city names)
 * 3. Preferred Broadcast Options listed on the game:
 *    - National cable / streaming sports networks (ESPN, TNT, TBS, FS1, NBA TV, MLB Network, NHL Network, etc.)
 *    - Regional Sports Cable Networks / RSNs (FanDuel/Bally Sports with region matching, MSG, NESN, YES, SNY,
 *      MASN, Monumental, Spectrum SportsNet, NBC Sports Regional, Marquee, Altitude, Space City, CHSN, ROOT, Victory+)
 *    - Over-The-Air broadcast networks (CBS, FOX, NBC, ABC) prioritized strongly for NFL (American Football)
 *      and used behind cable/RSN broadcasts when both exist for Basketball/Baseball/Hockey
 * 4. Team-specific Regional Cable Sports Network (RSN) lookup for NBA/MLB/NHL when the explicit broadcast isn't matched
 * 5. Local OTA affiliate fallback only when preferred broadcast/RSN channels aren't available
 */
object SportsChannelMatcher {

    private val networkAliases: Map<String, List<String>> = mapOf(
        "espn" to listOf("espn", "espn 1", "espn1", "espn usa", "espn east", "espn hd"),
        "espn2" to listOf("espn2", "espn 2"),
        "espnu" to listOf("espnu", "espn u"),
        "espn+" to listOf("espn+", "espn plus", "espn play", "espn"),
        "espnews" to listOf("espnews", "espn news"),
        "tnt" to listOf("tnt", "tnt east", "tnt west", "tnt drama", "tnt sports"),
        "tbs" to listOf("tbs", "tbs east", "tbs west"),
        "trutv" to listOf("trutv", "tru tv"),
        "abc" to listOf("abc"),
        "nbc" to listOf("nbc"),
        "peacock" to listOf("peacock", "nbc sports", "nbcsn"),
        "usa" to listOf("usa network", "usa net"),
        "usa net" to listOf("usa network", "usa net"),
        "cbs" to listOf("cbs"),
        "cbssn" to listOf("cbs sports network", "cbssn", "cbs sports"),
        "paramount+" to listOf("paramount", "cbs sports network", "cbs sports"),
        "fox" to listOf("fox"),
        "fs1" to listOf("fs1", "fox sports 1", "fox sport 1"),
        "fs2" to listOf("fs2", "fox sports 2", "fox sport 2"),
        "cw" to listOf("cw", "the cw"),
        "nbatv" to listOf("nba tv", "nbatv"),
        "nba tv" to listOf("nba tv", "nbatv"),
        "nba league pass" to listOf("nba league pass", "nba pass", "nba league", "nba ppv"),
        "nfl network" to listOf("nfl network", "nfl net", "nfln"),
        "nfln" to listOf("nfl network", "nfl net", "nfln"),
        "nfl+" to listOf("nfl network", "nfl redzone", "nfl sunday"),
        "prime video" to listOf("prime video", "amazon prime", "prime", "tnf", "thursday night football"),
        "mlb network" to listOf("mlb network", "mlbn", "mlb extra"),
        "nhl network" to listOf("nhl network", "nhln", "nhl center ice"),
        "nesn" to listOf("nesn", "nesn+"),
        "yes" to listOf("yes network", "yes"),
        "msg" to listOf("msg", "msg network", "msg sportsnet", "msgsn", "msg buffalo", "msgb"),
        "msgsn" to listOf("msgsn", "msg sportsnet", "msg", "msg network"),
        "msgb" to listOf("msgb", "msg buffalo", "msg", "msg network"),
        "msg2" to listOf("msg 2", "msg2", "msg"),
        "sny" to listOf("sny", "sportsnet new york"),
        "masn" to listOf("masn", "masn2"),
        "masn2" to listOf("masn2", "masn 2", "masn"),
        "mnmt" to listOf("monumental", "monumental sports", "mnmt", "nbc sports washington"),
        "monumental" to listOf("monumental", "monumental sports", "mnmt", "nbc sports washington"),
        "spectrum sportsnet" to listOf("spectrum sportsnet", "sportsnet la", "snla", "specsn", "spectrum"),
        "specsn" to listOf("spectrum sportsnet", "sportsnet la", "snla", "specsn", "spectrum"),
        "snla" to listOf("sportsnet la", "spectrum sportsnet", "snla"),
        "marquee" to listOf("marquee sports", "marquee", "marq"),
        "marq" to listOf("marquee sports", "marquee", "marq"),
        "altitude" to listOf("altitude", "altitude sports"),
        "alt" to listOf("altitude", "altitude sports"),
        "alt2" to listOf("altitude 2", "altitude"),
        "space city" to listOf("space city", "schn"),
        "schn" to listOf("space city", "schn"),
        "root sports" to listOf("root sports", "root sport"),
        "root" to listOf("root sports", "root sport"),
        "chsn" to listOf("chicago sports network", "chicago sports", "chsn", "nbc sports chicago"),
        "nbcsb" to listOf("nbc sports boston", "nbcs boston"),
        "nbcsba" to listOf("nbc sports bay area", "nbcs bay area"),
        "nbcs ca" to listOf("nbc sports california", "nbcs california"),
        "nbcsca" to listOf("nbc sports california", "nbcs california"),
        "nbcsp" to listOf("nbc sports philadelphia", "nbcs philly", "nbcs philadelphia"),
        "scripps" to listOf("scripps", "scripps sports"),
        "scripps sports" to listOf("scripps", "scripps sports"),
        "gcsen" to listOf("gcsen", "gulf coast sports"),
        "bally" to listOf("fanduel sports", "fanduel", "bally sports", "bally"),
        "fanduel" to listOf("fanduel sports", "fanduel", "bally sports", "bally"),
        "fdsn" to listOf("fanduel sports", "fanduel", "bally sports", "bally", "fdsn"),
        "victory+" to listOf("victory+", "victory plus", "victory"),
        "sky sports" to listOf("sky sports", "sky sp", "sky sports premier league", "sky sports main event"),
        "tnt sports" to listOf("tnt sports", "bt sport", "tnt"),
        "bein sports" to listOf("bein sports", "bein sport", "bein"),
        "dazn" to listOf("dazn"),
        "tsn" to listOf("tsn", "tsn 1", "tsn 2", "tsn 3", "tsn 4", "tsn 5"),
        "sportsnet" to listOf("sportsnet", "sn one", "sn 360"),
        "apple tv" to listOf("mls", "apple tv"),
        "mls season pass" to listOf("mls", "apple tv"),
        "ppv" to listOf("ppv", "ufc", "fight night", "box office")
    )

    // Regional suffix hints for FanDuel/Bally Sports Network codes (e.g. FDSNDET -> detroit)
    private val fdsnRegionHints: Map<String, List<String>> = mapOf(
        "det" to listOf("detroit"),
        "fl" to listOf("florida"),
        "sun" to listOf("sun", "florida"),
        "so" to listOf("south", "atlanta"),
        "se" to listOf("southeast", "south"),
        "sw" to listOf("southwest", "dallas", "san antonio"),
        "mw" to listOf("midwest", "st louis", "kansas city"),
        "no" to listOf("north", "minnesota"),
        "wi" to listOf("wisconsin", "milwaukee"),
        "oh" to listOf("ohio", "cleveland", "cincinnati"),
        "in" to listOf("indiana"),
        "sc" to listOf("socal", "west", "california"),
        "w" to listOf("west", "socal"),
        "ok" to listOf("oklahoma"),
        "kc" to listOf("kansas city", "midwest"),
        "az" to listOf("arizona")
    )

    // Known Regional Sports Cable Networks (RSNs) for NBA, MLB, and NHL teams when explicit broadcast isn't matched
    private val teamRegionalCableNetworks: Map<String, List<String>> = mapOf(
        // NBA
        "lakers" to listOf("spectrum sportsnet", "sportsnet la"),
        "clippers" to listOf("fanduel sports socal", "fanduel sports west", "bally sports socal"),
        "celtics" to listOf("nbc sports boston", "nbcs boston"),
        "knicks" to listOf("msg", "msg network"),
        "nets" to listOf("yes network", "yes"),
        "76ers" to listOf("nbc sports philadelphia", "nbcs philly"),
        "warriors" to listOf("nbc sports bay area", "nbcs bay area"),
        "kings" to listOf("nbc sports california", "nbcs california"),
        "bulls" to listOf("chicago sports network", "chsn", "nbc sports chicago"),
        "wizards" to listOf("monumental sports", "monumental", "mnmt"),
        "nuggets" to listOf("altitude", "altitude sports"),
        "rockets" to listOf("space city", "schn"),
        "pistons" to listOf("fanduel sports detroit", "bally sports detroit"),
        "heat" to listOf("fanduel sports sun", "bally sports sun"),
        "magic" to listOf("fanduel sports florida", "bally sports florida"),
        "hawks" to listOf("fanduel sports southeast", "fanduel sports south", "bally sports southeast"),
        "hornets" to listOf("fanduel sports southeast", "fanduel sports south", "bally sports southeast"),
        "cavaliers" to listOf("fanduel sports ohio", "bally sports ohio"),
        "pacers" to listOf("fanduel sports indiana", "bally sports indiana"),
        "bucks" to listOf("fanduel sports wisconsin", "bally sports wisconsin"),
        "timberwolves" to listOf("fanduel sports north", "bally sports north"),
        "grizzlies" to listOf("fanduel sports southeast", "fanduel sports south"),
        "spurs" to listOf("fanduel sports southwest", "bally sports southwest"),
        "thunder" to listOf("fanduel sports oklahoma", "bally sports oklahoma"),
        "mavericks" to listOf("victory+", "kfwa"),
        "pelicans" to listOf("gcsen", "gulf coast sports"),
        "raptors" to listOf("sportsnet", "tsn"),
        // MLB
        "yankees" to listOf("yes network", "yes"),
        "mets" to listOf("sny", "sportsnet new york"),
        "red sox" to listOf("nesn"),
        "dodgers" to listOf("sportsnet la", "spectrum sportsnet"),
        "cubs" to listOf("marquee sports", "marquee"),
        "white sox" to listOf("chicago sports network", "chsn"),
        "phillies" to listOf("nbc sports philadelphia", "nbcs philly"),
        "giants" to listOf("nbc sports bay area", "nbcs bay area"),
        "athletics" to listOf("nbc sports california", "nbcs california"),
        "orioles" to listOf("masn"),
        "nationals" to listOf("masn", "masn2"),
        "astros" to listOf("space city", "schn"),
        "mariners" to listOf("root sports"),
        "braves" to listOf("fanduel sports south", "fanduel sports southeast", "bally sports south"),
        "tigers" to listOf("fanduel sports detroit", "bally sports detroit"),
        "marlins" to listOf("fanduel sports florida", "bally sports florida"),
        "rays" to listOf("fanduel sports sun", "bally sports sun"),
        "reds" to listOf("fanduel sports ohio", "bally sports ohio"),
        "brewers" to listOf("fanduel sports wisconsin", "bally sports wisconsin"),
        "twins" to listOf("fanduel sports north", "bally sports north"),
        "cardinals" to listOf("fanduel sports midwest", "bally sports midwest"),
        "royals" to listOf("fanduel sports kansas city", "fanduel sports midwest"),
        "angels" to listOf("fanduel sports west", "bally sports west"),
        "rangers" to listOf("victory+", "fanduel sports southwest"),
        "blue jays" to listOf("sportsnet"),
        // NHL
        "bruins" to listOf("nesn"),
        "blackhawks" to listOf("chicago sports network", "chsn"),
        "capitals" to listOf("monumental sports", "monumental", "mnmt"),
        "avalanche" to listOf("altitude", "altitude sports"),
        "flyers" to listOf("nbc sports philadelphia", "nbcs philly"),
        "sharks" to listOf("nbc sports california", "nbcs california"),
        "islanders" to listOf("msgsn", "msg sportsnet", "msg"),
        "devils" to listOf("msgsn", "msg sportsnet", "msg"),
        "sabres" to listOf("msgb", "msg buffalo", "msg"),
        "red wings" to listOf("fanduel sports detroit", "bally sports detroit"),
        "stars" to listOf("victory+"),
        "ducks" to listOf("victory+"),
        "golden knights" to listOf("scripps sports", "scripps"),
        "panthers" to listOf("scripps sports", "scripps"),
        "blue jackets" to listOf("fanduel sports ohio", "bally sports ohio"),
        "hurricanes" to listOf("fanduel sports south", "bally sports south"),
        "predators" to listOf("fanduel sports south", "bally sports south"),
        "blues" to listOf("fanduel sports midwest", "bally sports midwest"),
        "wild" to listOf("fanduel sports north", "bally sports north"),
        "lightning" to listOf("fanduel sports sun", "bally sports sun")
    )

    // Over-The-Air (OTA) broadcast network keys
    private val otaNetworkKeys = setOf("abc", "cbs", "nbc", "fox", "cw")

    // Multi-feed streaming/PPV sports packages where playlists often have 15–40 numbered channels
    // (e.g., "NBA League Pass 01".."NBA League Pass 20", "ESPN+ 01".."ESPN+ 40").
    // Dedicated linear/regional networks (Spectrum SportsNet, ESPN, TNT, MSG, YES, etc.) must rank
    // ahead of unverified generic package feeds, and generic package feeds must be capped!
    private val packageNetworkKeys = setOf(
        "nba league pass", "espn+", "espn plus", "nfl+", "nfl sunday ticket",
        "mlb tv", "mlb.tv", "mlb extra innings", "nhl center ice",
        "mls season pass", "apple tv", "apple tv+", "peacock", "paramount+"
    )

    // Regional Cable Sports Network (RSN) keys
    private val rsnNetworkKeys = setOf(
        "nesn", "yes", "msg", "msgsn", "msgb", "msg2", "sny", "masn", "masn2",
        "mnmt", "monumental", "spectrum sportsnet", "specsn", "snla", "marquee", "marq",
        "altitude", "alt", "alt2", "space city", "schn", "root sports", "root",
        "chsn", "nbcsb", "nbcsba", "nbcs ca", "nbcsca", "nbcsp", "scripps",
        "scripps sports", "gcsen", "bally", "fanduel", "fdsn", "victory+"
    )

    private val usMarkerRegex = Regex(
        """(^|[\s|:\[\](/-])(us|usa|u\.s\.a\.|united states|us local|usa local)([\s|:\[\])/-]|$)""",
        RegexOption.IGNORE_CASE
    )

    // Distinct Regional Sports Cable Network (RSN) markers (separate from local OTA affiliates!)
    private val rsnHintRegex = Regex(
        """\b(regional|rsn|bally|fanduel|fdsn|nesn|msg|msgsn|msgb|sny|masn|monumental|mnmt|marquee|altitude|spectrum sportsnet|specsn|sportsnet la|snla|nbc sports|nbcs|chsn|chicago sports network|space city|schn|root sports|scripps sports|gcsen|victory\+|yes network)\b""",
        RegexOption.IGNORE_CASE
    )

    // Distinct Local Over-the-Air (OTA) affiliate markers (CBS/FOX/NBC/ABC callsigns & "Locals")
    private val localOtaHintRegex = Regex(
        """\b(local|locals|wabc|wcbs|wnbc|wnyw|kcbs|knbc|kttv|kcal|wbz|whdh|wfxt|wbbm|wmaq|wfld|wls|wpvi|kyw|wcau|wtxf|wfaa|kxas|kdfw|ktvt|kprc|khou|ktrk|kriv|wsb|wgcl|wxia|waga|wplg|wfor|wtvj|wsvn|wivb)\b""",
        RegexOption.IGNORE_CASE
    )

    // ONLY match foreign country prefixes at the START of a channel name or group title
    private val leadingForeignPrefixRegex = Regex(
        """^\s*[\[\(\*•-]*\s*(uk|gb|ar|ara|arab|fr|de|ger|es|esp|it|ita|pt|br|bra|nl|tr|tur|pl|pol|ru|rus|in|ind|pk|pak|gr|gre|ro|rom|bg|se|swe|no|nor|dk|den|fi|fin|mx|mex|latam|za|au|aus|nz|be|ch|at|cz|hu|il|jp|kr|cn|th|vn|id|my|ph|ex-yu|yu|al|hr|rs|ba|mk|af|africa|carib|ie|ire|eu)(\s*[\|:\]\)\/-]|\s+)""",
        RegexOption.IGNORE_CASE
    )

    internal enum class RegionTier(val bonus: Int, val tag: String?) {
        USA_RSN(135, "USA Regional"),
        USA_NATIONAL(130, "USA"),
        USA_LOCAL_OTA(90, "USA Local"),
        NEUTRAL_OR_CA(30, null),
        INTERNATIONAL(-90, null)
    }

    private data class PreparedChannel(
        val channel: ChannelEntity,
        val normLower: String,
        val nameLower: String,
        val groupLower: String,
        val tvgLower: String,
        val regionTier: RegionTier,
        val qualityBonus: Int,
        val isDedicatedSportsGroup: Boolean,
        val isLocalOtaChannel: Boolean,
        val programs: List<EpgProgramEntity>
    )

    fun buildMatchedGames(
        publicGames: List<SportGame>,
        channels: List<ChannelEntity>,
        epgPrograms: List<EpgProgramEntity>,
        pins: List<SportsChannelPinEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<SportGameWithChannels> {
        val pinMap = pins.associateBy({ it.matchKey.lowercase().trim() }, { it.channelId })
        val channelById = channels.associateBy { it.id }

        // Pre-index EPG programs once in O(M)
        val progsByTvgId = HashMap<String, MutableList<EpgProgramEntity>>()
        val progsByDisplay = HashMap<String, MutableList<EpgProgramEntity>>()
        for (prog in epgPrograms) {
            if (prog.channelTvgId.isNotBlank()) {
                progsByTvgId.getOrPut(prog.channelTvgId.lowercase()) { mutableListOf() }.add(prog)
            }
            if (prog.channelDisplayName.isNotBlank()) {
                progsByDisplay.getOrPut(prog.channelDisplayName.lowercase()) { mutableListOf() }.add(prog)
            }
        }

        // Precompute metadata ONCE per channel
        val preparedChannels = channels.map { ch ->
            val nameLower = ch.name.lowercase()
            val groupLower = ch.groupTitle.lowercase()
            val progs = (ch.tvgId.takeIf { it.isNotBlank() }?.let { progsByTvgId[it.lowercase()] })
                ?: ch.tvgName.takeIf { it.isNotBlank() }?.let { progsByDisplay[it.lowercase()] }
                ?: emptyList()
            val qualityBonus = when {
                nameLower.contains("4k") || nameLower.contains("uhd") ||
                    nameLower.contains("fhd") || nameLower.contains("60fps") -> 8
                nameLower.contains("hd") -> 4
                else -> 0
            }
            val tier = classifyRegion(ch)
            // Note: Do NOT treat "USA Locals" as a dedicated sports/PPV group!
            val isDedicatedSportsGroup = groupLower.contains("sport") || groupLower.contains("ppv") ||
                groupLower.contains("rsn") || groupLower.contains("regional") ||
                groupLower.contains("nba") || groupLower.contains("nfl") ||
                groupLower.contains("mlb") || groupLower.contains("nhl") ||
                groupLower.contains("mls") || groupLower.contains("soccer") ||
                groupLower.contains("football") || tier == RegionTier.USA_RSN

            PreparedChannel(
                channel = ch,
                normLower = ch.normalizedName.lowercase(),
                nameLower = nameLower,
                groupLower = groupLower,
                tvgLower = ch.tvgId.lowercase(),
                regionTier = tier,
                qualityBonus = qualityBonus,
                isDedicatedSportsGroup = isDedicatedSportsGroup,
                isLocalOtaChannel = tier == RegionTier.USA_LOCAL_OTA,
                programs = progs
            )
        }

        val allGames = publicGames.sortedWith(
            compareBy<SportGame>(
                {
                    when (it.status) {
                        GameStatus.LIVE -> 0
                        GameStatus.UPCOMING -> 1
                        GameStatus.FINAL -> 2
                    }
                },
                { it.startTimeMs }
            )
        )

        return allGames.map { game ->
            val candidates = matchPreparedChannelsForGame(
                game = game,
                preparedChannels = preparedChannels,
                channelById = channelById,
                pinMap = pinMap,
                nowMs = nowMs
            )
            SportGameWithChannels(game = game, matchedChannels = candidates)
        }
    }

    private data class ScoredEntry(
        val candidate: MatchedChannelCandidate,
        val isVerifiedMatchup: Boolean = false,
        val isGenericPackageFeed: Boolean = false
    )

    private fun matchPreparedChannelsForGame(
        game: SportGame,
        preparedChannels: List<PreparedChannel>,
        channelById: Map<Long, ChannelEntity>,
        pinMap: Map<String, Long>,
        nowMs: Long
    ): List<MatchedChannelCandidate> {
        val scored = HashMap<Long, ScoredEntry>(16)

        fun record(
            channel: ChannelEntity,
            score: Int,
            reason: String,
            key: String? = null,
            pinned: Boolean = false,
            verifiedMatchup: Boolean = false,
            genericPackageFeed: Boolean = false
        ) {
            val existing = scored[channel.id]
            if (existing == null || score > existing.candidate.score) {
                scored[channel.id] = ScoredEntry(
                    candidate = MatchedChannelCandidate(
                        channel = channel,
                        score = score,
                        matchReason = reason,
                        matchedNetworkKey = key,
                        isPinned = pinned
                    ),
                    isVerifiedMatchup = verifiedMatchup,
                    isGenericPackageFeed = genericPackageFeed
                )
            }
        }

        // 1. Direct EPG-detected channel
        game.directChannelId?.let { directId ->
            channelById[directId]?.let { ch ->
                val tier = classifyRegion(ch)
                record(
                    ch,
                    950 + tier.bonus,
                    "Program Guide: ${game.title}",
                    key = ch.normalizedName,
                    verifiedMatchup = true
                )
            }
        }

        // 2. User pins always take #1 priority
        val pinLookupKeys = buildList {
            game.broadcastNetworks.forEach { add(normalizeNetworkKey(it)) }
            add(game.homeTeam.lowercase().trim())
            add(game.awayTeam.lowercase().trim())
            add(game.league.shortLabel.lowercase())
        }.distinct().filter { it.isNotBlank() }

        for (key in pinLookupKeys) {
            val pinnedChannelId = pinMap[key] ?: continue
            val ch = channelById[pinnedChannelId] ?: continue
            record(
                ch,
                1500,
                "Pinned for ${key.uppercase()}",
                key = key,
                pinned = true,
                verifiedMatchup = true
            )
        }

        // Team NICKNAME tokens ONLY (never bare city names like "Boston" or "Detroit",
        // which previously caused random local CBS/FOX/ABC city affiliates to beat ESPN/RSNs!)
        val awayNicknameTokens = buildTeamNicknameTokens(game.awayTeam, game.awayFullName, game.awayLocation)
        val homeNicknameTokens = buildTeamNicknameTokens(game.homeTeam, game.homeFullName, game.homeLocation)
        val locationTokens = listOf(game.awayLocation, game.homeLocation)
            .flatMap { meaningfulTokens(it) }
            .filter { it.length >= 4 }
            .distinct()
        val awayAbbrLower = game.awayAbbr.lowercase().trim()
        val homeAbbrLower = game.homeAbbr.lowercase().trim()

        val isAmericanFootball = game.league == SportsLeague.NFL
        val isRegionalCableSport = game.league == SportsLeague.NBA ||
            game.league == SportsLeague.MLB ||
            game.league == SportsLeague.NHL

        val broadcastEntries = game.broadcastNetworks.map { rawNet ->
            val netKey = normalizeNetworkKey(rawNet)
            val aliases = expandNetworkAliases(netKey)
            val compactAliases = aliases.map { it.replace(" ", "") }
            arrayOf(rawNet, netKey, aliases, compactAliases)
        }
        val hasDedicatedCableOrRsnBroadcast = broadcastEntries.any {
            val k = it[1] as String
            k !in otaNetworkKeys && !isPackageNetworkKey(k)
        }
        val leagueKeywords = game.league.leagueKeywords

        // Known Regional Cable Sports Networks (RSNs) for the playing NBA/MLB/NHL teams
        val teamRsnAliases = if (isRegionalCableSport) {
            buildList {
                teamRegionalCableNetworks[game.homeTeam.lowercase().trim()]?.let { addAll(it) }
                teamRegionalCableNetworks[game.awayTeam.lowercase().trim()]?.let { addAll(it) }
            }.distinct()
        } else {
            emptyList()
        }

        for (pc in preparedChannels) {
            val ch = pc.channel
            val chNorm = pc.normLower
            val chNameLower = pc.nameLower
            val chGroupLower = pc.groupLower
            val chTvgLower = pc.tvgLower
            val hasTvg = chTvgLower.isNotEmpty()
            val regionTier = pc.regionTier

            val relevantProg = findRelevantProgram(pc.programs, game, nowMs)
            val progTitleLower = relevantProg?.title?.lowercase().orEmpty()

            var bestScore = 0
            var bestReason = ""
            var bestKey: String? = null
            var bestVerifiedMatchup = false
            var bestGenericPackage = false

            // A. EXACT CHANNEL NAME MATCHUP (dedicated game feeds like "NBA League Pass 07: Lakers vs Nuggets")
            val chAwayHit = matchesAnyTeamTokenFast(chNameLower, awayNicknameTokens, awayAbbrLower)
            val chHomeHit = matchesAnyTeamTokenFast(chNameLower, homeNicknameTokens, homeAbbrLower)
            if (chAwayHit && chHomeHit) {
                bestScore = 580
                bestReason = "Channel: ${ch.name}"
                bestKey = game.homeTeam.lowercase()
                bestVerifiedMatchup = true
            } else if ((chAwayHit || chHomeHit) && pc.isDedicatedSportsGroup && !pc.isLocalOtaChannel) {
                val matchedTeam = if (chHomeHit) game.homeTeam else game.awayTeam
                val score = 340
                if (score > bestScore) {
                    bestScore = score
                    bestReason = "Sports channel ($matchedTeam)"
                    bestKey = matchedTeam.lowercase()
                }
            }

            // B. EPG PROGRAM TITLE MATCH (exact matchup airing on this channel at game time)
            if (progTitleLower.isNotBlank()) {
                val progAwayHit = matchesAnyTeamTokenFast(progTitleLower, awayNicknameTokens, awayAbbrLower)
                val progHomeHit = matchesAnyTeamTokenFast(progTitleLower, homeNicknameTokens, homeAbbrLower)

                if (progAwayHit && progHomeHit) {
                    val nflLocalBoost = if (isAmericanFootball && pc.isLocalOtaChannel &&
                        locationTokens.any { loc -> containsWordBoundary(chNameLower, loc) }
                    ) 70 else 0
                    val score = 560 + nflLocalBoost
                    if (score > bestScore) {
                        bestScore = score
                        bestReason = "Program: ${relevantProg?.title}"
                        bestKey = game.homeTeam.lowercase()
                        bestVerifiedMatchup = true
                        bestGenericPackage = false
                    }
                } else if (progAwayHit || progHomeHit) {
                    val leagueInProg = leagueKeywords.any { progTitleLower.contains(it) } ||
                        progTitleLower.contains(" vs ") || progTitleLower.contains(" at ")
                    val score = if (leagueInProg && !pc.isLocalOtaChannel) 350 else if (leagueInProg) 280 else 210
                    if (score > bestScore) {
                        bestScore = score
                        bestReason = "Program: ${relevantProg?.title}"
                        bestKey = if (progHomeHit) game.homeTeam.lowercase() else game.awayTeam.lowercase()
                        bestGenericPackage = false
                    }
                }
            }

            // C. PREFERRED BROADCAST OPTIONS (Dedicated RSNs & National Cable FIRST, then OTA, then generic multi-feed packages)
            for (entry in broadcastEntries) {
                val rawNet = entry[0] as String
                val netKey = entry[1] as String
                @Suppress("UNCHECKED_CAST")
                val aliases = entry[2] as List<String>
                @Suppress("UNCHECKED_CAST")
                val compactAliases = entry[3] as List<String>
                val isOtaNet = netKey in otaNetworkKeys
                val isRsnNet = isRsnNetworkKey(netKey)
                val isPackageNet = isPackageNetworkKey(netKey)

                var matchedAlias: String? = null
                for (i in aliases.indices) {
                    val alias = aliases[i]
                    if (!isOtaNet && pc.isLocalOtaChannel && (alias == "nbc" || alias == "cbs" || alias == "fox" || alias == "abc")) {
                        continue
                    }
                    if (containsNetworkBoundary(chNorm, alias) ||
                        containsNetworkBoundary(chNameLower, alias) ||
                        (hasTvg && alias.length >= 3 && chTvgLower.contains(compactAliases[i]))
                    ) {
                        matchedAlias = alias
                        break
                    }
                }

                if (matchedAlias != null) {
                    val exactBoost = if (chNorm == matchedAlias || chNorm.startsWith("$matchedAlias ")) 40 else 0

                    val candidateScore = when {
                        // 1. Dedicated Regional Cable Sports Network (RSN) explicitly listed (Spectrum SportsNet, FanDuel, MSG, YES, NESN, etc.)
                        isRsnNet -> {
                            val regionMatchBonus = computeRsnRegionBonus(netKey, chNameLower, locationTokens)
                            465 + exactBoost + regionMatchBonus
                        }

                        // 2. Multi-feed streaming/PPV package (NBA League Pass, ESPN+, MLB.TV, etc.):
                        // If neither channel name nor EPG verified this game's teams, rank BELOW dedicated RSNs & cable networks!
                        isPackageNet -> {
                            val nonOtaPenalty = if (pc.isLocalOtaChannel) -60 else 0
                            250 + nonOtaPenalty
                        }

                        // 3. Dedicated National Cable / League Network (ESPN, TNT, TBS, FS1, NBA TV, MLB Network, NFL Network, Prime)
                        !isOtaNet -> {
                            val nonOtaPenalty = if (pc.isLocalOtaChannel) -60 else 0
                            460 + exactBoost + nonOtaPenalty
                        }

                        // 4. Over-The-Air Broadcast Network (CBS, FOX, NBC, ABC, CW)
                        else -> {
                            val cityMatch = locationTokens.any { loc ->
                                containsWordBoundary(chNameLower, loc) || containsWordBoundary(chGroupLower, loc)
                            }
                            if (isAmericanFootball) {
                                val nflCityBonus = if (cityMatch) 65 else 0
                                435 + exactBoost + nflCityBonus
                            } else {
                                val base = if (hasDedicatedCableOrRsnBroadcast) 365 else 420
                                val minorCityTieBreak = if (cityMatch) 20 else 0
                                base + exactBoost + minorCityTieBreak
                            }
                        }
                    }

                    if (candidateScore > bestScore) {
                        bestScore = candidateScore
                        bestReason = when {
                            isRsnNet -> "Regional broadcast ($rawNet)"
                            isPackageNet -> "Package feed ($rawNet)"
                            isOtaNet && pc.isLocalOtaChannel -> "Local $rawNet affiliate"
                            else -> "Broadcast on $rawNet"
                        }
                        bestKey = netKey
                        bestVerifiedMatchup = false
                        bestGenericPackage = isPackageNet
                    }
                }
            }

            // D. REGIONAL CABLE SPORTS NETWORK (RSN) FALLBACK FOR BASKETBALL / BASEBALL / HOCKEY
            // Guarded to RSN-classified channels so we never scan RSN aliases across thousands of generic channels.
            if (bestScore < 360 && teamRsnAliases.isNotEmpty() && regionTier == RegionTier.USA_RSN) {
                val matchedRsn = teamRsnAliases.firstOrNull { alias ->
                    containsNetworkBoundary(chNorm, alias) || containsNetworkBoundary(chNameLower, alias)
                }
                if (matchedRsn != null) {
                    val rsnScore = 365 + if (locationTokens.any { containsWordBoundary(chNameLower, it) }) 25 else 0
                    if (rsnScore > bestScore) {
                        bestScore = rsnScore
                        bestReason = "Regional cable (${matchedRsn.uppercase()})"
                        bestKey = matchedRsn
                        bestVerifiedMatchup = false
                        bestGenericPackage = false
                    }
                }
            }

            // E. LEAGUE SPORTS CHANNEL FALLBACK (e.g., NBA TV / MLB Network / NHL Network / NFL RedZone)
            if (bestScore == 0 && pc.isDedicatedSportsGroup && !pc.isLocalOtaChannel) {
                val leagueHit = leagueKeywords.firstOrNull { kw ->
                    kw.length >= 3 && (containsNetworkBoundary(chNameLower, kw) || chGroupLower.contains(kw))
                }
                if (leagueHit != null) {
                    bestScore = 170
                    bestReason = "${game.league.shortLabel} sports channel"
                    bestKey = game.league.shortLabel.lowercase()
                    bestGenericPackage = true
                }
            }

            // F. LOCAL OTA AFFILIATE CITY FALLBACK (Only when no broadcast network is specified,
            // never matching a conflicting OTA network like CBS on an ESPN/ABC game!)
            if (bestScore == 0 && pc.isLocalOtaChannel && broadcastEntries.isEmpty() && isAmericanFootball) {
                val cityHit = locationTokens.firstOrNull { loc -> containsWordBoundary(chNameLower, loc) }
                if (cityHit != null) {
                    bestScore = 195
                    bestReason = "Local ${cityHit.replaceFirstChar { it.uppercase() }} affiliate"
                    bestKey = game.homeTeam.lowercase()
                }
            }

            if (bestScore > 0) {
                var finalScore = bestScore + regionTier.bonus + pc.qualityBonus
                if (ch.isFavorite) finalScore += 20

                val taggedReason = if (regionTier.tag != null && !bestReason.contains(regionTier.tag, ignoreCase = true)) {
                    "${regionTier.tag} • $bestReason"
                } else {
                    bestReason
                }
                record(
                    channel = ch,
                    score = finalScore,
                    reason = taggedReason,
                    key = bestKey,
                    verifiedMatchup = bestVerifiedMatchup,
                    genericPackageFeed = bestGenericPackage
                )
            }
        }

        return selectDiverseTopCandidates(scored.values, maxResults = 10)
    }

    /**
     * Selects up to [maxResults] channels while preventing multi-feed sports packages
     * (like 15 numbered "NBA League Pass 01..15" channels) from drowning out dedicated
     * preferred networks (like Spectrum SportsNet, Altitude, ESPN, TNT):
     * - If a verified exact-matchup channel (channel name or EPG title matching both teams)
     *   is found, generic unverified package feeds are omitted completely so ONLY the correct
     *   channel + other dedicated preferred networks appear.
     * - Otherwise, dedicated preferred networks always rank first (capped at 3 per network key
     *   so every carrying network is represented), followed by at most 2 generic package feeds.
     */
    private fun selectDiverseTopCandidates(
        entries: Collection<ScoredEntry>,
        maxResults: Int
    ): List<MatchedChannelCandidate> {
        if (entries.isEmpty()) return emptyList()

        val sorted = entries.sortedWith(
            compareByDescending<ScoredEntry> { it.candidate.score }
                .thenBy { it.candidate.channel.name }
        )

        val hasVerifiedPackageMatch = sorted.any { entry ->
            entry.isVerifiedMatchup && !entry.isGenericPackageFeed &&
                isPackageChannelName(entry.candidate.channel.name)
        }

        val selected = ArrayList<MatchedChannelCandidate>(maxResults)
        val countByBucket = HashMap<String, Int>()

        for (entry in sorted) {
            if (selected.size >= maxResults) break

            if (entry.candidate.isPinned || entry.isVerifiedMatchup) {
                selected.add(entry.candidate)
                continue
            }

            // If we already found the exact NBA League Pass / PPV channel airing this game,
            // do NOT pollute the list with unverified generic numbered package feeds!
            if (entry.isGenericPackageFeed && hasVerifiedPackageMatch) {
                continue
            }

            val bucket = entry.candidate.matchedNetworkKey?.lowercase().orEmpty().ifBlank { "other" }
            val currentCount = countByBucket[bucket] ?: 0
            val cap = if (entry.isGenericPackageFeed) 2 else 3
            if (currentCount >= cap) continue

            countByBucket[bucket] = currentCount + 1
            selected.add(entry.candidate)
        }

        return selected
    }

    private fun isPackageChannelName(channelName: String): Boolean {
        val lower = channelName.lowercase()
        return lower.contains("league pass") ||
            lower.contains("nba pass") ||
            lower.contains("nba ppv") ||
            lower.contains("espn+") ||
            lower.contains("espn plus") ||
            lower.contains("sunday ticket") ||
            lower.contains("extra innings") ||
            lower.contains("center ice") ||
            lower.contains("season pass") ||
            lower.contains("ppv")
    }

    private fun isPackageNetworkKey(netKey: String): Boolean {
        return netKey in packageNetworkKeys ||
            netKey.contains("league pass") ||
            netKey.contains("extra innings") ||
            netKey.contains("center ice") ||
            netKey.contains("sunday ticket") ||
            netKey.contains("season pass")
    }

    internal fun classifyRegion(channel: ChannelEntity): RegionTier {
        val name = channel.name
        val group = channel.groupTitle
        val combined = "$group $name"
        val tvgLower = channel.tvgId.lowercase()

        val hasUs = usMarkerRegex.containsMatchIn(name) ||
            usMarkerRegex.containsMatchIn(group) ||
            tvgLower.endsWith(".us") ||
            tvgLower.endsWith(".usa")

        val hasLeadingForeign = !hasUs && (
            leadingForeignPrefixRegex.containsMatchIn(name) ||
                leadingForeignPrefixRegex.containsMatchIn(group) ||
                (tvgLower.contains(".") && (
                    tvgLower.endsWith(".uk") || tvgLower.endsWith(".fr") || tvgLower.endsWith(".de") ||
                        tvgLower.endsWith(".es") || tvgLower.endsWith(".it") || tvgLower.endsWith(".ar") ||
                        tvgLower.endsWith(".br") || tvgLower.endsWith(".pt") || tvgLower.endsWith(".nl") ||
                        tvgLower.endsWith(".tr") || tvgLower.endsWith(".pl") || tvgLower.endsWith(".ru")
                    ))
            )

        val hasRsn = rsnHintRegex.containsMatchIn(combined)
        val hasLocalOta = !hasRsn && localOtaHintRegex.containsMatchIn(combined)

        return when {
            hasLeadingForeign -> RegionTier.INTERNATIONAL
            hasRsn -> RegionTier.USA_RSN
            hasLocalOta -> RegionTier.USA_LOCAL_OTA
            hasUs -> RegionTier.USA_NATIONAL
            else -> RegionTier.NEUTRAL_OR_CA
        }
    }

    private fun isRsnNetworkKey(netKey: String): Boolean {
        return netKey in rsnNetworkKeys ||
            netKey.startsWith("fdsn") ||
            netKey.startsWith("bally") ||
            netKey.startsWith("fanduel") ||
            netKey.startsWith("nbcs") ||
            netKey.startsWith("msg") ||
            netKey.startsWith("spectrum") ||
            netKey.startsWith("specsn")
    }

    private fun computeRsnRegionBonus(
        netKey: String,
        chNameLower: String,
        gameLocationTokens: List<String>
    ): Int {
        // Specific FDSN suffix matching (e.g. "fdsndet" -> "detroit")
        if (netKey.startsWith("fdsn") && netKey.length > 4) {
            val suffix = netKey.removePrefix("fdsn").trim()
            val hints = fdsnRegionHints[suffix].orEmpty()
            if (hints.any { containsWordBoundary(chNameLower, it) }) {
                return 55
            }
        }
        // Any RSN channel mentioning one of the playing teams' cities (e.g. "FanDuel Sports Detroit", "NBC Sports Boston")
        if (gameLocationTokens.any { containsWordBoundary(chNameLower, it) }) {
            return 40
        }
        return 0
    }

    private fun findRelevantProgram(
        programs: List<EpgProgramEntity>,
        game: SportGame,
        nowMs: Long
    ): EpgProgramEntity? {
        if (programs.isEmpty()) return null
        val targetMs = if (game.status == GameStatus.UPCOMING && game.startTimeMs > nowMs) {
            game.startTimeMs + 15L * 60_000L
        } else {
            nowMs
        }
        return programs.firstOrNull { targetMs in it.startTimeMs..it.endTimeMs }
            ?: programs.firstOrNull { nowMs in it.startTimeMs..it.endTimeMs }
    }

    /**
     * Extracts ONLY team mascot/nickname tokens (e.g. "Celtics", "Lakers", "Red Sox", "Chiefs")
     * while stripping city/location words ("Boston", "Los Angeles", "Detroit") so local news/OTA
     * channels named after a city never falsely match as a team channel.
     */
    private fun buildTeamNicknameTokens(shortName: String, fullName: String, location: String): List<String> {
        val locWords = meaningfulTokens(location).toSet()
        val shortTokens = meaningfulTokens(shortName)
        val fullMinusLoc = meaningfulTokens(fullName).filter { it !in locWords }
        val combined = (shortTokens + fullMinusLoc).distinct()
        return if (combined.isNotEmpty()) combined else meaningfulTokens(fullName)
    }

    private fun matchesAnyTeamTokenFast(text: String, tokens: List<String>, abbrLower: String): Boolean {
        for (token in tokens) {
            if (token.length >= 4 && containsWordBoundary(text, token)) return true
        }
        if (abbrLower.length >= 3 && containsWordBoundary(text, abbrLower)) return true
        return false
    }

    fun programMatchesChannel(channel: ChannelEntity, prog: EpgProgramEntity): Boolean {
        if (channel.tvgId.isNotBlank() && prog.channelTvgId.equals(channel.tvgId, ignoreCase = true)) {
            return true
        }
        if (prog.channelDisplayName.isNotBlank() &&
            prog.channelDisplayName.equals(channel.tvgName, ignoreCase = true)
        ) {
            return true
        }
        return false
    }

    fun normalizeNetworkKey(raw: String): String {
        return raw.lowercase()
            .replace(Regex("""\([^)]*\)"""), "")
            .replace(Regex("""[^a-z0-9+]+"""), " ")
            .trim()
    }

    private fun expandNetworkAliases(normalizedNetwork: String): List<String> {
        if (normalizedNetwork.startsWith("fdsn") || normalizedNetwork.startsWith("bally")) {
            val suffix = normalizedNetwork.removePrefix("fdsn").trim()
            val regionHints = fdsnRegionHints[suffix].orEmpty()
            val specific = regionHints.flatMap { region ->
                listOf("fanduel sports $region", "fanduel $region", "bally sports $region")
            }
            return (specific + listOf("fanduel sports", "fanduel", "bally sports", "bally", "fdsn")).distinct()
        }
        val direct = networkAliases[normalizedNetwork]
        if (direct != null) return direct
        val partial = networkAliases.entries.firstOrNull { (k, _) ->
            normalizedNetwork.contains(k) || k.contains(normalizedNetwork)
        }?.value
        return (partial.orEmpty() + normalizedNetwork).distinct().filter { it.length >= 2 }
    }

    private fun meaningfulTokens(raw: String): List<String> {
        val stopWords = setOf(
            "the", "fc", "cf", "sc", "ac", "city", "united", "sport", "sports",
            "live", "club", "new", "san", "los", "las", "bay", "state", "north", "south"
        )
        return raw.lowercase()
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.length >= 3 && it !in stopWords }
    }

    /**
     * Zero-allocation word-boundary substring check (~300x faster than compiling Regex in inner loops).
     */
    private fun containsWordBoundary(haystack: String, needle: String): Boolean {
        if (needle.isEmpty() || haystack.length < needle.length) return false
        var idx = haystack.indexOf(needle)
        while (idx >= 0) {
            val leftOk = idx == 0 || !isAlphaNum(haystack[idx - 1])
            val end = idx + needle.length
            val rightOk = end == haystack.length || !isAlphaNum(haystack[end])
            if (leftOk && rightOk) return true
            idx = haystack.indexOf(needle, idx + 1)
        }
        return false
    }

    /**
     * Zero-allocation broadcast network match allowing glued suffixes like CBS2, NBC4, ESPNHD, TNTHD, NBATV.
     */
    private fun containsNetworkBoundary(haystack: String, alias: String): Boolean {
        if (alias.isEmpty() || haystack.length < alias.length) return false
        var idx = haystack.indexOf(alias)
        while (idx >= 0) {
            val leftOk = idx == 0 || !isAlphaNum(haystack[idx - 1])
            if (leftOk) {
                val end = idx + alias.length
                if (end == haystack.length || !isAlphaNum(haystack[end])) return true
                val tail = haystack.substring(end)
                if (tail.startsWith("hd") || tail.startsWith("fhd") || tail.startsWith("uhd") ||
                    tail.startsWith("4k") || tail.startsWith("sd") || tail.startsWith("tv")
                ) {
                    return true
                }
                if (tail[0].isDigit() && (tail.length == 1 || !tail[1].isLetter())) {
                    return true
                }
            }
            idx = haystack.indexOf(alias, idx + 1)
        }
        return false
    }

    private fun isAlphaNum(c: Char): Boolean {
        return (c in 'a'..'z') || (c in '0'..'9')
    }
}
