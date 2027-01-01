package com.peachystream.iptv.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.peachystream.iptv.data.local.PlaylistProfileEntity
import com.peachystream.iptv.ui.components.PeachyLogo
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight

private enum class LoginMethod(val label: String) {
    XTREAM("Xtream Codes"),
    M3U_URL("M3U URL"),
    M3U_FILE("Local File")
}

@Composable
fun LoginScreen(
    savedProfiles: List<PlaylistProfileEntity>,
    isSyncing: Boolean,
    syncProgressText: String? = null,
    isBackupBusy: Boolean = false,
    authError: String?,
    onClearError: () -> Unit,
    onLoginXtream: (name: String, server: String, username: String, password: String, epgUrl: String?) -> Unit,
    onLoginM3uUrl: (name: String, m3uUrl: String, epgUrl: String?) -> Unit,
    onLoginLocalM3u: (name: String, rawContent: String, epgUrl: String?) -> Unit,
    onSelectSavedProfile: (Long) -> Unit,
    onImportBackupUri: (Uri) -> Unit = {},
    onImportBackupFallback: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var method by rememberSaveable { mutableStateOf(LoginMethod.XTREAM) }
    var profileName by rememberSaveable { mutableStateOf("") }
    var serverUrl by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var m3uUrl by rememberSaveable { mutableStateOf("") }
    var epgUrl by rememberSaveable { mutableStateOf("") }
    var localM3uContent by remember { mutableStateOf<String?>(null) }
    var localFileLabel by rememberSaveable { mutableStateOf("No playlist file selected") }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    val backupPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            localValidationError = null
            onClearError()
            onImportBackupUri(uri)
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    localM3uContent = text
                    localFileLabel = uri.lastPathSegment ?: "Selected M3U playlist"
                    if (profileName.isBlank()) {
                        profileName = localFileLabel.substringBeforeLast(".")
                    }
                    localValidationError = null
                    onClearError()
                } else {
                    localValidationError = "Selected file is empty."
                }
            }.onFailure {
                localValidationError = "Could not read selected file."
            }
        }
    }

    val displayedError = localValidationError ?: authError

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        PeachyColors.SurfaceElevated,
                        PeachyColors.ObsidianBg,
                        PeachyColors.ObsidianBg
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Animated peach brand logo (matches app icon)
            PeachyLogo(
                size = 88.dp,
                animated = true,
                showBadgeBackground = true
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "PeachyStream",
                style = MaterialTheme.typography.headlineLarge,
                color = PeachyColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Sign in with your IPTV credentials to load Live TV, Sports Hub, EPG & VOD",
                style = MaterialTheme.typography.bodyMedium,
                color = PeachyColors.TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PeachyColors.SurfaceDark),
                border = BorderStroke(1.dp, PeachyColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Login method switcher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LoginMethod.entries.forEach { tab ->
                            val selected = method == tab
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    method = tab
                                    localValidationError = null
                                    onClearError()
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = PeachyColors.SurfaceElevated,
                                    labelColor = PeachyColors.TextSecondary,
                                    selectedContainerColor = PeachyColors.PeachPrimary,
                                    selectedLabelColor = PeachyColors.OnPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .tvFocusHighlight(RoundedCornerShape(10.dp))
                            )
                        }
                    }

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PeachyColors.PeachPrimary,
                        unfocusedBorderColor = PeachyColors.BorderSubtle,
                        focusedLabelColor = PeachyColors.PeachPrimary,
                        unfocusedLabelColor = PeachyColors.TextSecondary,
                        focusedTextColor = PeachyColors.TextPrimary,
                        unfocusedTextColor = PeachyColors.TextPrimary,
                        cursorColor = PeachyColors.PeachPrimary
                    )

                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        label = { Text("Profile Name (optional)") },
                        placeholder = { Text("e.g. Living Room TV") },
                        singleLine = true,
                        enabled = !isSyncing,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    when (method) {
                        LoginMethod.XTREAM -> {
                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = {
                                    serverUrl = it
                                    localValidationError = null
                                },
                                label = { Text("Server URL") },
                                placeholder = { Text("http://provider.example.com:8080") },
                                singleLine = true,
                                enabled = !isSyncing,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = username,
                                onValueChange = {
                                    username = it
                                    localValidationError = null
                                },
                                label = { Text("Username") },
                                singleLine = true,
                                enabled = !isSyncing,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = {
                                    password = it
                                    localValidationError = null
                                },
                                label = { Text("Password") },
                                singleLine = true,
                                enabled = !isSyncing,
                                visualTransformation = if (showPassword) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPassword) "Hide password" else "Show password",
                                            tint = PeachyColors.TextSecondary
                                        )
                                    }
                                },
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        LoginMethod.M3U_URL -> {
                            OutlinedTextField(
                                value = m3uUrl,
                                onValueChange = {
                                    m3uUrl = it
                                    localValidationError = null
                                },
                                label = { Text("M3U / M3U8 Playlist URL") },
                                placeholder = { Text("https://provider.example.com/playlist.m3u8") },
                                singleLine = true,
                                enabled = !isSyncing,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        LoginMethod.M3U_FILE -> {
                            OutlinedButton(
                                onClick = { filePicker.launch(arrayOf("*/*")) },
                                enabled = !isSyncing,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .tvFocusHighlight(RoundedCornerShape(12.dp))
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Choose .m3u / .m3u8 File")
                            }
                            Text(
                                text = localFileLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (localM3uContent != null) PeachyColors.LiveEmerald else PeachyColors.TextSecondary
                            )
                        }
                    }

                    OutlinedTextField(
                        value = epgUrl,
                        onValueChange = { epgUrl = it },
                        label = { Text("XMLTV EPG URL (optional)") },
                        placeholder = { Text("Auto-detected for Xtream / M3U header") },
                        singleLine = true,
                        enabled = !isSyncing,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!displayedError.isNullOrBlank()) {
                        Surface(
                            color = PeachyColors.LiveRed.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, PeachyColors.LiveRed.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = displayedError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PeachyColors.LiveRed,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Button(
                        onClick = {
                            localValidationError = null
                            onClearError()
                            val cleanEpg = epgUrl.trim().takeIf { it.isNotBlank() }
                            when (method) {
                                LoginMethod.XTREAM -> {
                                    when {
                                        serverUrl.isBlank() -> localValidationError = "Please enter your Xtream server URL."
                                        username.isBlank() -> localValidationError = "Please enter your username."
                                        password.isBlank() -> localValidationError = "Please enter your password."
                                        else -> onLoginXtream(
                                            profileName.trim().ifBlank { username.trim() },
                                            serverUrl.trim(),
                                            username.trim(),
                                            password.trim(),
                                            cleanEpg
                                        )
                                    }
                                }

                                LoginMethod.M3U_URL -> {
                                    if (m3uUrl.isBlank()) {
                                        localValidationError = "Please enter a valid M3U or M3U8 URL."
                                    } else {
                                        onLoginM3uUrl(
                                            profileName.trim().ifBlank { "My Playlist" },
                                            m3uUrl.trim(),
                                            cleanEpg
                                        )
                                    }
                                }

                                LoginMethod.M3U_FILE -> {
                                    val content = localM3uContent
                                    if (content.isNullOrBlank()) {
                                        localValidationError = "Please choose an .m3u or .m3u8 file first."
                                    } else {
                                        onLoginLocalM3u(
                                            profileName.trim().ifBlank { "Local Playlist" },
                                            content,
                                            cleanEpg
                                        )
                                    }
                                }
                            }
                        },
                        enabled = !isSyncing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PeachyColors.PeachPrimary,
                            contentColor = PeachyColors.OnPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .tvFocusHighlight(RoundedCornerShape(14.dp))
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = PeachyColors.OnPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = syncProgressText ?: "Signing in & syncing...",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text("Sign In & Start Watching", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = {
                    runCatching {
                        backupPicker.launch(arrayOf("application/json", "text/*", "*/*"))
                    }.onFailure {
                        onImportBackupFallback()
                    }
                },
                enabled = !isSyncing && !isBackupBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .tvFocusHighlight(RoundedCornerShape(14.dp))
            ) {
                Icon(
                    imageVector = Icons.Filled.Upload,
                    contentDescription = null,
                    tint = PeachyColors.PeachPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isBackupBusy) "Restoring backup..." else "Restore from PeachyStream Backup File",
                    color = PeachyColors.PeachSoft,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Quick switch back into previously saved profiles after signing out
            if (savedProfiles.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Or continue with a saved account",
                    style = MaterialTheme.typography.labelLarge,
                    color = PeachyColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    savedProfiles.forEach { profile ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PeachyColors.SurfaceDark,
                            border = BorderStroke(1.dp, PeachyColors.BorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusHighlight(RoundedCornerShape(14.dp))
                                .clickable(enabled = !isSyncing) { onSelectSavedProfile(profile.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(PeachyColors.SurfaceHighlight),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = PeachyColors.PeachPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PeachyColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${profile.sourceType} • ${profile.channelCount} channels",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PeachyColors.TextSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Sign in",
                                    tint = PeachyColors.PeachPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
