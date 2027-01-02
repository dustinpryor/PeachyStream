package com.peachystream.iptv.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.peachystream.iptv.data.local.SimklWatchlistEntity
import com.peachystream.iptv.data.local.VodType
import com.peachystream.iptv.data.simkl.SimklConfig
import com.peachystream.iptv.data.simkl.SimklWatchlistStatus
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight
import kotlinx.coroutines.delay

sealed class SimklAuthUiState {
    data object Idle : SimklAuthUiState()
    data object Loading : SimklAuthUiState()
    data class AwaitingApproval(
        val userCode: String,
        val verificationUri: String,
        val verificationUriComplete: String,
        val expiresAtMs: Long
    ) : SimklAuthUiState()
    data class Connected(val username: String) : SimklAuthUiState()
    data class Expired(val message: String = "Code expired. Request a new PIN to try again.") : SimklAuthUiState()
    data class Error(val message: String) : SimklAuthUiState()
}

fun openExternalUrlSafely(context: Context, url: String): Boolean {
    if (url.isBlank()) return false
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

fun generateQrImageBitmap(content: String, sizePx: Int = 420): ImageBitmap? {
    if (content.isBlank()) return null
    return runCatching {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
            }
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        bitmap.asImageBitmap()
    }.getOrNull()
}

