package com.peachystream.iptv.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class PeachyPalette(
    val isLight: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHighlight: Color,
    val primary: Color,
    val onPrimary: Color,
    val coralSecondary: Color,
    val softAccent: Color,
    val liveEmerald: Color,
    val liveRed: Color,
    val amberStar: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderSubtle: Color
)

enum class AppThemePreset(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val palette: PeachyPalette
) {
    PEACH_GLOW(
        id = "PEACH_GLOW",
        displayName = "Peachy Glow",
        subtitle = "Default warm peach theme",
        palette = PeachyPalette(
            isLight = false,
            background = Color(0xFF241410),
            surface = Color(0xFF331D16),
            surfaceElevated = Color(0xFF45271E),
            surfaceHighlight = Color(0xFF5A3327),
            primary = Color(0xFFFF9B71),
            onPrimary = Color(0xFF26110A),
            coralSecondary = Color(0xFFFF6F59),
            softAccent = Color(0xFFFFD5C2),
            liveEmerald = Color(0xFF34D399),
            liveRed = Color(0xFFFF5A6E),
            amberStar = Color(0xFFFFD166),
            textPrimary = Color(0xFFFFF6F0),
            textSecondary = Color(0xFFE3B8A6),
            borderSubtle = Color(0xFF6E3F31)
        )
    ),
    PEACH_CREAM(
        id = "PEACH_CREAM",
        displayName = "Peachy Cream",
        subtitle = "Soft pastel light peach",
        palette = PeachyPalette(
            isLight = true,
            background = Color(0xFFFFF2EA),
            surface = Color(0xFFFFE5D6),
            surfaceElevated = Color(0xFFFFD6BF),
            surfaceHighlight = Color(0xFFFFC3A3),
            primary = Color(0xFFE8633A),
            onPrimary = Color(0xFFFFF7F2),
            coralSecondary = Color(0xFFD94C38),
            softAccent = Color(0xFF9A3519),
            liveEmerald = Color(0xFF0E9F6E),
            liveRed = Color(0xFFD92D4B),
            amberStar = Color(0xFFD9820B),
            textPrimary = Color(0xFF2D150D),
            textSecondary = Color(0xFF7D4C3A),
            borderSubtle = Color(0xFFEBB69D)
        )
    ),
    MIDNIGHT_PEACH(
        id = "MIDNIGHT_PEACH",
        displayName = "Midnight Peach",
        subtitle = "Obsidian dark with peach accents",
        palette = PeachyPalette(
            isLight = false,
            background = Color(0xFF0E0D12),
            surface = Color(0xFF17151F),
            surfaceElevated = Color(0xFF211E2C),
            surfaceHighlight = Color(0xFF2D283B),
            primary = Color(0xFFFF8E6E),
            onPrimary = Color(0xFF1A0E0A),
            coralSecondary = Color(0xFFFF6B5B),
            softAccent = Color(0xFFFFC1A6),
            liveEmerald = Color(0xFF34D399),
            liveRed = Color(0xFFFF4D67),
            amberStar = Color(0xFFFFC857),
            textPrimary = Color(0xFFF7F4F9),
            textSecondary = Color(0xFFA9A2B8),
            borderSubtle = Color(0xFF312C40)
        )
    ),
    OCEAN_BLUE(
        id = "OCEAN_BLUE",
        displayName = "Ocean Pulse",
        subtitle = "Deep marine & electric cyan",
        palette = PeachyPalette(
            isLight = false,
            background = Color(0xFF0B1420),
            surface = Color(0xFF132133),
            surfaceElevated = Color(0xFF1B2E46),
            surfaceHighlight = Color(0xFF253E5C),
            primary = Color(0xFF4FB3FF),
            onPrimary = Color(0xFF071A2B),
            coralSecondary = Color(0xFF38D9C0),
            softAccent = Color(0xFFB3E0FF),
            liveEmerald = Color(0xFF34D399),
            liveRed = Color(0xFFFF5A6E),
            amberStar = Color(0xFFFFC857),
            textPrimary = Color(0xFFF1F7FF),
            textSecondary = Color(0xFF9BB6D3),
            borderSubtle = Color(0xFF2C4A6B)
        )
    ),
    EMERALD_PINE(
        id = "EMERALD_PINE",
        displayName = "Emerald Night",
        subtitle = "Forest dark & mint green",
        palette = PeachyPalette(
            isLight = false,
            background = Color(0xFF0B1714),
            surface = Color(0xFF132520),
            surfaceElevated = Color(0xFF1C352E),
            surfaceHighlight = Color(0xFF26473D),
            primary = Color(0xFF3EE0A5),
            onPrimary = Color(0xFF062118),
            coralSecondary = Color(0xFF25B89A),
            softAccent = Color(0xFFB4F7DD),
            liveEmerald = Color(0xFF34D399),
            liveRed = Color(0xFFFF5A6E),
            amberStar = Color(0xFFFFD166),
            textPrimary = Color(0xFFF0FBF7),
            textSecondary = Color(0xFF98C2B5),
            borderSubtle = Color(0xFF2E5449)
        )
    ),
    ROYAL_AMETHYST(
        id = "ROYAL_AMETHYST",
        displayName = "Royal Berry",
        subtitle = "Plum velvet & orchid lavender",
        palette = PeachyPalette(
            isLight = false,
            background = Color(0xFF160E1F),
            surface = Color(0xFF221730),
            surfaceElevated = Color(0xFF302142),
            surfaceHighlight = Color(0xFF402C57),
            primary = Color(0xFFC08CFF),
            onPrimary = Color(0xFF1E0D33),
            coralSecondary = Color(0xFFFF6EA8),
            softAccent = Color(0xFFE5CCFF),
            liveEmerald = Color(0xFF34D399),
            liveRed = Color(0xFFFF5A7A),
            amberStar = Color(0xFFFFD166),
            textPrimary = Color(0xFFFAF5FF),
            textSecondary = Color(0xFFC1AED6),
            borderSubtle = Color(0xFF51386E)
        )
    );

    companion object {
        val DEFAULT: AppThemePreset = PEACH_GLOW

        fun fromId(id: String?): AppThemePreset {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT
        }
    }
}

