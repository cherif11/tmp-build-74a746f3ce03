package com.example.game.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.model.CrashType
import com.example.game.model.HeroFlightState
import com.example.game.model.HeroPoseState
import com.example.game.model.HeroSkin
import com.example.game.model.SpeedLine
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class HeroSpriteSet(
    val hoverSprite: ImageBitmap,
    val turn1Sprite: ImageBitmap,
    val turn2Sprite: ImageBitmap,
    val diveSprite: ImageBitmap,
    val strikeSprite: ImageBitmap,
    val crashWallSprite: ImageBitmap,
    val crashBossSprite: ImageBitmap,
    val superLaserSprite: ImageBitmap? = null,
    val hypeSprite: ImageBitmap? = null,
    val readyMidSprite: ImageBitmap? = null,
    val readyMid2Sprite: ImageBitmap? = null,
    val battleSprite: ImageBitmap? = null,
    val battleAuraSprite: ImageBitmap? = null
)

/**
 * Renders the 2D/2.5D superhero strictly upright/vertical with zero sideways tilt during flight,
 * themed aura & speed wakes per HeroSkin, full 4-keyframe drawn somersault & steep boots-behind-cape dive,
 * and dedicated drawn crash reaction sprites upon impact.
 */
object HeroCanvasRenderer {

    fun drawSpeedLines(
        scope: DrawScope,
        lines: List<SpeedLine>,
        pose: HeroPoseState,
        cx: Float,
        heroSkin: HeroSkin = HeroSkin.CLASSIC_BLUE
    ) {
        val h = scope.size.height
        val w = scope.size.width
        val intensity = pose.speedLineIntensity.coerceIn(0f, 1f)
        if (intensity <= 0.04f) return

        for (line in lines) {
            val x = cx + line.xOffset * w * 0.38f
            val yStart = line.yNorm * h
            val yEnd = yStart - line.length * h * (0.7f + intensity * 0.9f)
            val color = when {
                line.isGold -> heroSkin.auraSecondary.copy(alpha = line.alpha * intensity * 0.90f)
                pose.flightState == HeroFlightState.HIGH_SPEED_DIVING || pose.flightState == HeroFlightState.SMASH_COMBO ->
                    lerp(Color.White, heroSkin.auraPrimary, 0.55f).copy(alpha = line.alpha * intensity * 0.80f)
                else -> Color.White.copy(alpha = line.alpha * intensity * 0.68f)
            }
            scope.drawLine(
                color = color,
                start = Offset(x, yStart),
                end = Offset(x, yEnd),
                strokeWidth = if (line.isGold) 4.4f else 2.8f,
                cap = StrokeCap.Round
            )
        }
    }

