package com.peachystream.iptv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.peachystream.iptv.ui.components.peachyClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.SeriesEpisodeEntity
import com.peachystream.iptv.data.local.SportsHubPreferences
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.remote.LinkedActorFilmography
import com.peachystream.iptv.data.remote.VodCastMember
import com.peachystream.iptv.data.remote.VodRichMetadata
import com.peachystream.iptv.data.search.LiveChannelSearchHit
import com.peachystream.iptv.data.search.UniversalSearchFilter
import com.peachystream.iptv.data.search.UniversalSearchResults
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsLeague
import com.peachystream.iptv.data.vod.VodTitleGrouper
import com.peachystream.iptv.ui.components.ChannelQuickActionsDialog
import com.peachystream.iptv.ui.components.SportsGameQuickActionsDialog
import com.peachystream.iptv.ui.components.VodQuickActionsDialog
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversalSearchScreen(
    query: String,
    results: UniversalSearchResults,
    showBackButton: Boolean,
    sportsPreferences: SportsHubPreferences = SportsHubPreferences(),
    sportsChannelSearchResults: List<ChannelEntity>,
    selectedSeriesEpisodes: List<SeriesEpisodeEntity>,
    isLoadingEpisodes: Boolean,
    selectedVodMetadata: VodRichMetadata?,
    isLoadingVodMetadata: Boolean,
    vodMetadataError: String?,
    relatedVodItems: List<VodItemEntity> = emptyList(),
    selectedActorFilmography: LinkedActorFilmography? = null,
    isLoadingActorFilmography: Boolean = false,
    actorFilmographyError: String? = null,
    hasTmdbApiKey: Boolean,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onEnsureSportsLoaded: () -> Unit,
    onWatchChannel: (ChannelEntity) -> Unit,
    onOpenCatchup: ((ChannelEntity) -> Unit)? = null,
    onToggleChannelFavorite: (ChannelEntity) -> Unit,
    onSearchSportsPickerChannels: (String) -> Unit,
    onPinSportsChannel: (matchKey: String, channelId: Long) -> Unit,
    onToggleFavoriteSportsTeam: ((String) -> Unit)? = null,
    onSetSportsLeagueFavorite: ((SportsLeague, Boolean) -> Unit)? = null,
    onSetSportsLeagueHidden: ((SportsLeague, Boolean) -> Unit)? = null,
    onLoadEpisodes: (VodItemEntity) -> Unit,
    onLoadVodMetadata: (VodItemEntity) -> Unit,
    onClearVodMetadata: () -> Unit,
    onLoadActorFilmography: (VodCastMember) -> Unit = {},
    onClearActorFilmography: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onPlayMovie: (VodItemEntity, Boolean) -> Unit,
    onPlayEpisode: (VodItemEntity, SeriesEpisodeEntity, Boolean) -> Unit,
    onToggleVodFavorite: (VodItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(UniversalSearchFilter.ALL) }
    var selectedVod by remember { mutableStateOf<VodItemEntity?>(null) }
    var detailHistory by remember { mutableStateOf<List<VodItemEntity>>(emptyList()) }
    var pickingForGame by remember { mutableStateOf<SportGameWithChannels?>(null) }
    var longPressedChannel by remember { mutableStateOf<ChannelEntity?>(null) }
    var longPressedVod by remember { mutableStateOf<VodItemEntity?>(null) }
    var longPressedGame by remember { mutableStateOf<SportGameWithChannels?>(null) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        onEnsureSportsLoaded()
        runCatching { focusRequester.requestFocus() }
    }

    val showSports = selectedFilter == UniversalSearchFilter.ALL || selectedFilter == UniversalSearchFilter.SPORTS
    val showLive = selectedFilter == UniversalSearchFilter.ALL || selectedFilter == UniversalSearchFilter.LIVE_TV
    val showMovies = selectedFilter == UniversalSearchFilter.ALL || selectedFilter == UniversalSearchFilter.MOVIES
    val showShows = selectedFilter == UniversalSearchFilter.ALL || selectedFilter == UniversalSearchFilter.SHOWS

    val visibleSports = if (showSports) results.sportsGames else emptyList()
    val visibleLive = if (showLive) results.liveChannels else emptyList()
    val groupedMovieResults = remember(results.movies) { VodTitleGrouper.groupItems(results.movies) }
    val groupedShowResults = remember(results.shows) { VodTitleGrouper.groupItems(results.shows) }
    val visibleMovies = if (showMovies) groupedMovieResults else emptyList()
    val visibleShows = if (showShows) groupedShowResults else emptyList()
    val visibleTotal = visibleSports.size + visibleLive.size + visibleMovies.size + visibleShows.size

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PeachyColors.ObsidianBg)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header + Search Input
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showBackButton) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = PeachyColors.TextPrimary
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = {
                    Text(
                        "Search Live TV, Movies, Shows, Sports...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = PeachyColors.PeachPrimary
                    )
                },
                trailingIcon = {
                    if (results.isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = PeachyColors.PeachPrimary
                        )
                    } else if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = PeachyColors.TextSecondary
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PeachyColors.PeachPrimary,
                    unfocusedBorderColor = PeachyColors.BorderSubtle,
                    focusedContainerColor = PeachyColors.SurfaceDark,
                    unfocusedContainerColor = PeachyColors.SurfaceDark,
                    focusedTextColor = PeachyColors.TextPrimary,
                    unfocusedTextColor = PeachyColors.TextPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Scope filter chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(UniversalSearchFilter.entries, key = { it.name }) { filter ->
                val count = when (filter) {
                    UniversalSearchFilter.ALL -> results.sportsGames.size + results.liveChannels.size + groupedMovieResults.size + groupedShowResults.size
                    UniversalSearchFilter.SPORTS -> results.sportsGames.size
                    UniversalSearchFilter.LIVE_TV -> results.liveChannels.size
                    UniversalSearchFilter.MOVIES -> groupedMovieResults.size
                    UniversalSearchFilter.SHOWS -> groupedShowResults.size
                }
                val label = if (query.trim().length >= 2) "${filter.label} ($count)" else filter.label
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(label) },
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

        when {
            query.trim().length < 2 -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = PeachyColors.PeachPrimary.copy(alpha = 0.65f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Search everything in PeachyStream",
                            style = MaterialTheme.typography.titleMedium,
                            color = PeachyColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Find live channels, currently airing programs, movies, TV shows, teams, and games. Press & hold any result for quick actions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        val quickSearches = listOf("NBA", "NFL", "ESPN", "News", "Action", "Comedy")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickSearches.forEach { term ->
                                AssistChip(
                                    onClick = { onQueryChange(term) },
                                    label = { Text(term) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = PeachyColors.SurfaceDark,
                                        labelColor = PeachyColors.PeachSoft
                                    ),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                    }
                }
            }

            !results.isSearching && visibleTotal == 0 -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = PeachyColors.TextSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No results for \"${query.trim()}\"",
                            style = MaterialTheme.typography.titleMedium,
                            color = PeachyColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try a team name, channel, show title, or switch the filter above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextSecondary
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // 1. Live Sports & Games
                    if (visibleSports.isNotEmpty()) {
                        item(key = "header_sports") {
                            SearchSectionHeader(
                                icon = Icons.Filled.EmojiEvents,
                                title = "Sports",
                                count = visibleSports.size
                            )
                        }
                        items(visibleSports, key = { "sport_${it.game.id}" }) { item ->
                            UniversalSportsResultCard(
                                item = item,
                                onWatchPrimary = onWatchChannel,
                                onOpenChannelPicker = { pickingForGame = item },
                                onLongClick = { longPressedGame = item }
                            )
                        }
                    }

                    // 2. Live TV Channels (+ On Now EPG matches)
                    if (visibleLive.isNotEmpty()) {
                        item(key = "header_live") {
                            SearchSectionHeader(
                                icon = Icons.Filled.LiveTv,
                                title = "Live TV",
                                count = visibleLive.size
                            )
                        }
                        items(visibleLive, key = { "live_${it.channel.id}" }) { hit ->
                            UniversalLiveChannelCard(
                                hit = hit,
                                onClick = { onWatchChannel(hit.channel) },
                                onLongClick = { longPressedChannel = hit.channel },
                                onToggleFavorite = { onToggleChannelFavorite(hit.channel) }
                            )
                        }
                    }

                    // 3. Movies (grouped across formats)
                    if (visibleMovies.isNotEmpty()) {
                        item(key = "header_movies") {
                            SearchSectionHeader(
                                icon = Icons.Filled.Movie,
                                title = "Movies",
                                count = visibleMovies.size
                            )
                        }
                        if (selectedFilter == UniversalSearchFilter.ALL) {
                            item(key = "row_movies") {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(visibleMovies, key = { "movie_card_${it.groupKey}" }) { group ->
                                        UniversalVodPosterCard(
                                            item = group.primaryItem,
                                            displayTitle = group.displayTitle,
                                            formatCount = group.variantCount,
                                            onClick = { selectedVod = group.primaryItem },
                                            onLongClick = { longPressedVod = group.primaryItem }
                                        )
                                    }
                                }
                            }
                        } else {
                            items(visibleMovies, key = { "movie_row_${it.groupKey}" }) { group ->
                                UniversalVodListRow(
                                    item = group.primaryItem,
                                    displayTitle = group.displayTitle,
                                    formatCount = group.variantCount,
                                    onClick = { selectedVod = group.primaryItem },
                                    onLongClick = { longPressedVod = group.primaryItem }
                                )
                            }
                        }
                    }

                    // 4. TV Shows (grouped across formats)
                    if (visibleShows.isNotEmpty()) {
                        item(key = "header_shows") {
                            SearchSectionHeader(
                                icon = Icons.Filled.Tv,
                                title = "TV Shows",
                                count = visibleShows.size
                            )
                        }
                        if (selectedFilter == UniversalSearchFilter.ALL) {
                            item(key = "row_shows") {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(visibleShows, key = { "show_card_${it.groupKey}" }) { group ->
                                        UniversalVodPosterCard(
                                            item = group.primaryItem,
                                            displayTitle = group.displayTitle,
                                            formatCount = group.variantCount,
                                            onClick = { selectedVod = group.primaryItem },
                                            onLongClick = { longPressedVod = group.primaryItem }
                                        )
                                    }
                                }
                            }
                        } else {
                            items(visibleShows, key = { "show_row_${it.groupKey}" }) { group ->
                                UniversalVodListRow(
                                    item = group.primaryItem,
                                    displayTitle = group.displayTitle,
                                    formatCount = group.variantCount,
                                    onClick = { selectedVod = group.primaryItem },
                                    onLongClick = { longPressedVod = group.primaryItem }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    longPressedChannel?.let { channel ->
        ChannelQuickActionsDialog(
            channel = channel,
            onToggleFavorite = { onToggleChannelFavorite(channel) },
            onWatchLive = { onWatchChannel(channel) },
            onOpenCatchup = if (channel.catchupDays > 0 && onOpenCatchup != null) {
                { onOpenCatchup(channel) }
            } else {
                null
            },
            onDismiss = { longPressedChannel = null }
        )
    }

    longPressedVod?.let { item ->
        VodQuickActionsDialog(
            item = item,
            onToggleFavorite = { onToggleVodFavorite(item) },
            onOpenDetails = { selectedVod = item },
            onPlayMovie = if (item.vodType == VodType.MOVIE.name) {
                { fromStart -> onPlayMovie(item, fromStart) }
            } else {
                null
            },
            onDismiss = { longPressedVod = null }
        )
    }

    longPressedGame?.let { target ->
        SportsGameQuickActionsDialog(
            item = target,
            favoriteTeams = sportsPreferences.favoriteTeams,
            favoriteLeagues = sportsPreferences.favoriteLeagues,
            onWatchPrimary = onWatchChannel,
            onOpenChannelPicker = { pickingForGame = target },
            onToggleFavoriteTeam = onToggleFavoriteSportsTeam,
            onToggleFavoriteLeague = onSetSportsLeagueFavorite,
            onHideLeague = onSetSportsLeagueHidden?.let { handler -> { league -> handler(league, true) } },
            onDismiss = { longPressedGame = null }
        )
    }

    selectedVod?.let { item ->
        VodDetailDialog(
            item = item,
            episodes = selectedSeriesEpisodes,
            isLoadingEpisodes = isLoadingEpisodes,
            richMetadata = selectedVodMetadata,
            isLoadingMetadata = isLoadingVodMetadata,
            metadataError = vodMetadataError,
            relatedVodItems = relatedVodItems,
            selectedActorFilmography = selectedActorFilmography,
            isLoadingActorFilmography = isLoadingActorFilmography,
            actorFilmographyError = actorFilmographyError,
            hasTmdbApiKey = hasTmdbApiKey,
            canNavigateBack = detailHistory.isNotEmpty(),
            onNavigateBack = {
                val prev = detailHistory.lastOrNull()
                if (prev != null) {
                    detailHistory = detailHistory.dropLast(1)
                    onClearActorFilmography()
                    selectedVod = prev
                }
            },
            onSelectRelatedVod = { target ->
                if (target.id != item.id) {
                    detailHistory = detailHistory + item
                    onClearActorFilmography()
                    selectedVod = target
                }
            },
            onLoadEpisodes = { onLoadEpisodes(item) },
            onLoadMetadata = { onLoadVodMetadata(item) },
            onLoadActorFilmography = onLoadActorFilmography,
            onClearActorFilmography = onClearActorFilmography,
            onToggleRelatedFavorite = onToggleVodFavorite,
            onPlayRelatedMovie = { rel, fromStart ->
                detailHistory = emptyList()
                onClearVodMetadata()
                selectedVod = null
                onPlayMovie(rel, fromStart)
            },
            onSearchInApp = { actorName ->
                detailHistory = emptyList()
                onClearVodMetadata()
                selectedVod = null
                onQueryChange(actorName)
            },
            onOpenSettings = {
                detailHistory = emptyList()
                onClearVodMetadata()
                selectedVod = null
                onOpenSettings()
            },
            onDismiss = {
                detailHistory = emptyList()
                onClearVodMetadata()
                selectedVod = null
            },
            onPlayMovie = { fromStart ->
                detailHistory = emptyList()
                selectedVod = null
                onPlayMovie(item, fromStart)
            },
            onPlayEpisode = { ep, fromStart ->
                detailHistory = emptyList()
                selectedVod = null
                onPlayEpisode(item, ep, fromStart)
            },
            onToggleFavorite = {
                onToggleVodFavorite(item)
                selectedVod = item.copy(isFavorite = !item.isFavorite)
            }
        )
    }

    pickingForGame?.let { target ->
        SportsChannelPickerDialog(
            gameWithChannels = target,
            searchResults = sportsChannelSearchResults,
            onSearchChange = onSearchSportsPickerChannels,
            onDismiss = {
                onSearchSportsPickerChannels("")
                pickingForGame = null
            },
            onWatch = { ch ->
                onSearchSportsPickerChannels("")
                pickingForGame = null
                onWatchChannel(ch)
            },
            onPin = { key, ch ->
                onPinSportsChannel(key, ch.id)
            }
        )
    }
}

@Composable
private fun SearchSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    count: Int
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PeachyColors.PeachPrimary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = PeachyColors.TextPrimary
        )
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            color = PeachyColors.SurfaceHighlight,
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall,
                color = PeachyColors.PeachSoft,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun UniversalSportsResultCard(
    item: SportGameWithChannels,
    onWatchPrimary: (ChannelEntity) -> Unit,
    onOpenChannelPicker: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val game = item.game
    val primary = item.primaryChannel
    val isLive = game.status == GameStatus.LIVE

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
        border = if (isLive) BorderStroke(1.dp, PeachyColors.LiveRed.copy(alpha = 0.45f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(RoundedCornerShape(16.dp))
            .peachyClickable(
                onClick = {
                    if (primary != null) onWatchPrimary(primary.channel) else onOpenChannelPicker()
                },
                onLongClick = { onLongClick() }
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = PeachyColors.SurfaceHighlight,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = game.league.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = PeachyColors.PeachSoft,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isLive) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(PeachyColors.LiveRed)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = game.statusDetail.ifBlank { game.status.name },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isLive) PeachyColors.LiveRed else PeachyColors.TextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (game.broadcastNetworks.isNotEmpty()) {
                    Text(
                        text = game.broadcastNetworks.take(2).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.PeachPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val scoreSuffix = if (game.awayScore.isNotBlank() || game.homeScore.isNotBlank()) {
                "  (${game.awayScore} - ${game.homeScore})"
            } else {
                ""
            }
            Text(
                text = "${game.awayTeam} vs ${game.homeTeam}$scoreSuffix",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PeachyColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (primary != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onWatchPrimary(primary.channel) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLive) PeachyColors.PeachPrimary else PeachyColors.SurfaceHighlight,
                            contentColor = if (isLive) PeachyColors.OnPrimary else PeachyColors.TextPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusHighlight(RoundedCornerShape(10.dp))
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Watch on ${primary.channel.name}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenChannelPicker,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = "Channels", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${item.matchedChannels.size}")
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onOpenChannelPicker,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusHighlight(RoundedCornerShape(10.dp))
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Channel")
                }
            }
        }
    }
}

@Composable
private fun UniversalLiveChannelCard(
    hit: LiveChannelSearchHit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val channel = hit.channel
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(RoundedCornerShape(14.dp))
            .peachyClickable(
                onClick = onClick,
                onLongClick = { onLongClick() }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PeachyColors.SurfaceHighlight),
                contentAlignment = Alignment.Center
            ) {
                if (!channel.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                } else {
                    Text(
                        text = channel.name.take(2).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PeachyColors.PeachPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = channel.groupTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachyColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                hit.currentProgram?.let { prog ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "On now: ${prog.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hit.matchedByProgram) PeachyColors.PeachPrimary else PeachyColors.PeachSoft,
                        fontWeight = if (hit.matchedByProgram) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favorite",
                    tint = if (channel.isFavorite) PeachyColors.AmberStar else PeachyColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun UniversalVodPosterCard(
    item: VodItemEntity,
    displayTitle: String = item.name,
    formatCount: Int = 1,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
        modifier = Modifier
            .width(122.dp)
            .tvFocusHighlight(RoundedCornerShape(14.dp))
            .peachyClickable(
                onClick = onClick,
                onLongClick = { onLongClick() }
            )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(PeachyColors.SurfaceHighlight),
                contentAlignment = Alignment.Center
            ) {
                if (!item.posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.posterUrl,
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Movie,
                        contentDescription = null,
                        tint = PeachyColors.PeachPrimary.copy(alpha = 0.5f),
                        modifier = Modifier.size(34.dp)
                    )
                }
                if (item.isFavorite) {
                    Surface(
                        color = PeachyColors.ObsidianBg.copy(alpha = 0.8f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Favorite",
                            tint = PeachyColors.AmberStar,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(13.dp)
                        )
                    }
                }
                if (formatCount > 1) {
                    Surface(
                        color = PeachyColors.PeachPrimary.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "$formatCount formats",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PeachyColors.OnPrimary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PeachyColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOf(item.releaseYear, item.rating)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun UniversalVodListRow(
    item: VodItemEntity,
    displayTitle: String = item.name,
    formatCount: Int = 1,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(RoundedCornerShape(14.dp))
            .peachyClickable(
                onClick = onClick,
                onLongClick = { onLongClick() }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PeachyColors.SurfaceHighlight),
                contentAlignment = Alignment.Center
            ) {
                if (!item.posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.posterUrl,
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Movie,
                        contentDescription = null,
                        tint = PeachyColors.PeachPrimary.copy(alpha = 0.5f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildList {
                    if (formatCount > 1) add("$formatCount formats")
                    if (item.releaseYear.isNotBlank()) add(item.releaseYear)
                    if (item.genre.isNotBlank()) add(item.genre)
                    if (item.categoryName.isNotBlank()) add(item.categoryName)
                }.joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (formatCount > 1) PeachyColors.PeachSoft else PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (item.isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = "Favorite",
                    tint = PeachyColors.AmberStar,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
