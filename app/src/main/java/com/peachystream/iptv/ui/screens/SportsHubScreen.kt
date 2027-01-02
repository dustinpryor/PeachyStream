package com.peachystream.iptv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.peachystream.iptv.ui.components.peachyClickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.SportsHubPreferences
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGame
import com.peachystream.iptv.data.sports.SportGameDetails
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsChannelMatcher
import com.peachystream.iptv.data.sports.SportsDateWindow
import com.peachystream.iptv.data.sports.SportsHubOrganizer
import com.peachystream.iptv.data.sports.SportsLeague
import com.peachystream.iptv.data.sports.SportsTeamDirectory
import com.peachystream.iptv.ui.components.SportsGameDetailsDialog
import com.peachystream.iptv.ui.components.SportsGameQuickActionsDialog
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SportsHubScreen(
    games: List<SportGameWithChannels>,
    channelSearchResults: List<ChannelEntity>,
    sportsPreferences: SportsHubPreferences,
    selectedLeague: SportsLeague?,
    isRefreshing: Boolean,
    isTv: Boolean = false,
    selectedGameDetails: SportGameDetails? = null,
    isLoadingGameDetails: Boolean = false,
    onLoadGameDetails: (SportGame) -> Unit = {},
    onClearGameDetails: () -> Unit = {},
    onSearchChannels: (String) -> Unit,
    onSelectLeague: (SportsLeague?) -> Unit,
    onSetLeagueHidden: (SportsLeague, Boolean) -> Unit,
    onClearHiddenLeagues: () -> Unit,
    onSetLeagueFavorite: (SportsLeague, Boolean) -> Unit,
    onToggleFavoriteTeam: (String) -> Unit,
    onRefresh: () -> Unit,
    onWatchChannel: (ChannelEntity) -> Unit,
    onPinChannel: (matchKey: String, channelId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var liveOnly by remember { mutableStateOf(false) }
    var selectedDayOffset by remember { mutableIntStateOf(0) }
    var detailsGame by remember { mutableStateOf<SportGameWithChannels?>(null) }
    var pickingForGame by remember { mutableStateOf<SportGameWithChannels?>(null) }
    var longPressedGame by remember { mutableStateOf<SportGameWithChannels?>(null) }
    var showCustomizeDialog by remember { mutableStateOf(false) }
    // 5-day strip (-1..+3): start at index 0 so Yesterday, Today, and the next 3 days are immediately visible
    val calendarListState = rememberLazyListState(initialFirstVisibleItemIndex = 0)

    LaunchedEffect(Unit) {
        if (games.isEmpty() && !isRefreshing) {
            onRefresh()
        }
    }

    val visibleLeagues = remember(sportsPreferences.hiddenLeagues, sportsPreferences.favoriteLeagues) {
        SportsHubOrganizer.visibleLeaguesOrdered(
            hiddenLeagues = sportsPreferences.hiddenLeagues,
            favoriteLeagues = sportsPreferences.favoriteLeagues
        )
    }

    val dayCounts = remember(games, sportsPreferences.hiddenLeagues, selectedLeague) {
        SportsHubOrganizer.countGamesByDayOffset(
            games = games,
            hiddenLeagues = sportsPreferences.hiddenLeagues,
            selectedLeague = selectedLeague
        )
    }

    val filteredGames = remember(games, sportsPreferences, selectedLeague, liveOnly, selectedDayOffset) {
        SportsHubOrganizer.filterAndSortGames(
            games = games,
            hiddenLeagues = sportsPreferences.hiddenLeagues,
            favoriteLeagues = sportsPreferences.favoriteLeagues,
            favoriteTeams = sportsPreferences.favoriteTeams,
            selectedLeague = selectedLeague,
            liveOnly = liveOnly,
            selectedDayOffset = if (liveOnly) null else selectedDayOffset
        )
    }

    val liveCount = remember(games, sportsPreferences.hiddenLeagues) {
        games.count {
            it.game.status == GameStatus.LIVE && it.game.league.name !in sportsPreferences.hiddenLeagues
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PeachyColors.ObsidianBg)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Sports Hub",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PeachyColors.TextPrimary
                    )
                    if (liveCount > 0) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            color = PeachyColors.LiveRed.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(PeachyColors.LiveRed)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "$liveCount LIVE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PeachyColors.LiveRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                val customSummary = buildList {
                    if (sportsPreferences.favoriteTeams.isNotEmpty()) {
                        add("${sportsPreferences.favoriteTeams.size} fav teams")
                    }
                    if (sportsPreferences.favoriteLeagues.isNotEmpty()) {
                        add("${sportsPreferences.favoriteLeagues.size} fav leagues")
                    }
                    if (sportsPreferences.hiddenLeagues.isNotEmpty()) {
                        add("${sportsPreferences.hiddenLeagues.size} hidden")
                    }
                }.joinToString(" • ")

                Text(
                    text = customSummary.ifBlank { "Yesterday through next 3 days • broadcast channels matched" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = PeachyColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = liveOnly,
                    onClick = {
                        liveOnly = !liveOnly
                        if (liveOnly) selectedDayOffset = 0
                    },
                    label = { Text("Live") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PeachyColors.LiveRed.copy(alpha = 0.22f),
                        selectedLabelColor = PeachyColors.LiveRed
                    ),
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                )
                IconButton(
                    onClick = { showCustomizeDialog = true },
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                ) {
                    val hasCustomization = sportsPreferences.hiddenLeagues.isNotEmpty() ||
                        sportsPreferences.favoriteLeagues.isNotEmpty() ||
                        sportsPreferences.favoriteTeams.isNotEmpty()
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Customize Sports Hub",
                        tint = if (hasCustomization) PeachyColors.PeachPrimary else PeachyColors.TextSecondary
                    )
                }
                IconButton(onClick = onRefresh) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = PeachyColors.PeachPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh scores",
                            tint = PeachyColors.PeachPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Simple 5-day calendar strip: Yesterday (-1), Today (0), Next 3 days (+1..+3)
        LazyRow(
            state = calendarListState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(SportsDateWindow.ALL_DAY_OFFSETS, key = { it }) { offset ->
                val dayMs = remember(offset) { SportsDateWindow.dayStartMs(offset) }
                val isSelected = !liveOnly && selectedDayOffset == offset
                val isToday = offset == 0
                val gameCount = dayCounts[offset] ?: 0
                val topLabel = remember(offset, dayMs) {
                    when (offset) {
                        -1 -> "Yest"
                        0 -> "Today"
                        1 -> "Tom"
                        else -> SimpleDateFormat("EEE", Locale.US).format(Date(dayMs))
                    }
                }
                val dateLabel = remember(dayMs) {
                    SimpleDateFormat("MMM d", Locale.US).format(Date(dayMs))
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) PeachyColors.PeachPrimary else PeachyColors.SurfaceDark,
                    border = when {
                        isSelected -> null
                        isToday -> BorderStroke(1.dp, PeachyColors.PeachPrimary.copy(alpha = 0.65f))
                        else -> BorderStroke(1.dp, PeachyColors.BorderSubtle)
                    },
                    modifier = Modifier
                        .width(74.dp)
                        .tvFocusHighlight(RoundedCornerShape(14.dp))
                        .clickable {
                            selectedDayOffset = offset
                            liveOnly = false
                        }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = topLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isSelected -> PeachyColors.OnPrimary
                                isToday -> PeachyColors.PeachPrimary
                                else -> PeachyColors.TextSecondary
                            },
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) PeachyColors.OnPrimary else PeachyColors.TextPrimary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (gameCount > 0) "$gameCount" else "—",
                            fontSize = 10.sp,
                            fontWeight = if (gameCount > 0) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                isSelected -> PeachyColors.OnPrimary.copy(alpha = 0.85f)
                                gameCount > 0 -> PeachyColors.PeachSoft
                                else -> PeachyColors.TextSecondary.copy(alpha = 0.5f)
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedLeague == null,
                    onClick = { onSelectLeague(null) },
                    label = { Text("All Sports") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = PeachyColors.SurfaceDark,
                        labelColor = PeachyColors.TextSecondary,
                        selectedContainerColor = PeachyColors.PeachPrimary,
                        selectedLabelColor = PeachyColors.OnPrimary
                    ),
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                )
            }
            items(visibleLeagues, key = { it.name }) { league ->
                val isFavLeague = league.name in sportsPreferences.favoriteLeagues
                FilterChip(
                    selected = selectedLeague == league,
                    onClick = { onSelectLeague(league) },
                    leadingIcon = if (isFavLeague) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = if (selectedLeague == league) PeachyColors.OnPrimary else PeachyColors.AmberStar,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        null
                    },
                    label = { Text(league.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = PeachyColors.SurfaceDark,
                        labelColor = PeachyColors.TextSecondary,
                        selectedContainerColor = PeachyColors.PeachPrimary,
                        selectedLabelColor = PeachyColors.OnPrimary
                    ),
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filteredGames.isEmpty()) {
            val selectedDayTitle = remember(selectedDayOffset) {
                when (selectedDayOffset) {
                    -1 -> "Yesterday"
                    0 -> "Today"
                    1 -> "Tomorrow"
                    else -> SimpleDateFormat("EEE, MMM d", Locale.US)
                        .format(Date(SportsDateWindow.dayStartMs(selectedDayOffset)))
                }
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = PeachyColors.PeachPrimary.copy(alpha = 0.5f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when {
                            isRefreshing -> "Loading scoreboards..."
                            liveOnly -> "No live games right now"
                            else -> "No games for $selectedDayTitle"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = PeachyColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pick another day above or adjust your sport filters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.TextSecondary
                    )
                    if (selectedDayOffset != 0 || liveOnly) {
                        Spacer(modifier = Modifier.height(10.dp))
                        TextButton(
                            onClick = {
                                liveOnly = false
                                selectedDayOffset = 0
                            }
                        ) {
                            Text("Back to Today", color = PeachyColors.PeachPrimary)
                        }
                    }
                }
            }
        } else if (isTv) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                gridItems(filteredGames, key = { it.game.id }) { item ->
                    val isFavTeamGame = SportsHubOrganizer.matchesFavoriteTeam(
                        item.game,
                        sportsPreferences.favoriteTeams
                    )
                    val isFavLeagueGame = item.game.league.name in sportsPreferences.favoriteLeagues
                    SportGameCard(
                        item = item,
                        isFavoriteTeamGame = isFavTeamGame,
                        isFavoriteLeagueGame = isFavLeagueGame,
                        onOpenDetails = {
                            detailsGame = item
                            onLoadGameDetails(item.game)
                        },
                        onWatchPrimary = { ch -> onWatchChannel(ch) },
                        onOpenChannelPicker = { pickingForGame = item },
                        onLongClick = { longPressedGame = item }
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredGames, key = { it.game.id }) { item ->
                    val isFavTeamGame = SportsHubOrganizer.matchesFavoriteTeam(
                        item.game,
                        sportsPreferences.favoriteTeams
                    )
                    val isFavLeagueGame = item.game.league.name in sportsPreferences.favoriteLeagues
                    SportGameCard(
                        item = item,
                        isFavoriteTeamGame = isFavTeamGame,
                        isFavoriteLeagueGame = isFavLeagueGame,
                        onOpenDetails = {
                            detailsGame = item
                            onLoadGameDetails(item.game)
                        },
                        onWatchPrimary = { ch -> onWatchChannel(ch) },
                        onOpenChannelPicker = { pickingForGame = item },
                        onLongClick = { longPressedGame = item }
                    )
                }
            }
        }
    }

    detailsGame?.let { target ->
        // Keep detailsGame in sync with latest scores/channels if refreshed
        val liveTarget = games.firstOrNull { it.game.id == target.game.id } ?: target
        SportsGameDetailsDialog(
            item = liveTarget,
            details = selectedGameDetails?.takeIf { it.gameId == liveTarget.game.id },
            isLoading = isLoadingGameDetails,
            onRefresh = { onLoadGameDetails(liveTarget.game) },
            onWatchChannel = { ch ->
                detailsGame = null
                onClearGameDetails()
                onWatchChannel(ch)
            },
            onOpenChannelPicker = {
                pickingForGame = liveTarget
            },
            onDismiss = {
                detailsGame = null
                onClearGameDetails()
            }
        )
    }

    longPressedGame?.let { target ->
        SportsGameQuickActionsDialog(
            item = target,
            favoriteTeams = sportsPreferences.favoriteTeams,
            favoriteLeagues = sportsPreferences.favoriteLeagues,
            onWatchPrimary = { ch -> onWatchChannel(ch) },
            onOpenChannelPicker = { pickingForGame = target },
            onToggleFavoriteTeam = onToggleFavoriteTeam,
            onToggleFavoriteLeague = onSetLeagueFavorite,
            onHideLeague = { league -> onSetLeagueHidden(league, true) },
            onDismiss = { longPressedGame = null }
        )
    }

    pickingForGame?.let { target ->
        SportsChannelPickerDialog(
            gameWithChannels = target,
            searchResults = channelSearchResults,
            onSearchChange = onSearchChannels,
            onDismiss = {
                onSearchChannels("")
                pickingForGame = null
            },
            onWatch = { ch ->
                onSearchChannels("")
                pickingForGame = null
                onWatchChannel(ch)
            },
            onPin = { key, ch ->
                onPinChannel(key, ch.id)
            }
        )
    }

    if (showCustomizeDialog) {
        CustomizeSportsHubDialog(
            preferences = sportsPreferences,
            activeGames = games,
            onSetLeagueHidden = onSetLeagueHidden,
            onClearHiddenLeagues = onClearHiddenLeagues,
            onSetLeagueFavorite = onSetLeagueFavorite,
            onToggleFavoriteTeam = onToggleFavoriteTeam,
            onDismiss = { showCustomizeDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SportGameCard(
    item: SportGameWithChannels,
    isFavoriteTeamGame: Boolean,
    isFavoriteLeagueGame: Boolean,
    onOpenDetails: () -> Unit,
    onWatchPrimary: (ChannelEntity) -> Unit,
    onOpenChannelPicker: () -> Unit,
    onLongClick: () -> Unit
) {
    val game = item.game
    val primary = item.primaryChannel
    val isLive = game.status == GameStatus.LIVE

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
        border = if (isFavoriteTeamGame) BorderStroke(1.5.dp, PeachyColors.AmberStar.copy(alpha = 0.7f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(RoundedCornerShape(18.dp))
            .peachyClickable(
                onClick = onOpenDetails,
                onLongClick = onLongClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isLive) {
                        Brush.horizontalGradient(
                            listOf(
                                PeachyColors.PeachCoral.copy(alpha = 0.14f),
                                PeachyColors.SurfaceDark
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(PeachyColors.SurfaceDark, PeachyColors.SurfaceDark)
                        )
                    }
                )
                .padding(16.dp)
        ) {
            // Top bar: League badge + Favorite badge + Live/Clock status + Broadcast Networks
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Surface(
                        color = PeachyColors.SurfaceHighlight,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            if (isFavoriteTeamGame || isFavoriteLeagueGame) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = "Favorite",
                                    tint = PeachyColors.AmberStar,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            Text(
                                text = game.league.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = PeachyColors.PeachSoft,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isLive) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(PeachyColors.LiveRed)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = game.statusDetail.ifBlank { game.status.name },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isLive) PeachyColors.LiveRed else PeachyColors.TextSecondary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (game.broadcastNetworks.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "TV: ${game.broadcastNetworks.take(2).joinToString(" • ")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = PeachyColors.PeachPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Matchup & Scores
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TeamRow(
                    name = game.awayTeam,
                    abbr = game.awayAbbr,
                    logoUrl = game.awayLogoUrl,
                    score = game.awayScore,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "VS",
                    style = MaterialTheme.typography.labelMedium,
                    color = PeachyColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                TeamRow(
                    name = game.homeTeam,
                    abbr = game.homeAbbr,
                    logoUrl = game.homeLogoUrl,
                    score = game.homeScore,
                    alignEnd = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Broadcast Channel Link & Actions
            if (primary != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onWatchPrimary(primary.channel) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLive) PeachyColors.PeachPrimary else PeachyColors.SurfaceHighlight,
                            contentColor = if (isLive) PeachyColors.OnPrimary else PeachyColors.TextPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusHighlight(RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Watch on ${primary.channel.name}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenChannelPicker,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "All channels",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${item.matchedChannels.size}")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Matched: ${primary.matchReason}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (primary.isPinned) PeachyColors.LiveEmerald else PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onOpenChannelPicker,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusHighlight(RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Filled.LiveTv, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Link a channel from your playlist")
                }
            }
        }
    }
}

@Composable
private fun TeamRow(
    name: String,
    abbr: String,
    logoUrl: String?,
    score: String,
    alignEnd: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start
    ) {
        if (alignEnd && score.isNotBlank()) {
            Text(
                text = score,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PeachyColors.TextPrimary
            )
            Spacer(modifier = Modifier.width(10.dp))
        }

        if (!alignEnd) {
            TeamBadge(abbr = abbr, logoUrl = logoUrl)
            Spacer(modifier = Modifier.width(8.dp))
        }

        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            color = PeachyColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )

        if (alignEnd) {
            Spacer(modifier = Modifier.width(8.dp))
            TeamBadge(abbr = abbr, logoUrl = logoUrl)
        }

        if (!alignEnd && score.isNotBlank()) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = score,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PeachyColors.TextPrimary
            )
        }
    }
}

