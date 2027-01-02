package com.peachystream.iptv.ui.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.peachystream.iptv.data.local.SeriesEpisodeEntity
import com.peachystream.iptv.data.local.SimklWatchlistEntity
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodSortOrder
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.remote.LinkedActorFilmography
import com.peachystream.iptv.data.remote.LinkedVodCredit
import com.peachystream.iptv.data.remote.VodCastMember
import com.peachystream.iptv.data.remote.VodRichMetadata
import com.peachystream.iptv.data.simkl.SimklConfig
import com.peachystream.iptv.data.simkl.SimklLibraryMatcher
import com.peachystream.iptv.data.simkl.SimklMatchedVod
import com.peachystream.iptv.data.simkl.SimklWatchlistStatus
import com.peachystream.iptv.player.VodResumeHelper
import com.peachystream.iptv.ui.ListFilterState
import com.peachystream.iptv.ui.components.ActorQuickActionsDialog
import com.peachystream.iptv.ui.components.EpisodeQuickActionsDialog
import com.peachystream.iptv.ui.components.SimklAttributionPill
import com.peachystream.iptv.ui.components.SimklStatusPill
import com.peachystream.iptv.ui.components.SimklWatchlistStatusDialog
import com.peachystream.iptv.ui.components.SortOrderDialog
import com.peachystream.iptv.ui.components.VodQuickActionsDialog
import com.peachystream.iptv.ui.components.openExternalUrlSafely
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight

@Composable
fun VodScreen(
    fixedVodType: VodType,
    vodItems: List<VodItemEntity>,
    totalCount: Int,
    categories: List<String>,
    hiddenCategoryCount: Int,
    filterState: ListFilterState,
    sortOrder: VodSortOrder = VodSortOrder.NAME_ASC,
    recentlyWatched: List<VodItemEntity>,
    recentFavorites: List<VodItemEntity>,
    simklConnected: Boolean = false,
    simklWatchlistItems: List<SimklWatchlistEntity> = emptyList(),
    simklWatchlistShelf: List<SimklMatchedVod> = emptyList(),
    simklWatchedEpisodesByShowId: Map<Long, Set<Pair<Int, Int>>> = emptyMap(),
    selectedSeriesEpisodes: List<SeriesEpisodeEntity>,
    isLoadingEpisodes: Boolean,
    selectedVodMetadata: VodRichMetadata? = null,
    isLoadingVodMetadata: Boolean = false,
    vodMetadataError: String? = null,
    relatedVodItems: List<VodItemEntity> = emptyList(),
    selectedActorFilmography: LinkedActorFilmography? = null,
    isLoadingActorFilmography: Boolean = false,
    actorFilmographyError: String? = null,
    hasTmdbApiKey: Boolean = false,
    isRefreshing: Boolean = false,
    syncProgressText: String? = null,
    onRefresh: (force: Boolean) -> Unit = {},
    onSelectSortOrder: (VodSortOrder) -> Unit = {},
    onLoadVodMetadata: (VodItemEntity) -> Unit = {},
    onClearVodMetadata: () -> Unit = {},
    onLoadActorFilmography: (VodCastMember) -> Unit = {},
    onClearActorFilmography: () -> Unit = {},
    onSearchInApp: ((String) -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
    onCategorySelect: (String) -> Unit,
    onToggleFavoritesOnly: (Boolean) -> Unit,
    onManageCategories: () -> Unit,
    onHideCategory: ((String) -> Unit)? = null,
    onLoadMore: () -> Unit,
    onLoadEpisodes: (VodItemEntity) -> Unit,
    onPlayMovie: (VodItemEntity, startFromBeginning: Boolean) -> Unit,
    onPlayEpisode: (VodItemEntity, SeriesEpisodeEntity, startFromBeginning: Boolean) -> Unit,
    onToggleFavorite: (VodItemEntity) -> Unit,
    onSetSimklWatchlistStatus: (VodItemEntity, SimklWatchlistStatus) -> Unit = { _, _ -> },
    onSetSimklMovieWatched: (VodItemEntity, Boolean) -> Unit = { _, _ -> },
    onSetSimklEpisodeWatched: (VodItemEntity, SeriesEpisodeEntity, Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var selectedVod by remember(fixedVodType) { mutableStateOf<VodItemEntity?>(null) }
    var detailHistory by remember(fixedVodType) { mutableStateOf<List<VodItemEntity>>(emptyList()) }
    var longPressedVod by remember(fixedVodType) { mutableStateOf<VodItemEntity?>(null) }
    var simklPickerVod by remember(fixedVodType) { mutableStateOf<VodItemEntity?>(null) }
    var showSortDialog by remember(fixedVodType) { mutableStateOf(false) }

    val searchQuery = filterState.query
    val selectedCategory = filterState.category
    val favoritesOnly = filterState.favoritesOnly

    val groupedVodItems = remember(vodItems) {
        com.peachystream.iptv.data.vod.VodTitleGrouper.groupItems(vodItems)
    }
    val groupedRecentlyWatched = remember(recentlyWatched) {
        com.peachystream.iptv.data.vod.VodTitleGrouper.groupItems(recentlyWatched)
    }
    val groupedFavorites = remember(recentFavorites) {
        com.peachystream.iptv.data.vod.VodTitleGrouper.groupItems(recentFavorites)
    }

    val screenTitle = if (fixedVodType == VodType.MOVIE) "Movies" else "Shows"
    val itemNoun = if (fixedVodType == VodType.MOVIE) "movies" else "shows"

    // Only ask ViewModel to check if Shows need initial sync when viewing the unfiltered All Shows list
    LaunchedEffect(fixedVodType) {
        if (fixedVodType == VodType.SERIES &&
            selectedCategory == "All" &&
            searchQuery.isBlank() &&
            !favoritesOnly &&
            vodItems.isEmpty() &&
            !isRefreshing
        ) {
            onRefresh(false)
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
                Text(
                    text = screenTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = PeachyColors.TextPrimary
                )
                val subtitleText = if (isRefreshing) {
                    syncProgressText ?: "Syncing $itemNoun..."
                } else {
                    buildList {
                        add("$totalCount $itemNoun")
                        if (sortOrder != VodSortOrder.NAME_ASC) add("Sorted: ${sortOrder.shortLabel}")
                        if (hiddenCategoryCount > 0) add("$hiddenCategoryCount hidden")
                    }.joinToString(" • ")
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PeachyColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { showSortDialog = true },
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = "Sort $itemNoun",
                        tint = if (sortOrder != VodSortOrder.NAME_ASC) PeachyColors.PeachPrimary else PeachyColors.TextSecondary
                    )
                }
                IconButton(
                    onClick = onManageCategories,
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = Icons.Filled.VisibilityOff,
                        contentDescription = "Hide categories",
                        tint = if (hiddenCategoryCount > 0) PeachyColors.PeachPrimary else PeachyColors.TextSecondary
                    )
                }
                FilterChip(
                    selected = favoritesOnly,
                    onClick = { onToggleFavoritesOnly(!favoritesOnly) },
                    label = { Text("Favorites") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (favoritesOnly) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favorites",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PeachyColors.PeachPrimary.copy(alpha = 0.22f),
                        selectedLabelColor = PeachyColors.PeachSoft,
                        selectedLeadingIconColor = PeachyColors.AmberStar
                    ),
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                )
            }
        }

        if (isRefreshing && vodItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                color = PeachyColors.PeachPrimary,
                trackColor = PeachyColors.SurfaceHighlight,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onCategorySelect(cat) },
                    label = { Text(cat) },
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

        Spacer(modifier = Modifier.height(10.dp))

        val showTopShelves = searchQuery.isBlank() && !favoritesOnly && selectedCategory == "All"

        if (vodItems.isEmpty() && (!showTopShelves || (recentlyWatched.isEmpty() && recentFavorites.isEmpty()))) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isRefreshing) {
                        CircularProgressIndicator(color = PeachyColors.PeachPrimary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = syncProgressText ?: "Syncing $itemNoun...",
                            color = PeachyColors.TextPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            tint = PeachyColors.PeachPrimary.copy(alpha = 0.5f),
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No $itemNoun found", color = PeachyColors.TextPrimary)
                        if (fixedVodType == VodType.SERIES && searchQuery.isBlank() && !favoritesOnly && selectedCategory == "All") {
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { onRefresh(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.PeachPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                            ) {
                                Text(
                                    text = "Sync Shows",
                                    color = PeachyColors.OnPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. Recently Watched row (above Favorites)
                if (showTopShelves && groupedRecentlyWatched.isNotEmpty()) {
                    item(key = "shelf_recently_watched", span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = PeachyColors.PeachPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Recently Watched",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PeachyColors.TextPrimary
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(groupedRecentlyWatched, key = { "rw_${it.primaryItem.id}" }) { group ->
                                    VodShelfCard(
                                        item = group.primaryItem,
                                        displayTitle = group.displayTitle,
                                        formatCount = group.variantCount,
                                        showProgress = true,
                                        showFavoriteBadge = group.primaryItem.isFavorite,
                                        onClick = { selectedVod = group.primaryItem },
                                        onLongClick = { longPressedVod = group.primaryItem }
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Last 10 added Favorites row (below Recently Watched, above full list)
                if (showTopShelves && groupedFavorites.isNotEmpty()) {
                    item(key = "shelf_favorites", span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = PeachyColors.AmberStar,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Favorites",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PeachyColors.TextPrimary
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(groupedFavorites, key = { "fav_${it.primaryItem.id}" }) { group ->
                                    VodShelfCard(
                                        item = group.primaryItem,
                                        displayTitle = group.displayTitle,
                                        formatCount = group.variantCount,
                                        showProgress = false,
                                        showFavoriteBadge = true,
                                        onClick = { selectedVod = group.primaryItem },
                                        onLongClick = { longPressedVod = group.primaryItem }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Dedicated Simkl Watchlist shelf (separate from local Favorites; shown only when Simkl is connected)
                if (showTopShelves && simklConnected && simklWatchlistShelf.isNotEmpty()) {
                    item(key = "shelf_simkl_watchlist", span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bookmark,
                                        contentDescription = null,
                                        tint = PeachyColors.PeachPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Simkl Watchlist",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PeachyColors.TextPrimary
                                    )
                                }
                                SimklAttributionPill()
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(simklWatchlistShelf, key = { "simkl_${it.vod.id}" }) { entry ->
                                    VodShelfCard(
                                        item = entry.vod,
                                        showProgress = entry.watchlist.status == SimklWatchlistStatus.WATCHING.apiKey,
                                        showFavoriteBadge = entry.vod.isFavorite,
                                        onClick = { selectedVod = entry.vod },
                                        onLongClick = { longPressedVod = entry.vod }
                                    )
                                }
                            }
                        }
                    }
                }

                // Section label above main grid whenever top shelves are displayed
                if (showTopShelves && (groupedRecentlyWatched.isNotEmpty() || groupedFavorites.isNotEmpty() || (simklConnected && simklWatchlistShelf.isNotEmpty())) && groupedVodItems.isNotEmpty()) {
                    item(key = "header_all_vod", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "All $screenTitle",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PeachyColors.PeachSoft,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                items(groupedVodItems, key = { it.groupKey }) { group ->
                    VodPosterCard(
                        item = group.primaryItem,
                        displayTitle = group.displayTitle,
                        formatCount = group.variantCount,
                        onClick = { selectedVod = group.primaryItem },
                        onLongClick = { longPressedVod = group.primaryItem }
                    )
                }
                if (vodItems.size < totalCount) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(
                                onClick = onLoadMore,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                            ) {
                                Text("Load More (${vodItems.size} of $totalCount)")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortDialog) {
        SortOrderDialog(
            title = "Sort $screenTitle",
            options = VodSortOrder.entries.map { it to it.label },
            selected = sortOrder,
            onSelect = onSelectSortOrder,
            onDismiss = { showSortDialog = false }
        )
    }

    longPressedVod?.let { item ->
        val matchedSimkl = remember(item.id, simklWatchlistItems, simklConnected) {
            if (simklConnected) SimklLibraryMatcher.matchVodToWatchlist(item, simklWatchlistItems) else null
        }
        val statusLabel = SimklWatchlistStatus.fromApiKey(matchedSimkl?.status)?.label
        val isWatched = matchedSimkl?.status == SimklWatchlistStatus.COMPLETED.apiKey
        VodQuickActionsDialog(
            item = item,
            onToggleFavorite = { onToggleFavorite(item) },
            onOpenDetails = { selectedVod = item },
            onPlayMovie = if (item.vodType == VodType.MOVIE.name) {
                { fromStart -> onPlayMovie(item, fromStart) }
            } else {
                null
            },
            onHideCategory = onHideCategory,
            simklConnected = simklConnected,
            simklStatusLabel = statusLabel,
            simklIsWatched = isWatched,
            onOpenSimklWatchlist = { simklPickerVod = item },
            onToggleSimklMovieWatched = { watched -> onSetSimklMovieWatched(item, watched) },
            onDismiss = { longPressedVod = null }
        )
    }

    simklPickerVod?.let { item ->
        val matchedSimkl = remember(item.id, simklWatchlistItems) {
            SimklLibraryMatcher.matchVodToWatchlist(item, simklWatchlistItems)
        }
        SimklWatchlistStatusDialog(
            title = item.name,
            vodType = if (item.vodType == VodType.MOVIE.name) VodType.MOVIE else VodType.SERIES,
            currentMatch = matchedSimkl,
            onSelectStatus = { status -> onSetSimklWatchlistStatus(item, status) },
            onDismiss = { simklPickerVod = null }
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
            simklConnected = simklConnected,
            simklWatchlistItems = simklWatchlistItems,
            simklWatchedEpisodesByShowId = simklWatchedEpisodesByShowId,
            onSetSimklWatchlistStatus = onSetSimklWatchlistStatus,
            onSetSimklMovieWatched = onSetSimklMovieWatched,
            onSetSimklEpisodeWatched = onSetSimklEpisodeWatched,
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
            onToggleRelatedFavorite = onToggleFavorite,
            onPlayRelatedMovie = { rel, fromStart ->
                detailHistory = emptyList()
                selectedVod = null
                onClearVodMetadata()
                onPlayMovie(rel, fromStart)
            },
            onHideCategory = onHideCategory,
            onSearchInApp = onSearchInApp?.let { search ->
                { query ->
                    detailHistory = emptyList()
                    selectedVod = null
                    onClearVodMetadata()
                    search(query)
                }
            },
            onOpenSettings = {
                detailHistory = emptyList()
                selectedVod = null
                onClearVodMetadata()
                onOpenSettings()
            },
            onDismiss = {
                detailHistory = emptyList()
                selectedVod = null
                onClearVodMetadata()
            },
            onPlayMovie = { fromStart ->
                detailHistory = emptyList()
                selectedVod = null
                onClearVodMetadata()
                onPlayMovie(item, fromStart)
            },
            onPlayEpisode = { ep, fromStart ->
                detailHistory = emptyList()
                selectedVod = null
                onClearVodMetadata()
                onPlayEpisode(item, ep, fromStart)
            },
            onToggleFavorite = {
                onToggleFavorite(item)
                selectedVod = item.copy(isFavorite = !item.isFavorite)
            }
        )
    }
}

@Composable
private fun VodShelfCard(
    item: VodItemEntity,
    displayTitle: String = item.name,
    formatCount: Int = 1,
    showProgress: Boolean,
    showFavoriteBadge: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val progress = if (item.durationMs > 0L && item.resumePositionMs > 0L) {
        (item.resumePositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
        modifier = Modifier
            .width(126.dp)
            .tvFocusHighlight(RoundedCornerShape(12.dp))
            .peachyClickable(
                onClick = onClick,
                onLongClick = { onLongClick() }
            )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.70f)
                    .background(
                        Brush.verticalGradient(
                            listOf(PeachyColors.SurfaceHighlight, PeachyColors.SurfaceDark)
                        )
                    ),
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
                        tint = PeachyColors.PeachPrimary.copy(alpha = 0.7f),
                        modifier = Modifier.size(30.dp)
                    )
                }

                if (formatCount > 1) {
                    Surface(
                        color = PeachyColors.PeachPrimary.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 6.dp, bottom = if (showProgress && progress > 0f) 8.dp else 6.dp)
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

                if (showFavoriteBadge) {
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

                if (showProgress && progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = PeachyColors.PeachPrimary,
                        trackColor = Color.Black.copy(alpha = 0.5f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(4.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = PeachyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    showProgress && item.resumePositionMs > 5_000L -> "Resume ${formatDurationMs(item.resumePositionMs)}"
                    item.releaseYear.isNotBlank() -> item.releaseYear
                    else -> item.categoryName
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (showProgress && item.resumePositionMs > 5_000L) PeachyColors.PeachPrimary else PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun VodPosterCard(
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
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .background(
                        Brush.verticalGradient(
                            listOf(PeachyColors.SurfaceHighlight, PeachyColors.SurfaceDark)
                        )
                    ),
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
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            tint = PeachyColors.PeachPrimary.copy(alpha = 0.7f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = displayTitle.take(18),
                            style = MaterialTheme.typography.labelLarge,
                            color = PeachyColors.PeachSoft,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }

                if (item.isFavorite) {
                    Surface(
                        color = PeachyColors.ObsidianBg.copy(alpha = 0.85f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Favorite",
                            tint = PeachyColors.AmberStar,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(14.dp)
                        )
                    }
                }

                if (item.rating.isNotBlank()) {
                    Surface(
                        color = PeachyColors.ObsidianBg.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "★ ${item.rating}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PeachyColors.AmberStar,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (formatCount > 1) {
                    Surface(
                        color = PeachyColors.PeachPrimary.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "$formatCount formats",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PeachyColors.OnPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = PeachyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(item.releaseYear, item.categoryName)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    style = MaterialTheme.typography.labelMedium,
                    color = PeachyColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VodDetailDialog(
    item: VodItemEntity,
    episodes: List<SeriesEpisodeEntity>,
    isLoadingEpisodes: Boolean,
    richMetadata: VodRichMetadata?,
    isLoadingMetadata: Boolean,
    metadataError: String?,
    relatedVodItems: List<VodItemEntity> = emptyList(),
    selectedActorFilmography: LinkedActorFilmography? = null,
    isLoadingActorFilmography: Boolean = false,
    actorFilmographyError: String? = null,
    hasTmdbApiKey: Boolean,
    simklConnected: Boolean = false,
    simklWatchlistItems: List<SimklWatchlistEntity> = emptyList(),
    simklWatchedEpisodesByShowId: Map<Long, Set<Pair<Int, Int>>> = emptyMap(),
    onSetSimklWatchlistStatus: (VodItemEntity, SimklWatchlistStatus) -> Unit = { _, _ -> },
    onSetSimklMovieWatched: (VodItemEntity, Boolean) -> Unit = { _, _ -> },
    onSetSimklEpisodeWatched: (VodItemEntity, SeriesEpisodeEntity, Boolean) -> Unit = { _, _, _ -> },
    canNavigateBack: Boolean = false,
    onNavigateBack: () -> Unit = {},
    onSelectRelatedVod: (VodItemEntity) -> Unit = {},
    onLoadEpisodes: () -> Unit,
    onLoadMetadata: () -> Unit,
    onLoadActorFilmography: (VodCastMember) -> Unit = {},
    onClearActorFilmography: () -> Unit = {},
    onToggleRelatedFavorite: (VodItemEntity) -> Unit = {},
    onPlayRelatedMovie: (VodItemEntity, Boolean) -> Unit = { _, _ -> },
    onHideCategory: ((String) -> Unit)? = null,
    onSearchInApp: ((String) -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    onPlayMovie: (startFromBeginning: Boolean) -> Unit,
    onPlayEpisode: (SeriesEpisodeEntity, startFromBeginning: Boolean) -> Unit,
    onToggleFavorite: () -> Unit
) {
    val isSeries = item.vodType == VodType.SERIES.name
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    var quickActionEpisode by remember(item.id) { mutableStateOf<SeriesEpisodeEntity?>(null) }
    var activeActor by remember(item.id) { mutableStateOf<VodCastMember?>(null) }
    var activeActorInitialTab by remember(item.id) { mutableStateOf(ActorFilmographyTab.ALL) }
    var longPressedActor by remember(item.id) { mutableStateOf<VodCastMember?>(null) }
    var longPressedRelatedVod by remember(item.id) { mutableStateOf<VodItemEntity?>(null) }
    var showSimklStatusPicker by remember(item.id) { mutableStateOf(false) }
    var simklPickerRelatedVod by remember(item.id) { mutableStateOf<VodItemEntity?>(null) }

    val matchedSimkl = remember(item.id, simklWatchlistItems, simklConnected) {
        if (simklConnected) SimklLibraryMatcher.matchVodToWatchlist(item, simklWatchlistItems) else null
    }
    val watchedEpisodeSet = remember(matchedSimkl?.simklId, simklWatchedEpisodesByShowId, simklConnected) {
        if (simklConnected && matchedSimkl != null) {
            simklWatchedEpisodesByShowId[matchedSimkl.simklId].orEmpty()
        } else {
            emptySet()
        }
    }
    val isSimklMovieWatched = !isSeries && matchedSimkl?.status == SimklWatchlistStatus.COMPLETED.apiKey

    LaunchedEffect(item.id) {
        onLoadMetadata()
        if (isSeries) onLoadEpisodes()
    }

    val episodesBySeason = remember(episodes) {
        VodSeasonOrganizer.groupBySeason(episodes)
    }
    val seasons = remember(episodesBySeason) {
        episodesBySeason.keys.toList()
    }
    var selectedSeason by remember(item.id, seasons) {
        mutableStateOf(VodSeasonOrganizer.resolveDefaultSeason(episodes))
    }
    val seasonEpisodes = episodesBySeason[selectedSeason].orEmpty()
    val resumableEpisode = remember(episodes) {
        episodes
            .filter { VodResumeHelper.hasResumableProgress(it.resumePositionMs, it.durationMs) }
            .maxByOrNull { it.lastWatchedAt }
    }
    val movieResumeMs = remember(item.resumePositionMs, item.durationMs) {
        VodResumeHelper.effectiveResumeMs(item.resumePositionMs, item.durationMs)
    }

    val heroImage = richMetadata?.backdropUrl ?: richMetadata?.posterUrl ?: item.backdropUrl ?: item.posterUrl
    val displayTitle = richMetadata?.title?.ifBlank { item.name } ?: item.name
    val displayYear = richMetadata?.releaseYear?.ifBlank { item.releaseYear } ?: item.releaseYear
    val displayRating = richMetadata?.rating?.ifBlank { item.rating } ?: item.rating
    val displayDescription = richMetadata?.overview?.ifBlank { item.plot } ?: item.plot
    val displayGenres = remember(richMetadata, item.genre) {
        richMetadata?.genres?.takeIf { it.isNotEmpty() }
            ?: item.genre.split(",", "/", "|").map { it.trim() }.filter { it.isNotBlank() }
    }
    val runtimeText = remember(richMetadata, isSeries, seasons) {
        val mins = richMetadata?.runtimeMinutes ?: 0
        when {
            !isSeries && mins >= 60 -> "${mins / 60}h ${mins % 60}m"
            !isSeries && mins > 0 -> "${mins}m"
            isSeries && (richMetadata?.numberOfSeasons ?: 0) > 0 -> {
                val s = richMetadata!!.numberOfSeasons
                "$s ${if (s == 1) "Season" else "Seasons"}"
            }
            isSeries && seasons.isNotEmpty() -> {
                "${seasons.size} ${if (seasons.size == 1) "Season" else "Seasons"}"
            }
            isSeries && mins > 0 -> "${mins}m/ep"
            else -> ""
        }
    }

    Dialog(
        onDismissRequest = {
            if (canNavigateBack) onNavigateBack() else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = PeachyColors.ObsidianBg,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.90f)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Banner with Backdrop / Poster + Back, Title + Favorite & Close buttons
                item(key = "hero_banner") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(PeachyColors.SurfaceDark)
                    ) {
                        if (!heroImage.isNullOrBlank()) {
                            AsyncImage(
                                model = heroImage,
                                contentDescription = displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.35f),
                                            PeachyColors.ObsidianBg.copy(alpha = 0.55f),
                                            PeachyColors.ObsidianBg
                                        )
                                    )
                                )
                        )

                        // Top-left back button when navigating through Related Titles / Actor Filmography
                        if (canNavigateBack) {
                            Surface(
                                shape = CircleShape,
                                color = PeachyColors.ObsidianBg.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                IconButton(
                                    onClick = onNavigateBack,
                                    modifier = Modifier.tvFocusHighlight(CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to previous title",
                                        tint = PeachyColors.TextPrimary
                                    )
                                }
                            }
                        }

                        // Top-right favorite & close controls
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = PeachyColors.ObsidianBg.copy(alpha = 0.72f)
                            ) {
                                IconButton(
                                    onClick = onToggleFavorite,
                                    modifier = Modifier.tvFocusHighlight(CircleShape)
                                ) {
                                    Icon(
                                        imageVector = if (item.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        contentDescription = "Favorite",
                                        tint = if (item.isFavorite) PeachyColors.AmberStar else PeachyColors.TextPrimary
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = PeachyColors.ObsidianBg.copy(alpha = 0.72f)
                            ) {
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

                        // Bottom title + quick metadata pills
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = PeachyColors.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val tagline = richMetadata?.tagline.orEmpty()
                            if (tagline.isNotBlank()) {
                                Text(
                                    text = "\"$tagline\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontStyle = FontStyle.Italic,
                                    color = PeachyColors.PeachSoft,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Meta badges + Genres + Play CTA
                item(key = "meta_and_actions") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (displayRating.isNotBlank()) {
                                Surface(
                                    color = PeachyColors.AmberStar.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    val ratingLabel = if (richMetadata?.sourceLabel == "TMDB" && richMetadata.voteCount > 0) {
                                        "★ $displayRating (${richMetadata.voteCount} votes)"
                                    } else {
                                        "★ $displayRating"
                                    }
                                    Text(
                                        text = ratingLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PeachyColors.AmberStar,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (displayYear.isNotBlank()) {
                                MetaPill(displayYear)
                            }
                            if (runtimeText.isNotBlank()) {
                                MetaPill(runtimeText)
                            }
                            if (!richMetadata?.status.isNullOrBlank()) {
                                MetaPill(richMetadata!!.status)
                            }
                            if (item.categoryName.isNotBlank()) {
                                MetaPill(item.categoryName)
                            }
                            if (simklConnected && matchedSimkl != null) {
                                SimklStatusPill(statusKey = matchedSimkl.status)
                            }
                        }

                        if (displayGenres.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                displayGenres.forEach { genre ->
                                    Surface(
                                        color = PeachyColors.PeachPrimary.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(20.dp)
                                    ) {
                                        Text(
                                            text = genre,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PeachyColors.PeachSoft,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Primary Play Controls for Movies (resumes by default with Start Over option)
                        if (!isSeries) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onPlayMovie(false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.PeachPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PeachyColors.OnPrimary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (movieResumeMs > 0L) {
                                            "Resume (${VodResumeHelper.formatTimestamp(movieResumeMs)})"
                                        } else {
                                            "Play Movie"
                                        },
                                        color = PeachyColors.OnPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (movieResumeMs > 0L) {
                                    OutlinedButton(
                                        onClick = { onPlayMovie(true) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Replay,
                                            contentDescription = null,
                                            tint = PeachyColors.PeachSoft,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Start Over")
                                    }
                                }
                            }
                        } else if (resumableEpisode != null) {
                            val epResumeMs = VodResumeHelper.effectiveResumeMs(
                                resumableEpisode.resumePositionMs,
                                resumableEpisode.durationMs
                            )
                            val epCode = "S%02dE%02d".format(
                                resumableEpisode.seasonNumber,
                                resumableEpisode.episodeNumber
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onPlayEpisode(resumableEpisode, false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.PeachPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PeachyColors.OnPrimary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Resume $epCode (${VodResumeHelper.formatTimestamp(epResumeMs)})",
                                        color = PeachyColors.OnPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onPlayEpisode(resumableEpisode, true) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Replay,
                                        contentDescription = null,
                                        tint = PeachyColors.PeachSoft,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Start $epCode Over")
                                }
                            }
                        }

                        // Simkl Watchlist, Watched & Attribution Controls (only when Simkl is connected)
                        if (simklConnected) {
                            val currentStatusLabel = SimklWatchlistStatus.fromApiKey(matchedSimkl?.status)?.label
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showSimklStatusPicker = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bookmark,
                                        contentDescription = null,
                                        tint = PeachyColors.PeachPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (currentStatusLabel != null) "Simkl: $currentStatusLabel" else "Simkl Watchlist",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (!isSeries) {
                                    OutlinedButton(
                                        onClick = { onSetSimklMovieWatched(item, !isSimklMovieWatched) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = if (isSimklMovieWatched) PeachyColors.LiveEmerald else PeachyColors.TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isSimklMovieWatched) "Watched" else "Mark Watched",
                                            color = if (isSimklMovieWatched) PeachyColors.LiveEmerald else PeachyColors.TextPrimary
                                        )
                                    }
                                }
                                if (matchedSimkl != null && matchedSimkl.simklId > 0L) {
                                    OutlinedButton(
                                        onClick = {
                                            val url = SimklConfig.simklWebUrl(
                                                simklType = matchedSimkl.simklType,
                                                simklId = matchedSimkl.simklId,
                                                slug = matchedSimkl.slug
                                            )
                                            openExternalUrlSafely(context, url)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("View on Simkl")
                                    }
                                }
                            }
                        }

                        if (isLoadingMetadata) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = PeachyColors.PeachPrimary
                                )
                                Text(
                                    text = if (hasTmdbApiKey) "Loading TMDB details..." else "Loading details...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PeachyColors.TextSecondary
                                )
                            }
                        }

                        if (!metadataError.isNullOrBlank()) {
                            Surface(
                                color = PeachyColors.LiveRed.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = metadataError,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PeachyColors.LiveRed,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                // Description / Overview Section
                if (displayDescription.isNotBlank()) {
                    item(key = "overview_section") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Description",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = PeachyColors.TextPrimary
                            )
                            Text(
                                text = displayDescription,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                        }
                    }
                }

                // Directors / Creators / Writers / Studios Section
                val directors = richMetadata?.directors.orEmpty()
                val creators = richMetadata?.creators.orEmpty()
                val writers = richMetadata?.writers.orEmpty()
                val networksOrStudios = richMetadata?.networksOrStudios.orEmpty()
                if (directors.isNotEmpty() || creators.isNotEmpty() || writers.isNotEmpty() || networksOrStudios.isNotEmpty()) {
                    item(key = "credits_section") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PeachyColors.SurfaceDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (directors.isNotEmpty()) {
                                    CreditLine(
                                        label = if (directors.size == 1) "Director" else "Directors",
                                        value = directors.joinToString(", ")
                                    )
                                }
                                if (creators.isNotEmpty()) {
                                    CreditLine(
                                        label = if (creators.size == 1) "Creator" else "Creators",
                                        value = creators.joinToString(", ")
                                    )
                                }
                                if (writers.isNotEmpty()) {
                                    CreditLine(
                                        label = if (writers.size == 1) "Writer" else "Writers",
                                        value = writers.joinToString(", ")
                                    )
                                }
                                if (networksOrStudios.isNotEmpty()) {
                                    CreditLine(
                                        label = if (isSeries) "Network" else "Studio",
                                        value = networksOrStudios.joinToString(", ")
                                    )
                                }
                            }
                        }
                    }
                }

                // Cast / Actors Section (clickable to view actor's Movies & Shows; press & hold for quick actions)
                val cast = richMetadata?.cast.orEmpty()
                if (cast.isNotEmpty()) {
                    item(key = "cast_section") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Cast & Actors",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PeachyColors.TextPrimary
                                )
                                Text(
                                    text = "Tap or hold actor",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PeachyColors.PeachSoft
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(cast, key = { "${it.personId}_${it.name}_${it.character}" }) { member ->
                                    CastMemberCard(
                                        member = member,
                                        onClick = {
                                            activeActorInitialTab = ActorFilmographyTab.ALL
                                            activeActor = member
                                            onLoadActorFilmography(member)
                                        },
                                        onLongClick = { longPressedActor = member }
                                    )
                                }
                            }
                        }
                    }
                }

                // Tip to add TMDB API key when not configured yet
                if (!hasTmdbApiKey) {
                    item(key = "tmdb_tip_banner") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PeachyColors.SurfaceDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = null,
                                    tint = PeachyColors.PeachPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Add a free TMDB API key in Settings for full descriptions, cast, directors, ratings & artwork.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PeachyColors.TextSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenSettings) {
                                    Text("Settings", color = PeachyColors.PeachPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Seasons & Episodes Section (for Shows)
                if (isSeries) {
                    item(key = "seasons_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isLoadingEpisodes) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(90.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = PeachyColors.PeachPrimary)
                                }
                            } else if (episodes.isEmpty()) {
                                Text(
                                    text = "No episodes loaded for this series.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PeachyColors.TextSecondary
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (seasons.size > 1) {
                                            "Seasons (${seasons.size})"
                                        } else {
                                            VodSeasonOrganizer.seasonLabel(selectedSeason)
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PeachyColors.TextPrimary
                                    )
                                    Text(
                                        text = "${seasonEpisodes.size} ${if (seasonEpisodes.size == 1) "episode" else "episodes"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PeachyColors.PeachSoft
                                    )
                                }

                                if (seasons.size > 1) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(seasons, key = { it }) { seasonNum ->
                                            val count = episodesBySeason[seasonNum]?.size ?: 0
                                            FilterChip(
                                                selected = selectedSeason == seasonNum,
                                                onClick = { selectedSeason = seasonNum },
                                                label = {
                                                    Text("${VodSeasonOrganizer.seasonLabel(seasonNum)} ($count)")
                                                },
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
                                }
                            }
                        }
                    }

                    if (!isLoadingEpisodes && seasonEpisodes.isNotEmpty()) {
                        items(seasonEpisodes, key = { "ep_${it.id}" }) { ep ->
                            val epResumeMs = VodResumeHelper.effectiveResumeMs(ep.resumePositionMs, ep.durationMs)
                            val epProgress = if (epResumeMs > 0L) {
                                VodResumeHelper.progressFraction(epResumeMs, ep.durationMs)
                            } else {
                                0f
                            }
                            val isEpWatchedOnSimkl = simklConnected &&
                                ((ep.seasonNumber to ep.episodeNumber) in watchedEpisodeSet)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PeachyColors.SurfaceDark,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .tvFocusHighlight(RoundedCornerShape(12.dp))
                                    .peachyClickable(
                onClick = { onPlayEpisode(ep, false) },
                onLongClick = { quickActionEpisode = ep
                                         }
            )
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isEpWatchedOnSimkl) {
                                                PeachyColors.LiveEmerald.copy(alpha = 0.2f)
                                            } else {
                                                PeachyColors.PeachPrimary.copy(alpha = 0.18f)
                                            }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            ) {
                                                if (isEpWatchedOnSimkl) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = "Watched on Simkl",
                                                        tint = PeachyColors.LiveEmerald,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "E%02d".format(ep.episodeNumber),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isEpWatchedOnSimkl) PeachyColors.LiveEmerald else PeachyColors.PeachPrimary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = VodSeasonOrganizer.cleanEpisodeTitle(ep),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = PeachyColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (ep.plot.isNotBlank()) {
                                                Text(
                                                    text = ep.plot,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = PeachyColors.TextSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            val subParts = buildList {
                                                if (isEpWatchedOnSimkl) add("Watched")
                                                if (epResumeMs > 0L) {
                                                    add("Resume at ${VodResumeHelper.formatTimestamp(epResumeMs)}")
                                                }
                                                if (ep.durationMs >= 60_000L) {
                                                    add("${ep.durationMs / 60_000L}m")
                                                }
                                            }
                                            if (subParts.isNotEmpty()) {
                                                Text(
                                                    text = subParts.joinToString(" • "),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = when {
                                                        epResumeMs > 0L -> PeachyColors.PeachPrimary
                                                        isEpWatchedOnSimkl -> PeachyColors.LiveEmerald
                                                        else -> PeachyColors.TextSecondary
                                                    }
                                                )
                                            }
                                        }
                                        if (epResumeMs > 0L) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = PeachyColors.SurfaceElevated,
                                                modifier = Modifier
                                                    .padding(end = 6.dp)
                                                    .tvFocusHighlight(RoundedCornerShape(8.dp))
                                                    .clickable { onPlayEpisode(ep, true) }
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Replay,
                                                        contentDescription = "Start over",
                                                        tint = PeachyColors.PeachSoft,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "Restart",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = PeachyColors.PeachSoft,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = if (epResumeMs > 0L) "Resume episode" else "Play episode",
                                            tint = PeachyColors.PeachPrimary
                                        )
                                    }
                                    if (epProgress > 0f) {
                                        LinearProgressIndicator(
                                            progress = { epProgress },
                                            color = PeachyColors.PeachPrimary,
                                            trackColor = PeachyColors.SurfaceElevated,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Related Titles Section (at the bottom of the page, below the episode list for Shows)
                if (relatedVodItems.isNotEmpty()) {
                    item(key = "related_titles_section") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = PeachyColors.PeachPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Related Titles",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PeachyColors.TextPrimary
                                    )
                                }
                                Text(
                                    text = "${relatedVodItems.size} in library • Hold for options",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PeachyColors.PeachSoft
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(relatedVodItems, key = { "rel_${it.id}" }) { related ->
                                    RelatedVodCard(
                                        item = related,
                                        onClick = { onSelectRelatedVod(related) },
                                        onLongClick = { longPressedRelatedVod = related }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSimklStatusPicker && simklConnected) {
        SimklWatchlistStatusDialog(
            title = displayTitle,
            vodType = if (isSeries) VodType.SERIES else VodType.MOVIE,
            currentMatch = matchedSimkl,
            onSelectStatus = { status -> onSetSimklWatchlistStatus(item, status) },
            onDismiss = { showSimklStatusPicker = false }
        )
    }

    quickActionEpisode?.let { ep ->
        val epWatched = simklConnected && ((ep.seasonNumber to ep.episodeNumber) in watchedEpisodeSet)
        EpisodeQuickActionsDialog(
            episodeTitle = VodSeasonOrganizer.cleanEpisodeTitle(ep),
            seasonEpisodeCode = "S%02dE%02d".format(ep.seasonNumber, ep.episodeNumber),
            resumePositionMs = ep.resumePositionMs,
            durationMs = ep.durationMs,
            simklConnected = simklConnected,
            simklEpisodeWatched = epWatched,
            onToggleSimklEpisodeWatched = { watched -> onSetSimklEpisodeWatched(item, ep, watched) },
            onResume = { onPlayEpisode(ep, false) },
            onStartOver = { onPlayEpisode(ep, true) },
            onDismiss = { quickActionEpisode = null }
        )
    }

    longPressedActor?.let { actor ->
        ActorQuickActionsDialog(
            actorName = actor.name,
            characterName = actor.character,
            onViewAllTitles = {
                activeActorInitialTab = ActorFilmographyTab.ALL
                activeActor = actor
                onLoadActorFilmography(actor)
            },
            onViewMoviesOnly = {
                activeActorInitialTab = ActorFilmographyTab.MOVIES
                activeActor = actor
                onLoadActorFilmography(actor)
            },
            onViewShowsOnly = {
                activeActorInitialTab = ActorFilmographyTab.SHOWS
                activeActor = actor
                onLoadActorFilmography(actor)
            },
            onSearchLibrary = onSearchInApp?.let { search ->
                { search(actor.name) }
            },
            onCopyName = {
                clipboardManager.setText(AnnotatedString(actor.name))
            },
            onDismiss = { longPressedActor = null }
        )
    }

    activeActor?.let { actor ->
        ActorFilmographyDialog(
            actor = actor,
            filmography = selectedActorFilmography,
            isLoading = isLoadingActorFilmography,
            errorMessage = actorFilmographyError,
            hasTmdbApiKey = hasTmdbApiKey,
            initialTab = activeActorInitialTab,
            onSelectLibraryTitle = { matched ->
                activeActor = null
                onClearActorFilmography()
                onSelectRelatedVod(matched)
            },
            onLongClickLibraryTitle = { matched ->
                longPressedRelatedVod = matched
            },
            onOpenSettings = {
                activeActor = null
                onClearActorFilmography()
                onOpenSettings()
            },
            onDismiss = {
                activeActor = null
                onClearActorFilmography()
            }
        )
    }

    longPressedRelatedVod?.let { rel ->
        val relSimkl = remember(rel.id, simklWatchlistItems, simklConnected) {
            if (simklConnected) SimklLibraryMatcher.matchVodToWatchlist(rel, simklWatchlistItems) else null
        }
        VodQuickActionsDialog(
            item = rel,
            onToggleFavorite = { onToggleRelatedFavorite(rel) },
            onOpenDetails = {
                activeActor = null
                onClearActorFilmography()
                onSelectRelatedVod(rel)
            },
            onPlayMovie = if (rel.vodType == VodType.MOVIE.name) {
                { fromStart -> onPlayRelatedMovie(rel, fromStart) }
            } else {
                null
            },
            onHideCategory = onHideCategory,
            simklConnected = simklConnected,
            simklStatusLabel = SimklWatchlistStatus.fromApiKey(relSimkl?.status)?.label,
            simklIsWatched = relSimkl?.status == SimklWatchlistStatus.COMPLETED.apiKey,
            onOpenSimklWatchlist = { simklPickerRelatedVod = rel },
            onToggleSimklMovieWatched = { watched -> onSetSimklMovieWatched(rel, watched) },
            onDismiss = { longPressedRelatedVod = null }
        )
    }

    simklPickerRelatedVod?.let { rel ->
        val relSimkl = remember(rel.id, simklWatchlistItems) {
            SimklLibraryMatcher.matchVodToWatchlist(rel, simklWatchlistItems)
        }
        SimklWatchlistStatusDialog(
            title = rel.name,
            vodType = if (rel.vodType == VodType.MOVIE.name) VodType.MOVIE else VodType.SERIES,
            currentMatch = relSimkl,
            onSelectStatus = { status -> onSetSimklWatchlistStatus(rel, status) },
            onDismiss = { simklPickerRelatedVod = null }
        )
    }
}

@Composable
private fun MetaPill(text: String) {
    Surface(
        color = PeachyColors.SurfaceElevated,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = PeachyColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CreditLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = PeachyColors.PeachSoft
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = PeachyColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CastMemberCard(
    member: VodCastMember,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = PeachyColors.SurfaceDark,
        modifier = Modifier
            .width(120.dp)
            .tvFocusHighlight(RoundedCornerShape(12.dp))
            .peachyClickable(
                onClick = onClick,
                onLongClick = { onLongClick() }
            )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(PeachyColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (!member.profileUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = member.profileUrl,
                        contentDescription = member.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = PeachyColors.PeachPrimary.copy(alpha = 0.8f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = member.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = PeachyColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (member.character.isNotBlank()) {
                Text(
                    text = member.character,
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachyColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "View titles →",
                style = MaterialTheme.typography.labelSmall,
                color = PeachyColors.PeachPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RelatedVodCard(
    item: VodItemEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val isSeries = item.vodType == VodType.SERIES.name
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
        modifier = Modifier
            .width(122.dp)
            .tvFocusHighlight(RoundedCornerShape(12.dp))
            .peachyClickable(
                onClick = onClick,
                onLongClick = { onLongClick() }
            )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .background(
                        Brush.verticalGradient(
                            listOf(PeachyColors.SurfaceHighlight, PeachyColors.SurfaceDark)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!item.posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.posterUrl,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (isSeries) Icons.Filled.Tv else Icons.Filled.Movie,
                        contentDescription = null,
                        tint = PeachyColors.PeachPrimary.copy(alpha = 0.7f),
                        modifier = Modifier.size(30.dp)
                    )
                }

                Surface(
                    color = PeachyColors.ObsidianBg.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = if (isSeries) "Show" else "Movie",
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.PeachSoft,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }

                if (item.rating.isNotBlank()) {
                    Surface(
                        color = PeachyColors.ObsidianBg.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "★ ${item.rating}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PeachyColors.AmberStar,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                if (item.isFavorite) {
                    Surface(
                        color = PeachyColors.ObsidianBg.copy(alpha = 0.85f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Favorite",
                            tint = PeachyColors.AmberStar,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(12.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = PeachyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = listOf(item.releaseYear, item.categoryName)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private enum class ActorFilmographyTab(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    SHOWS("Shows")
}

@Composable
private fun ActorFilmographyDialog(
    actor: VodCastMember,
    filmography: LinkedActorFilmography?,
    isLoading: Boolean,
    errorMessage: String?,
    hasTmdbApiKey: Boolean,
    initialTab: ActorFilmographyTab = ActorFilmographyTab.ALL,
    onSelectLibraryTitle: (VodItemEntity) -> Unit,
    onLongClickLibraryTitle: (VodItemEntity) -> Unit = {},
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember(actor.name, actor.personId, initialTab) { mutableStateOf(initialTab) }
    var expandBio by remember(actor.name, actor.personId) { mutableStateOf(false) }

    val displayName = filmography?.actorName?.ifBlank { actor.name } ?: actor.name
    val displayPhoto = filmography?.profileUrl ?: actor.profileUrl
    val movies = filmography?.movies.orEmpty()
    val shows = filmography?.shows.orEmpty()
    val inLibraryCount = remember(movies, shows) {
        movies.count { it.matchedItem != null } + shows.count { it.matchedItem != null }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = PeachyColors.ObsidianBg,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PeachyColors.SurfaceDark)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(PeachyColors.SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!displayPhoto.isNullOrBlank()) {
                            AsyncImage(
                                model = displayPhoto,
                                contentDescription = displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = PeachyColors.PeachPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = PeachyColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitleParts = buildList {
                            if (!filmography?.knownForDepartment.isNullOrBlank()) {
                                add(filmography!!.knownForDepartment)
                            }
                            if (!isLoading) {
                                add("${movies.size} Movies • ${shows.size} Shows")
                                if (inLibraryCount > 0) add("$inLibraryCount in library")
                            }
                        }
                        if (subtitleParts.isNotEmpty()) {
                            Text(
                                text = subtitleParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelMedium,
                                color = PeachyColors.PeachSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.tvFocusHighlight(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close actor filmography",
                            tint = PeachyColors.TextPrimary
                        )
                    }
                }

                // Filter tabs: All / Movies / Shows
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ActorFilmographyTab.entries) { tab ->
                        val count = when (tab) {
                            ActorFilmographyTab.ALL -> movies.size + shows.size
                            ActorFilmographyTab.MOVIES -> movies.size
                            ActorFilmographyTab.SHOWS -> shows.size
                        }
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = {
                                Text(if (isLoading) tab.label else "${tab.label} ($count)")
                            },
                            leadingIcon = {
                                when (tab) {
                                    ActorFilmographyTab.MOVIES -> Icon(
                                        Icons.Filled.Movie,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    ActorFilmographyTab.SHOWS -> Icon(
                                        Icons.Filled.Tv,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    ActorFilmographyTab.ALL -> null
                                }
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

                // Body
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!filmography?.biography.isNullOrBlank()) {
                        item(key = "actor_bio") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PeachyColors.SurfaceDark,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandBio = !expandBio }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = filmography!!.biography,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PeachyColors.TextSecondary,
                                        maxLines = if (expandBio) Int.MAX_VALUE else 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (filmography.biography.length > 180) {
                                        Text(
                                            text = if (expandBio) "Show less" else "Read more",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PeachyColors.PeachPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isLoading) {
                        item(key = "actor_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(color = PeachyColors.PeachPrimary)
                                    Text(
                                        text = "Loading titles for $displayName...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PeachyColors.TextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        if (!errorMessage.isNullOrBlank()) {
                            item(key = "actor_error") {
                                Surface(
                                    color = PeachyColors.LiveRed.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = errorMessage,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PeachyColors.LiveRed,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }

                        val showMoviesSection = selectedTab == ActorFilmographyTab.ALL || selectedTab == ActorFilmographyTab.MOVIES
                        val showShowsSection = selectedTab == ActorFilmographyTab.ALL || selectedTab == ActorFilmographyTab.SHOWS

                        if (showMoviesSection && movies.isNotEmpty()) {
                            item(key = "header_actor_movies") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Movie,
                                        contentDescription = null,
                                        tint = PeachyColors.PeachPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Movies (${movies.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PeachyColors.TextPrimary
                                    )
                                }
                            }
                            items(movies, key = { "am_${it.title}_${it.releaseYear}_${it.matchedItem?.id}" }) { credit ->
                                ActorCreditRow(
                                    credit = credit,
                                    onOpenInLibrary = credit.matchedItem?.let { matched ->
                                        { onSelectLibraryTitle(matched) }
                                    },
                                    onLongClickInLibrary = credit.matchedItem?.let { matched ->
                                        { onLongClickLibraryTitle(matched) }
                                    }
                                )
                            }
                        }

                        if (showShowsSection && shows.isNotEmpty()) {
                            item(key = "header_actor_shows") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Tv,
                                        contentDescription = null,
                                        tint = PeachyColors.PeachPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "TV Shows (${shows.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PeachyColors.TextPrimary
                                    )
                                }
                            }
                            items(shows, key = { "as_${it.title}_${it.releaseYear}_${it.matchedItem?.id}" }) { credit ->
                                ActorCreditRow(
                                    credit = credit,
                                    onOpenInLibrary = credit.matchedItem?.let { matched ->
                                        { onSelectLibraryTitle(matched) }
                                    },
                                    onLongClickInLibrary = credit.matchedItem?.let { matched ->
                                        { onLongClickLibraryTitle(matched) }
                                    }
                                )
                            }
                        }

                        val isEmptyForCurrentTab = when (selectedTab) {
                            ActorFilmographyTab.ALL -> movies.isEmpty() && shows.isEmpty()
                            ActorFilmographyTab.MOVIES -> movies.isEmpty()
                            ActorFilmographyTab.SHOWS -> shows.isEmpty()
                        }
                        if (isEmptyForCurrentTab) {
                            item(key = "actor_empty") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = PeachyColors.SurfaceDark,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (!hasTmdbApiKey) {
                                                "No local titles matched $displayName yet"
                                            } else {
                                                "No ${selectedTab.label.lowercase()} found for $displayName"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PeachyColors.TextPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                        if (!hasTmdbApiKey) {
                                            Text(
                                                text = "Add a free TMDB API key in Settings to browse every actor's full Movies & Shows filmography linked to your library.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PeachyColors.TextSecondary,
                                                textAlign = TextAlign.Center
                                            )
                                            Button(
                                                onClick = onOpenSettings,
                                                colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.PeachPrimary),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("Open Settings", color = PeachyColors.OnPrimary, fontWeight = FontWeight.Bold)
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
    }
}

@Composable
private fun ActorCreditRow(
    credit: LinkedVodCredit,
    onOpenInLibrary: (() -> Unit)?,
    onLongClickInLibrary: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val inLibrary = onOpenInLibrary != null
    val isSeries = credit.vodType == VodType.SERIES
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (inLibrary) PeachyColors.SurfaceElevated else PeachyColors.SurfaceDark,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onOpenInLibrary != null) {
                    Modifier
                        .tvFocusHighlight(RoundedCornerShape(12.dp))
                        .peachyClickable(
                            onClick = onOpenInLibrary,
                            onLongClick = onLongClickInLibrary
                        )
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PeachyColors.SurfaceHighlight),
                contentAlignment = Alignment.Center
            ) {
                if (!credit.posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = credit.posterUrl,
                        contentDescription = credit.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (isSeries) Icons.Filled.Tv else Icons.Filled.Movie,
                        contentDescription = null,
                        tint = PeachyColors.PeachPrimary.copy(alpha = 0.7f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = credit.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (credit.character.isNotBlank()) {
                    Text(
                        text = "as ${credit.character}",
                        style = MaterialTheme.typography.bodySmall,
                        color = PeachyColors.PeachSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val metaParts = buildList {
                    add(if (isSeries) "TV Show" else "Movie")
                    if (credit.releaseYear.isNotBlank()) add(credit.releaseYear)
                    if (credit.rating.isNotBlank()) add("★ ${credit.rating}")
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachyColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (inLibrary) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PeachyColors.PeachPrimary
                ) {
                    Text(
                        text = "Open",
                        style = MaterialTheme.typography.labelMedium,
                        color = PeachyColors.OnPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PeachyColors.SurfaceHighlight
                ) {
                    Text(
                        text = "TMDB",
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

object VodSeasonOrganizer {

    private val redundantSeasonEpPrefix = Regex(
        """^S\d{1,2}\s*E\d{1,3}\s*(?:[-•:|]\s*)?""",
        RegexOption.IGNORE_CASE
    )

    fun groupBySeason(episodes: List<SeriesEpisodeEntity>): Map<Int, List<SeriesEpisodeEntity>> {
        if (episodes.isEmpty()) return emptyMap()
        return episodes
            .groupBy { it.seasonNumber }
            .entries
            .sortedBy { (season, _) -> if (season == 0) Int.MAX_VALUE else season }
            .associate { (season, eps) ->
                season to eps.sortedBy { it.episodeNumber }
            }
    }

    fun resolveDefaultSeason(episodes: List<SeriesEpisodeEntity>): Int {
        if (episodes.isEmpty()) return 1
        val recentlyWatched = episodes
            .filter { it.lastWatchedAt > 0L || it.resumePositionMs > 5_000L }
            .maxByOrNull { it.lastWatchedAt }
        if (recentlyWatched != null) return recentlyWatched.seasonNumber
        return groupBySeason(episodes).keys.firstOrNull() ?: 1
    }

    fun seasonLabel(seasonNumber: Int): String {
        return if (seasonNumber <= 0) "Specials" else "Season $seasonNumber"
    }

    fun cleanEpisodeTitle(episode: SeriesEpisodeEntity): String {
        val stripped = episode.title.trim().replace(redundantSeasonEpPrefix, "").trim()
        return stripped.ifBlank { "Episode ${episode.episodeNumber}" }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%02d:%02d".format(mins, secs)
}
