package com.example.game.engine

import com.example.game.model.CrashType
import com.example.game.model.HeroFlightState
import com.example.game.model.HeroPoseState
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class HeroAnimationController {

    private var animTime = 0f
    private var impactTimer = 0f
    private var impactDuration = 0.24f
    private var hypeTimer = 0f
    private val hypeDuration = 2.15f
    private var punchAlternator = false
    private var punchSide = 1f

    // 0f = upright hover, 0.33 = turn1 (forward tuck), 0.66 = turn2 (rear extend), 1f = full dive
    private var rawTransition = 0f
    private var diveWeight = 0f
    private var strikeWeight = 0f
    private var maxDiveWeight = 0f

    private var armSpread = 0.52f
    private var armReach = 0.86f
    private var leftPunch = 0f
    private var rightPunch = 0f
    private var legSpread = 0.34f
    private var legTrailBend = 0.25f
    private var squashX = 1f
    private var squashY = 1f
    private var capeStretch = 1f
    private var capeFlutterAmp = 1f
    private var capeFlare = 0.9f
    private var auraIntensity = 0f
    private var glowRadius = 1f
    private var speedLineIntensity = 0.3f
    private var impactFlash = 0f

    fun reset() {
        animTime = 0f
        impactTimer = 0f
        hypeTimer = 0f
        rawTransition = 0f
        diveWeight = 0f
        strikeWeight = 0f
        maxDiveWeight = 0f
        armSpread = 0.52f
        armReach = 0.86f
        leftPunch = 0f
        rightPunch = 0f
        legSpread = 0.34f
        legTrailBend = 0.25f
        squashX = 1f
        squashY = 1f
        capeStretch = 1f
        capeFlutterAmp = 1f
        capeFlare = 0.9f
        auraIntensity = 0f
        glowRadius = 1f
        speedLineIntensity = 0.3f
        impactFlash = 0f
    }

    fun triggerImpact(isSuper: Boolean) {
        impactDuration = if (isSuper) 0.20f else 0.26f
        impactTimer = impactDuration
        punchAlternator = !punchAlternator
        punchSide = if (punchAlternator) 1f else -1f
        squashX = if (isSuper) 1.08f else 1.11f
        squashY = if (isSuper) 0.92f else 0.89f
        impactFlash = 1f
        capeFlare = 1.1f
        strikeWeight = 1f
    }

    fun triggerHypeReaction() {
        hypeTimer = hypeDuration
    }

    fun update(
        dt: Float,
        isPressingScreen: Boolean,
        isHighSpeedDive: Boolean,
        isSupercharged: Boolean,
        isVictory: Boolean,
        isDefeated: Boolean,
        approachingBreakableFactor: Float,
        towerAngularVelocity: Float,
        isMaxSpeedDive: Boolean = false,
        crashType: CrashType = CrashType.NONE,
        crashProgress: Float = 0f
    ): HeroPoseState {
        animTime += dt
        if (impactTimer > 0f) {
            impactTimer = (impactTimer - dt).coerceAtLeast(0f)
        }
        if (isPressingScreen || isDefeated || isVictory) {
            hypeTimer = 0f
        } else if (hypeTimer > 0f) {
            hypeTimer = (hypeTimer - dt).coerceAtLeast(0f)
        }
        val hypeProgress = if (hypeTimer > 0f) (1f - (hypeTimer / hypeDuration)).coerceIn(0f, 1f) else 0f
        impactFlash = (impactFlash - dt * 5.2f).coerceAtLeast(0f)

        val currentFlightState = when {
            isDefeated -> HeroFlightState.DEFEATED
            isVictory -> HeroFlightState.VICTORY
            !isPressingScreen -> HeroFlightState.NORMAL_FLYING
            isSupercharged -> HeroFlightState.SMASH_COMBO
            impactTimer > 0f -> HeroFlightState.IMPACT
            isHighSpeedDive -> HeroFlightState.HIGH_SPEED_DIVING
            else -> HeroFlightState.HIGH_SPEED_DIVING
        }

        // Smooth, clearly readable 4-keyframe sprite flip transition (~0.40s between hover and dive)
        val targetTransition = if (isPressingScreen && !isVictory && !isDefeated) 1f else 0f
        val transitionSpeed = if (isDefeated) 5.5f else 2.5f
        rawTransition = if (rawTransition < targetTransition) {
            (rawTransition + transitionSpeed * dt).coerceAtMost(targetTransition)
        } else {
            (rawTransition - transitionSpeed * dt).coerceAtLeast(targetTransition)
        }
        val midFlip = sin(rawTransition * PI.toFloat()).coerceIn(0f, 1f)

        val prep = approachingBreakableFactor.coerceIn(0f, 1f)
        val targetDiveW: Float
        val targetStrikeW: Float
        val targetMaxDiveW = if (isPressingScreen && !isVictory && !isDefeated && (isMaxSpeedDive || isSupercharged)) {
            1f
        } else {
            0f
        }
        when {
            !isPressingScreen || isVictory || isDefeated -> {
                targetDiveW = 0f
                targetStrikeW = 0f
            }
            currentFlightState == HeroFlightState.IMPACT -> {
                targetDiveW = 0.08f
                targetStrikeW = 0.92f
            }
            currentFlightState == HeroFlightState.SMASH_COMBO -> {
                targetDiveW = if (impactTimer > 0f) 0.25f else 0.85f
                targetStrikeW = if (impactTimer > 0f) 0.75f else 0.15f
            }
            else -> {
                targetDiveW = 1f - prep * 0.55f
                targetStrikeW = prep * 0.55f
            }
        }

        val targetSquashX: Float
        val targetSquashY: Float
        val targetCapeStretch: Float
        val targetCapeFlutter: Float
        val targetCapeFlare: Float
        val targetAura: Float
        val targetGlow: Float
        val targetSpeedLines: Float

        when {
            isDefeated -> {
                targetSquashX = 1.05f
                targetSquashY = 0.95f
                targetCapeStretch = 0.9f
                targetCapeFlutter = 0.5f
                targetCapeFlare = 1.0f
                targetAura = 0f
                targetGlow = 0.6f
                targetSpeedLines = 0f
            }
            isVictory || !isPressingScreen -> {
                val hypeEnv = if (hypeTimer > 0f) sin(hypeProgress * PI.toFloat()).coerceIn(0f, 1f) else 0f
                val hypeWave = if (hypeTimer > 0f) sin(hypeProgress * PI.toFloat() * 4f) * hypeEnv else 0f
                targetSquashX = 1f + hypeWave * 0.03f
                targetSquashY = 1f - hypeWave * 0.025f
                targetCapeStretch = 0.95f + hypeEnv * 0.12f
                targetCapeFlutter = 0.75f + hypeEnv * 0.55f
                targetCapeFlare = 1.0f + hypeEnv * 0.10f
                targetAura = 0.22f + hypeEnv * 0.55f
                targetGlow = 1.1f + hypeEnv * 0.45f
                targetSpeedLines = 0.16f + hypeEnv * 0.24f
            }
            currentFlightState == HeroFlightState.SMASH_COMBO -> {
                targetSquashX = 0.98f + 0.02f * sin(animTime * 18f)
                targetSquashY = 1.02f - 0.02f * sin(animTime * 18f)
                targetCapeStretch = 1.15f
                targetCapeFlutter = 1.5f
                targetCapeFlare = 1.08f
                targetAura = 1f
                targetGlow = 1.75f
                targetSpeedLines = 1f
            }
            currentFlightState == HeroFlightState.IMPACT -> {
                val p = 1f - (impactTimer / impactDuration)
                targetSquashX = 1f + 0.07f * (1f - p)
                targetSquashY = 1f - 0.06f * (1f - p)
                targetCapeStretch = 1.04f
                targetCapeFlutter = 1.25f
                targetCapeFlare = 1.05f
                targetAura = if (isSupercharged) 1f else 0.42f
                targetGlow = 1.45f
                targetSpeedLines = 0.72f
            }
            else -> {
                targetSquashX = 1f
                targetSquashY = 1f
                targetCapeStretch = 1.05f
                targetCapeFlutter = 1.25f
                targetCapeFlare = 1.0f
                targetAura = 0.28f
                targetGlow = 1.32f
                targetSpeedLines = 0.85f
            }
        }

        val fastLerp = 1f - exp(-28f * dt)
        val medLerp = 1f - exp(-14f * dt)
        val slowLerp = 1f - exp(-8f * dt)

        diveWeight += (targetDiveW - diveWeight) * fastLerp
        strikeWeight += (targetStrikeW - strikeWeight) * fastLerp
        maxDiveWeight += (targetMaxDiveW - maxDiveWeight) * medLerp

        squashX += (targetSquashX - squashX) * fastLerp
        squashY += (targetSquashY - squashY) * fastLerp
        capeStretch += (targetCapeStretch - capeStretch) * medLerp
        capeFlutterAmp += (targetCapeFlutter - capeFlutterAmp) * medLerp
        capeFlare += (targetCapeFlare - capeFlare) * medLerp
        auraIntensity += (targetAura - auraIntensity) * slowLerp
        glowRadius += (targetGlow - glowRadius) * medLerp
        speedLineIntensity += (targetSpeedLines - speedLineIntensity) * medLerp

        val cp = crashProgress.coerceIn(0f, 1f)
        val activeCrashType = if (isDefeated) crashType else CrashType.NONE
        val crashRollDeg = when (activeCrashType) {
            CrashType.WALL -> {
                if (cp < 0.16f) {
                    sin(cp * 42f) * 5f
                } else {
                    val rp = ((cp - 0.16f) / 0.84f).coerceIn(0f, 1f)
                    sin(rp * PI.toFloat() * 2.5f) * (13f * (1f - rp * 0.45f))
                }
            }
            CrashType.BOSS -> {
                if (cp < 0.14f) {
                    sin(cp * 48f) * 8f
                } else {
                    val rp = ((cp - 0.14f) / 0.86f).coerceIn(0f, 1f)
                    -18f * sin(rp * PI.toFloat()) + sin(rp * 18f) * (7f * (1f - rp * 0.35f))
                }
            }
            CrashType.NONE -> 0f
        }
        val crashSquashX = when (activeCrashType) {
            CrashType.WALL -> if (cp < 0.24f) 1.34f - cp * 0.8f else squashX
            CrashType.BOSS -> if (cp < 0.20f) 1.30f - cp * 0.6f else squashX
            CrashType.NONE -> squashX
        }
        val crashSquashY = when (activeCrashType) {
            CrashType.WALL -> if (cp < 0.24f) 0.68f + cp * 0.8f else squashY
            CrashType.BOSS -> if (cp < 0.20f) 0.72f + cp * 0.6f else squashY
            CrashType.NONE -> squashY
        }
        val crashKnockX = when (activeCrashType) {
            CrashType.WALL -> sin(cp * PI.toFloat() * 3f) * 0.14f * (1f - cp * 0.5f)
            CrashType.BOSS -> sin(cp * PI.toFloat()) * 0.62f
            CrashType.NONE -> 0f
        }
        val crashBodyBob = when (activeCrashType) {
            CrashType.WALL -> if (cp < 0.20f) 0.18f * (1f - cp / 0.20f) else -0.22f * sin(((cp - 0.20f) / 0.80f) * PI.toFloat())
            CrashType.BOSS -> if (cp < 0.16f) 0.20f else -0.35f * sin(((cp - 0.16f) / 0.84f) * PI.toFloat())
            CrashType.NONE -> 0f
        }

        val baseBob = when {
            isDefeated -> crashBodyBob
            !isPressingScreen -> sin(animTime * 3.8f) * 0.12f
            currentFlightState == HeroFlightState.IMPACT -> (impactTimer / impactDuration) * 0.07f
            else -> sin(animTime * 15f) * 0.014f
        }
        val hypeBounce = if (hypeTimer > 0f && !isDefeated && !isPressingScreen) {
            // Single crisp crouch-to-hover settle synced to the quick 0.95s battle-ready pose
            sin(hypeProgress * PI.toFloat()) * 0.06f
        } else {
            0f
        }
        val hypeTiltDeg = 0f
        val flipArcBob = if (isDefeated) 0f else -0.10f * midFlip
        val bodyBob = baseBob * (1f - midFlip * 0.5f) + flipArcBob + hypeBounce

        val hoverWeight = (1f - rawTransition).coerceIn(0f, 1f)

        return HeroPoseState(
            flightState = currentFlightState,
            animTime = animTime,
            hoverWeight = hoverWeight,
            diveWeight = (diveWeight * rawTransition).coerceIn(0f, 1f),
            strikeWeight = (strikeWeight * rawTransition).coerceIn(0f, 1f),
            maxDiveWeight = (maxDiveWeight * rawTransition).coerceIn(0f, 1f),
            transitionProgress = rawTransition,
            transitionBurst = midFlip,
            punchSide = punchSide,
            armSpread = armSpread,
            armReach = armReach,
            leftPunch = leftPunch,
            rightPunch = rightPunch,
            legSpread = legSpread,
            legKickPhase = animTime * 7f,
            legTrailBend = legTrailBend,
            squashX = crashSquashX,
            squashY = crashSquashY,
            torsoRollDeg = crashRollDeg + hypeTiltDeg,
            bodyBobOffset = bodyBob,
            headTiltDeg = 0f,
            capeWavePhase = animTime * (if (isPressingScreen) 14f else 6.5f),
            capeStretch = capeStretch,
            capeFlutterAmp = capeFlutterAmp,
            capeFlare = capeFlare,
            auraIntensity = auraIntensity,
            glowRadius = glowRadius,
            speedLineIntensity = (speedLineIntensity + midFlip * 0.40f).coerceIn(0f, 1f),
            impactFlash = if (activeCrashType != CrashType.NONE && cp < 0.35f) (1f - cp / 0.35f) else impactFlash,
            crashType = activeCrashType,
            crashProgress = cp,
            crashKnockX = crashKnockX,
            hypeProgress = hypeProgress
        )
    }
}
