package com.example.game.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.model.BackdropTheme
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

data class BackdropSpriteSet(
    val skyCity: ImageBitmap,
    val floatingIslands: ImageBitmap,
    val sunsetSkyline: ImageBitmap,
    val cloudTemples: ImageBitmap,
    val snowPeaks: ImageBitmap,
    val volcanoCitadel: ImageBitmap
)

object SkyCityBackdropRenderer {

    private var cachedGlowKey: Long = -1L
    private var cachedGlowBrush: Brush? = null

    fun drawBackdrop(
        scope: DrawScope,
        backdropTheme: BackdropTheme,
        sprites: BackdropSpriteSet,
        scrollDistance: Float,
        animTime: Float
    ) {
        val w = scope.size.width
        val h = scope.size.height

        val bgBitmap = when (backdropTheme) {
            BackdropTheme.SKY_CITY -> sprites.skyCity
            BackdropTheme.FLOATING_ISLANDS -> sprites.floatingIslands
            BackdropTheme.SUNSET_SKYLINE -> sprites.sunsetSkyline
            BackdropTheme.CLOUD_TEMPLES -> sprites.cloudTemples
            BackdropTheme.SNOW_PEAKS -> sprites.snowPeaks
            BackdropTheme.VOLCANO_CITADEL -> sprites.volcanoCitadel
        }

        // Aspect-fill with slight vertical headroom for smooth parallax pan as the hero dives
        val imgW = bgBitmap.width.toFloat().coerceAtLeast(1f)
        val imgH = bgBitmap.height.toFloat().coerceAtLeast(1f)
        val baseScale = max(w / imgW, h / imgH) * 1.12f
        val drawW = (imgW * baseScale).roundToInt()
        val drawH = (imgH * baseScale).roundToInt()
        val extraH = (drawH - h).coerceAtLeast(0f)

        // Smooth continuous oscillation/pan within the extra vertical margin so edges never expose
        val panProgress = ((scrollDistance * 0.014f) % 1f).coerceIn(0f, 1f)
        val panEase = 0.5f - 0.5f * kotlin.math.cos(panProgress * Math.PI).toFloat()
        val dstX = ((w - drawW) * 0.5f).roundToInt()
        val dstY = (-extraH * panEase).roundToInt()

        scope.drawImage(
            image = bgBitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bgBitmap.width, bgBitmap.height),
            dstOffset = IntOffset(dstX, dstY),
            dstSize = IntSize(drawW, drawH)
        )

        // Subtle atmospheric sun glow behind the tower center so the foreground action pops cleanly
        val glowCenter = Offset(w * 0.5f, h * 0.28f)
        val glowRadius = w * 0.55f
        val glowKey = (backdropTheme.ordinal.toLong() shl 32) xor
            (w.roundToInt().toLong() shl 16) xor
            h.roundToInt().toLong()
        val glowBrush = cachedGlowBrush?.takeIf { cachedGlowKey == glowKey } ?: run {
            val glowColor = when (backdropTheme) {
                BackdropTheme.SUNSET_SKYLINE -> Color(0xFFFFD89A)
                BackdropTheme.VOLCANO_CITADEL -> Color(0xFFFFB266)
                BackdropTheme.SNOW_PEAKS -> Color(0xFFD6F9FF)
                BackdropTheme.CLOUD_TEMPLES -> Color(0xFFE0FFFF)
                BackdropTheme.FLOATING_ISLANDS,
                BackdropTheme.SKY_CITY -> Color.White
            }
            Brush.radialGradient(
                colors = listOf(glowColor.copy(alpha = 0.24f), Color.Transparent),
                center = glowCenter,
                radius = glowRadius
            ).also {
                cachedGlowKey = glowKey
                cachedGlowBrush = it
            }
        }
        scope.drawCircle(
            brush = glowBrush,
            radius = glowRadius,
            center = glowCenter
        )

        // Light animated cloud wisps drifting upward as the hero dives downward
        val wispTint = when (backdropTheme) {
            BackdropTheme.SUNSET_SKYLINE -> Color(0xFFFFE1C2)
            BackdropTheme.VOLCANO_CITADEL -> Color(0xFFFFD1A8)
            BackdropTheme.SNOW_PEAKS -> Color(0xFFEBFBFF)
            else -> Color.White
        }
        drawCloudBand(scope, scrollDistance * 0.34f, animTime, w, h, wispTint, alpha = 0.22f, scale = 1.05f)
    }

    private fun drawCloudBand(
        scope: DrawScope,
        scroll: Float,
        animTime: Float,
        w: Float,
        h: Float,
        tint: Color,
        alpha: Float,
        scale: Float
    ) {
        val cloudCount = 6
        val span = h * 1.3f
        for (i in 0 until cloudCount) {
            val baseNorm = i.toFloat() / cloudCount
            val yRaw = ((baseNorm * span - (scroll * h * 0.08f) % span) + span) % span - h * 0.12f
            val sideLeft = i % 2 == 0
            val drift = sin(animTime * 0.4f + i * 1.7f) * w * 0.015f
            val cx = if (sideLeft) w * (0.08f + (i % 3) * 0.05f) + drift else w * (0.86f - (i % 3) * 0.05f) + drift
            val r = w * 0.085f * scale * (0.85f + (i % 3) * 0.16f)

            val puffColor = tint.copy(alpha = alpha)
            scope.drawCircle(color = puffColor, radius = r, center = Offset(cx, yRaw))
            scope.drawCircle(color = puffColor, radius = r * 0.76f, center = Offset(cx - r * 0.68f, yRaw + r * 0.18f))
            scope.drawCircle(color = puffColor, radius = r * 0.80f, center = Offset(cx + r * 0.68f, yRaw + r * 0.14f))
        }
    }
}
