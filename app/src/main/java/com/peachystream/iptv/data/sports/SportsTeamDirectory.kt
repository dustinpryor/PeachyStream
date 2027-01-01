package com.peachystream.iptv.data.sports

data class SportLeagueTeamsGroup(
    val sport: String,
    val league: SportsLeague,
    val teams: List<String>
)

/**
 * Curated directory of official teams broken down by sport and league so users can browse
 * and star favorite teams cleanly inside the Sports Hub customization dialog.
 */
object SportsTeamDirectory {

    val sportCategories: List<String> = listOf(
        "Basketball",
        "Football",
        "Baseball",
        "Hockey",
        "Soccer",
        "MMA"
    )

    private val leagueTeams: Map<SportsLeague, List<String>> = mapOf(
        SportsLeague.NBA to listOf(
            "Atlanta Hawks",
            "Boston Celtics",
            "Brooklyn Nets",
            "Charlotte Hornets",
            "Chicago Bulls",
            "Cleveland Cavaliers",
            "Dallas Mavericks",
            "Denver Nuggets",
            "Detroit Pistons",
            "Golden State Warriors",
            "Houston Rockets",
            "Indiana Pacers",
            "LA Clippers",
            "Los Angeles Lakers",
            "Memphis Grizzlies",
            "Miami Heat",
            "Milwaukee Bucks",
            "Minnesota Timberwolves",
            "New Orleans Pelicans",
            "New York Knicks",
            "Oklahoma City Thunder",
            "Orlando Magic",
            "Philadelphia 76ers",
            "Phoenix Suns",
            "Portland Trail Blazers",
            "Sacramento Kings",
            "San Antonio Spurs",
            "Toronto Raptors",
            "Utah Jazz",
            "Washington Wizards"
        ),
        SportsLeague.NFL to listOf(
            "Arizona Cardinals",
            "Atlanta Falcons",
            "Baltimore Ravens",
            "Buffalo Bills",
            "Carolina Panthers",
            "Chicago Bears",
            "Cincinnati Bengals",
            "Cleveland Browns",
            "Dallas Cowboys",
            "Denver Broncos",
            "Detroit Lions",
            "Green Bay Packers",
            "Houston Texans",
            "Indianapolis Colts",
            "Jacksonville Jaguars",
            "Kansas City Chiefs",
            "Las Vegas Raiders",
            "Los Angeles Chargers",
            "Los Angeles Rams",
            "Miami Dolphins",
            "Minnesota Vikings",
            "New England Patriots",
            "New Orleans Saints",
            "New York Giants",
            "New York Jets",
            "Philadelphia Eagles",
            "Pittsburgh Steelers",
            "San Francisco 49ers",
            "Seattle Seahawks",
            "Tampa Bay Buccaneers",
            "Tennessee Titans",
            "Washington Commanders"
        ),
        SportsLeague.MLB to listOf(
            "Arizona Diamondbacks",
            "Athletics",
            "Atlanta Braves",
            "Baltimore Orioles",
            "Boston Red Sox",
            "Chicago Cubs",
            "Chicago White Sox",
            "Cincinnati Reds",
            "Cleveland Guardians",
            "Colorado Rockies",
            "Detroit Tigers",
            "Houston Astros",
            "Kansas City Royals",
            "Los Angeles Angels",
            "Los Angeles Dodgers",
            "Miami Marlins",
            "Milwaukee Brewers",
            "Minnesota Twins",
            "New York Mets",
            "New York Yankees",
            "Philadelphia Phillies",
            "Pittsburgh Pirates",
            "San Diego Padres",
            "San Francisco Giants",
            "Seattle Mariners",
            "St. Louis Cardinals",
            "Tampa Bay Rays",
            "Texas Rangers",
            "Toronto Blue Jays",
            "Washington Nationals"
        ),
        SportsLeague.NHL to listOf(
            "Anaheim Ducks",
            "Boston Bruins",
            "Buffalo Sabres",
            "Calgary Flames",
            "Carolina Hurricanes",
            "Chicago Blackhawks",
            "Colorado Avalanche",
            "Columbus Blue Jackets",
            "Dallas Stars",
            "Detroit Red Wings",
            "Edmonton Oilers",
            "Florida Panthers",
            "Los Angeles Kings",
            "Minnesota Wild",
            "Montreal Canadiens",
            "Nashville Predators",
            "New Jersey Devils",
            "New York Islanders",
            "New York Rangers",
            "Ottawa Senators",
            "Philadelphia Flyers",
            "Pittsburgh Penguins",
            "San Jose Sharks",
            "Seattle Kraken",
            "St. Louis Blues",
            "Tampa Bay Lightning",
            "Toronto Maple Leafs",
            "Utah Hockey Club",
            "Vancouver Canucks",
            "Vegas Golden Knights",
            "Washington Capitals",
            "Winnipeg Jets"
        ),
        SportsLeague.PREMIER_LEAGUE to listOf(
            "Arsenal",
            "Aston Villa",
            "Bournemouth",
            "Brentford",
            "Brighton & Hove Albion",
            "Chelsea",
            "Crystal Palace",
            "Everton",
            "Fulham",
            "Ipswich Town",
            "Leeds United",
            "Leicester City",
            "Liverpool",
            "Manchester City",
            "Manchester United",
            "Newcastle United",
            "Nottingham Forest",
            "Southampton",
            "Tottenham Hotspur",
            "West Ham United",
            "Wolverhampton Wanderers"
        ),
        SportsLeague.CHAMPIONS_LEAGUE to listOf(
            "AC Milan",
            "Ajax",
            "Arsenal",
            "Atletico Madrid",
            "Barcelona",
            "Bayer Leverkusen",
            "Bayern Munich",
            "Benfica",
            "Borussia Dortmund",
            "Celtic",
            "Chelsea",
            "Inter Milan",
            "Juventus",
            "Liverpool",
            "Manchester City",
            "Napoli",
            "Paris Saint-Germain",
            "Porto",
            "PSV Eindhoven",
            "Real Madrid",
            "RB Leipzig",
            "Sporting CP"
        ),
        SportsLeague.LA_LIGA to listOf(
            "Alaves",
            "Athletic Club",
            "Atletico Madrid",
            "Barcelona",
            "Celta Vigo",
            "Espanyol",
            "Getafe",
            "Girona",
            "Las Palmas",
            "Leganes",
            "Mallorca",
            "Osasuna",
            "Rayo Vallecano",
            "Real Betis",
            "Real Madrid",
            "Real Sociedad",
            "Real Valladolid",
            "Sevilla",
            "Valencia",
            "Villarreal"
        ),
        SportsLeague.MLS to listOf(
            "Atlanta United",
            "Austin FC",
            "CF Montreal",
            "Charlotte FC",
            "Chicago Fire",
            "Colorado Rapids",
            "Columbus Crew",
            "D.C. United",
            "FC Cincinnati",
            "FC Dallas",
            "Houston Dynamo",
            "Inter Miami CF",
            "LA Galaxy",
            "LAFC",
            "Minnesota United",
            "Nashville SC",
            "New England Revolution",
            "New York City FC",
            "New York Red Bulls",
            "Orlando City SC",
            "Philadelphia Union",
            "Portland Timbers",
            "Real Salt Lake",
            "San Diego FC",
            "San Jose Earthquakes",
            "Seattle Sounders FC",
            "Sporting Kansas City",
            "St. Louis CITY SC",
            "Toronto FC",
            "Vancouver Whitecaps"
        ),
        SportsLeague.UFC to listOf(
            "UFC Fight Night",
            "UFC Main Card",
            "UFC PPV"
        )
    )

