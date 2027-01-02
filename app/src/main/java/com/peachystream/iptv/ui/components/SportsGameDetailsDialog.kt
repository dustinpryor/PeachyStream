package com.peachystream.iptv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGameDetails
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportLineScore
import com.peachystream.iptv.data.sports.SportPlayerLeader
import com.peachystream.iptv.data.sports.SportStandingGroup
import com.peachystream.iptv.data.sports.SportStatComparison
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight

/**
 * Full-featured Sports Game Details page showing scoreboard, live/final team stats,
 * period linescore, top player leaders, and league standings with both playing teams highlighted.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SportsGameDetailsDialog(
    item: SportGameWithChannels,
    details: SportGameDetails?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onWatchChannel: (ChannelEntity) -> Unit,
    onOpenChannelPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val game = item.game
    val primary = item.primaryChannel
    val isLive = game.status == GameStatus.LIVE
    var selectedTab by remember(game.id) { mutableIntStateOf(0) } // 0 = Game Stats, 1 = Standings
    var selectedStandingsGroupIdx by remember(game.id) { mutableIntStateOf(0) }

    // Auto-select the standings group containing either playing team once standings arrive
    LaunchedEffect(details?.standings) {
        val groups = details?.standings.orEmpty()
        if (groups.isNotEmpty()) {
            val matchIdx = groups.indexOfFirst { grp ->
                grp.rows.any { row ->
                    row.teamAbbr.equals(game.homeAbbr, ignoreCase = true) ||
                        row.teamAbbr.equals(game.awayAbbr, ignoreCase = true)
                }
            }
            if (matchIdx >= 0) selectedStandingsGroupIdx = matchIdx
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = PeachyColors.ObsidianBg,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, PeachyColors.BorderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.90f)
                .guardDialogInitialSelectKey()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PeachyColors.SurfaceDark)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = PeachyColors.PeachPrimary.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = game.league.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = PeachyColors.PeachPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (isLive) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(PeachyColors.LiveRed)
                            )
                        }
                        Text(
                            text = game.statusDetail,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isLive) PeachyColors.LiveRed else PeachyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.tvFocusHighlight(CircleShape)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = PeachyColors.PeachPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh stats",
                                    tint = PeachyColors.PeachPrimary
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.tvFocusHighlight(CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = PeachyColors.TextPrimary
                            )
                        }
                    }
                }

                HorizontalDivider(color = PeachyColors.BorderSubtle)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Scoreboard Hero Card
                    item(key = "hero_scoreboard") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
                            border = BorderStroke(1.dp, PeachyColors.BorderSubtle)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                if (isLive) PeachyColors.PeachCoral.copy(alpha = 0.16f) else PeachyColors.SurfaceElevated,
                                                PeachyColors.SurfaceDark
                                            )
                                        )
                                    )
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    ScoreboardTeamBlock(
                                        name = game.awayTeam,
                                        abbr = game.awayAbbr,
                                        logoUrl = game.awayLogoUrl,
                                        score = game.awayScore,
                                        record = details?.awayRecord.orEmpty(),
                                        alignEnd = false,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (game.status == GameStatus.UPCOMING) "AT" else "—",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PeachyColors.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    )
                                    ScoreboardTeamBlock(
                                        name = game.homeTeam,
                                        abbr = game.homeAbbr,
                                        logoUrl = game.homeLogoUrl,
                                        score = game.homeScore,
                                        record = details?.homeRecord.orEmpty(),
                                        alignEnd = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                val venueLine = buildList {
                                    val v = details?.venue?.takeIf { it.isNotBlank() } ?: game.venue
                                    if (v.isNotBlank()) add(v)
                                    if (!details?.attendance.isNullOrBlank()) add("Attendance: ${details?.attendance}")
                                    if (game.broadcastNetworks.isNotEmpty()) {
                                        add("TV: ${game.broadcastNetworks.take(4).joinToString(" • ")}")
                                    }
                                }.joinToString("  •  ")
                                if (venueLine.isNotBlank()) {
                                    Text(
                                        text = venueLine,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PeachyColors.TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Watch Live & Channel Picker Actions
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (primary != null) {
                                        Button(
                                            onClick = { onWatchChannel(primary.channel) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = PeachyColors.PeachPrimary,
                                                contentColor = PeachyColors.OnPrimary
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .tvFocusHighlight(RoundedCornerShape(12.dp))
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Watch on ${primary.channel.name}",
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = onOpenChannelPicker,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                                        ) {
                                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Channels (${item.matchedChannels.size})")
                                        }
                                    } else {
                                        Button(
                                            onClick = onOpenChannelPicker,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = PeachyColors.PeachPrimary,
                                                contentColor = PeachyColors.OnPrimary
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .tvFocusHighlight(RoundedCornerShape(12.dp))
                                        ) {
                                            Icon(Icons.Filled.LiveTv, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Find Channel in Playlist", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Section Switcher: Game Stats | League Standings
                    item(key = "details_tabs") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                label = { Text("Game Stats", fontWeight = FontWeight.SemiBold) },
                                leadingIcon = {
                                    Icon(Icons.Filled.BarChart, contentDescription = null, modifier = Modifier.size(17.dp))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = PeachyColors.SurfaceDark,
                                    labelColor = PeachyColors.TextSecondary,
                                    selectedContainerColor = PeachyColors.PeachPrimary,
                                    selectedLabelColor = PeachyColors.OnPrimary,
                                    selectedLeadingIconColor = PeachyColors.OnPrimary
                                ),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                            )
                            FilterChip(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                label = {
                                    val countSuffix = details?.standings?.takeIf { it.isNotEmpty() }?.let { "" } ?: ""
                                    Text("${game.league.shortLabel} Standings$countSuffix", fontWeight = FontWeight.SemiBold)
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(17.dp))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = PeachyColors.SurfaceDark,
                                    labelColor = PeachyColors.TextSecondary,
                                    selectedContainerColor = PeachyColors.PeachPrimary,
                                    selectedLabelColor = PeachyColors.OnPrimary,
                                    selectedLeadingIconColor = PeachyColors.OnPrimary
                                ),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                            )
                        }
                    }

                    if (isLoading && details == null) {
                        item(key = "loading_details") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = PeachyColors.PeachPrimary)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Loading live game stats & league standings...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PeachyColors.TextSecondary
                                    )
                                }
                            }
                        }
                    } else if (selectedTab == 0) {
                        // TAB 0: GAME STATS (Linescore + Team Stats + Leaders)
                        val lineScore = details?.lineScore
                        if (lineScore != null) {
                            item(key = "linescore") {
                                LineScoreCard(
                                    awayAbbr = game.awayAbbr,
                                    homeAbbr = game.homeAbbr,
                                    awayTotal = game.awayScore.ifBlank { "-" },
                                    homeTotal = game.homeScore.ifBlank { "-" },
                                    lineScore = lineScore
                                )
                            }
                        }

                        val stats = details?.teamStats.orEmpty()
                        if (stats.isNotEmpty()) {
                            item(key = "team_stats_card") {
                                TeamStatsComparisonCard(
                                    awayAbbr = game.awayAbbr,
                                    homeAbbr = game.homeAbbr,
                                    stats = stats
                                )
                            }
                        }

                        val leaders = details?.leaders.orEmpty()
                        if (leaders.isNotEmpty()) {
                            item(key = "leaders_header") {
                                Text(
                                    text = "Top Performers",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PeachyColors.TextPrimary
                                )
                            }
                            item(key = "leaders_row") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    leaders.forEach { leader ->
                                        PlayerLeaderCard(leader = leader)
                                    }
                                }
                            }
                        }

                        if (lineScore == null && stats.isEmpty() && leaders.isEmpty()) {
                            item(key = "stats_empty") {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (game.status == GameStatus.UPCOMING) {
                                                "Live box score starts at tipoff / kickoff"
                                            } else {
                                                "Detailed box score is not available for this matchup"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PeachyColors.TextPrimary
                                        )
                                        Text(
                                            text = "Switch to the ${game.league.shortLabel} Standings tab above to see current league rankings and team records.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PeachyColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // TAB 1: LEAGUE STANDINGS
                        val groups = details?.standings.orEmpty()
                        if (groups.isEmpty()) {
                            item(key = "standings_empty") {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                                ) {
                                    Text(
                                        text = "League standings are not available for ${game.league.displayName}.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PeachyColors.TextSecondary,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            if (groups.size > 1) {
                                item(key = "standings_group_chips") {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        itemsIndexed(groups) { idx, grp ->
                                            FilterChip(
                                                selected = selectedStandingsGroupIdx == idx,
                                                onClick = { selectedStandingsGroupIdx = idx },
                                                label = { Text(grp.name) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = PeachyColors.SurfaceDark,
                                                    labelColor = PeachyColors.TextSecondary,
                                                    selectedContainerColor = PeachyColors.PeachPrimary.copy(alpha = 0.25f),
                                                    selectedLabelColor = PeachyColors.PeachSoft
                                                ),
                                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                            )
                                        }
                                    }
                                }
                            }
                            val activeGroup = groups.getOrElse(selectedStandingsGroupIdx) { groups.first() }
                            item(key = "standings_table_${activeGroup.name}") {
                                LeagueStandingsCard(
                                    group = activeGroup,
                                    highlightAbbrs = setOf(
                                        game.awayAbbr.uppercase(),
                                        game.homeAbbr.uppercase()
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreboardTeamBlock(
    name: String,
    abbr: String,
    logoUrl: String?,
    score: String,
    record: String,
    alignEnd: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!alignEnd) {
                TeamCrest(logoUrl = logoUrl, abbr = abbr)
            }
            Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOf(abbr, record).filter { it.isNotBlank() }.joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary
                    )
                }
            }
            if (alignEnd) {
                TeamCrest(logoUrl = logoUrl, abbr = abbr)
            }
        }
        if (score.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = score,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PeachyColors.PeachSoft
            )
        }
    }
}

@Composable
private fun TeamCrest(logoUrl: String?, abbr: String) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(PeachyColors.SurfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = abbr,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            )
        } else {
            Text(
                text = abbr.take(3),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = PeachyColors.PeachPrimary
            )
        }
    }
}

@Composable
private fun LineScoreCard(
    awayAbbr: String,
    homeAbbr: String,
    awayTotal: String,
    homeTotal: String,
    lineScore: SportLineScore
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Scoring Breakdown",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = PeachyColors.TextPrimary
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "TEAM",
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachyColors.TextSecondary,
                    modifier = Modifier.width(58.dp)
                )
                lineScore.periodLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "T",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.PeachSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(38.dp)
                )
            }
            HorizontalDivider(color = PeachyColors.BorderSubtle)
            LineScoreTeamRow(abbr = awayAbbr, values = lineScore.awayValues, total = awayTotal)
            LineScoreTeamRow(abbr = homeAbbr, values = lineScore.homeValues, total = homeTotal)
        }
    }
}

@Composable
private fun LineScoreTeamRow(abbr: String, values: List<String>, total: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = abbr,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = PeachyColors.TextPrimary,
            modifier = Modifier.width(58.dp)
        )
        values.forEach { v ->
            Text(
                text = v,
                style = MaterialTheme.typography.bodySmall,
                color = PeachyColors.TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            text = total,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = PeachyColors.PeachPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(38.dp)
        )
    }
}

@Composable
private fun TeamStatsComparisonCard(
    awayAbbr: String,
    homeAbbr: String,
    stats: List<SportStatComparison>
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = awayAbbr,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.PeachPrimary
                )
                Text(
                    text = "Team Stats",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.TextPrimary
                )
                Text(
                    text = homeAbbr,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.LiveEmerald
                )
            }
            HorizontalDivider(color = PeachyColors.BorderSubtle)
            stats.forEach { stat ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stat.awayDisplay,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = PeachyColors.TextPrimary
                        )
                        Text(
                            text = stat.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = PeachyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stat.homeDisplay,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = PeachyColors.TextPrimary
                        )
                    }
                    val a = stat.awayNumeric?.coerceAtLeast(0f)
                    val h = stat.homeNumeric?.coerceAtLeast(0f)
                    if (a != null && h != null && (a + h) > 0f) {
                        val awayFraction = (a / (a + h)).coerceIn(0.05f, 0.95f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(PeachyColors.SurfaceHighlight),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(awayFraction)
                                    .fillMaxHeight()
                                    .background(PeachyColors.PeachPrimary)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f - awayFraction)
                                    .fillMaxHeight()
                                    .background(PeachyColors.LiveEmerald)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerLeaderCard(leader: SportPlayerLeader) {
    Surface(
        color = PeachyColors.SurfaceDark,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, PeachyColors.BorderSubtle)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(PeachyColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (!leader.headshotUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = leader.headshotUrl,
                        contentDescription = leader.playerName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = leader.teamAbbr.take(3),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PeachyColors.PeachPrimary
                    )
                }
            }
            Column {
                Text(
                    text = "${leader.category} • ${leader.teamAbbr}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachyColors.PeachSoft
                )
                Text(
                    text = leader.playerName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.TextPrimary
                )
                Text(
                    text = leader.statDisplay,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PeachyColors.PeachPrimary
                )
            }
        }
    }
}

@Composable
private fun LeagueStandingsCard(
    group: SportStandingGroup,
    highlightAbbrs: Set<String>
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = group.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = PeachyColors.PeachSoft
            )
            // Table header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#", style = MaterialTheme.typography.labelSmall, color = PeachyColors.TextSecondary, modifier = Modifier.width(26.dp))
                Text("TEAM", style = MaterialTheme.typography.labelSmall, color = PeachyColors.TextSecondary, modifier = Modifier.weight(1f))
                Text("W", style = MaterialTheme.typography.labelSmall, color = PeachyColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                Text("L", style = MaterialTheme.typography.labelSmall, color = PeachyColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                if (group.rows.any { it.tiesOrOtl.isNotBlank() && it.tiesOrOtl != "0" }) {
                    Text(
                        if (group.usesPointsTable) "T/OT" else "T",
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(36.dp)
                    )
                }
                Text(
                    if (group.usesPointsTable) "PTS" else "PCT",
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachyColors.TextSecondary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(46.dp)
                )
                Text(
                    if (group.usesPointsTable) "DIFF" else "GB",
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachyColors.TextSecondary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(42.dp)
                )
                Text("STRK", style = MaterialTheme.typography.labelSmall, color = PeachyColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.width(42.dp))
            }
            HorizontalDivider(color = PeachyColors.BorderSubtle)
            val showTiesCol = group.rows.any { it.tiesOrOtl.isNotBlank() && it.tiesOrOtl != "0" }
            group.rows.forEach { row ->
                val isPlayingTeam = row.teamAbbr.uppercase() in highlightAbbrs
                Surface(
                    color = if (isPlayingTeam) PeachyColors.PeachPrimary.copy(alpha = 0.16f) else PeachyColors.SurfaceDark,
                    border = if (isPlayingTeam) BorderStroke(1.dp, PeachyColors.PeachPrimary.copy(alpha = 0.65f)) else null,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = row.rank.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isPlayingTeam) PeachyColors.PeachPrimary else PeachyColors.TextSecondary,
                            modifier = Modifier.width(24.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (!row.logoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = row.logoUrl,
                                    contentDescription = row.teamAbbr,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = row.teamName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isPlayingTeam) FontWeight.Bold else FontWeight.Medium,
                                color = if (isPlayingTeam) PeachyColors.PeachSoft else PeachyColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(row.wins.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall, color = PeachyColors.TextPrimary, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                        Text(row.losses.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall, color = PeachyColors.TextPrimary, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                        if (showTiesCol) {
                            Text(row.tiesOrOtl.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall, color = PeachyColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.width(36.dp))
                        }
                        Text(
                            row.pctOrPts.ifBlank { "-" },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPlayingTeam) PeachyColors.PeachPrimary else PeachyColors.TextPrimary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(46.dp)
                        )
                        Text(row.gamesBehindOrDiff.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall, color = PeachyColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.width(42.dp))
                        Text(row.streak.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall, color = PeachyColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.width(42.dp))
                    }
                }
            }
        }
    }
}