val LocalPeachyPalette = staticCompositionLocalOf { AppThemePreset.DEFAULT.palette }

object PeachyColors {
    val ObsidianBg: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.background
    val SurfaceDark: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.surface
    val SurfaceElevated: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.surfaceElevated
    val SurfaceHighlight: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.surfaceHighlight
    val PeachPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.primary
    val OnPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.onPrimary
    val PeachCoral: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.coralSecondary
    val PeachSoft: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.softAccent
    val LiveEmerald: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.liveEmerald
    val LiveRed: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.liveRed
    val AmberStar: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.amberStar
    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.textPrimary
    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.textSecondary
    val BorderSubtle: Color
        @Composable @ReadOnlyComposable get() = LocalPeachyPalette.current.borderSubtle
}

private val PeachyTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun PeachyStreamTheme(
    themeId: String = AppThemePreset.DEFAULT.id,
    content: @Composable () -> Unit
) {
    val preset = remember(themeId) { AppThemePreset.fromId(themeId) }
    val p = preset.palette

    val colorScheme = remember(p) {
        if (p.isLight) {
            lightColorScheme(
                primary = p.primary,
                onPrimary = p.onPrimary,
                primaryContainer = p.surfaceHighlight,
                onPrimaryContainer = p.textPrimary,
                secondary = p.coralSecondary,
                onSecondary = p.onPrimary,
                secondaryContainer = p.surfaceElevated,
                onSecondaryContainer = p.textPrimary,
                tertiary = p.liveEmerald,
                background = p.background,
                onBackground = p.textPrimary,
                surface = p.surface,
                onSurface = p.textPrimary,
                surfaceVariant = p.surfaceElevated,
                onSurfaceVariant = p.textSecondary,
                outline = p.borderSubtle
            )
        } else {
            darkColorScheme(
                primary = p.primary,
                onPrimary = p.onPrimary,
                primaryContainer = p.surfaceHighlight,
                onPrimaryContainer = p.softAccent,
                secondary = p.coralSecondary,
                onSecondary = p.onPrimary,
                secondaryContainer = p.surfaceElevated,
                onSecondaryContainer = p.softAccent,
                tertiary = p.liveEmerald,
                background = p.background,
                onBackground = p.textPrimary,
                surface = p.surface,
                onSurface = p.textPrimary,
                surfaceVariant = p.surfaceElevated,
                onSurfaceVariant = p.textSecondary,
                outline = p.borderSubtle
            )
        }
    }

    CompositionLocalProvider(LocalPeachyPalette provides p) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PeachyTypography,
            content = content
        )
    }
}

/**
 * Adds crisp Android TV D-pad focus visual feedback (theme accent glow border + subtle scale)
 * without interfering with normal touch clicks on phones and tablets.
 */
fun Modifier.tvFocusHighlight(
    shape: Shape = RoundedCornerShape(14.dp),
    focusedScale: Float = 1.03f
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    val focusColor = PeachyColors.PeachPrimary
    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        label = "tvFocusScale"
    )
    this
        .scale(scale)
        .onFocusChanged { isFocused = it.isFocused }
        .then(
            if (isFocused) {
                Modifier.border(
                    BorderStroke(2.5.dp, focusColor),
                    shape
                )
            } else {
                Modifier
            }
        )
}
