package com.peachystream.iptv.ui.screens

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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.peachystream.iptv.data.local.ChannelEntity
import com.peachystream.iptv.data.local.SeriesEpisodeEntity
import com.peachystream.iptv.data.local.SimklWatchlistEntity
import com.peachystream.iptv.data.local.SportsHubPreferences
import com.peachystream.iptv.data.local.VodItemEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.remote.LinkedActorFilmography
import com.peachystream.iptv.data.remote.VodCastMember
import com.peachystream.iptv.data.remote.VodRichMetadata
import com.peachystream.iptv.data.simkl.SimklLibraryMatcher
import com.peachystream.iptv.data.simkl.SimklMatchedVod
import com.peachystream.iptv.data.simkl.SimklWatchlistStatus
import com.peachystream.iptv.data.sports.GameStatus
import com.peachystream.iptv.data.sports.SportGameWithChannels
import com.peachystream.iptv.data.sports.SportsLeague
import com.peachystream.iptv.ui.ChannelNowNext
import com.peachystream.iptv.ui.HomeFeedOrganizer
import com.peachystream.iptv.ui.HomeSportCardItem
import com.peachystream.iptv.ui.MainDestination
import com.peachystream.iptv.ui.components.ChannelQuickActionsDialog
import com.peachystream.iptv.ui.components.SimklAttributionPill
import com.peachystream.iptv.ui.components.SimklWatchlistStatusDialog
import com.peachystream.iptv.ui.components.SportsGameQuickActionsDialog
import com.peachystream.iptv.ui.components.VodQuickActionsDialog
import com.peachystream.iptv.ui.components.peachyClickable
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    activeProfileName: String,
    isTv: Boolean,
    showChannelNumbers: Boolean = true,
    sportsGames: List<SportGameWithChannels>,
    sportsPreferences: SportsHubPreferences,
    sportsChannelSearchResults: List<ChannelEntity>,
    selectedGameDetails: com.peachystream.iptv.data.sports.SportGameDetails? = null,
    isLoadingGameDetails: Boolean = false,
    onLoadGameDetails: (com.peachystream.iptv.data.sports.SportGame) -> Unit = {},
    onClearGameDetails: () -> Unit = {},
    recentlyWatchedMovies: List<VodItemEntity>,
    recentlyWatchedShows: List<VodItemEntity>,
    recentlyWatchedChannels: List<ChannelEntity>,
    recentChannelNowNextMap: Map<Long, ChannelNowNext>,
    favoriteMovies: List<VodItemEntity>,
    favoriteShows: List<VodItemEntity>,
    simklConnected: Boolean = false,
    simklWatchlistItems: List<SimklWatchlistEntity> = emptyList(),
    simklWatchlistShelf: List<SimklMatchedVod> = emptyList(),
    simklWatchedEpisodesByShowId: Map<Long, Set<Pair<Int, Int>>> = emptyMap(),
    selectedSeriesEpisodes: List<SeriesEpisodeEntity>,
    isLoadingEpisodes: Boolean,
    selectedVodMetadata: VodRichMetadata?,
    isLoadingVodMetadata: Boolean,
    vodMetadataError: String?,
    relatedVodItems: List<VodItemEntity>,
    selectedActorFilmography: LinkedActorFilmography?,
    isLoadingActorFilmography: Boolean,
    actorFilmographyError: String?,
    hasTmdbApiKey: Boolean,
    onLoadEpisodes: (VodItemEntity) -> Unit,
    onLoadVodMetadata: (VodItemEntity) -> Unit,
    onClearVodMetadata: () -> Unit,
    onLoadActorFilmography: (VodCastMember) -> Unit,
    onClearActorFilmography: () -> Unit,
    onWatchChannel: (ChannelEntity) -> Unit,
    onOpenCatchup: (ChannelEntity) -> Unit,
    onToggleChannelFavorite: (ChannelEntity) -> Unit,
    onPlayMovie: (VodItemEntity, Boolean) -> Unit,
    onPlayEpisode: (VodItemEntity, SeriesEpisodeEntity, Boolean) -> Unit,
    onToggleVodFavorite: (VodItemEntity) -> Unit,
    onSetSimklWatchlistStatus: (VodItemEntity, SimklWatchlistStatus) -> Unit = { _, _ -> },
    onSetSimklMovieWatched: (VodItemEntity, Boolean) -> Unit = { _, _ -> },
    onSetSimklEpisodeWatched: (VodItemEntity, SeriesEpisodeEntity, Boolean) -> Unit = { _, _, _ -> },
    onSearchSportsChannels: (String) -> Unit,
    onPinSportsChannel: (matchKey: String, channelId: Long) -> Unit,
    onToggleFavoriteSportsTeam: (String) -> Unit,
    onSetSportsLeagueFavorite: (SportsLeague, Boolean) -> Unit,
    onSetSportsLeagueHidden: (SportsLeague, Boolean) -> Unit,
    onNavigateTo: (MainDestination) -> Unit,
    onSearchInApp: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val homeSports = remember(sportsGames, sportsPreferences) {
        HomeFeedOrganizer.filterSportsForHome(sportsGames, sportsPreferences)
    }
    val recentlyWatchedVod = remember(recentlyWatchedMovies, recentlyWatchedShows) {
        com.peachystream.iptv.data.vod.VodTitleGrouper.groupItems(
            HomeFeedOrganizer.mergeRecentlyWatchedVod(recentlyWatchedMovies, recentlyWatchedShows)
        ).map { it.primaryItem }
    }
    val groupedFavoriteMovies = remember(favoriteMovies) {
        com.peachystream.iptv.data.vod.VodTitleGrouper.groupItems(favoriteMovies).map { it.primaryItem }
    }
    val groupedFavoriteShows = remember(favoriteShows) {
        com.peachystream.iptv.data.vod.VodTitleGrouper.groupItems(favoriteShows).map { it.primaryItem }
    }
    val recentChannels = remember(recentlyWatchedChannels) {
        HomeFeedOrganizer.capRecentChannels(recentlyWatchedChannels)
    }

    val hasAnySection = homeSports.isNotEmpty() ||
        recentlyWatchedVod.isNotEmpty() ||
        (simklConnected && simklWatchlistShelf.isNotEmpty()) ||
        recentChannels.isNotEmpty() ||
        groupedFavoriteMovies.isNotEmpty() ||
        groupedFavoriteShows.isNotEmpty()

    var selectedVod by remember { mutableStateOf<VodItemEntity?>(null) }
    var detailHistory by remember { mutableStateOf<List<VodItemEntity>>(emptyList()) }
    var longPressedVod by remember { mutableStateOf<VodItemEntity?>(null) }
    var simklPickerVod by remember { mutableStateOf<VodItemEntity?>(null) }
    var longPressedChannel by remember { mutableStateOf<ChannelEntity?>(null) }
    var longPressedGame by remember { mutableStateOf<SportGameWithChannels?>(null) }
    var detailsGame by remember { mutableStateOf<SportGameWithChannels?>(null) }
    var pickingForGame by remember { mutableStateOf<SportGameWithChannels?>(null) }

    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }
    val posterWidth = if (isTv) 144.dp else 126.dp
    val sportCardWidth = if (isTv) 316.dp else 286.dp
    val channelCardWidth = if (isTv) 236.dp else 208.dp
    val shelfPadding = PaddingValues(horizontal = 16.dp)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PeachyColors.ObsidianBg),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "home_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Home",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = PeachyColors.TextPrimary
                )
                if (activeProfileName.isNotBlank()) {
                    Text(
                        text = activeProfileName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (!hasAnySection) {
            item(key = "home_empty") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Welcome to PeachyStream",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = PeachyColors.TextPrimary
                        )
                        Text(
                            text = "Watch channels, movies, or shows—or star favorite sports, leagues, and teams—and they'll show up right here on your Home screen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onNavigateTo(MainDestination.LIVE_TV) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PeachyColors.PeachPrimary,
                                    contentColor = PeachyColors.OnPrimary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                            ) {
                                Icon(Icons.Filled.LiveTv, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Live TV", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onNavigateTo(MainDestination.SPORTS) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sports")
                            }
                            OutlinedButton(
                                onClick = { onNavigateTo(MainDestination.MOVIES) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                            ) {
                                Icon(Icons.Filled.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Movies")
                            }
                            OutlinedButton(
                                onClick = { onNavigateTo(MainDestination.SHOWS) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                            ) {
                                Icon(Icons.Filled.Tv, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shows")
                            }
                        }
                    }
                }
            }
        }

        // 1. Sports Events (Today & Tomorrow, followed teams strictly first; hidden if empty)
        if (homeSports.isNotEmpty()) {
            item(key = "section_sports") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeSectionHeader(
                        title = "Your Sports",
                        subtitle = "Today & Tomorrow"
                    )
                    LazyRow(
                        contentPadding = shelfPadding,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(homeSports, key = { "home_sport_${it.gameWithChannels.game.id}" }) { entry ->
                            HomeSportEventCard(
                                entry = entry,
                                cardWidth = sportCardWidth,
                                timeFmt = timeFmt,
                                onClick = {
                                    detailsGame = entry.gameWithChannels
                                    onLoadGameDetails(entry.gameWithChannels.game)
                                },
                                onLongClick = { longPressedGame = entry.gameWithChannels }
                            )
                        }
                    }
                }
            }
        }

        // 2. Recently Watched Shows & Movies
        if (recentlyWatchedVod.isNotEmpty()) {
            item(key = "section_recent_vod") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeSectionHeader(
                        title = "Recently Watched",
                        subtitle = "Shows & Movies"
                    )
                    LazyRow(
                        contentPadding = shelfPadding,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentlyWatchedVod, key = { "home_rw_vod_${it.id}" }) { item ->
                            HomeVodPosterCard(
                                item = item,
                                cardWidth = posterWidth,
                                showTypeBadge = true,
                                showProgress = true,
                                showFavoriteBadge = item.isFavorite,
                                showRatingBadge = false,
                                onClick = {
                                    detailHistory = emptyList()
                                    selectedVod = item
                                },
                                onLongClick = { longPressedVod = item }
                            )
                        }
                    }
                }
            }
        }

        // 2b. Simkl Watchlist (separate from local Favorites; hidden when Simkl is disconnected)
        if (simklConnected && simklWatchlistShelf.isNotEmpty()) {
            item(key = "section_simkl_watchlist") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Simkl Watchlist",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = PeachyColors.TextPrimary
                            )
                            Text(
                                text = "Plan to Watch & Watching",
                                style = MaterialTheme.typography.labelMedium,
                                color = PeachyColors.TextSecondary
                            )
                        }
                        SimklAttributionPill()
                    }
                    LazyRow(
                        contentPadding = shelfPadding,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(simklWatchlistShelf, key = { "home_simkl_${it.vod.id}" }) { entry ->
                            HomeVodPosterCard(
                                item = entry.vod,
                                cardWidth = posterWidth,
                                showTypeBadge = true,
                                showProgress = entry.watchlist.status == SimklWatchlistStatus.WATCHING.apiKey,
                                showFavoriteBadge = entry.vod.isFavorite,
                                showRatingBadge = false,
                                onClick = {
                                    detailHistory = emptyList()
                                    selectedVod = entry.vod
                                },
                                onLongClick = { longPressedVod = entry.vod }
                            )
                        }
                    }
                }
            }
        }

        // 3. Recently Watched Channels (last 10 max)
        if (recentChannels.isNotEmpty()) {
            item(key = "section_recent_channels") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeSectionHeader(
                        title = "Recently Watched Channels",
                        subtitle = "Last ${recentChannels.size}"
                    )
                    LazyRow(
                        contentPadding = shelfPadding,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentChannels, key = { "home_rw_ch_${it.id}" }) { channel ->
                            HomeChannelCard(
                                channel = channel,
                                nowNext = recentChannelNowNextMap[channel.id],
                                cardWidth = channelCardWidth,
                                showChannelNumbers = showChannelNumbers,
                                onClick = { onWatchChannel(channel) },
                                onLongClick = { longPressedChannel = channel }
                            )
                        }
                    }
                }
            }
        }

        // 4. Favorite Movies
        if (groupedFavoriteMovies.isNotEmpty()) {
            item(key = "section_fav_movies") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeSectionHeader(
                        title = "Favorite Movies",
                        subtitle = "${groupedFavoriteMovies.size} saved"
                    )
                    LazyRow(
                        contentPadding = shelfPadding,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(groupedFavoriteMovies, key = { "home_fav_m_${it.id}" }) { item ->
                            HomeVodPosterCard(
                                item = item,
                                cardWidth = posterWidth,
                                showTypeBadge = false,
                                showProgress = false,
                                showFavoriteBadge = true,
                                showRatingBadge = true,
                                onClick = {
                                    detailHistory = emptyList()
                                    selectedVod = item
                                },
                                onLongClick = { longPressedVod = item }
                            )
                        }
                    }
                }
            }
        }

        // 5. Favorite Shows
        if (groupedFavoriteShows.isNotEmpty()) {
            item(key = "section_fav_shows") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeSectionHeader(
                        title = "Favorite Shows",
                        subtitle = "${groupedFavoriteShows.size} saved"
                    )
                    LazyRow(
                        contentPadding = shelfPadding,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(groupedFavoriteShows, key = { "home_fav_s_${it.id}" }) { item ->
                            HomeVodPosterCard(
                                item = item,
                                cardWidth = posterWidth,
                                showTypeBadge = false,
                                showProgress = false,
                                showFavoriteBadge = true,
                                showRatingBadge = true,
                                onClick = {
                                    detailHistory = emptyList()
                                    selectedVod = item
                                },
                                onLongClick = { longPressedVod = item }
                            )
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
            onOpenCatchup = if (channel.catchupDays > 0) {
                { onOpenCatchup(channel) }
            } else {
                null
            },
            onDismiss = { longPressedChannel = null }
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
            onToggleFavorite = { onToggleVodFavorite(item) },
            onOpenDetails = {
                detailHistory = emptyList()
                selectedVod = item
            },
            onPlayMovie = if (item.vodType == VodType.MOVIE.name) {
                { fromStart -> onPlayMovie(item, fromStart) }
            } else {
                null
            },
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

    detailsGame?.let { target ->
        val liveTarget = sportsGames.firstOrNull { it.game.id == target.game.id } ?: target
        com.peachystream.iptv.ui.components.SportsGameDetailsDialog(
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
            onWatchPrimary = onWatchChannel,
            onOpenChannelPicker = { pickingForGame = target },
            onToggleFavoriteTeam = onToggleFavoriteSportsTeam,
            onToggleFavoriteLeague = onSetSportsLeagueFavorite,
            onHideLeague = { league -> onSetSportsLeagueHidden(league, true) },
            onDismiss = { longPressedGame = null }
        )
    }

    pickingForGame?.let { target ->
        SportsChannelPickerDialog(
            gameWithChannels = target,
            searchResults = sportsChannelSearchResults,
            onSearchChange = onSearchSportsChannels,
            onDismiss = {
                onSearchSportsChannels("")
                pickingForGame = null
            },
            onWatch = { ch ->
                onSearchSportsChannels("")
                pickingForGame = null
                onWatchChannel(ch)
            },
            onPin = { key, ch ->
                onPinSportsChannel(key, ch.id)
            }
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
                onSearchInApp(actorName)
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
}

@Composable
private fun HomeSectionHeader(
    title: String,
    subtitle: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = PeachyColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = PeachyColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeSportEventCard(
    entry: HomeSportCardItem,
    cardWidth: Dp,
    timeFmt: SimpleDateFormat,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val item = entry.gameWithChannels
    val game = item.game
    val primary = item.primaryChannel
    val isLive = game.status == GameStatus.LIVE
    val statusText = when {
        isLive -> game.statusDetail.ifBlank { "LIVE" }
        game.status == GameStatus.FINAL -> game.statusDetail.ifBlank { "Final" }
        entry.dayOffset == 0 -> "Today • ${timeFmt.format(Date(game.startTimeMs))}"
        entry.dayOffset == 1 -> "Tomorrow • ${timeFmt.format(Date(game.startTimeMs))}"
        else -> game.statusDetail.ifBlank { timeFmt.format(Date(game.startTimeMs)) }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
        border = if (entry.isFavoriteTeam) {
            BorderStroke(1.5.dp, PeachyColors.AmberStar.copy(alpha = 0.75f))
        } else {
            null
        },
        modifier = Modifier
            .width(cardWidth)
            .tvFocusHighlight(RoundedCornerShape(16.dp))
            .peachyClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isLive) {
                        Brush.horizontalGradient(
                            listOf(PeachyColors.PeachCoral.copy(alpha = 0.16f), PeachyColors.SurfaceDark)
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(PeachyColors.SurfaceDark, PeachyColors.SurfaceDark)
                        )
                    }
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // League + Status + Broadcast
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Surface(
                        color = PeachyColors.SurfaceHighlight,
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            if (entry.isFavoriteTeam || entry.isFavoriteLeague) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = "Favorite",
                                    tint = PeachyColors.AmberStar,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            Text(
                                text = game.league.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = PeachyColors.PeachSoft,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (isLive) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(PeachyColors.LiveRed)
                        )
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLive) PeachyColors.LiveRed else PeachyColors.TextSecondary,
                        fontWeight = if (isLive) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (game.broadcastNetworks.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = game.broadcastNetworks.first(),
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachyColors.PeachPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Matchup rows (compact vertical layout for clean card width)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HomeTeamScoreRow(
                    name = game.awayTeam,
                    abbr = game.awayAbbr,
                    logoUrl = game.awayLogoUrl,
                    score = game.awayScore
                )
                HomeTeamScoreRow(
                    name = game.homeTeam,
                    abbr = game.homeAbbr,
                    logoUrl = game.homeLogoUrl,
                    score = game.homeScore
                )
            }

            // Channel match footer
            Surface(
                color = if (isLive && primary != null) {
                    PeachyColors.PeachPrimary.copy(alpha = 0.2f)
                } else {
                    PeachyColors.SurfaceElevated
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = if (primary != null) Icons.Filled.PlayArrow else Icons.Filled.LiveTv,
                        contentDescription = null,
                        tint = if (primary != null) PeachyColors.PeachPrimary else PeachyColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (primary != null) {
                            "Watch on ${primary.channel.name}"
                        } else {
                            "Link channel"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (primary != null) PeachyColors.TextPrimary else PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTeamScoreRow(
    name: String,
    abbr: String,
    logoUrl: String?,
    score: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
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
                        .padding(3.dp)
                )
            } else {
                Text(
                    text = abbr.take(3),
                    fontSize = 9.sp,
                    color = PeachyColors.PeachPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = PeachyColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (score.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = score,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = PeachyColors.TextPrimary
            )
        }
    }
}

@Composable
private fun HomeVodPosterCard(
    item: VodItemEntity,
    cardWidth: Dp,
    showTypeBadge: Boolean,
    showProgress: Boolean,
    showFavoriteBadge: Boolean,
    showRatingBadge: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val isSeries = item.vodType == VodType.SERIES.name
    val progress = if (item.durationMs > 0L && item.resumePositionMs > 0L) {
        (item.resumePositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
        modifier = Modifier
            .width(cardWidth)
            .tvFocusHighlight(RoundedCornerShape(14.dp))
            .peachyClickable(
                onClick = onClick,
                onLongClick = onLongClick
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
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (isSeries) Icons.Filled.Tv else Icons.Filled.Movie,
                        contentDescription = null,
                        tint = PeachyColors.PeachPrimary.copy(alpha = 0.7f),
                        modifier = Modifier.size(32.dp)
                    )
                }

                if (showTypeBadge) {
                    Surface(
                        color = PeachyColors.ObsidianBg.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = if (isSeries) "SHOW" else "MOVIE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = PeachyColors.PeachSoft,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                } else if (showRatingBadge && item.rating.isNotBlank()) {
                    Surface(
                        color = PeachyColors.ObsidianBg.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "★ ${item.rating}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PeachyColors.AmberStar,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                if (showFavoriteBadge) {
                    Surface(
                        color = PeachyColors.ObsidianBg.copy(alpha = 0.82f),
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

            Column(modifier = Modifier.padding(9.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = PeachyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    showProgress && item.resumePositionMs > 5_000L -> "Resume ${formatHomeDuration(item.resumePositionMs)}"
                    item.releaseYear.isNotBlank() -> item.releaseYear
                    else -> item.categoryName
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (showProgress && item.resumePositionMs > 5_000L) {
                            PeachyColors.PeachPrimary
                        } else {
                            PeachyColors.TextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeChannelCard(
    channel: ChannelEntity,
    nowNext: ChannelNowNext?,
    cardWidth: Dp,
    showChannelNumbers: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val currentProg = nowNext?.current
    val nowMs = System.currentTimeMillis()
    val progress = if (currentProg != null && currentProg.endTimeMs > currentProg.startTimeMs) {
        ((nowMs - currentProg.startTimeMs).toFloat() / (currentProg.endTimeMs - currentProg.startTimeMs).toFloat())
            .coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
        modifier = Modifier
            .width(cardWidth)
            .tvFocusHighlight(RoundedCornerShape(14.dp))
            .peachyClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PeachyColors.SurfaceElevated),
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
                            color = PeachyColors.PeachPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(PeachyColors.LiveEmerald)
                        )
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = PeachyColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (showChannelNumbers) {
                            Text(
                                text = "#${channel.channelNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PeachyColors.TextSecondary
                            )
                        }
                        if (channel.isFavorite) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Favorite",
                                tint = PeachyColors.AmberStar,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        if (channel.catchupDays > 0) {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = "Catch-Up",
                                tint = PeachyColors.PeachPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = currentProg?.title ?: channel.groupTitle.ifBlank { "Live TV" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (currentProg != null) PeachyColors.TextPrimary else PeachyColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (currentProg != null) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = PeachyColors.PeachPrimary,
                        trackColor = PeachyColors.SurfaceHighlight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

private fun formatHomeDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}