@Composable
fun SimklConnectDialog(
    authState: SimklAuthUiState,
    isTv: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PeachyColors.SurfaceDark,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Sync,
                    contentDescription = null,
                    tint = PeachyColors.PeachPrimary
                )
                Text(
                    text = "Connect Simkl",
                    color = PeachyColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (authState) {
                    is SimklAuthUiState.Loading, SimklAuthUiState.Idle -> {
                        CircularProgressIndicator(color = PeachyColors.PeachPrimary)
                        Text(
                            text = "Requesting Simkl activation code...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    is SimklAuthUiState.AwaitingApproval -> {
                        val qrBitmap = remember(authState.verificationUriComplete) {
                            generateQrImageBitmap(authState.verificationUriComplete, 380)
                        }
                        var remainingSec by remember(authState.expiresAtMs) {
                            mutableLongStateOf(((authState.expiresAtMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L))
                        }
                        LaunchedEffect(authState.expiresAtMs) {
                            while (remainingSec > 0L) {
                                delay(1_000L)
                                remainingSec = ((authState.expiresAtMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                            }
                        }

                        Text(
                            text = if (isTv) {
                                "Scan the QR code with your phone or visit simkl.com/pin and enter this code:"
                            } else {
                                "Tap the button below to approve on Simkl, or visit simkl.com/pin and enter this code:"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )

                        if (qrBitmap != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                modifier = Modifier.padding(vertical = 2.dp)
                            ) {
                                Image(
                                    bitmap = qrBitmap,
                                    contentDescription = "Simkl activation QR code",
                                    modifier = Modifier
                                        .size(if (isTv) 176.dp else 156.dp)
                                        .padding(10.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PeachyColors.SurfaceElevated,
                            border = BorderStroke(1.dp, PeachyColors.PeachPrimary.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = authState.userCode,
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.sp,
                                color = PeachyColors.PeachPrimary,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }

                        Text(
                            text = authState.verificationUri.removePrefix("https://"),
                            style = MaterialTheme.typography.labelLarge,
                            color = PeachyColors.PeachSoft,
                            fontWeight = FontWeight.SemiBold
                        )

                        if (!isTv) {
                            Button(
                                onClick = {
                                    openExternalUrlSafely(context, authState.verificationUriComplete)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PeachyColors.PeachPrimary,
                                    contentColor = PeachyColors.OnPrimary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open simkl.com/pin", fontWeight = FontWeight.Bold)
                            }
                        }

                        val mins = remainingSec / 60L
                        val secs = remainingSec % 60L
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = PeachyColors.PeachPrimary
                            )
                            Text(
                                text = "Waiting for approval • %d:%02d left".format(mins, secs),
                                style = MaterialTheme.typography.labelMedium,
                                color = PeachyColors.TextSecondary
                            )
                        }
                    }

                    is SimklAuthUiState.Connected -> {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = PeachyColors.LiveEmerald,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Connected as ${authState.username}!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PeachyColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Syncing your Simkl watchlist, watched checkmarks, and resume points now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PeachyColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    is SimklAuthUiState.Expired -> {
                        Text(
                            text = authState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PeachyColors.PeachPrimary,
                                contentColor = PeachyColors.OnPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate New Code", fontWeight = FontWeight.Bold)
                        }
                    }

                    is SimklAuthUiState.Error -> {
                        Text(
                            text = authState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeachyColors.LiveRed,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PeachyColors.PeachPrimary,
                                contentColor = PeachyColors.OnPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Try Again", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Text(
                    text = "Powered by Simkl • Local Favorites remain separate",
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachyColors.TextSecondary.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            if (authState is SimklAuthUiState.Connected) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PeachyColors.PeachPrimary,
                        contentColor = PeachyColors.OnPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (authState !is SimklAuthUiState.Connected) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                ) {
                    Text("Cancel")
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SimklWatchlistStatusDialog(
    title: String,
    vodType: VodType,
    currentMatch: SimklWatchlistEntity?,
    onSelectStatus: (SimklWatchlistStatus) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val options = remember(vodType) { SimklWatchlistStatus.optionsFor(vodType) }
    val currentStatus = SimklWatchlistStatus.fromApiKey(currentMatch?.status)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PeachyColors.SurfaceDark,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Simkl Watchlist",
                    color = PeachyColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = PeachyColors.TextSecondary,
                    maxLines = 2
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { status ->
                    val selected = status == currentStatus
                    val icon = when (status) {
                        SimklWatchlistStatus.WATCHING -> Icons.Filled.PlayCircle
                        SimklWatchlistStatus.PLAN_TO_WATCH -> Icons.Filled.Bookmark
                        SimklWatchlistStatus.HOLD -> Icons.Filled.PauseCircle
                        SimklWatchlistStatus.COMPLETED -> Icons.Filled.CheckCircle
                        SimklWatchlistStatus.DROPPED -> Icons.Filled.RemoveCircleOutline
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) PeachyColors.PeachPrimary.copy(alpha = 0.2f) else PeachyColors.SurfaceElevated,
                        border = if (selected) BorderStroke(1.dp, PeachyColors.PeachPrimary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusHighlight(RoundedCornerShape(12.dp))
                            .peachyClickable(
                                onClick = {
                                    onSelectStatus(status)
                                    onDismiss()
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) PeachyColors.PeachPrimary else PeachyColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = status.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) PeachyColors.PeachSoft else PeachyColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Text(
                                    text = "Current",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PeachyColors.PeachPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (currentMatch != null && currentMatch.simklId > 0L) {
                    Spacer(modifier = Modifier.height(2.dp))
                    OutlinedButton(
                        onClick = {
                            val url = SimklConfig.simklWebUrl(
                                simklType = currentMatch.simklType,
                                simklId = currentMatch.simklId,
                                slug = currentMatch.slug
                            )
                            openExternalUrlSafely(context, url)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusHighlight(RoundedCornerShape(10.dp))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View on Simkl")
                    }
                }

                Text(
                    text = "Powered by Simkl",
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachyColors.TextSecondary.copy(alpha = 0.78f),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
fun SimklAttributionPill(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = PeachyColors.SurfaceElevated,
        modifier = modifier
    ) {
        Text(
            text = "Powered by Simkl",
            style = MaterialTheme.typography.labelSmall,
            color = PeachyColors.TextSecondary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SimklStatusPill(
    statusKey: String,
    modifier: Modifier = Modifier
) {
    val parsed = SimklWatchlistStatus.fromApiKey(statusKey) ?: return
    val bgColor = when (parsed) {
        SimklWatchlistStatus.COMPLETED -> PeachyColors.LiveEmerald.copy(alpha = 0.2f)
        SimklWatchlistStatus.WATCHING -> PeachyColors.PeachPrimary.copy(alpha = 0.22f)
        SimklWatchlistStatus.PLAN_TO_WATCH -> Color(0xFF38BDF8).copy(alpha = 0.2f)
        SimklWatchlistStatus.HOLD -> PeachyColors.AmberStar.copy(alpha = 0.2f)
        SimklWatchlistStatus.DROPPED -> PeachyColors.TextSecondary.copy(alpha = 0.2f)
    }
    val textColor = when (parsed) {
        SimklWatchlistStatus.COMPLETED -> PeachyColors.LiveEmerald
        SimklWatchlistStatus.WATCHING -> PeachyColors.PeachSoft
        SimklWatchlistStatus.PLAN_TO_WATCH -> Color(0xFF7DD3FC)
        SimklWatchlistStatus.HOLD -> PeachyColors.AmberStar
        SimklWatchlistStatus.DROPPED -> PeachyColors.TextSecondary
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Text(
            text = if (parsed == SimklWatchlistStatus.COMPLETED) "✓ Simkl Watched" else "Simkl: ${parsed.label}",
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