@Composable
private fun TeamBadge(abbr: String, logoUrl: String?) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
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
                style = MaterialTheme.typography.labelMedium,
                color = PeachyColors.PeachPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomizeSportsHubDialog(
    preferences: SportsHubPreferences,
    activeGames: List<SportGameWithChannels>,
    onSetLeagueHidden: (SportsLeague, Boolean) -> Unit,
    onClearHiddenLeagues: () -> Unit,
    onSetLeagueFavorite: (SportsLeague, Boolean) -> Unit,
    onToggleFavoriteTeam: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0 = Sports & Leagues, 1 = Favorite Teams
    var teamSearch by remember { mutableStateOf("") }
    var selectedSport by remember { mutableStateOf<String?>(null) }
    var selectedLeague by remember { mutableStateOf<SportsLeague?>(null) }
    var expandedLeagues by remember { mutableStateOf(setOf(SportsLeague.NBA.name)) }

    val availableLeaguesForSport = remember(selectedSport) {
        if (selectedSport == null) {
            SportsLeague.entries
        } else {
            SportsLeague.entries.filter { it.sportCategory.equals(selectedSport, ignoreCase = true) }
        }
    }

    val groupedTeams = remember(activeGames, selectedSport, selectedLeague, teamSearch) {
        SportsTeamDirectory.buildGroupedTeams(
            activeGames = activeGames,
            selectedSport = selectedSport,
            selectedLeague = selectedLeague,
            searchQuery = teamSearch
        )
    }

    val favoriteLowerSet = remember(preferences.favoriteTeams) {
        preferences.favoriteTeams.map { it.lowercase() }.toSet()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PeachyColors.SurfaceDark,
        title = {
            Column {
                Text("Customize Sports Hub", color = PeachyColors.TextPrimary)
                Text(
                    text = "Hide sports or star favorite leagues & teams to show first",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PeachyColors.TextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text("Sports & Leagues") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PeachyColors.PeachPrimary,
                            selectedLabelColor = PeachyColors.OnPrimary
                        )
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = {
                            Text(
                                if (preferences.favoriteTeams.isNotEmpty()) {
                                    "Teams (${preferences.favoriteTeams.size})"
                                } else {
                                    "Teams"
                                }
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PeachyColors.PeachPrimary,
                            selectedLabelColor = PeachyColors.OnPrimary
                        )
                    )
                }

                if (activeTab == 0) {
                    if (preferences.hiddenLeagues.isNotEmpty()) {
                        OutlinedButton(onClick = onClearHiddenLeagues) {
                            Text("Show All Sports (${preferences.hiddenLeagues.size} hidden)")
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(SportsLeague.entries, key = { it.name }) { league ->
                            val isHidden = league.name in preferences.hiddenLeagues
                            val isFav = league.name in preferences.favoriteLeagues
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (!isHidden) PeachyColors.SurfaceElevated else PeachyColors.ObsidianBg.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { onSetLeagueFavorite(league, !isFav) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                            contentDescription = "Favorite league",
                                            tint = if (isFav) PeachyColors.AmberStar else PeachyColors.TextSecondary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = league.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (!isHidden) PeachyColors.TextPrimary else PeachyColors.TextSecondary
                                        )
                                        Text(
                                            text = "${league.sportCategory} • " + when {
                                                isHidden -> "Hidden"
                                                isFav -> "Pinned first"
                                                else -> "Visible"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isFav) PeachyColors.AmberStar else PeachyColors.TextSecondary
                                        )
                                    }
                                    Switch(
                                        checked = !isHidden,
                                        onCheckedChange = { visible -> onSetLeagueHidden(league, !visible) },
                                        colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Search or custom add team
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = teamSearch,
                            onValueChange = { teamSearch = it },
                            placeholder = { Text("Search teams or add custom...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = PeachyColors.PeachPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (teamSearch.isNotEmpty()) {
                                    IconButton(onClick = { teamSearch = "" }) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear",
                                            tint = PeachyColors.TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        if (teamSearch.trim().length >= 2) {
                            IconButton(
                                onClick = {
                                    val cleaned = teamSearch.trim()
                                    if (cleaned.isNotBlank()) {
                                        onToggleFavoriteTeam(cleaned)
                                        teamSearch = ""
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Add custom team",
                                    tint = PeachyColors.PeachPrimary
                                )
                            }
                        }
                    }

                    // Sport filter row
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSport == null,
                                onClick = {
                                    selectedSport = null
                                    selectedLeague = null
                                },
                                label = { Text("All Sports") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PeachyColors.PeachPrimary,
                                    selectedLabelColor = PeachyColors.OnPrimary
                                )
                            )
                        }
                        items(SportsTeamDirectory.sportCategories) { sport ->
                            FilterChip(
                                selected = selectedSport == sport,
                                onClick = {
                                    selectedSport = sport
                                    selectedLeague = null
                                },
                                label = { Text(sport) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PeachyColors.PeachPrimary,
                                    selectedLabelColor = PeachyColors.OnPrimary
                                )
                            )
                        }
                    }

                    // League sub-filter row when more than one league exists in the active sport
                    if (availableLeaguesForSport.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedLeague == null,
                                    onClick = { selectedLeague = null },
                                    label = { Text("All Leagues") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PeachyColors.PeachPrimary.copy(alpha = 0.24f),
                                        selectedLabelColor = PeachyColors.PeachSoft
                                    )
                                )
                            }
                            items(availableLeaguesForSport, key = { it.name }) { league ->
                                FilterChip(
                                    selected = selectedLeague == league,
                                    onClick = { selectedLeague = league },
                                    label = { Text(league.displayName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PeachyColors.PeachPrimary.copy(alpha = 0.24f),
                                        selectedLabelColor = PeachyColors.PeachSoft
                                    )
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 210.dp, max = 330.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (preferences.favoriteTeams.isNotEmpty() && teamSearch.isBlank()) {
                            item(key = "followed_teams_header") {
                                Column {
                                    Text(
                                        text = "Following (${preferences.favoriteTeams.size}) — shown first",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PeachyColors.PeachSoft
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        preferences.favoriteTeams.sorted().forEach { team ->
                                            FilterChip(
                                                selected = true,
                                                onClick = { onToggleFavoriteTeam(team) },
                                                label = { Text(team) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Filled.Star,
                                                        contentDescription = null,
                                                        tint = PeachyColors.AmberStar,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                trailingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Filled.Close,
                                                        contentDescription = "Remove",
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = PeachyColors.PeachPrimary.copy(alpha = 0.24f),
                                                    selectedLabelColor = PeachyColors.TextPrimary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (groupedTeams.isEmpty()) {
                            item(key = "no_team_matches") {
                                Text(
                                    text = "No matching teams. Tap + above to follow \"${teamSearch.trim()}\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PeachyColors.TextSecondary
                                )
                            }
                        } else {
                            items(groupedTeams, key = { it.league.name }) { group ->
                                val autoExpand = selectedSport != null ||
                                    selectedLeague != null ||
                                    teamSearch.isNotBlank() ||
                                    groupedTeams.size == 1
                                val isExpanded = autoExpand || group.league.name in expandedLeagues
                                val followedInLeague = group.teams.count { it.lowercase() in favoriteLowerSet }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = PeachyColors.SurfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    expandedLeagues = if (group.league.name in expandedLeagues) {
                                                        expandedLeagues - group.league.name
                                                    } else {
                                                        expandedLeagues + group.league.name
                                                    }
                                                },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${group.sport} • ${group.league.displayName}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PeachyColors.TextPrimary
                                                )
                                                Text(
                                                    text = buildString {
                                                        append("${group.teams.size} teams")
                                                        if (followedInLeague > 0) {
                                                            append(" • $followedInLeague followed")
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (followedInLeague > 0) PeachyColors.AmberStar else PeachyColors.TextSecondary
                                                )
                                            }
                                            if (!autoExpand) {
                                                Icon(
                                                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                                                    tint = PeachyColors.PeachPrimary
                                                )
                                            }
                                        }

                                        if (isExpanded) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                group.teams.forEach { team ->
                                                    val isFollowed = team.lowercase() in favoriteLowerSet
                                                    FilterChip(
                                                        selected = isFollowed,
                                                        onClick = { onToggleFavoriteTeam(team) },
                                                        label = { Text(team) },
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = if (isFollowed) Icons.Filled.Star else Icons.Filled.Add,
                                                                contentDescription = null,
                                                                tint = if (isFollowed) PeachyColors.AmberStar else PeachyColors.TextSecondary,
                                                                modifier = Modifier.size(15.dp)
                                                            )
                                                        },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            containerColor = PeachyColors.SurfaceDark,
                                                            labelColor = PeachyColors.TextPrimary,
                                                            selectedContainerColor = PeachyColors.PeachPrimary.copy(alpha = 0.24f),
                                                            selectedLabelColor = PeachyColors.TextPrimary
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
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = PeachyColors.PeachPrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
internal fun SportsChannelPickerDialog(
    gameWithChannels: SportGameWithChannels,
    searchResults: List<ChannelEntity>,
    onSearchChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onWatch: (ChannelEntity) -> Unit,
    onPin: (matchKey: String, channel: ChannelEntity) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val pinKey = remember(gameWithChannels) {
        gameWithChannels.game.broadcastNetworks.firstOrNull()
            ?.let { SportsChannelMatcher.normalizeNetworkKey(it) }
            ?.takeIf { it.isNotBlank() }
            ?: gameWithChannels.game.homeTeam.lowercase().trim()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PeachyColors.SurfaceDark,
        title = {
            Column {
                Text(
                    text = "${gameWithChannels.game.awayTeam} vs ${gameWithChannels.game.homeTeam}",
                    style = MaterialTheme.typography.titleLarge,
                    color = PeachyColors.TextPrimary
                )
                if (gameWithChannels.game.broadcastNetworks.isNotEmpty()) {
                    Text(
                        text = "Broadcast: ${gameWithChannels.game.broadcastNetworks.joinToString(", ")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.PeachPrimary
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = search,
                    onValueChange = {
                        search = it
                        onSearchChange(it)
                    },
                    placeholder = { Text("Search any channel to watch or pin...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (search.isBlank()) {
                        if (gameWithChannels.matchedChannels.isEmpty()) {
                            item {
                                Text(
                                    text = "No automatic channel matches found. Type above to search your playlist and pin a channel for ${pinKey.uppercase()}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PeachyColors.TextSecondary
                                )
                            }
                        } else {
                            items(gameWithChannels.matchedChannels, key = { it.channel.id }) { cand ->
                                ChannelPickerRow(
                                    channel = cand.channel,
                                    subtitle = cand.matchReason,
                                    isPinned = cand.isPinned,
                                    onWatch = { onWatch(cand.channel) },
                                    onPin = { onPin(cand.matchedNetworkKey ?: pinKey, cand.channel) }
                                )
                            }
                        }
                    } else {
                        items(searchResults, key = { it.id }) { ch ->
                            ChannelPickerRow(
                                channel = ch,
                                subtitle = ch.groupTitle,
                                isPinned = false,
                                onWatch = { onWatch(ch) },
                                onPin = { onPin(pinKey, ch) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PeachyColors.PeachPrimary)
            }
        }
    )
}

@Composable
private fun ChannelPickerRow(
    channel: ChannelEntity,
    subtitle: String,
    isPinned: Boolean,
    onWatch: () -> Unit,
    onPin: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = PeachyColors.SurfaceElevated,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onWatch)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = PeachyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isPinned) PeachyColors.LiveEmerald else PeachyColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onPin) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = "Pin preferred channel",
                    tint = if (isPinned) PeachyColors.LiveEmerald else PeachyColors.TextSecondary
                )
            }
            IconButton(onClick = onWatch) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Watch",
                    tint = PeachyColors.PeachPrimary
                )
            }
        }
    }
}