    fun drawSuperLaserBeams(
        scope: DrawScope,
        heroCenter: Offset,
        targetScreenY: Float,
        unitRadius: Float,
        pose: HeroPoseState,
        hitPulse: Float
    ) {
        val u = unitRadius * 0.44f
        val spriteHeightPx = u * 5.8f
        val diveHeightPx = spriteHeightPx * 0.78f
        val steepHeightPx = diveHeightPx * 1.08f
        val steepWidthPx = steepHeightPx * (317f / 512f)
        val bobY = pose.bodyBobOffset * u * 3.0f
        val knockX = pose.crashKnockX * u * 3.2f
        val spriteCenterY = heroCenter.y - spriteHeightPx * 0.16f + bobY - diveHeightPx * 0.08f
        val eyeOriginY = spriteCenterY + (0.952f - 0.5f) * steepHeightPx * pose.squashY
        if (targetScreenY <= eyeOriginY + 4f) return

        val eyeSpread = steepWidthPx * 0.088f * pose.squashX
        val eyeCenterX = heroCenter.x + knockX + steepWidthPx * 0.025f * pose.squashX
        val flicker = 1f + 0.18f * sin(pose.animTime * 48f) + hitPulse * 0.35f
        val leftEye = Offset(eyeCenterX - eyeSpread, eyeOriginY)
        val rightEye = Offset(eyeCenterX + eyeSpread, eyeOriginY)
        val leftTarget = Offset(eyeCenterX - eyeSpread * 0.70f, targetScreenY)
        val rightTarget = Offset(eyeCenterX + eyeSpread * 0.70f, targetScreenY)

        val outerWidth = u * 0.56f * flicker
        val midWidth = u * 0.28f * flicker
        val coreWidth = u * 0.12f * flicker

        // Outer fiery crimson plasma beams
        scope.drawLine(
            color = Color(0xFFFF1744).copy(alpha = 0.46f),
            start = leftEye,
            end = leftTarget,
            strokeWidth = outerWidth,
            cap = StrokeCap.Round
        )
        scope.drawLine(
            color = Color(0xFFFF1744).copy(alpha = 0.46f),
            start = rightEye,
            end = rightTarget,
            strokeWidth = outerWidth,
            cap = StrokeCap.Round
        )

        // Bright scarlet-gold mid beams
        scope.drawLine(
            color = Color(0xFFFF6D00).copy(alpha = 0.85f),
            start = leftEye,
            end = leftTarget,
            strokeWidth = midWidth,
            cap = StrokeCap.Round
        )
        scope.drawLine(
            color = Color(0xFFFF6D00).copy(alpha = 0.85f),
            start = rightEye,
            end = rightTarget,
            strokeWidth = midWidth,
            cap = StrokeCap.Round
        )

        // Razor white-hot inner laser cores
        scope.drawLine(
            color = Color(0xFFFFF8E1),
            start = leftEye,
            end = leftTarget,
            strokeWidth = coreWidth,
            cap = StrokeCap.Round
        )
        scope.drawLine(
            color = Color(0xFFFFF8E1),
            start = rightEye,
            end = rightTarget,
            strokeWidth = coreWidth,
            cap = StrokeCap.Round
        )

        // Muzzle flares at hero visor/eyes
        for (eye in listOf(leftEye, rightEye)) {
            scope.drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFFFF5252), Color.Transparent),
                    center = eye,
                    radius = u * 0.55f * flicker
                ),
                radius = u * 0.55f * flicker,
                center = eye
            )
        }

        // Laser focal scorch blast at target ring depth
        val impactRadius = u * (1.85f + hitPulse * 1.45f) * (0.94f + 0.08f * sin(pose.animTime * 36f))
        val impactCenter = Offset(heroCenter.x, targetScreenY)
        scope.drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color(0xFFFFD84A).copy(alpha = 0.82f),
                    Color(0xFFFF1744).copy(alpha = 0.52f),
                    Color.Transparent
                ),
                center = impactCenter,
                radius = impactRadius
            ),
            topLeft = Offset(impactCenter.x - impactRadius, impactCenter.y - impactRadius * 0.42f),
            size = Size(impactRadius * 2f, impactRadius * 0.84f)
        )
    }

    fun drawHeroSuperAbilityEffect(
        scope: DrawScope,
        heroSkin: HeroSkin,
        heroCenter: Offset,
        targetScreenY: Float,
        unitRadius: Float,
        pose: HeroPoseState,
        hitPulse: Float,
        laserActive: Boolean
    ) {
        when (heroSkin) {
            HeroSkin.CLASSIC_BLUE -> {
                if (laserActive) {
                    drawSuperLaserBeams(
                        scope = scope,
                        heroCenter = heroCenter,
                        targetScreenY = targetScreenY,
                        unitRadius = unitRadius,
                        pose = pose,
                        hitPulse = hitPulse
                    )
                }
            }
            HeroSkin.BALD_PUNCH -> drawBaldShockwaveCone(scope, heroCenter, targetScreenY, unitRadius, pose, hitPulse)
            HeroSkin.CYBER_NEON -> drawCyberEmpArcs(scope, heroCenter, targetScreenY, unitRadius, pose, hitPulse)
            HeroSkin.FLAME_PHOENIX -> drawPhoenixFireballs(scope, heroCenter, targetScreenY, unitRadius, pose, hitPulse)
        }
    }

    private fun drawBaldShockwaveCone(
        scope: DrawScope,
        heroCenter: Offset,
        targetScreenY: Float,
        unitRadius: Float,
        pose: HeroPoseState,
        hitPulse: Float
    ) {
        val u = unitRadius * 0.44f
        val fistY = heroCenter.y + u * 0.95f
        val spanY = (targetScreenY - fistY).coerceAtLeast(u * 2.2f)
        val ringCount = 3
        for (i in 0 until ringCount) {
            val phase = ((pose.animTime * 4.2f + i / ringCount.toFloat()) % 1f)
            val y = fistY + spanY * phase
            val rx = u * (1.3f + phase * 3.8f + hitPulse * 1.1f)
            val ry = rx * 0.34f
            val alpha = (1f - phase * 0.72f) * (0.62f + hitPulse * 0.35f)
            scope.drawOval(
                color = Color(0xFFFFD83B).copy(alpha = alpha),
                topLeft = Offset(heroCenter.x - rx, y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = (u * (0.28f - phase * 0.14f)).coerceAtLeast(3f))
            )
            scope.drawOval(
                color = Color(0xFFFF3D00).copy(alpha = alpha * 0.65f),
                topLeft = Offset(heroCenter.x - rx * 1.12f, y - ry * 1.12f),
                size = Size(rx * 2.24f, ry * 2.24f),
                style = Stroke(width = (u * 0.14f).coerceAtLeast(2f))
            )
        }
        // Compressed fist air-blast shock cone
        val conePath = Path().apply {
            moveTo(heroCenter.x - u * 0.8f, fistY)
            lineTo(heroCenter.x + u * 0.8f, fistY)
            lineTo(heroCenter.x + u * 3.4f, fistY + spanY * 0.85f)
            lineTo(heroCenter.x - u * 3.4f, fistY + spanY * 0.85f)
            close()
        }
        scope.drawPath(
            path = conePath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFF59D).copy(alpha = 0.42f + hitPulse * 0.25f),
                    Color(0xFFFF9100).copy(alpha = 0.22f),
                    Color.Transparent
                ),
                startY = fistY,
                endY = fistY + spanY * 0.9f
            )
        )
    }

    private fun drawCyberEmpArcs(
        scope: DrawScope,
        heroCenter: Offset,
        targetScreenY: Float,
        unitRadius: Float,
        pose: HeroPoseState,
        hitPulse: Float
    ) {
        val u = unitRadius * 0.44f
        val originY = heroCenter.y + u * 0.6f
        val endY = targetScreenY.coerceAtLeast(originY + u * 2.0f)
        val arcs = 4
        val segments = 5
        for (a in 0 until arcs) {
            val sideSpread = ((a - 1.5f) / 1.5f) * u * 2.8f
            val jitterSeed = pose.animTime * 28f + a * 2.1f
            val path = Path().apply {
                moveTo(heroCenter.x + sideSpread * 0.22f, originY)
                for (s in 1 until segments) {
                    val t = s.toFloat() / segments
                    val bx = heroCenter.x + sideSpread * (0.25f + t * 0.9f) + sin(jitterSeed + s * 3.7f) * u * 0.68f
                    val by = originY + (endY - originY) * t
                    lineTo(bx, by)
                }
                lineTo(heroCenter.x + sideSpread * 1.15f, endY)
            }
            scope.drawPath(
                path = path,
                color = Color(0xFF7C4DFF).copy(alpha = 0.62f + hitPulse * 0.28f),
                style = Stroke(width = u * 0.28f, cap = StrokeCap.Round)
            )
            scope.drawPath(
                path = path,
                color = Color(0xFF2EF2FF).copy(alpha = 0.92f),
                style = Stroke(width = u * 0.13f, cap = StrokeCap.Round)
            )
            scope.drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.9f),
                style = Stroke(width = u * 0.05f, cap = StrokeCap.Round)
            )
        }
        val empR = u * (2.6f + 0.5f * sin(pose.animTime * 16f) + hitPulse * 1.1f)
        scope.drawOval(
            color = Color(0xFF2EF2FF).copy(alpha = 0.68f + hitPulse * 0.28f),
            topLeft = Offset(heroCenter.x - empR, endY - empR * 0.34f),
            size = Size(empR * 2f, empR * 0.68f),
            style = Stroke(width = u * 0.16f)
        )
    }

    private fun drawPhoenixFireballs(
        scope: DrawScope,
        heroCenter: Offset,
        targetScreenY: Float,
        unitRadius: Float,
        pose: HeroPoseState,
        hitPulse: Float
    ) {
        val u = unitRadius * 0.44f
        val spriteHeightPx = u * 5.8f
        val diveHeightPx = spriteHeightPx * 0.78f
        val steepHeightPx = diveHeightPx * 1.08f
        // Aspect ratio of img_hero_flame_super_blast.png (342x512)
        val steepWidthPx = steepHeightPx * (342f / 512f)
        val bobY = pose.bodyBobOffset * u * 3.0f
        val knockX = pose.crashKnockX * u * 3.2f
        val maxW = pose.maxDiveWeight.coerceIn(0f, 1f)
        val vibX = sin(pose.animTime * 42f) * u * 0.045f * maxW
        val spriteCenterY = heroCenter.y - spriteHeightPx * 0.16f + bobY - diveHeightPx * 0.08f

        // Open palm centers measured on img_hero_flame_super_blast.png: (0.238, 0.862) & (0.762, 0.862)
        val palmSpread = steepWidthPx * 0.262f * pose.squashX
        val palmOriginY = spriteCenterY + (0.862f - 0.5f) * steepHeightPx * pose.squashY
        val centerX = heroCenter.x + knockX + vibX
        val leftPalm = Offset(centerX - palmSpread, palmOriginY)
        val rightPalm = Offset(centerX + palmSpread, palmOriginY)
        val endY = targetScreenY.coerceAtLeast(palmOriginY + u * 1.6f)
        val spanY = endY - palmOriginY

        val pulse = 1f + 0.16f * sin(pose.animTime * 42f) + hitPulse * 0.3f

        // Scorching impact glow on the target surface
        val scorchR = u * (2.35f + hitPulse * 1.25f)
        scope.drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFF59D).copy(alpha = 0.76f),
                    Color(0xFFFF5722).copy(alpha = 0.48f),
                    Color.Transparent
                ),
                center = Offset(heroCenter.x, endY),
                radius = scorchR
            ),
            topLeft = Offset(heroCenter.x - scorchR, endY - scorchR * 0.36f),
            size = Size(scorchR * 2f, scorchR * 0.72f)
        )

        // Glowing launch bursts right inside both open palms
        val palms = listOf(leftPalm, rightPalm)
        for ((idx, palm) in palms.withIndex()) {
            val sidePhase = ((pose.animTime * 3.8f + idx * 0.5f) % 1f)
            val launchPop = (1f - (sidePhase / 0.28f)).coerceIn(0f, 1f)
            val glowR = u * (0.68f + launchPop * 0.42f) * pulse
            scope.drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.94f),
                        Color(0xFFFFEB3B).copy(alpha = 0.85f),
                        Color(0xFFFF5722).copy(alpha = 0.48f),
                        Color.Transparent
                    ),
                    center = palm,
                    radius = glowR
                ),
                radius = glowR,
                center = palm
            )
        }

        // Fireballs blasting straight down alternately from the left and right open palms
        val fireballCount = 4
        for (i in 0 until fireballCount) {
            val isRight = (i % 2 == 1)
            val palm = if (isRight) rightPalm else leftPalm
            val sideSign = if (isRight) 1f else -1f
            val phase = ((pose.animTime * 3.8f + i / fireballCount.toFloat()) % 1f)

            // Begin right at the open palm center and converge smoothly downward onto the tower rings
            val targetX = heroCenter.x + sideSign * u * 0.65f
            val wobble = sin(phase * Math.PI.toFloat() * 2.2f + i * 1.4f) * u * 0.26f * phase
            val fx = palm.x + (targetX - palm.x) * (phase * 0.82f) + wobble
            val fy = palmOriginY + u * 0.14f + spanY * phase

            val tailFraction = 0.30f.coerceAtMost(phase + 0.04f)
            val tailPhase = (phase - tailFraction).coerceAtLeast(0f)
            val tailWobble = sin(tailPhase * Math.PI.toFloat() * 2.2f + i * 1.4f) * u * 0.26f * tailPhase
            val tailX = palm.x + (targetX - palm.x) * (tailPhase * 0.82f) + tailWobble
            val tailY = (palmOriginY + u * 0.14f + spanY * tailPhase).coerceAtLeast(palmOriginY)

            scope.drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFFF3D00).copy(alpha = 0.84f),
                        Color(0xFFFFD54F).copy(alpha = 0.96f)
                    ),
                    start = Offset(tailX, tailY),
                    end = Offset(fx, fy)
                ),
                start = Offset(tailX, tailY),
                end = Offset(fx, fy),
                strokeWidth = u * (0.48f - phase * 0.06f),
                cap = StrokeCap.Round
            )

            val ballScale = (0.72f + phase * 0.38f) * (1f + hitPulse * 0.24f)
            val ballR = u * 0.56f * ballScale
            scope.drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        Color(0xFFFFEE58),
                        Color(0xFFFF6D00),
                        Color(0xFFD50000).copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(fx, fy),
                    radius = ballR * 1.65f
                ),
                radius = ballR * 1.65f,
                center = Offset(fx, fy)
            )
            scope.drawCircle(
                color = Color(0xFFFFFDE7),
                radius = ballR * 0.42f,
                center = Offset(fx, fy)
            )
        }
    }

    fun drawSuperheroFromBehind(
        scope: DrawScope,
        heroCenter: Offset,
        unitRadius: Float,
        pose: HeroPoseState,
        sprites: HeroSpriteSet,
        heroSkin: HeroSkin = HeroSkin.CLASSIC_BLUE
    ) {
        val u = unitRadius * 0.44f
        val spriteHeightPx = u * 5.8f
        val hoverHeightPx = spriteHeightPx * 0.96f
        val diveHeightPx = spriteHeightPx * 0.78f
        val turn1HeightPx = spriteHeightPx * 0.84f
        val turn2HeightPx = spriteHeightPx * 0.82f
        val strikeHeightPx = spriteHeightPx * 0.80f
        val crashHeightPx = spriteHeightPx * 0.98f

        val bobY = pose.bodyBobOffset * u * 3.0f
        val centerOffsetY = -spriteHeightPx * 0.16f + bobY
        val knockX = pose.crashKnockX * u * 3.2f
        val t = pose.transitionProgress.coerceIn(0f, 1f)

        // Real 4-keyframe sprite step weights with smoothstep crossfades between drawn poses for every hero
        val wHover = 1f - smoothStep(0.18f, 0.32f, t)
        val wTurn1 = (smoothStep(0.18f, 0.32f, t) * (1f - smoothStep(0.46f, 0.60f, t))).coerceIn(0f, 1f)
        val wTurn2 = (smoothStep(0.46f, 0.60f, t) * (1f - smoothStep(0.74f, 0.88f, t))).coerceIn(0f, 1f)
        val wDiveFull = smoothStep(0.74f, 0.88f, t)

        scope.translate(left = heroCenter.x + knockX, top = heroCenter.y + centerOffsetY) {
            if (pose.crashType != CrashType.NONE) {
                drawCrashImpactBurst(this, u, diveHeightPx, pose)
            }

            if (wHover > 0.02f && pose.crashType == CrashType.NONE) {
                drawHoverLevitationAura(
                    scope = this,
                    u = u,
                    hoverWidthPx = hoverHeightPx * (sprites.hoverSprite.width.toFloat() / sprites.hoverSprite.height.toFloat()),
                    hoverHeightPx = hoverHeightPx,
                    alpha = wHover,
                    pose = pose,
                    heroSkin = heroSkin
                )
            }

            val activeDiveAura = (wTurn2 * 0.55f + wDiveFull).coerceIn(0f, 1f)
            if (activeDiveAura > 0.02f && pose.crashType == CrashType.NONE) {
                drawFlightAuraAndTrail(this, u, diveHeightPx, pose, activeDiveAura, heroSkin)
            }
            if (pose.hypeProgress > 0.01f && pose.hypeProgress < 0.99f && pose.crashType == CrashType.NONE) {
                drawHeroHypeReaction(
                    scope = this,
                    u = u,
                    hoverHeightPx = hoverHeightPx,
                    pose = pose,
                    heroSkin = heroSkin,
                    behindBody = true,
                    battleAuraSprite = sprites.battleAuraSprite
                )
            }

            rotate(degrees = pose.torsoRollDeg, pivot = Offset.Zero) {
                scale(scaleX = pose.squashX, scaleY = pose.squashY, pivot = Offset.Zero) {
                    if (pose.crashType != CrashType.NONE) {
                        val cp = pose.crashProgress
                        if (cp < 0.13f) {
                            drawCenteredSprite(
                                sprite = sprites.strikeSprite,
                                targetHeightPx = strikeHeightPx,
                                offsetY = diveHeightPx * 0.04f,
                                alpha = 1f
                            )
                        } else {
                            val crashSprite = if (pose.crashType == CrashType.BOSS) {
                                sprites.crashBossSprite
                            } else {
                                sprites.crashWallSprite
                            }
                            drawCenteredSprite(
                                sprite = crashSprite,
                                targetHeightPx = crashHeightPx,
                                offsetY = 0f,
                                alpha = 1f
                            )
                        }
                    } else {
                        // Keyframe 0: Upright hover <-> fierce battle-ready intro pose (READY) OR joyful cheer pose (VICTORY)
                        if (wHover > 0.02f) {
                            val hp = pose.hypeProgress
                            val isVictoryCheer = pose.flightState == HeroFlightState.VICTORY && sprites.hypeSprite != null
                            val isBattleIntro = !isVictoryCheer && sprites.battleSprite != null && hp > 0.02f && hp < 0.98f
                            when {
                                isVictoryCheer && sprites.hypeSprite != null -> {
                                    // Happy celebration alternates hover <-> laughing/cheering victory pose
                                    val cheerMix = if (((pose.animTime * 2.2f).toInt() % 2) == 0) 1f else 0f
                                    val cheerScale = when (heroSkin) {
                                        HeroSkin.CLASSIC_BLUE -> 1.07f
                                        HeroSkin.BALD_PUNCH -> 1.04f
                                        HeroSkin.CYBER_NEON -> 1.06f
                                        HeroSkin.FLAME_PHOENIX -> 1.05f
                                    }
                                    val cheerOffsetY = -hoverHeightPx * (cheerScale - 1f) * 0.55f
                                    if (cheerMix < 0.5f) {
                                        drawCenteredSprite(sprites.hoverSprite, hoverHeightPx, 0f, wHover)
                                    } else {
                                        drawCenteredSprite(sprites.hypeSprite, hoverHeightPx * cheerScale, cheerOffsetY, wHover)
                                    }
                                }
                                isBattleIntro && sprites.battleSprite != null -> {
                                    // Smooth, quick 4-keyframe sequence (total ~0.95s):
                                    // 0.00..0.09: hover -> readyMid (35% anticipation)
                                    // 0.09..0.18: readyMid -> readyMid2 (70% surge)
                                    // 0.18..0.28: readyMid2 -> battle (100% peak power-up!)
                                    // 0.28..0.68: battle crisp brief hold (~0.38s, not exaggerated)
                                    // 0.68..0.78: battle -> readyMid2 (exhale/ease down)
                                    // 0.78..0.89: readyMid2 -> readyMid (lowering tension)
                                    // 0.89..1.00: readyMid -> hover (fluid settle)
                                    val mid1 = sprites.readyMidSprite
                                    val mid2 = sprites.readyMid2Sprite
                                    var wHoverF = 0f
                                    var wMid1F = 0f
                                    var wMid2F = 0f
                                    var wBattleF = 0f
                                    if (mid1 != null && mid2 != null) {
                                        when {
                                            hp < 0.09f -> {
                                                val p = smoothStep(0.0f, 0.09f, hp)
                                                wHoverF = 1f - p; wMid1F = p
                                            }
                                            hp < 0.18f -> {
                                                val p = smoothStep(0.09f, 0.18f, hp)
                                                wMid1F = 1f - p; wMid2F = p
                                            }
                                            hp < 0.28f -> {
                                                val p = smoothStep(0.18f, 0.28f, hp)
                                                wMid2F = 1f - p; wBattleF = p
                                            }
                                            hp < 0.68f -> {
                                                wBattleF = 1f
                                            }
                                            hp < 0.78f -> {
                                                val p = smoothStep(0.68f, 0.78f, hp)
                                                wBattleF = 1f - p; wMid2F = p
                                            }
                                            hp < 0.89f -> {
                                                val p = smoothStep(0.78f, 0.89f, hp)
                                                wMid2F = 1f - p; wMid1F = p
                                            }
                                            else -> {
                                                val p = smoothStep(0.89f, 1.0f, hp)
                                                wMid1F = 1f - p; wHoverF = p
                                            }
                                        }
                                    } else if (mid1 != null) {
                                        when {
                                            hp < 0.12f -> {
                                                val p = smoothStep(0.0f, 0.12f, hp)
                                                wHoverF = 1f - p; wMid1F = p
                                            }
                                            hp < 0.24f -> {
                                                val p = smoothStep(0.12f, 0.24f, hp)
                                                wMid1F = 1f - p; wBattleF = p
                                            }
                                            hp < 0.68f -> wBattleF = 1f
                                            hp < 0.82f -> {
                                                val p = smoothStep(0.68f, 0.82f, hp)
                                                wBattleF = 1f - p; wMid1F = p
                                            }
                                            else -> {
                                                val p = smoothStep(0.82f, 1.0f, hp)
                                                wMid1F = 1f - p; wHoverF = p
                                            }
                                        }
                                    } else {
                                        val p = when {
                                            hp < 0.16f -> smoothStep(0.0f, 0.16f, hp)
                                            hp < 0.72f -> 1f
                                            else -> 1f - smoothStep(0.72f, 1.0f, hp)
                                        }
                                        wHoverF = 1f - p; wBattleF = p
                                    }

                                    val battleScale = when (heroSkin) {
                                        HeroSkin.CLASSIC_BLUE -> 1.015f
                                        HeroSkin.BALD_PUNCH -> 1.035f
                                        HeroSkin.CYBER_NEON -> 1.035f
                                        HeroSkin.FLAME_PHOENIX -> 1.045f
                                    }
                                    val mid1Scale = 1f + (battleScale - 1f) * 0.35f
                                    val mid2Scale = 1f + (battleScale - 1f) * 0.72f
                                    val battleOffsetY = -hoverHeightPx * (battleScale - 1f) * 0.30f
                                    val mid1OffsetY = battleOffsetY * 0.35f
                                    val mid2OffsetY = battleOffsetY * 0.72f

                                    // Gentle high-energy tremor during late charge & peak power-up hold (none for calm confident Classic Blue)
                                    val tremorWeight = (wBattleF + wMid2F * 0.35f).coerceIn(0f, 1f)
                                    val tremorAmp = when (heroSkin) {
                                        HeroSkin.FLAME_PHOENIX -> u * 0.048f
                                        HeroSkin.CYBER_NEON -> u * 0.036f
                                        HeroSkin.CLASSIC_BLUE -> 0f
                                        HeroSkin.BALD_PUNCH -> u * 0.016f
                                    } * tremorWeight
                                    val tremorX = sin(pose.animTime * 68f) * tremorAmp
                                    val tremorY = cos(pose.animTime * 54f) * tremorAmp * 0.42f

                                    val aHover = (wHoverF * wHover).coerceIn(0f, 1f)
                                    val aMid1 = (wMid1F * wHover).coerceIn(0f, 1f)
                                    val aMid2 = (wMid2F * wHover).coerceIn(0f, 1f)
                                    val aBattle = (wBattleF * wHover).coerceIn(0f, 1f)

                                    if (aHover > 0.02f) {
                                        drawCenteredSprite(sprites.hoverSprite, hoverHeightPx, 0f, aHover)
                                    }
                                    if (aMid1 > 0.02f && mid1 != null) {
                                        drawCenteredSprite(mid1, hoverHeightPx * mid1Scale, mid1OffsetY, aMid1)
                                    }
                                    if (aMid2 > 0.02f && mid2 != null) {
                                        translate(left = tremorX * 0.5f, top = tremorY * 0.5f) {
                                            drawCenteredSprite(mid2, hoverHeightPx * mid2Scale, mid2OffsetY, aMid2)
                                        }
                                    }
                                    if (aBattle > 0.02f) {
                                        translate(left = tremorX, top = tremorY) {
                                            drawCenteredSprite(sprites.battleSprite, hoverHeightPx * battleScale, battleOffsetY, aBattle)
                                        }
                                    }
                                }
                                else -> {
                                    drawCenteredSprite(sprites.hoverSprite, hoverHeightPx, 0f, wHover)
                                }
                            }
                        }

                        // Keyframe 1: Forward somersault tuck
                        if (wTurn1 > 0.02f) {
                            drawCenteredSprite(sprites.turn1Sprite, turn1HeightPx, -diveHeightPx * 0.03f, wTurn1)
                        }

                        // Keyframe 2: Rear-view dive extension (boots visible behind cape) during transition
                        val transTurn2Alpha = (wTurn2 * (1f - pose.maxDiveWeight)).coerceIn(0f, 1f)
                        if (transTurn2Alpha > 0.02f) {
                            drawCenteredSprite(sprites.turn2Sprite, turn2HeightPx, -diveHeightPx * 0.06f, transTurn2Alpha)
                        }

                        // Keyframe 3: Full downward dive / smash punch / max-speed steep dive with boots behind cape
                        if (wDiveFull > 0.02f) {
                            val maxW = pose.maxDiveWeight.coerceIn(0f, 1f)
                            val normalW = (1f - maxW).coerceIn(0f, 1f)

                            if (normalW > 0.02f) {
                                val totalPoseW = (pose.diveWeight + pose.strikeWeight).coerceAtLeast(0.001f)
                                val normDive = (pose.diveWeight / totalPoseW).coerceIn(0f, 1f)
                                val normStrike = (pose.strikeWeight / totalPoseW).coerceIn(0f, 1f)

                                if (normDive > 0.02f) {
                                    drawCenteredSprite(sprites.diveSprite, diveHeightPx, 0f, normDive * normalW * wDiveFull)
                                }
                                if (normStrike > 0.02f) {
                                    scale(scaleX = pose.punchSide, scaleY = 1f, pivot = Offset.Zero) {
                                        drawCenteredSprite(sprites.strikeSprite, strikeHeightPx, diveHeightPx * 0.03f, normStrike * normalW * wDiveFull)
                                    }
                                }
                            }

                            if (maxW > 0.02f) {
                                val steepHeightPx = diveHeightPx * 1.08f
                                val vibX = sin(pose.animTime * 42f) * u * 0.045f * maxW
                                val bootTopY = -steepHeightPx * 0.68f
                                val wakeW = u * 0.72f
                                drawLine(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            heroSkin.auraSecondary.copy(alpha = 0.68f * maxW * wDiveFull),
                                            Color.White.copy(alpha = 0.50f * maxW * wDiveFull)
                                        ),
                                        startY = bootTopY - steepHeightPx * 0.25f,
                                        endY = bootTopY + steepHeightPx * 0.14f
                                    ),
                                    start = Offset(vibX - wakeW * 0.3f, bootTopY - steepHeightPx * 0.25f),
                                    end = Offset(vibX - wakeW * 0.3f, bootTopY + steepHeightPx * 0.14f),
                                    strokeWidth = u * 0.14f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            heroSkin.auraPrimary.copy(alpha = 0.68f * maxW * wDiveFull),
                                            Color.White.copy(alpha = 0.50f * maxW * wDiveFull)
                                        ),
                                        startY = bootTopY - steepHeightPx * 0.25f,
                                        endY = bootTopY + steepHeightPx * 0.14f
                                    ),
                                    start = Offset(vibX + wakeW * 0.3f, bootTopY - steepHeightPx * 0.25f),
                                    end = Offset(vibX + wakeW * 0.3f, bootTopY + steepHeightPx * 0.14f),
                                    strokeWidth = u * 0.14f,
                                    cap = StrokeCap.Round
                                )
                                val superSteepSprite = if (sprites.superLaserSprite != null && pose.flightState == HeroFlightState.SMASH_COMBO) {
                                    sprites.superLaserSprite
                                } else {
                                    sprites.turn2Sprite
                                }
                                translate(left = vibX, top = 0f) {
                                    drawCenteredSprite(
                                        sprite = superSteepSprite,
                                        targetHeightPx = steepHeightPx,
                                        offsetY = -diveHeightPx * 0.08f,
                                        alpha = maxW * wDiveFull
                                    )
                                }
                            }

                            val usingSuperLaserPose = sprites.superLaserSprite != null &&
                                pose.flightState == HeroFlightState.SMASH_COMBO &&
                                maxW > 0.35f
                            if (!usingSuperLaserPose) {
                                val fistY = diveHeightPx * 0.43f
                                val leadGlowR = u * (1.05f + pose.impactFlash * 0.8f)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = (0.58f + pose.impactFlash * 0.35f) * wDiveFull),
                                            heroSkin.auraSecondary.copy(alpha = (0.38f + pose.impactFlash * 0.45f) * wDiveFull),
                                            Color.Transparent
                                        ),
                                        center = Offset(0f, fistY),
                                        radius = leadGlowR
                                    ),
                                    radius = leadGlowR,
                                    center = Offset(0f, fistY)
                                )
                            }
                        }
                    }
                }
            }

            if (pose.crashType != CrashType.NONE && pose.crashProgress > 0.16f) {
                drawDizzyStars(this, u, crashHeightPx, pose.animTime, pose.crashType)
            }
            if (pose.hypeProgress > 0.01f && pose.hypeProgress < 0.99f && pose.crashType == CrashType.NONE) {
                drawHeroHypeReaction(
                    scope = this,
                    u = u,
                    hoverHeightPx = hoverHeightPx,
                    pose = pose,
                    heroSkin = heroSkin,
                    behindBody = false
                )
            }
        }
    }

    private fun drawCrashImpactBurst(
        scope: DrawScope,
        u: Float,
        diveHeightPx: Float,
        pose: HeroPoseState
    ) {
        val cp = pose.crashProgress.coerceIn(0f, 1f)
        val impactY = if (pose.crashType == CrashType.WALL) diveHeightPx * 0.36f else diveHeightPx * 0.24f
        if (cp < 0.48f) {
            val p = (cp / 0.48f).coerceIn(0f, 1f)
            val alpha = (1f - p) * 0.92f
            val r = u * (2.0f + p * 3.4f)
            val primary = if (pose.crashType == CrashType.BOSS) Color(0xFFFF3366) else Color(0xFFFF6D2E)
            val core = if (pose.crashType == CrashType.BOSS) Color(0xFFE040FB) else Color(0xFFFFE066)

            scope.drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = alpha),
                        core.copy(alpha = alpha * 0.8f),
                        primary.copy(alpha = alpha * 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(0f, impactY),
                    radius = r
                ),
                radius = r,
                center = Offset(0f, impactY)
            )

            val spikes = if (pose.crashType == CrashType.BOSS) 12 else 9
            for (i in 0 until spikes) {
                val a = (i.toFloat() / spikes) * Math.PI * 2.0 + cp * 2.5
                val rIn = r * 0.32f
                val rOut = r * (if (i % 2 == 0) 1.25f else 0.82f)
                scope.drawLine(
                    color = primary.copy(alpha = alpha),
                    start = Offset((cos(a) * rIn).toFloat(), impactY + (sin(a) * rIn * 0.65f).toFloat()),
                    end = Offset((cos(a) * rOut).toFloat(), impactY + (sin(a) * rOut * 0.65f).toFloat()),
                    strokeWidth = u * 0.16f * (1f - p * 0.5f),
                    cap = StrokeCap.Round
                )
            }
        }
    }

    private fun drawDizzyStars(
        scope: DrawScope,
        u: Float,
        crashHeightPx: Float,
        animTime: Float,
        crashType: CrashType
    ) {
        val orbitY = -crashHeightPx * 0.58f
        val rx = u * 1.45f
        val ry = u * 0.36f
        val starColor = if (crashType == CrashType.BOSS) Color(0xFFFF5252) else Color(0xFFFFD84A)
        for (i in 0 until 3) {
            val angle = animTime * 7.5f + i * (Math.PI.toFloat() * 2f / 3f)
            val sx = cos(angle) * rx
            val sy = orbitY + sin(angle) * ry
            val r = u * 0.20f
            scope.drawCircle(color = starColor, radius = r, center = Offset(sx, sy))
            scope.drawCircle(color = Color.White, radius = r * 0.45f, center = Offset(sx, sy))
        }
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun DrawScope.drawCenteredSprite(
        sprite: ImageBitmap,
        targetHeightPx: Float,
        offsetY: Float,
        alpha: Float
    ) {
        val widthPx = targetHeightPx * (sprite.width.toFloat() / sprite.height.toFloat())
        val dstOffset = IntOffset(
            (-widthPx * 0.5f).roundToInt(),
            (-targetHeightPx * 0.5f + offsetY).roundToInt()
        )
        val dstSize = IntSize(widthPx.roundToInt(), targetHeightPx.roundToInt())
        drawImage(
            image = sprite,
            dstOffset = dstOffset,
            dstSize = dstSize,
            alpha = alpha.coerceIn(0f, 1f)
        )
    }

    private fun drawHoverLevitationAura(
        scope: DrawScope,
        u: Float,
        hoverWidthPx: Float,
        hoverHeightPx: Float,
        alpha: Float,
        pose: HeroPoseState,
        heroSkin: HeroSkin
    ) {
        val a = alpha.coerceIn(0f, 1f)
        if (a <= 0.02f) return

        val streakOffsets = floatArrayOf(-0.46f, -0.32f, -0.16f, 0.16f, 0.32f, 0.46f)
        streakOffsets.forEachIndexed { idx, xFrac ->
            val phase = pose.animTime * (3.6f + idx * 0.4f) + idx * 1.1f
            val yPulse = sin(phase) * hoverHeightPx * 0.08f
            val x = xFrac * hoverWidthPx * 1.15f
            val topY = -hoverHeightPx * 0.42f + yPulse
            val botY = hoverHeightPx * 0.62f + yPulse
            scope.drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        heroSkin.auraPrimary.copy(alpha = 0.58f * a),
                        heroSkin.accentColor.copy(alpha = 0.38f * a),
                        Color.Transparent
                    ),
                    startY = topY,
                    endY = botY
                ),
                start = Offset(x, topY),
                end = Offset(x, botY),
                strokeWidth = u * 0.16f,
                cap = StrokeCap.Round
            )
        }

        val shadowY = hoverHeightPx * 0.58f - pose.bodyBobOffset * u * 1.5f
        val shadowW = hoverWidthPx * (0.68f - pose.bodyBobOffset * 0.2f)
        scope.drawOval(
            color = heroSkin.accentColor.copy(alpha = 0.26f * a),
            topLeft = Offset(-shadowW * 0.5f, shadowY),
            size = Size(shadowW, u * 0.32f)
        )
    }

    private fun drawFlightAuraAndTrail(
        scope: DrawScope,
        u: Float,
        spriteHeightPx: Float,
        pose: HeroPoseState,
        weight: Float,
        heroSkin: HeroSkin
    ) {
        val glowR = u * 2.85f * pose.glowRadius
        val isSuper = pose.flightState == HeroFlightState.SMASH_COMBO
        val auraAlpha = (0.34f + pose.auraIntensity * 0.55f).coerceIn(0f, 0.92f) * weight

        val trailTop = -spriteHeightPx * 0.85f
        val trailWidth = u * (2.6f + pose.auraIntensity * 1.0f)
        val softCoreTint = lerp(heroSkin.auraPrimary, Color.White, 0.42f)
        val trailBrush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                if (isSuper) heroSkin.auraSecondary.copy(alpha = auraAlpha * 0.76f)
                else heroSkin.auraPrimary.copy(alpha = auraAlpha * 0.56f),
                if (isSuper) heroSkin.auraPrimary.copy(alpha = auraAlpha * 0.88f)
                else softCoreTint.copy(alpha = auraAlpha * 0.65f),
                Color.Transparent
            ),
            startY = trailTop,
            endY = spriteHeightPx * 0.50f
        )
        scope.drawRect(
            brush = trailBrush,
            topLeft = Offset(-trailWidth * 0.5f, trailTop),
            size = Size(trailWidth, spriteHeightPx * 0.50f - trailTop)
        )

        scope.drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (isSuper) heroSkin.superCore.copy(alpha = 0.78f * weight)
                    else heroSkin.auraSecondary.copy(alpha = (0.36f + pose.impactFlash * 0.44f) * weight),
                    heroSkin.auraPrimary.copy(alpha = (if (isSuper) 0.48f else 0.26f) * weight),
                    Color.Transparent
                ),
                center = Offset.Zero,
                radius = glowR
            ),
            radius = glowR,
            center = Offset.Zero
        )
    }

    private fun drawHeroHypeReaction(
        scope: DrawScope,
        u: Float,
        hoverHeightPx: Float,
        pose: HeroPoseState,
        heroSkin: HeroSkin,
        behindBody: Boolean,
        battleAuraSprite: ImageBitmap? = null
    ) {
        val hp = pose.hypeProgress.coerceIn(0f, 1f)
        val env = sin(hp * Math.PI).toFloat().coerceIn(0f, 1f)
        if (env <= 0.02f) return

        if (behindBody) {
            // Radiant power-up backdrop behind the hero (extra subtle & calm for Classic Blue Superman pose)
            val isCalmClassic = heroSkin == HeroSkin.CLASSIC_BLUE
            val burstR = u * (if (isCalmClassic) 2.2f + hp * 0.5f else 2.6f + hp * 2.2f)
            val burstAlpha = if (isCalmClassic) 0.24f else 0.55f
            scope.drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        heroSkin.superCore.copy(alpha = burstAlpha * env),
                        heroSkin.auraPrimary.copy(alpha = (if (isCalmClassic) 0.14f else 0.35f) * env),
                        Color.Transparent
                    ),
                    center = Offset.Zero,
                    radius = burstR
                ),
                radius = burstR,
                center = Offset.Zero
            )

            // Hero-specific signature silhouette reaction behind body
            when (heroSkin) {
                HeroSkin.FLAME_PHOENIX -> {
                    // Painted organic anime golden-orange ki flame aura rising behind Flame Titan
                    if (battleAuraSprite != null) {
                        val flickerA = 1f + 0.065f * sin(pose.animTime * 26f)
                        val flickerB = 1f + 0.08f * cos(pose.animTime * 34f + 1.2f)
                        val auraH = hoverHeightPx * 1.44f
                        val auraW = auraH * (battleAuraSprite.width.toFloat() / battleAuraSprite.height.toFloat()) * 1.42f
                        val baseCenterY = -hoverHeightPx * 0.06f

                        // Outer roaring flame layer (slightly wider & gently mirrored for organic motion)
                        scope.translate(left = 0f, top = baseCenterY + hoverHeightPx * 0.04f) {
                            scope.scale(scaleX = -1.08f * flickerB, scaleY = 1.04f * flickerA, pivot = Offset(0f, auraH * 0.42f)) {
                                drawImage(
                                    image = battleAuraSprite,
                                    dstOffset = IntOffset((-auraW * 0.5f).roundToInt(), (-auraH * 0.5f).roundToInt()),
                                    dstSize = IntSize(auraW.roundToInt(), auraH.roundToInt()),
                                    alpha = (0.72f * env).coerceIn(0f, 1f)
                                )
                            }
                        }

                        // Inner crisp rising flame core layer
                        scope.translate(left = 0f, top = baseCenterY) {
                            scope.scale(scaleX = 0.96f * flickerA, scaleY = 1.06f * flickerB, pivot = Offset(0f, auraH * 0.45f)) {
                                drawImage(
                                    image = battleAuraSprite,
                                    dstOffset = IntOffset((-auraW * 0.5f).roundToInt(), (-auraH * 0.5f).roundToInt()),
                                    dstSize = IntSize(auraW.roundToInt(), auraH.roundToInt()),
                                    alpha = (0.94f * env).coerceIn(0f, 1f)
                                )
                            }
                        }
                    }

                    // Soft radial warm heat shock ring expanding cleanly beneath boots
                    val p = (hp * 2.2f) % 1f
                    val rx = u * (1.7f + p * 2.7f)
                    scope.drawOval(
                        color = Color(0xFFFFB74D).copy(alpha = (1f - p) * 0.58f * env),
                        topLeft = Offset(-rx, hoverHeightPx * 0.30f - rx * 0.24f),
                        size = Size(rx * 2f, rx * 0.48f),
                        style = Stroke(width = (u * 0.16f * (1f - p * 0.55f)).coerceAtLeast(2f))
                    )
                }
                HeroSkin.CYBER_NEON -> {
                    // Rotating holographic targeting halo + sharp branching lightning behind Cyber Knight
                    val ringR = u * (2.5f + sin(hp * Math.PI * 3f).toFloat() * 0.24f)
                    scope.rotate(degrees = hp * 210f, pivot = Offset.Zero) {
                        scope.drawCircle(
                            color = Color(0xFF00E5FF).copy(alpha = 0.78f * env),
                            radius = ringR,
                            center = Offset.Zero,
                            style = Stroke(width = u * 0.14f)
                        )
                        for (i in 0 until 6) {
                            val a = Math.toRadians((i * 60.0))
                            val px = (cos(a) * ringR).toFloat()
                            val py = (sin(a) * ringR).toFloat()
                            scope.drawCircle(
                                color = Color(0xFF7C4DFF).copy(alpha = 0.92f * env),
                                radius = u * 0.22f,
                                center = Offset(px, py)
                            )
                        }
                    }
                    // Heavy crackling lightning bolts fanning out behind shoulders
                    for (side in floatArrayOf(-1f, 1f)) {
                        for (b in 0 until 2) {
                            val jitter = sin(pose.animTime * 42f + b * 2.7f + side) * u * 0.35f
                            val startY = -hoverHeightPx * (0.18f - b * 0.22f)
                            val bolt = Path().apply {
                                moveTo(side * u * 0.5f, startY)
                                lineTo(side * u * 1.9f + jitter, startY - u * 0.65f)
                                lineTo(side * u * 1.5f - jitter * 0.5f, startY - u * 1.25f)
                                lineTo(side * u * 3.1f + jitter, startY - u * 2.05f)
                            }
                            scope.drawPath(bolt, Color(0xFF7C4DFF).copy(alpha = 0.62f * env), style = Stroke(width = u * 0.24f, cap = StrokeCap.Round))
                            scope.drawPath(bolt, Color(0xFF00E5FF).copy(alpha = 0.95f * env), style = Stroke(width = u * 0.11f, cap = StrokeCap.Round))
                            scope.drawPath(bolt, Color.White.copy(alpha = 0.85f * env), style = Stroke(width = u * 0.045f, cap = StrokeCap.Round))
                        }
                    }
                }
                HeroSkin.BALD_PUNCH -> {
                    // Fierce golden-crimson shockwave rings pulsing behind Valkyrie's combat stance
                    for (k in 0 until 3) {
                        val p = ((hp * 2.1f + k * 0.33f) % 1f)
                        val rx = u * (1.7f + p * 2.9f)
                        scope.drawOval(
                            color = (if (k % 2 == 0) Color(0xFFFFD83B) else Color(0xFFFF3D67)).copy(alpha = (1f - p) * 0.86f * env),
                            topLeft = Offset(-rx, -rx * 0.42f + hoverHeightPx * 0.14f),
                            size = Size(rx * 2f, rx * 0.84f),
                            style = Stroke(width = (u * 0.18f * (1f - p * 0.5f)).coerceAtLeast(2f))
                        )
                    }
                }
                HeroSkin.CLASSIC_BLUE -> {
                    // Calm, assured subtle halo behind Sky Hero's confident Superman stance (no violent shockwave rings)
                    val haloR = u * 2.05f
                    scope.drawCircle(
                        color = Color(0xFF4BA8FF).copy(alpha = 0.22f * env),
                        radius = haloR,
                        center = Offset.Zero,
                        style = Stroke(width = (u * 0.08f).coerceAtLeast(1.5f))
                    )
                }
            }
            return
        }

        // Foreground hype reaction accents (drawn crisply in front of the hero)
        when (heroSkin) {
            HeroSkin.CLASSIC_BLUE -> {
                // Two subtle classic heroic glints off to the sides — calm & confident
                for (i in 0 until 2) {
                    val side = if (i == 0) -1f else 1f
                    val p = ((hp * 1.4f + i * 0.45f) % 1f)
                    val twinkle = sin(p * Math.PI).toFloat().coerceIn(0f, 1f)
                    val sx = side * u * 1.95f
                    val sy = hoverHeightPx * (if (i == 0) -0.18f else -0.02f)
                    val sr = u * (0.20f * twinkle)
                    drawFourPointStar(
                        scope,
                        Offset(sx, sy),
                        sr,
                        Color(0xFFFFE57F).copy(alpha = 0.72f * twinkle * env)
                    )
                }
            }
            HeroSkin.BALD_PUNCH -> {
                // Rotating 4-point golden star sparkles around Star Valkyrie
                val angles = floatArrayOf(-35f, 35f, 145f, 215f)
                angles.forEachIndexed { idx, deg ->
                    val rad = Math.toRadians((deg + hp * 40f).toDouble())
                    val dist = u * (2.05f + 0.35f * sin(hp * Math.PI * 4f + idx).toFloat())
                    val sx = (cos(rad) * dist).toFloat()
                    val sy = (sin(rad) * dist * 0.78f).toFloat() - hoverHeightPx * 0.08f
                    val sr = u * (0.36f + 0.12f * sin(hp * Math.PI * 6f + idx).toFloat())
                    drawFourPointStar(scope, Offset(sx, sy), sr, Color(0xFFFFE55C).copy(alpha = env))
                }
            }
            HeroSkin.CYBER_NEON -> {
                // Crackling neon electric zigzag bolts around Cyber Knight
                for (i in 0 until 4) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val baseY = -hoverHeightPx * 0.30f + i * u * 0.65f
                    val x0 = side * u * 1.15f
                    val boltPath = Path().apply {
                        moveTo(x0, baseY)
                        lineTo(x0 + side * u * 0.48f, baseY - u * 0.28f)
                        lineTo(x0 + side * u * 0.24f, baseY - u * 0.55f)
                        lineTo(x0 + side * u * 0.72f, baseY - u * 0.85f)
                    }
                    scope.drawPath(
                        path = boltPath,
                        color = Color(0xFF00E5FF).copy(alpha = 0.90f * env),
                        style = Stroke(width = u * 0.11f, cap = StrokeCap.Round)
                    )
                }
            }
            HeroSkin.FLAME_PHOENIX -> {
                // Rising glowing ember sparks swirling past Flame Titan
                for (i in 0 until 6) {
                    val p = ((hp * 1.6f + i * 0.17f) % 1f)
                    val side = if (i % 2 == 0) -1f else 1f
                    val ex = side * u * (0.9f + sin(p * Math.PI * 2f + i).toFloat() * 0.75f)
                    val ey = hoverHeightPx * 0.35f - p * hoverHeightPx * 0.95f
                    val er = u * (0.20f * (1f - p * 0.5f))
                    scope.drawCircle(
                        color = Color(0xFFFFD54F).copy(alpha = (1f - p) * env),
                        radius = er,
                        center = Offset(ex, ey)
                    )
                }
            }
        }
    }

    private fun drawFourPointStar(scope: DrawScope, center: Offset, r: Float, color: Color) {
        val path = Path().apply {
            moveTo(center.x, center.y - r)
            lineTo(center.x + r * 0.28f, center.y - r * 0.28f)
            lineTo(center.x + r, center.y)
            lineTo(center.x + r * 0.28f, center.y + r * 0.28f)
            lineTo(center.x, center.y + r)
            lineTo(center.x - r * 0.28f, center.y + r * 0.28f)
            lineTo(center.x - r, center.y)
            lineTo(center.x - r * 0.28f, center.y - r * 0.28f)
            close()
        }
        scope.drawPath(path, color = color)
        scope.drawCircle(Color.White.copy(alpha = color.alpha * 0.9f), radius = r * 0.24f, center = center)
    }
}
