package com.peachystream.iptv.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.peachystream.iptv.data.local.CategoryScope
import com.peachystream.iptv.data.local.PlayerSettings
import com.peachystream.iptv.data.local.PlaylistProfileEntity
import com.peachystream.iptv.data.sync.BackgroundSyncScheduler
import com.peachystream.iptv.data.update.AppUpdateInfo
import com.peachystream.iptv.data.update.AppUpdateState
import com.peachystream.iptv.ui.MainDestination
import com.peachystream.iptv.ui.components.PeachyLogo
import com.peachystream.iptv.ui.theme.AppThemePreset
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    appUpdateState: AppUpdateState = AppUpdateState.Idle,
    isBackupBusy: Boolean = false,
    defaultBackupFileName: String = "PeachyStream-Backup.json",
    onExportBackupUri: (Uri) -> Unit = {},
    onExportBackupFallback: () -> Unit = {},
    onImportBackupUri: (Uri) -> Unit = {},
    onImportBackupFallback: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: (AppUpdateInfo) -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onManageCategories: (CategoryScope) -> Unit = {},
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
    var tmdbKeyDraft by remember(playerSettings.tmdbApiKey) { mutableStateOf(playerSettings.tmdbApiKey) }
    var showTmdbKey by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }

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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PeachyColors.ObsidianBg)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Profiles & Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PeachyColors.TextPrimary
                    )
                    Text(
                        text = "Manage M3U playlists, Xtream logins, EPG & parental controls",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.TextSecondary
                    )
                }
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
            }
        }

        // Active Profile Quick Actions
        if (activeProfile != null) {
            item {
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
                                    Icon(Icons.Filled.Sync, contentDescription = null, tint = PeachyColors.OnPrimary)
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

        item {
            Text(
                text = "Your Playlists & Profiles",
                style = MaterialTheme.typography.titleMedium,
                color = PeachyColors.TextPrimary
            )
        }

        items(profiles, key = { it.id }) { profile ->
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
                    IconButton(onClick = { onDeleteProfile(profile.id) }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete profile",
                            tint = PeachyColors.TextSecondary
                        )
                    }
                }
            }
        }

        // Hidden Categories Section
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.VisibilityOff,
                    contentDescription = null,
                    tint = PeachyColors.PeachPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Hide Categories",
                    style = MaterialTheme.typography.titleMedium,
                    color = PeachyColors.TextPrimary
                )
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

        // Parental Controls Section
        item {
            Spacer(modifier = Modifier.height(4.dp))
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
                        OutlinedButton(onClick = { showParentalDialog = true }) {
                            Text(if (lockOn) "Configure Lock / PIN" else "Enable Parental Lock")
                        }
                        if (lockOn && !parentalUnlocked) {
                            Button(
                                onClick = { showUnlockDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = PeachyColors.PeachPrimary)
                            ) {
                                Text("Unlock with PIN", color = PeachyColors.OnPrimary)
                            }
                        } else if (lockOn && parentalUnlocked) {
                            OutlinedButton(onClick = onRelockParental) {
                                Text("Re-Lock Now")
                            }
                        }
                    }
                }
            }
        }

        // Appearance & Theme Color Picker
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = null,
                    tint = PeachyColors.PeachPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "App Theme Colors (${AppThemePreset.entries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = PeachyColors.TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val activePreset = AppThemePreset.fromId(playerSettings.themeId)
                    Text(
                        text = "Active: ${activePreset.displayName} — swipe to browse ${AppThemePreset.entries.size} dark & light themes",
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

        // TMDB Metadata (VOD Information)
        item {
            Spacer(modifier = Modifier.height(4.dp))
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

        // Background Auto-Sync (Playlist & EPG separate schedules)
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = PeachyColors.PeachPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Background Auto-Sync",
                    style = MaterialTheme.typography.titleMedium,
                    color = PeachyColors.TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Playlist Auto-Sync
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Auto-Sync Playlist",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = PeachyColors.TextPrimary
                            )
                            Text(
                                text = if (playerSettings.autoSyncPlaylistEnabled) {
                                    "Refreshes channels, movies & shows every ${playerSettings.autoSyncPlaylistIntervalHours}h in background"
                                } else {
                                    "Automatically refresh playlist channels & VOD in the background"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = playerSettings.autoSyncPlaylistEnabled,
                            onCheckedChange = { enabled ->
                                onSetAutoSyncPlaylist(enabled, playerSettings.autoSyncPlaylistIntervalHours)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
                        )
                    }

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

                    // 2. EPG Auto-Sync (independent schedule)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Auto-Sync TV Guide (EPG)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = PeachyColors.TextPrimary
                            )
                            Text(
                                text = if (playerSettings.autoSyncEpgEnabled) {
                                    "Refreshes XMLTV guide data every ${playerSettings.autoSyncEpgIntervalHours}h in background"
                                } else {
                                    "Automatically refresh TV guide & program info in the background"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = playerSettings.autoSyncEpgEnabled,
                            onCheckedChange = { enabled ->
                                onSetAutoSyncEpg(enabled, playerSettings.autoSyncEpgIntervalHours)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
                        )
                    }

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

        // App, Live TV & Player Preferences
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "App, Live TV & Player Preferences",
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Startup Screen", color = PeachyColors.TextPrimary)
                        Text(
                            "Choose which tab PeachyStream opens on every launch.",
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
                                    MainDestination.SETTINGS -> Icons.Filled.Person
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

                    HorizontalDivider(color = PeachyColors.BorderSubtle)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Live TV Guide Layout", color = PeachyColors.TextPrimary)
                        Text(
                            "Choose the scrollable timeline EPG grid (default on TV) or channel cards.",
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
                    }

                    HorizontalDivider(color = PeachyColors.BorderSubtle)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto Picture-in-Picture (PiP)", color = PeachyColors.TextPrimary)
                            Text(
                                "Minimize playing video to floating window when leaving app",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = playerSettings.autoPipEnabled,
                            onCheckedChange = onSetAutoPip,
                            colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Prefer Hardware Video Decoding", color = PeachyColors.TextPrimary)
                            Text(
                                "Smoother 60fps & 4K playback on mobile & Android TV",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = playerSettings.preferHardwareDecoder,
                            onCheckedChange = onSetHardwareDecoder,
                            colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Skip Intros, Recaps & Credits", color = PeachyColors.TextPrimary)
                            Text(
                                "Uses open SkipDB.tv timestamps for Movies & Shows (no API key needed)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = playerSettings.skipDbEnabled,
                            onCheckedChange = onSetSkipDbEnabled,
                            colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
                        )
                    }

                    if (playerSettings.skipDbEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Skip Segments", color = PeachyColors.TextPrimary)
                                Text(
                                    "Automatically jump past intros, recaps & credits instead of showing a button",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PeachyColors.TextSecondary
                                )
                            }
                            Switch(
                                checked = playerSettings.autoSkipSegments,
                                onCheckedChange = onSetAutoSkipSegments,
                                colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Play Next Episode", color = PeachyColors.TextPrimary)
                            Text(
                                "Automatically play the next episode when one finishes or when you skip end credits",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = playerSettings.autoPlayNextEpisode,
                            onCheckedChange = onSetAutoPlayNextEpisode,
                            colors = SwitchDefaults.colors(checkedTrackColor = PeachyColors.PeachPrimary)
                        )
                    }

                    Column {
                        Text("Default Aspect Ratio", color = PeachyColors.TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Fit" to 0, "Fill" to 1, "Zoom" to 2).forEach { (label, mode) ->
                                FilterChip(
                                    selected = playerSettings.preferredResizeMode == mode,
                                    onClick = { onSetResizeMode(mode) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                    ) {
                        Text("Sign Out / Switch Account")
                    }
                }
            }
        }

        // Full App Backup & Restore (transfer everything to another device)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Backup,
                            contentDescription = null,
                            tint = PeachyColors.PeachPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Backup & Restore (All Devices)",
                            style = MaterialTheme.typography.titleMedium,
                            color = PeachyColors.TextPrimary
                        )
                    }

                    Text(
                        text = "Export everything — profiles, playlist credentials, theme, TMDB key, sort orders, auto-sync, Sports Hub preferences, hidden categories, favorites, watch history, resume points & pinned channels — to a single file you can import on any other device.",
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

        // App Updates via GitHub Releases
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = PeachyColors.PeachPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "App Updates",
                            style = MaterialTheme.typography.titleMedium,
                            color = PeachyColors.TextPrimary
                        )
                    }

                    Text(
                        text = when (val st = appUpdateState) {
                            is AppUpdateState.Idle ->
                                "Installed: v${com.peachystream.iptv.BuildConfig.VERSION_NAME} (Build ${com.peachystream.iptv.BuildConfig.VERSION_CODE}). Checks GitHub Releases automatically."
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
                            is AppUpdateState.UpdateAvailable, is AppUpdateState.ReadyToInstall -> PeachyColors.PeachPrimary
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

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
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
                            enabled = appUpdateState !is AppUpdateState.Checking && appUpdateState !is AppUpdateState.Downloading,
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

        item {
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
                    text = "PeachyStream v${com.peachystream.iptv.BuildConfig.VERSION_NAME} (Build ${com.peachystream.iptv.BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelMedium,
                    color = PeachyColors.TextSecondary
                )
            }
        }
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