    fun teamsForLeague(league: SportsLeague): List<String> = leagueTeams[league].orEmpty()

    /**
     * Builds the full list of Sport -> League -> Teams groups, merging in any active teams/fighters
     * from currently loaded games so live matchups are always selectable under their exact league.
     */
    fun buildGroupedTeams(
        activeGames: List<SportGameWithChannels> = emptyList(),
        selectedSport: String? = null,
        selectedLeague: SportsLeague? = null,
        searchQuery: String = ""
    ): List<SportLeagueTeamsGroup> {
        val dynamicByLeague = HashMap<SportsLeague, MutableList<String>>()
        for (item in activeGames) {
            val league = item.game.league
            val bucket = dynamicByLeague.getOrPut(league) { mutableListOf() }
            listOf(item.game.awayFullName, item.game.homeFullName).forEach { raw ->
                val clean = raw.trim()
                if (clean.length >= 3 && !clean.equals("TBD", ignoreCase = true)) {
                    bucket.add(clean)
                }
            }
        }

        val query = searchQuery.trim().lowercase()

        return SportsLeague.entries.mapNotNull { league ->
            if (selectedSport != null && !league.sportCategory.equals(selectedSport, ignoreCase = true)) {
                return@mapNotNull null
            }
            if (selectedLeague != null && league != selectedLeague) {
                return@mapNotNull null
            }

            val merged = (leagueTeams[league].orEmpty() + dynamicByLeague[league].orEmpty())
                .distinctBy { normalizeForDedup(it) }
                .sorted()

            val filtered = if (query.isBlank()) {
                merged
            } else {
                val leagueMatches = league.displayName.lowercase().contains(query) ||
                    league.shortLabel.lowercase().contains(query) ||
                    league.sportCategory.lowercase().contains(query)
                if (leagueMatches) merged else merged.filter { it.lowercase().contains(query) }
            }

            if (filtered.isEmpty()) {
                null
            } else {
                SportLeagueTeamsGroup(
                    sport = league.sportCategory,
                    league = league,
                    teams = filtered
                )
            }
        }
    }

    private fun normalizeForDedup(name: String): String {
        return name.lowercase()
            .replace(Regex("""\b(fc|cf|sc|ac)\b"""), "")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
    }
}
