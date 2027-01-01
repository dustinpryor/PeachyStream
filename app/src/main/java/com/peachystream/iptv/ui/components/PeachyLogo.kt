package com.peachystream.iptv.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.peachystream.iptv.R
import com.peachystream.iptv.ui.theme.PeachyColors

/**
 * Shared PeachyStream brand mark built from the exact same illustrated peach vectors
 * (`ic_peach_body` + `ic_peach_stem_leaves`) used by the Android launcher icon and TV banner.
 *
 * When [animated] is true, the peach gently floats and breathes while its stem and twin leaves
 * sway independently from the cleft pivot.
 */
@Composable
fun PeachyLogo(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    animated: Boolean = true,
    showBadgeBackground: Boolean = true,
    badgeShape: Shape = RoundedCornerShape(size * 0.28f),
    contentDescription: String? = "PeachyStream logo"
) {
    val bodyPainter = painterResource(id = R.drawable.ic_peach_body)
    val stemLeavesPainter = painterResource(id = R.drawable.ic_peach_stem_leaves)

    val floatOffsetFraction: Float
    val breathScaleX: Float
    val breathScaleY: Float
    val leafSwayDegrees: Float
    val auraAlpha: Float

    if (animated) {
        val transition = rememberInfiniteTransition(label = "peachyLogoMotion")
        val bob by transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "peachBob"
        )
        val sway by transition.animateFloat(
            initialValue = -5.5f,
            targetValue = 5.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "leafSway"
        )
        val glow by transition.animateFloat(
            initialValue = 0.16f,
            targetValue = 0.34f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "peachAura"
        )
        floatOffsetFraction = bob * 0.028f
        breathScaleX = 1f + (-bob * 0.018f)
        breathScaleY = 1f + (bob * 0.020f)
        leafSwayDegrees = sway
        auraAlpha = glow
    } else {
        floatOffsetFraction = 0f
        breathScaleX = 1f
        breathScaleY = 1f
        leafSwayDegrees = 0f
        auraAlpha = 0.22f
    }

    // Adaptive icon artwork sits inside the 66/108 safe zone; zoom slightly so it fills UI emblems crisply.
    val artworkZoom = if (showBadgeBackground) 1.24f else 1.44f

    val containerModifier = if (showBadgeBackground) {
        modifier
            .size(size)
            .clip(badgeShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF40231A),
                        Color(0xFF25130E),
                        Color(0xFF160B08)
                    )
                )
            )
            .border(
                border = BorderStroke(
                    width = if (size >= 56.dp) 1.5.dp else 1.dp,
                    color = PeachyColors.PeachPrimary.copy(alpha = 0.35f)
                ),
                shape = badgeShape
            )
    } else {
        modifier.size(size)
    }

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center
    ) {
        if (showBadgeBackground) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.84f)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                PeachyColors.PeachPrimary.copy(alpha = auraAlpha),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Stem & twin leaves layer (pivots right where the stem joins the peach cleft)
        Image(
            painter = stemLeavesPainter,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = this.size.height * floatOffsetFraction
                    scaleX = artworkZoom * breathScaleX
                    scaleY = artworkZoom * breathScaleY
                    rotationZ = leafSwayDegrees
                    transformOrigin = TransformOrigin(0.50f, 0.38f)
                }
        )

        // Plump animated peach body layer
        Image(
            painter = bodyPainter,
            contentDescription = contentDescription,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = this.size.height * floatOffsetFraction
                    scaleX = artworkZoom * breathScaleX
                    scaleY = artworkZoom * breathScaleY
                    transformOrigin = TransformOrigin(0.50f, 0.56f)
                }
        )
    }
}
