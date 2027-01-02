package com.peachystream.iptv.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.peachystream.iptv.BuildConfig
import com.peachystream.iptv.data.local.CategoryScope
import com.peachystream.iptv.data.local.PlayerSettings
import com.peachystream.iptv.data.local.PlaylistProfileEntity
import com.peachystream.iptv.data.local.SimklPreferences
import com.peachystream.iptv.data.sync.BackgroundSyncScheduler
import com.peachystream.iptv.data.update.AppUpdateInfo
import com.peachystream.iptv.data.update.AppUpdateState
import com.peachystream.iptv.ui.MainDestination
import com.peachystream.iptv.ui.components.PeachyLogo
import com.peachystream.iptv.ui.components.SettingsBackAction
import com.peachystream.iptv.ui.components.SimklAuthUiState
import com.peachystream.iptv.ui.components.SimklConnectDialog
import com.peachystream.iptv.ui.components.TvRemoteKeyPolicy
import com.peachystream.iptv.ui.theme.AppThemePreset
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsPage(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    PLAYLISTS(
        title = "Playlists & Sync",
        subtitle = "Profiles, M3U/Xtream logins, EPG & auto-sync",
        icon = Icons.Filled.Sync
    ),
    APPEARANCE(
        title = "Appearance & Startup",
        subtitle = "Startup screen, app themes & Live TV layout",
        icon = Icons.Filled.Palette
    ),
    PLAYBACK(
        title = "Playback & SkipDB",
        subtitle = "PiP, decoding, aspect ratio, skip & auto-next",
        icon = Icons.Filled.PlayArrow
    ),
    CONTENT(
        title = "Categories, Simkl & Metadata",
        subtitle = "Simkl sync, TMDB key, hidden categories & PIN",
        icon = Icons.Filled.Tune
    ),
    BACKUP_UPDATES(
        title = "Backup & Updates",
        subtitle = "Export/import full backup & app updates",
        icon = Icons.Filled.SystemUpdate
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfilesSettingsScreen(
    profiles: List<PlaylistProfileEntity>,
    activeProfile: PlaylistProfileEntity?,
    playerSettings: PlayerSettings,
    isSyncing: Boolean,
    syncProgressText: String? = null,
    parentalUnlocked: Boolean,
    hiddenLiveCount: Int = 0,
    hiddenMovieCount: Int = 0,
    hiddenShowCount: Int = 0,
    simklPreferences: SimklPreferences = SimklPreferences(),
    simklAuthState: SimklAuthUiState = SimklAuthUiState.Idle,
    isSyncingSimkl: Boolean = false,
    simklWatchlistCount: Int = 0,
    appUpdateState: AppUpdateState = AppUpdateState.Idle,
    isBackupBusy: Boolean = false,
    defaultBackupFileName: String = "PeachyStream-Backup.json",
    isTv: Boolean = false,
    onConnectSimkl: () -> Unit = {},
    onCancelSimklAuth: () -> Unit = {},
    onSyncSimklNow: () -> Unit = {},
    onSetSimklScrobbleEnabled: (Boolean) -> Unit = {},
    onDisconnectSimkl: () -> Unit = {},
    onExportBackupUri: (Uri) -> Unit = {},
    onExportBackupFallback: () -> Unit = {},
    onImportBackupUri: (Uri) -> Unit = {},
    onImportBackupFallback: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: (AppUpdateInfo) -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onManageCategories: (CategoryScope) -> Unit = {},
    onSetShowChannelNumbers: (Boolean) -> Unit = {},
    onSwitchProfile: (Long) -> Unit,
    onDeleteProfile: (Long) -> Unit,
    onSyncActive: () -> Unit,
    onAddM3uUrl: (name: String, url: String, epgUrl: String?) -> Unit,
    onAddLocalM3u: (name: String, content: String, epgUrl: String?) -> Unit,
    onAddXtream: (name: String, server: String, user: String, pass: String, epgUrl: String?) -> Unit,
    onSignOut: () -> Unit,
    onUpdateEpgUrl: (String) -> Unit,
    onConfigureParental: (enabled: Boolean, newPin: String?, blockedCategories: Set<String>?) -> Unit,
    onAttemptUnlockParental: (String) -> Boolean,
    onRelockParental: () -> Unit,
    onSetAutoPip: (Boolean) -> Unit,
    onSetResizeMode: (Int) -> Unit,
    onSetHardwareDecoder: (Boolean) -> Unit,
    onSetLiveViewMode: (String) -> Unit = {},
    onSetStartupDestination: (MainDestination) -> Unit = {},
    onSetSkipDbEnabled: (Boolean) -> Unit = {},
    onSetAutoSkipSegments: (Boolean) -> Unit = {},
    onSetAutoPlayNextEpisode: (Boolean) -> Unit = {},
    onSelectTheme: (String) -> Unit,
    onSaveTmdbApiKey: (String) -> Unit = {},
    onSetAutoSyncPlaylist: (enabled: Boolean, intervalHours: Int) -> Unit = { _, _ -> },
    onSetAutoSyncEpg: (enabled: Boolean, intervalHours: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showParentalDialog by remember { mutableStateOf(false) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var showEpgDialog by remember { mutableStateOf(false) }
    var showSimklDisconnectConfirm by remember { mutableStateOf(false) }
    var tmdbKeyDraft by remember(playerSettings.tmdbApiKey) { mutableStateOf(playerSettings.tmdbApiKey) }
    var showTmdbKey by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }

    val useTwoPane = isTv || LocalConfiguration.current.screenWidthDp >= 720
    var selectedTwoPanePageName by rememberSaveable { mutableStateOf(SettingsPage.PLAYLISTS.name) }
    var selectedMobilePageName by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedTwoPanePage = remember(selectedTwoPanePageName) {
        SettingsPage.entries.firstOrNull { it.name == selectedTwoPanePageName } ?: SettingsPage.PLAYLISTS
    }
    val selectedMobilePage = remember(selectedMobilePageName) {
        selectedMobilePageName?.let { name -> SettingsPage.entries.firstOrNull { it.name == name } }
    }

    val categoryListFocusRequester = remember { FocusRequester() }
    var isDetailFocused by remember { mutableStateOf(false) }

    val backAction = TvRemoteKeyPolicy.resolveSettingsBackAction(
        isTv = isTv,
        useTwoPane = useTwoPane,
        isDetailFocused = isDetailFocused,
        hasSelectedMobilePage = selectedMobilePage != null
    )

    BackHandler(enabled = backAction != SettingsBackAction.PASS_THROUGH) {
        when (backAction) {
            SettingsBackAction.POP_SUBPAGE -> selectedMobilePageName = null
            SettingsBackAction.FOCUS_CATEGORY_LIST -> runCatching { categoryListFocusRequester.requestFocus() }
            SettingsBackAction.PASS_THROUGH -> Unit
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackupUri(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackupUri(uri)
    }

    val totalHiddenCategories = hiddenLiveCount + hiddenMovieCount + hiddenShowCount
    val activePreset = AppThemePreset.fromId(playerSettings.themeId)

    val pageBadge: (SettingsPage) -> String = { page ->
        when (page) {
            SettingsPage.PLAYLISTS -> activeProfile?.name ?: "${profiles.size} saved"
            SettingsPage.APPEARANCE -> activePreset.displayName
            SettingsPage.PLAYBACK -> if (playerSettings.skipDbEnabled) "SkipDB On" else "SkipDB Off"
            SettingsPage.CONTENT -> when {
                simklPreferences.isConnected -> "Simkl On"
                totalHiddenCategories > 0 -> "$totalHiddenCategories hidden"
                activeProfile?.parentalLockEnabled == true -> "PIN Lock"
                playerSettings.tmdbApiKey.isNotBlank() -> "TMDB On"
                else -> "Default"
            }
            SettingsPage.BACKUP_UPDATES -> when (appUpdateState) {
                is AppUpdateState.UpdateAvailable,
                is AppUpdateState.ReadyToInstall -> "Update"
                else -> "v${BuildConfig.VERSION_NAME}"
            }
        }
    }

    val pageBadgeHighlight: (SettingsPage) -> Boolean = { page ->
        page == SettingsPage.BACKUP_UPDATES &&
            (appUpdateState is AppUpdateState.UpdateAvailable || appUpdateState is AppUpdateState.ReadyToInstall)
    }

    val renderPageItems: LazyListScope.(SettingsPage) -> Unit = { page ->
        when (page) {
            SettingsPage.PLAYLISTS -> {
                if (activeProfile != null) {
                    item(key = "active_profile_card") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceElevated)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Active Profile: ${activeProfile.name}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PeachyColors.PeachSoft
                                )
                                Text(
                                    text = "${activeProfile.channelCount} Live Channels • ${activeProfile.vodCount} VOD • Type: ${activeProfile.sourceType}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PeachyColors.TextSecondary
                                )
                                if (activeProfile.lastSyncedAt > 0L) {
                                    Text(
                                        text = "Last synced: ${dateFmt.format(Date(activeProfile.lastSyncedAt))}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PeachyColors.TextSecondary
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onSyncActive,
                                        enabled = !isSyncing,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PeachyColors.PeachPrimary,
                                            contentColor = PeachyColors.OnPrimary
                                        ),
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                    ) {
                                        if (isSyncing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = PeachyColors.OnPrimary
                                            )
                                        } else {
                                            Icon(
                                                Icons.Filled.Sync,
                                                contentDescription = null,
                                                tint = PeachyColors.OnPrimary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isSyncing) (syncProgressText ?: "Syncing...") else "Sync Playlist & EPG",
                                            color = PeachyColors.OnPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { showEpgDialog = true },
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                    ) {
                                        Text("Set XMLTV EPG URL")
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "profiles_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PeachyColors.PeachPrimary,
                                contentColor = PeachyColors.OnPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusHighlight(RoundedCornerShape(12.dp))
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = PeachyColors.OnPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add New Playlist",
                                color = PeachyColors.OnPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "Saved Playlists & Profiles",
                            style = MaterialTheme.typography.titleMedium,
                            color = PeachyColors.TextPrimary
                        )
                    }
                }

                items(profiles, key = { "profile_${it.id}" }) { profile ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (profile.isActive) PeachyColors.SurfaceHighlight else PeachyColors.SurfaceDark
                        ),
                        border = if (profile.isActive) BorderStroke(1.5.dp, PeachyColors.PeachPrimary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusHighlight(RoundedCornerShape(14.dp))
                            .clickable { onSwitchProfile(profile.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PeachyColors.TextPrimary
                                    )
                                    if (profile.isActive) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Active",
                                            tint = PeachyColors.LiveEmerald,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${profile.sourceType} • ${profile.channelCount} channels • ${profile.vodCount} VOD",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PeachyColors.TextSecondary
                                )
                            }
                            IconButton(
                                onClick = { onDeleteProfile(profile.id) },
                                modifier = Modifier.tvFocusHighlight(CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete profile",
                                    tint = PeachyColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                item(key = "sign_out_btn") {
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                    ) {
                        Text("Sign Out / Switch Account")
                    }
                }

                item(key = "auto_sync_card") {
                    Spacer(modifier = Modifier.height(2.dp))
                    SectionLabelRow(icon = Icons.Filled.Schedule, title = "Background Auto-Sync")
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SettingsToggleRow(
                                title = "Auto-Sync Playlist",
                                description = if (playerSettings.autoSyncPlaylistEnabled) {
                                    "Refreshes channels, movies & shows every ${playerSettings.autoSyncPlaylistIntervalHours}h in background"
                                } else {
                                    "Automatically refresh playlist channels & VOD in the background"
                                },
                                checked = playerSettings.autoSyncPlaylistEnabled,
                                onToggle = { enabled ->
                                    onSetAutoSyncPlaylist(enabled, playerSettings.autoSyncPlaylistIntervalHours)
                                }
                            )

                            if (playerSettings.autoSyncPlaylistEnabled) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Playlist sync interval",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PeachyColors.PeachSoft
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        BackgroundSyncScheduler.PLAYLIST_INTERVAL_OPTIONS_HOURS.forEach { hrs ->
                                            val selected = playerSettings.autoSyncPlaylistIntervalHours == hrs
                                            FilterChip(
                                                selected = selected,
                                                onClick = { onSetAutoSyncPlaylist(true, hrs) },
                                                label = { Text("Every ${hrs}h") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = PeachyColors.PeachPrimary,
                                                    selectedLabelColor = PeachyColors.OnPrimary
                                                ),
                                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = PeachyColors.BorderSubtle)

                            SettingsToggleRow(
                                title = "Auto-Sync TV Guide (EPG)",
                                description = if (playerSettings.autoSyncEpgEnabled) {
                                    "Refreshes XMLTV guide data every ${playerSettings.autoSyncEpgIntervalHours}h in background"
                                } else {
                                    "Automatically refresh TV guide & program info in the background"
                                },
                                checked = playerSettings.autoSyncEpgEnabled,
                                onToggle = { enabled ->
                                    onSetAutoSyncEpg(enabled, playerSettings.autoSyncEpgIntervalHours)
                                }
                            )

                            if (playerSettings.autoSyncEpgEnabled) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "EPG sync interval",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PeachyColors.PeachSoft
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        BackgroundSyncScheduler.EPG_INTERVAL_OPTIONS_HOURS.forEach { hrs ->
                                            val selected = playerSettings.autoSyncEpgIntervalHours == hrs
                                            FilterChip(
                                                selected = selected,
                                                onClick = { onSetAutoSyncEpg(true, hrs) },
                                                label = { Text("Every ${hrs}h") },
                                                colors = FilterChipDefaults.filterChipColors(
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
                }
            }

            SettingsPage.APPEARANCE -> {
                item(key = "startup_screen_card") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Startup Screen",
                                style = MaterialTheme.typography.titleMedium,
                                color = PeachyColors.TextPrimary
                            )
                            Text(
                                text = "Choose which tab PeachyStream opens on every launch.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                            val activeStartup = MainDestination.fromStartupKey(playerSettings.startupDestination)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MainDestination.startupChoices.forEach { dest ->
                                    val selected = dest == activeStartup
                                    val icon = when (dest) {
                                        MainDestination.HOME -> Icons.Filled.Home
                                        MainDestination.LIVE_TV -> Icons.Filled.LiveTv
                                        MainDestination.SPORTS -> Icons.Filled.EmojiEvents
                                        MainDestination.MOVIES -> Icons.Filled.Movie
                                        MainDestination.SHOWS -> Icons.Filled.Tv
                                        MainDestination.SETTINGS -> Icons.Filled.Settings
                                        MainDestination.SEARCH -> Icons.Filled.Home
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSetStartupDestination(dest) },
                                        label = { Text(dest.label) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PeachyColors.PeachPrimary,
                                            selectedLabelColor = PeachyColors.OnPrimary,
                                            selectedLeadingIconColor = PeachyColors.OnPrimary
                                        ),
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "live_layout_card") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Live TV Guide Layout",
                                style = MaterialTheme.typography.titleMedium,
                                color = PeachyColors.TextPrimary
                            )
                            Text(
                                text = "Choose the scrollable timeline EPG grid (default on TV) or channel cards.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                            val isGridMode = playerSettings.liveViewMode.equals("GRID", ignoreCase = true)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = isGridMode,
                                    onClick = { onSetLiveViewMode("GRID") },
                                    label = { Text("EPG Grid") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.GridView,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PeachyColors.PeachPrimary,
                                        selectedLabelColor = PeachyColors.OnPrimary,
                                        selectedLeadingIconColor = PeachyColors.OnPrimary
                                    ),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                )
                                FilterChip(
                                    selected = !isGridMode,
                                    onClick = { onSetLiveViewMode("CARDS") },
                                    label = { Text("Channel Cards") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.ViewAgenda,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PeachyColors.PeachPrimary,
                                        selectedLabelColor = PeachyColors.OnPrimary,
                                        selectedLeadingIconColor = PeachyColors.OnPrimary
                                    ),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                )
                            }
                            HorizontalDivider(color = PeachyColors.BorderSubtle)
                            SettingsToggleRow(
                                title = "Show Channel Numbers",
                                description = "Display #channel numbers next to channels in Live TV, EPG grid, Home, and Player",
                                checked = playerSettings.showChannelNumbers,
                                onToggle = onSetShowChannelNumbers
                            )
                        }
                    }
                }

                item(key = "theme_colors_card") {
                    SectionLabelRow(
                        icon = Icons.Filled.Palette,
                        title = "App Theme Colors (${AppThemePreset.entries.size})"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Active: ${activePreset.displayName} — browse ${AppThemePreset.entries.size} dark & light themes",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                items(AppThemePreset.entries, key = { it.id }) { preset ->
                                    val selected = preset.id == activePreset.id
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = preset.palette.surface,
                                        border = BorderStroke(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) preset.palette.primary else preset.palette.borderSubtle
                                        ),
                                        modifier = Modifier
                                            .width(148.dp)
                                            .tvFocusHighlight(RoundedCornerShape(14.dp))
                                            .clickable { onSelectTheme(preset.id) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(preset.palette.primary)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(preset.palette.coralSecondary)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(preset.palette.background)
                                                            .border(1.dp, preset.palette.borderSubtle, CircleShape)
                                                    )
                                                }
                                                if (selected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(preset.palette.primary),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Check,
                                                            contentDescription = "Selected",
                                                            tint = preset.palette.onPrimary,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Column {
                                                Text(
                                                    text = preset.displayName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = preset.palette.textPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = preset.subtitle,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = preset.palette.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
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

            SettingsPage.PLAYBACK -> {
                item(key = "player_behavior_card") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Player Behavior",
                                style = MaterialTheme.typography.titleMedium,
                                color = PeachyColors.TextPrimary
                            )
                            SettingsToggleRow(
                                title = "Picture-in-Picture on Home Button",
                                description = "Shrink playing video into a floating PiP window when pressing Home (Off = exit app normally)",
                                checked = playerSettings.autoPipEnabled,
                                onToggle = onSetAutoPip
                            )
                            HorizontalDivider(color = PeachyColors.BorderSubtle)
                            SettingsToggleRow(
                                title = "Prefer Hardware Video Decoding",
                                description = "Smoother 60fps & 4K playback on mobile & Android TV",
                                checked = playerSettings.preferHardwareDecoder,
                                onToggle = onSetHardwareDecoder
                            )
                            HorizontalDivider(color = PeachyColors.BorderSubtle)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Default Aspect Ratio",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PeachyColors.TextPrimary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("Fit" to 0, "Fill" to 1, "Zoom" to 2).forEach { (label, mode) ->
                                        FilterChip(
                                            selected = playerSettings.preferredResizeMode == mode,
                                            onClick = { onSetResizeMode(mode) },
                                            label = { Text(label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PeachyColors.PeachPrimary,
                                                selectedLabelColor = PeachyColors.OnPrimary
                                            ),
                                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PeachyColors.SurfaceElevated
                            ) {
                                Text(
                                    text = "Subtitles and closed captions start off by default on Live TV, Catch-Up, Movies, Shows, and the mini-preview. You can enable any available subtitle track anytime from the player menu.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PeachyColors.TextSecondary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "skipdb_autonext_card") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "SkipDB & Auto-Next",
                                style = MaterialTheme.typography.titleMedium,
                                color = PeachyColors.TextPrimary
                            )
                            SettingsToggleRow(
                                title = "Skip Intros, Recaps & Credits",
                                description = "Uses open SkipDB.tv timestamps for Movies & Shows (no API key needed)",
                                checked = playerSettings.skipDbEnabled,
                                onToggle = onSetSkipDbEnabled
                            )
                            if (playerSettings.skipDbEnabled) {
                                HorizontalDivider(color = PeachyColors.BorderSubtle)
                                SettingsToggleRow(
                                    title = "Auto-Skip Segments",
                                    description = "Automatically jump past intros, recaps & credits instead of showing a button",
                                    checked = playerSettings.autoSkipSegments,
                                    onToggle = onSetAutoSkipSegments
                                )
                            }
                            HorizontalDivider(color = PeachyColors.BorderSubtle)
                            SettingsToggleRow(
                                title = "Auto-Play Next Episode",
                                description = "Automatically play the next episode when one finishes or when you skip end credits",
                                checked = playerSettings.autoPlayNextEpisode,
                                onToggle = onSetAutoPlayNextEpisode
                            )
                        }
                    }
                }
            }

            SettingsPage.CONTENT -> {
                item(key = "simkl_sync_card") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = null,
                            tint = PeachyColors.PeachPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Simkl Sync (Watchlist & Progress)",
                            style = MaterialTheme.typography.titleMedium,
                            color = PeachyColors.TextPrimary
                        )
                        if (simklPreferences.isConnected) {
                            Surface(
                                color = PeachyColors.LiveEmerald.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Connected",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PeachyColors.LiveEmerald,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!simklPreferences.isConnected) {
                                Text(
                                    text = "Optional: Connect your Simkl account to sync your Plan to Watch & Watching lists, watched checkmarks, and cross-device playback progress. Local Favorites and built-in watch history stay untouched if you don't use Simkl.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PeachyColors.TextSecondary
                                )
                                Button(
                                    onClick = onConnectSimkl,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PeachyColors.PeachPrimary,
                                        contentColor = PeachyColors.OnPrimary
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Sync,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Connect Simkl Account", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                val userDisplay = simklPreferences.username.ifBlank { "Simkl Member" }
                                val syncInfo = buildList {
                                    add("$simklWatchlistCount titles tracked")
                                    if (simklPreferences.lastSyncAtMs > 0L) {
                                        add("Synced ${dateFmt.format(Date(simklPreferences.lastSyncAtMs))}")
                                    }
                                }.joinToString(" • ")

                                Text(
                                    text = "Signed in as $userDisplay",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PeachyColors.TextPrimary
                                )
                                Text(
                                    text = syncInfo,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PeachyColors.TextSecondary
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(
                                            text = "Auto-scrobble VOD playback",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PeachyColors.TextPrimary
                                        )
                                        Text(
                                            text = "Sync start, pause, resume & watched checkmarks for Movies & Shows (newest progress wins).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PeachyColors.TextSecondary
                                        )
                                    }
                                    Switch(
                                        checked = simklPreferences.scrobbleEnabled,
                                        onCheckedChange = onSetSimklScrobbleEnabled,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = PeachyColors.OnPrimary,
                                            checkedTrackColor = PeachyColors.PeachPrimary
                                        )
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onSyncSimklNow,
                                        enabled = !isSyncingSimkl,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PeachyColors.PeachPrimary,
                                            contentColor = PeachyColors.OnPrimary
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                    ) {
                                        if (isSyncingSimkl) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = PeachyColors.OnPrimary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Syncing...", fontWeight = FontWeight.Bold)
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Sync,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Sync Simkl Now", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { showSimklDisconnectConfirm = true },
                                        enabled = !isSyncingSimkl,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                    ) {
                                        Text("Disconnect", color = PeachyColors.LiveRed)
                                    }
                                }
                            }
                            Text(
                                text = "Powered by Simkl • Favorites stay local; Simkl Watchlist stays separate.",
                                style = MaterialTheme.typography.labelSmall,
                                color = PeachyColors.TextSecondary.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                item(key = "hide_categories_card") {
                    SectionLabelRow(icon = Icons.Filled.VisibilityOff, title = "Hide Categories")
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Hide unwanted categories from Live TV, Movies, and Shows.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onManageCategories(CategoryScope.LIVE) },
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                ) {
                                    Text(
                                        if (hiddenLiveCount > 0) "Live TV ($hiddenLiveCount hidden)" else "Live TV"
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onManageCategories(CategoryScope.MOVIE) },
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                ) {
                                    Text(
                                        if (hiddenMovieCount > 0) "Movies ($hiddenMovieCount hidden)" else "Movies"
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onManageCategories(CategoryScope.SERIES) },
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                ) {
                                    Text(
                                        if (hiddenShowCount > 0) "Shows ($hiddenShowCount hidden)" else "Shows"
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "tmdb_metadata_card") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = PeachyColors.PeachPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "TMDB Metadata (VOD Info)",
                            style = MaterialTheme.typography.titleMedium,
                            color = PeachyColors.TextPrimary
                        )
                        if (playerSettings.tmdbApiKey.isNotBlank()) {
                            Surface(
                                color = PeachyColors.LiveEmerald.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Connected",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PeachyColors.LiveEmerald,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Enter your free TMDB API key (v3 key or v4 Read Access Token) to display full descriptions, actors, directors, creators, ratings, runtime, and artwork on Movies & Shows.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                            OutlinedTextField(
                                value = tmdbKeyDraft,
                                onValueChange = { tmdbKeyDraft = it },
                                label = { Text("TMDB API Key or Read Access Token") },
                                placeholder = { Text("Paste key from themoviedb.org/settings/api") },
                                singleLine = true,
                                visualTransformation = if (showTmdbKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showTmdbKey = !showTmdbKey }) {
                                        Icon(
                                            imageVector = if (showTmdbKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showTmdbKey) "Hide key" else "Show key",
                                            tint = PeachyColors.TextSecondary
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onSaveTmdbApiKey(tmdbKeyDraft.trim()) },
                                    enabled = tmdbKeyDraft.trim() != playerSettings.tmdbApiKey.trim(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PeachyColors.PeachPrimary,
                                        contentColor = PeachyColors.OnPrimary
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                ) {
                                    Text("Save TMDB Key", fontWeight = FontWeight.Bold)
                                }
                                if (playerSettings.tmdbApiKey.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            tmdbKeyDraft = ""
                                            onSaveTmdbApiKey("")
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                    ) {
                                        Text("Clear Key")
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "parental_controls_card") {
                    Text(
                        text = "Parental Controls",
                        style = MaterialTheme.typography.titleMedium,
                        color = PeachyColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val lockOn = activeProfile?.parentalLockEnabled == true
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (lockOn) "Adult & Blocked Categories Hidden" else "Parental Lock Off",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PeachyColors.TextPrimary
                                    )
                                    Text(
                                        text = if (lockOn && parentalUnlocked) {
                                            "Temporarily unlocked for this session"
                                        } else {
                                            "Protect categories & adult content behind a 4-digit PIN"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PeachyColors.TextSecondary
                                    )
                                }
                                Icon(
                                    imageVector = if (lockOn && !parentalUnlocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                    contentDescription = null,
                                    tint = if (lockOn) PeachyColors.PeachPrimary else PeachyColors.TextSecondary
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showParentalDialog = true },
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                ) {
                                    Text(if (lockOn) "Configure Lock / PIN" else "Enable Parental Lock")
                                }
                                if (lockOn && !parentalUnlocked) {
                                    Button(
                                        onClick = { showUnlockDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.PeachPrimary),
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                    ) {
                                        Text("Unlock with PIN", color = PeachyColors.OnPrimary)
                                    }
                                } else if (lockOn && parentalUnlocked) {
                                    OutlinedButton(
                                        onClick = onRelockParental,
                                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                    ) {
                                        Text("Re-Lock Now")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SettingsPage.BACKUP_UPDATES -> {
                item(key = "backup_restore_card") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionLabelRow(
                                icon = Icons.Filled.Backup,
                                title = "Backup & Restore (All Devices)"
                            )
                            Text(
                                text = "Export everything — profiles, playlist credentials, theme, TMDB key, startup screen, sort orders, auto-sync, Sports Hub preferences, hidden categories, favorites, watch history, resume points & pinned channels — to a single file you can import on any other device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PeachyColors.TextSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            exportBackupLauncher.launch(defaultBackupFileName)
                                        }.onFailure {
                                            onExportBackupFallback()
                                        }
                                    },
                                    enabled = !isBackupBusy && !isSyncing,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PeachyColors.PeachPrimary,
                                        contentColor = PeachyColors.OnPrimary
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isBackupBusy) "Working..." else "Export Full Backup",
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            importBackupLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                        }.onFailure {
                                            onImportBackupFallback()
                                        }
                                    },
                                    enabled = !isBackupBusy && !isSyncing,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Upload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import Backup File")
                                }
                            }
                        }
                    }
                }

                item(key = "app_updates_card") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionLabelRow(
                                icon = Icons.Filled.SystemUpdate,
                                title = "App Updates"
                            )
                            Text(
                                text = when (val st = appUpdateState) {
                                    is AppUpdateState.Idle ->
                                        "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}). Checks GitHub Releases automatically."
                                    is AppUpdateState.Checking ->
                                        "Checking GitHub Releases for a newer version..."
                                    is AppUpdateState.UpToDate ->
                                        "You're up to date on v${st.currentVersion}!"
                                    is AppUpdateState.UpdateAvailable ->
                                        "New version available: ${st.info.tagName} (${st.info.releaseTitle})"
                                    is AppUpdateState.Downloading -> {
                                        val pct = if (st.totalBytes > 0L) "${(st.progress * 100).toInt()}%" else ""
                                        "Downloading ${st.info.tagName}... $pct".trim()
                                    }
                                    is AppUpdateState.ReadyToInstall ->
                                        "${st.info.tagName} downloaded and ready to install."
                                    is AppUpdateState.Error ->
                                        "Update check failed: ${st.message}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when (appUpdateState) {
                                    is AppUpdateState.UpdateAvailable,
                                    is AppUpdateState.ReadyToInstall -> PeachyColors.PeachPrimary
                                    is AppUpdateState.UpToDate -> PeachyColors.LiveEmerald
                                    is AppUpdateState.Error -> PeachyColors.LiveRed
                                    else -> PeachyColors.TextSecondary
                                }
                            )

                            if (appUpdateState is AppUpdateState.Downloading) {
                                if (appUpdateState.totalBytes > 0L) {
                                    LinearProgressIndicator(
                                        progress = { appUpdateState.progress },
                                        color = PeachyColors.PeachPrimary,
                                        trackColor = PeachyColors.SurfaceHighlight,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        color = PeachyColors.PeachPrimary,
                                        trackColor = PeachyColors.SurfaceHighlight,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                when (val st = appUpdateState) {
                                    is AppUpdateState.UpdateAvailable -> {
                                        Button(
                                            onClick = { onDownloadUpdate(st.info) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = PeachyColors.PeachPrimary,
                                                contentColor = PeachyColors.OnPrimary
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                        ) {
                                            Text("Update to ${st.info.tagName}", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    is AppUpdateState.ReadyToInstall -> {
                                        Button(
                                            onClick = onInstallUpdate,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = PeachyColors.PeachPrimary,
                                                contentColor = PeachyColors.OnPrimary
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                        ) {
                                            Text("Install ${st.info.tagName}", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    else -> Unit
                                }

                                OutlinedButton(
                                    onClick = onCheckForUpdates,
                                    enabled = appUpdateState !is AppUpdateState.Checking &&
                                        appUpdateState !is AppUpdateState.Downloading,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                                ) {
                                    Text(
                                        text = when (appUpdateState) {
                                            is AppUpdateState.Checking -> "Checking..."
                                            is AppUpdateState.Downloading -> "Downloading..."
                                            else -> "Check for Updates"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "about_footer") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    ) {
                        PeachyLogo(
                            size = 24.dp,
                            animated = false,
                            showBadgeBackground = true
                        )
                        Text(
                            text = "PeachyStream v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelMedium,
                            color = PeachyColors.TextSecondary
                        )
                    }
                }
            }
        }
    }

    if (useTwoPane) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .background(PeachyColors.ObsidianBg)
        ) {
            Column(
                modifier = Modifier
                    .width(256.dp)
                    .fillMaxHeight()
                    .background(PeachyColors.SurfaceDark)
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        color = PeachyColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} • ${activeProfile?.name ?: "No active profile"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = PeachyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                SettingsPage.entries.forEach { page ->
                    val selected = page == selectedTwoPanePage
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) PeachyColors.SurfaceHighlight else PeachyColors.SurfaceDark,
                        border = if (selected) BorderStroke(1.dp, PeachyColors.PeachPrimary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (selected) Modifier.focusRequester(categoryListFocusRequester) else Modifier
                            )
                            .tvFocusHighlight(RoundedCornerShape(12.dp))
                            .clickable { selectedTwoPanePageName = page.name }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = page.icon,
                                contentDescription = null,
                                tint = if (selected) PeachyColors.PeachPrimary else PeachyColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = page.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) PeachyColors.PeachSoft else PeachyColors.TextPrimary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pageBadge(page),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (pageBadgeHighlight(page)) {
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

            VerticalDivider(color = PeachyColors.BorderSubtle)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onFocusChanged { isDetailFocused = it.hasFocus }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                item(key = "detail_header_${selectedTwoPanePage.name}") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = selectedTwoPanePage.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = PeachyColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = selectedTwoPanePage.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextSecondary
                        )
                    }
                }
                renderPageItems(selectedTwoPanePage)
            }
        }
    } else if (selectedMobilePage == null) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .background(PeachyColors.ObsidianBg)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "mobile_hub_header") {
                Column(
                    modifier = Modifier.padding(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PeachyColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Playlists, startup, themes, playback, metadata & updates",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.TextSecondary
                    )
                }
            }

            items(SettingsPage.entries, key = { it.name }) { page ->
                val highlight = pageBadgeHighlight(page)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
                    border = if (highlight) BorderStroke(1.dp, PeachyColors.PeachPrimary) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusHighlight(RoundedCornerShape(16.dp))
                        .clickable { selectedMobilePageName = page.name }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(PeachyColors.SurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = page.icon,
                                contentDescription = null,
                                tint = PeachyColors.PeachPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = page.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PeachyColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (highlight) {
                                        PeachyColors.PeachPrimary.copy(alpha = 0.2f)
                                    } else {
                                        PeachyColors.SurfaceElevated
                                    }
                                ) {
                                    Text(
                                        text = pageBadge(page),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (highlight) PeachyColors.PeachPrimary else PeachyColors.PeachSoft,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = page.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = PeachyColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = PeachyColors.TextSecondary
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .background(PeachyColors.ObsidianBg)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "mobile_subpage_header_${selectedMobilePage.name}") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { selectedMobilePageName = null },
                        modifier = Modifier.tvFocusHighlight(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Settings",
                            tint = PeachyColors.TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedMobilePage.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = PeachyColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = selectedMobilePage.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = PeachyColors.TextSecondary
                        )
                    }
                }
            }
            renderPageItems(selectedMobilePage)
        }
    }


    if (simklAuthState !is SimklAuthUiState.Idle) {
        SimklConnectDialog(
            authState = simklAuthState,
            isTv = isTv,
            onRetry = onConnectSimkl,
            onDismiss = onCancelSimklAuth
        )
    }

    if (showSimklDisconnectConfirm) {
        AlertDialog(
            onDismissRequest = { showSimklDisconnectConfirm = false },
            containerColor = PeachyColors.SurfaceDark,
            title = { Text("Disconnect Simkl?", color = PeachyColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "PeachyStream will revoke your Simkl token and hide Simkl shelves. Your built-in local Favorites and watch history will stay completely intact.",
                    color = PeachyColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSimklDisconnectConfirm = false
                        onDisconnectSimkl()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.LiveRed),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                ) {
                    Text("Disconnect", color = PeachyColors.OnPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSimklDisconnectConfirm = false },
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddDialog) {
        AddPlaylistDialog(
            onDismiss = { showAddDialog = false },
            onAddM3uUrl = { name, url, epg ->
                showAddDialog = false
                onAddM3uUrl(name, url, epg)
            },
            onAddLocalM3u = { name, content, epg ->
                showAddDialog = false
                onAddLocalM3u(name, content, epg)
            },
            onAddXtream = { name, server, user, pass, epg ->
                showAddDialog = false
                onAddXtream(name, server, user, pass, epg)
            }
        )
    }

    if (showEpgDialog && activeProfile != null) {
        var epgInput by remember { mutableStateOf(activeProfile.epgUrl.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEpgDialog = false },
            containerColor = PeachyColors.SurfaceDark,
            title = { Text("XMLTV EPG Source", color = PeachyColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = epgInput,
                    onValueChange = { epgInput = it },
                    label = { Text("XMLTV URL (.xml or .xml.gz)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEpgDialog = false
                        if (epgInput.isNotBlank()) onUpdateEpgUrl(epgInput)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.PeachPrimary)
                ) {
                    Text("Save & Sync", color = PeachyColors.ObsidianBg)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEpgDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showParentalDialog && activeProfile != null) {
        var enabled by remember { mutableStateOf(activeProfile.parentalLockEnabled) }
        var pin by remember { mutableStateOf("") }
        var blockedCsv by remember { mutableStateOf(activeProfile.blockedCategoriesCsv) }

        AlertDialog(
            onDismissRequest = { showParentalDialog = false },
            containerColor = PeachyColors.SurfaceDark,
            title = { Text("Parental Controls", color = PeachyColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Enable Parental Lock", color = PeachyColors.TextPrimary)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 6) pin = it.filter(Char::isDigit) },
                        label = { Text("Set / Change PIN (4+ digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = blockedCsv,
                        onValueChange = { blockedCsv = it },
                        label = { Text("Blocked Categories (comma separated)") },
                        placeholder = { Text("e.g. Adult, PPV, Horror") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cats = blockedCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
                        onConfigureParental(enabled, pin.takeIf { it.length >= 4 }, cats)
                        showParentalDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.PeachPrimary)
                ) {
                    Text("Save", color = PeachyColors.ObsidianBg)
                }
            },
            dismissButton = {
                TextButton(onClick = { showParentalDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showUnlockDialog) {
        var pinAttempt by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showUnlockDialog = false },
            containerColor = PeachyColors.SurfaceDark,
            title = { Text("Enter Parental PIN", color = PeachyColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinAttempt,
                        onValueChange = {
                            pinAttempt = it.filter(Char::isDigit)
                            pinError = false
                        },
                        label = { Text("PIN") },
                        isError = pinError,
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError) {
                        Text("Incorrect PIN. Please try again.", color = PeachyColors.LiveRed)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onAttemptUnlockParental(pinAttempt)) {
                            showUnlockDialog = false
                        } else {
                            pinError = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.PeachPrimary)
                ) {
                    Text("Unlock", color = PeachyColors.ObsidianBg)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnlockDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddPlaylistDialog(
    onDismiss: () -> Unit,
    onAddM3uUrl: (name: String, url: String, epgUrl: String?) -> Unit,
    onAddLocalM3u: (name: String, content: String, epgUrl: String?) -> Unit,
    onAddXtream: (name: String, server: String, user: String, pass: String, epgUrl: String?) -> Unit
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf("XTREAM") } // XTREAM, M3U_URL, M3U_FILE
    var name by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }
    var xtreamServer by remember { mutableStateOf("") }
    var xtreamUser by remember { mutableStateOf("") }
    var xtreamPass by remember { mutableStateOf("") }
    var localFileContent by remember { mutableStateOf<String?>(null) }
    var localFileLabel by remember { mutableStateOf("No file selected") }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    localFileContent = text
                    localFileLabel = uri.lastPathSegment ?: "Selected M3U file"
                    if (name.isBlank()) name = localFileLabel.substringBeforeLast(".")
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PeachyColors.SurfaceDark,
        title = { Text("Add IPTV Playlist", color = PeachyColors.TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = mode == "XTREAM",
                        onClick = { mode = "XTREAM" },
                        label = { Text("Xtream") }
                    )
                    FilterChip(
                        selected = mode == "M3U_URL",
                        onClick = { mode = "M3U_URL" },
                        label = { Text("M3U URL") }
                    )
                    FilterChip(
                        selected = mode == "M3U_FILE",
                        onClick = { mode = "M3U_FILE" },
                        label = { Text("Local File") }
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name") },
                    placeholder = { Text("e.g. Living Room TV") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                when (mode) {
                    "XTREAM" -> {
                        OutlinedTextField(
                            value = xtreamServer,
                            onValueChange = { xtreamServer = it },
                            label = { Text("Server URL (http://host:port)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = xtreamUser,
                            onValueChange = { xtreamUser = it },
                            label = { Text("Username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = xtreamPass,
                            onValueChange = { xtreamPass = it },
                            label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    "M3U_URL" -> {
                        OutlinedTextField(
                            value = m3uUrl,
                            onValueChange = { m3uUrl = it },
                            label = { Text("M3U / M3U8 Playlist URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    "M3U_FILE" -> {
                        OutlinedButton(
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Choose .m3u / .m3u8 File")
                        }
                        Text(
                            text = localFileLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = PeachyColors.PeachSoft
                        )
                    }
                }

                OutlinedTextField(
                    value = epgUrl,
                    onValueChange = { epgUrl = it },
                    label = { Text("Optional XMLTV EPG URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val epg = epgUrl.trim().takeIf { it.isNotBlank() }
                    when (mode) {
                        "XTREAM" -> if (xtreamServer.isNotBlank() && xtreamUser.isNotBlank()) {
                            onAddXtream(name.ifBlank { xtreamUser }, xtreamServer, xtreamUser, xtreamPass, epg)
                        }
                        "M3U_URL" -> if (m3uUrl.isNotBlank()) {
                            onAddM3uUrl(name.ifBlank { "M3U Playlist" }, m3uUrl, epg)
                        }
                        "M3U_FILE" -> localFileContent?.let { content ->
                            onAddLocalM3u(name.ifBlank { "Local M3U" }, content, epg)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.PeachPrimary)
            ) {
                Text("Add & Sync", color = PeachyColors.ObsidianBg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SectionLabelRow(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PeachyColors.PeachPrimary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = PeachyColors.TextPrimary
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .tvFocusHighlight(RoundedCornerShape(12.dp))
            .clickable { onToggle(!checked) }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = PeachyColors.TextPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = PeachyColors.TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
        )
    }
}

