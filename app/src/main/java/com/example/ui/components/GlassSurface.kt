package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.BackdropCobalt
import com.example.ui.theme.BackdropEmeraldMist
import com.example.ui.theme.BackdropIndigo
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.GlassSheenTop
import com.example.ui.theme.GlassSpecBottomRight
import com.example.ui.theme.GlassSpecTopLeft
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShieldCrimson

fun glassFillBrush(
    topAlpha: Float = 0.14f,
    bottomAlpha: Float = 0.04f,
    tint: Color = Color.White
): Brush = Brush.linearGradient(
    colors = listOf(
        tint.copy(alpha = topAlpha),
        tint.copy(alpha = (topAlpha + bottomAlpha) * 0.48f),
        tint.copy(alpha = bottomAlpha)
    ),
    start = Offset.Zero,
    end = Offset(600f, 900f)
)

fun glassBorderBrush(accent: Color? = null, brightAlpha: Float = 0.50f): Brush {
    val startColor = accent?.copy(alpha = (brightAlpha + 0.15f).coerceAtMost(0.85f))
        ?: GlassSpecTopLeft.copy(alpha = brightAlpha)
    val midColor = accent?.copy(alpha = 0.22f) ?: Color.White.copy(alpha = 0.18f)
    val endColor = accent?.copy(alpha = 0.10f) ?: GlassSpecBottomRight
    return Brush.linearGradient(
        colors = listOf(startColor, midColor, endColor),
        start = Offset.Zero,
        end = Offset(480f, 640f)
    )
}

@Composable
fun GlassBorderStroke(
    accent: Color? = null,
    width: Dp = 1.dp,
    brightAlpha: Float = 0.50f
): BorderStroke = BorderStroke(width = width, brush = glassBorderBrush(accent, brightAlpha))

/**
 * Full-screen luminous crystal backdrop that breathes subtly behind all clear glass surfaces.
 */
@Composable
fun AmbientGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val drift = rememberInfiniteTransition(label = "glassBackdropDrift")
    val phase by drift.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbPhase"
    )
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_arena_hero_1798467629125)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        BackdropCobalt,
                        ObsidianVoid,
                        BackdropEmeraldMist,
                        BackdropIndigo
                    )
                )
            )
    ) {
        // Subtle hardware texture layer visible faintly through clear glass panels
        AsyncImage(
            model = R.drawable.img_arena_hero_1798467629125,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            alpha = 0.18f,
            modifier = Modifier.fillMaxSize()
        )

        // Luminous drifting light pools & specular glass rays
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    // Top-right electric emerald glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ElectricLime.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(w * (0.86f - phase * 0.12f), h * (0.12f + phase * 0.06f)),
                            radius = w * 0.72f
                        ),
                        radius = w * 0.72f,
                        center = Offset(w * (0.86f - phase * 0.12f), h * (0.12f + phase * 0.06f))
                    )
                    // Mid-left cyber cyan glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(CyberCyan.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(w * (0.14f + phase * 0.10f), h * (0.44f - phase * 0.08f)),
                            radius = w * 0.75f
                        ),
                        radius = w * 0.75f,
                        center = Offset(w * (0.14f + phase * 0.10f), h * (0.44f - phase * 0.08f))
                    )
                    // Lower-right subtle crimson-violet prism glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ShieldCrimson.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(w * (0.78f - phase * 0.16f), h * (0.82f - phase * 0.05f)),
                            radius = w * 0.65f
                        ),
                        radius = w * 0.65f,
                        center = Offset(w * (0.78f - phase * 0.16f), h * (0.82f - phase * 0.05f))
                    )
                    // Diagonal specular glass light beam
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.045f),
                                Color.Transparent
                            ),
                            start = Offset(0f, h * 0.1f),
                            end = Offset(w, h * 0.65f)
                        )
                    )
                }
        )

        content()
    }
}

/**
 * True clear glass container with translucent gradient fill, specular inner top sheen,
 * and crisp gradient hairline crystal border.
 */
@Composable
fun GlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    accent: Color? = null,
    borderWidth: Dp = 1.dp,
    topAlpha: Float = 0.15f,
    bottomAlpha: Float = 0.04f,
    tint: Color = Color.White,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .clip(shape)
            .background(glassFillBrush(topAlpha = topAlpha, bottomAlpha = bottomAlpha, tint = tint))
            .drawBehind {
                // Crisp subtle top specular sheen simulating light catching glass
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            GlassSheenTop.copy(alpha = (topAlpha * 1.15f).coerceAtMost(0.28f)),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.32f
                    )
                )
            }
            .border(width = borderWidth, brush = glassBorderBrush(accent = accent), shape = shape)
            .then(clickModifier),
        content = content
    )
}
