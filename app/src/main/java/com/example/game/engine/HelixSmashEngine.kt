package com.example.game.engine

import androidx.compose.ui.graphics.Color
import com.example.game.model.BackdropTheme
import com.example.game.model.BarrierOccupantKind
import com.example.game.model.CrashType
import com.example.game.model.DebrisParticle
import com.example.game.model.FallingVillain
import com.example.game.model.FloatingPopup
import com.example.game.model.FlyingCoin
import com.example.game.model.GamePhase
import com.example.game.model.HeroSkin
import com.example.game.model.LevelPalette
import com.example.game.model.PlatformRing
import com.example.game.model.SegmentType
import com.example.game.model.ShockwaveEffect
import com.example.game.model.SpeedLine
import com.example.game.model.StageTheme
import com.example.game.model.WorldRenderSnapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class IntroAudioTrigger {
    NONE,
    VILLAIN_LAUGH,
    CIVILIAN_CRY
}

data class EngineStepEvents(
    val smashedBreakable: Boolean = false,
    val smashedSuper: Boolean = false,
    val laserSmashed: Boolean = false,
    val superAbilityTriggered: Boolean = false,
    val passedGap: Boolean = false,
    val activatedSuperCombo: Boolean = false,
    val crashStarted: Boolean = false,
    val crashed: Boolean = false,
    val crashedByBoss: Boolean = false,
    val levelCompleted: Boolean = false,
    val finalBlow: Boolean = false,
    val rescueHit: Boolean = false,
    val introAudioTrigger: IntroAudioTrigger = IntroAudioTrigger.NONE,
    val heroIntroCallout: Boolean = false,
    val scoreDelta: Int = 0,
    val diamondsDelta: Int = 0,
    val coinsDelta: Int = 0,
    val coinsCollected: Int = 0,
    val combo: Int = 0,
    val superchargeTarget: Int = 3,
    val superchargeFraction: Float = 0f,
    val superchargeRemaining: Int = 0,
    val superchargeMax: Int = 7,
    val isSupercharged: Boolean = false,
    val progress: Float = 0f
)

class HelixSmashEngine {

    companion object {
        const val SUPERCHARGE_BASE_CHARGES = 7
        private const val CLASSIC_LASER_RANGE_WORLD = 1.68f
        private const val EMP_RANGE_WORLD = 2.70f
        private const val PHOENIX_INFERNO_RANGE_WORLD = 2.05f
        private const val MAX_DEBRIS_PARTICLES = 36
    }

    private var level = 1
    private var stageTheme = StageTheme.SUPERVILLAINS
    private var backdropTheme = BackdropTheme.SKY_CITY
    private var barrierShape = com.example.game.model.BarrierShape.CIRCLE
    private var heroSkin = HeroSkin.CLASSIC_BLUE
    private var heroPowerTiers: Map<HeroSkin, Int> = emptyMap()
    private var palette: LevelPalette = LevelGenerator.paletteForLevel(1)
    private var rings: MutableList<PlatformRing> = mutableListOf()
    private val debris: MutableList<DebrisParticle> = mutableListOf()
    private val fallingVillains: MutableList<FallingVillain> = mutableListOf()
    private val flyingCoins: MutableList<FlyingCoin> = mutableListOf()
    private val shockwaves: MutableList<ShockwaveEffect> = mutableListOf()
    private val speedLines: MutableList<SpeedLine> = mutableListOf()
    private val popups: MutableList<FloatingPopup> = mutableListOf()

    private val heroAnimator = HeroAnimationController()
    private val rng = Random(2026)

    private var heroWorldY = 0f
    private var cameraWorldY = 0f
    private var diveSpeed = 3.2f
    private var towerAngleDeg = 0f
    private var angularVelocity = 0f
    private var screenShake = 0f
    private var scrollBgDistance = 0f
    private var frameTick = 0L

    private var combo = 0
    private var superchargeThreshold = 3
    private var gapStreak = 0
    private var superchargeCharges = 0
    private var superchargeMaxCharges = SUPERCHARGE_BASE_CHARGES
    private var hitstopTimer = 0f
    private var finalRingY = 20f
    private var pendingLevelComplete = false
    private var pendingRescueComplete = false
    private var pendingHeroCelebrate = true
    private var finishDelayTimer = 0f

    private var pendingCrash = false
    private var crashDelayTimer = 0f
    private var crashDuration = 0.70f
    private var crashType = CrashType.NONE
    private var crashImpactWorldY = 0f
    private var crashedByBossPending = false

    private var laserActive = false
    private var laserTargetWorldY = 0f
    private var laserHitPulse = 0f
    private var heroSuperAbilityActive = false
    private var abilityTargetWorldY = 0f
    private var abilityPulse = 0f
    private val phoenixBurnedRingIds = mutableSetOf<Int>()

    private var introPanActive = false
    private var introPanTimer = 0f
    private var introAudioPending = false
    private var fastSkipToHero = false
    private var popupSideSign = 1f

    fun skipIntroToHero() {
        if (introPanActive || introAudioPending) {
            introPanActive = false
            introAudioPending = false
            val targetCamY = heroWorldY + 1.15f
            if (kotlin.math.abs(cameraWorldY - targetCamY) > 5.5f) {
                cameraWorldY = targetCamY + if (cameraWorldY > targetCamY) 2.8f else -2.8f
            }
            fastSkipToHero = true
            popups.removeAll { it.text == "MWAHAHA!" || it.text == "HELP!" }
        }
    }

    init {
        initSpeedLines()
        loadLevel(1)
    }

    private fun initSpeedLines() {
        speedLines.clear()
        repeat(20) {
            speedLines.add(
                SpeedLine(
                    xOffset = (rng.nextFloat() * 2f - 1f),
                    yNorm = rng.nextFloat(),
                    length = 0.08f + rng.nextFloat() * 0.14f,
                    speed = 1.4f + rng.nextFloat() * 1.6f,
                    alpha = 0.25f + rng.nextFloat() * 0.55f,
                    isGold = it % 4 == 0
                )
            )
        }
    }

    fun setHeroSkin(skin: HeroSkin) {
        heroSkin = skin
    }

    fun setHeroPowerTiers(tiers: Map<HeroSkin, Int>) {
        heroPowerTiers = tiers
    }

    private fun currentSuperMaxCharges(): Int {
        val tier = (heroPowerTiers[heroSkin] ?: 0).coerceIn(0, 5)
        return SUPERCHARGE_BASE_CHARGES + tier
    }

    private fun currentSuperFraction(): Float =
        if (superchargeCharges <= 0 || superchargeMaxCharges <= 0) 0f
        else (superchargeCharges.toFloat() / superchargeMaxCharges.toFloat()).coerceIn(0f, 1f)

    private fun consumeSuperchargeUse() {
        if (superchargeCharges <= 0) return
        superchargeCharges = (superchargeCharges - 1).coerceAtLeast(0)
        if (superchargeCharges == 0 && combo >= superchargeThreshold) {
            combo = 0
            gapStreak = 0
        }
    }

    fun startIntroShowcase() {
        val hasVillain = rings.any { r -> r.villains.any { !it.kind.isRescueTarget } }
        val hasRescueTarget = rings.any { r -> r.villains.any { it.kind.isRescueTarget } }
        val hasTargetCharacter = stageTheme != StageTheme.GOLD_BONUS
        introPanActive = hasTargetCharacter
        introPanTimer = 0f
        introAudioPending = hasVillain || hasRescueTarget
        fastSkipToHero = false
        cameraWorldY = if (introPanActive) {
            (finalRingY - 1.25f).coerceAtLeast(0.85f)
        } else {
            0.85f
        }
    }

    fun loadLevel(newLevel: Int) {
        level = newLevel.coerceAtLeast(1)
        stageTheme = LevelGenerator.themeForLevel(level)
        backdropTheme = LevelGenerator.backdropForLevel(level)
        barrierShape = LevelGenerator.shapeForLevel(level)
        palette = LevelGenerator.paletteForLevel(level)
        rings = LevelGenerator.generateTower(level).toMutableList()
        val playableRingCount = (rings.size - 1).coerceAtLeast(1)
        superchargeThreshold = when {
            level == 1 -> (playableRingCount - LevelGenerator.TUTORIAL_SUPERCHARGE_FINAL_SLABS).coerceAtLeast(4)
            LevelGenerator.isPetRescueLevel(level) -> LevelGenerator.PET_RESCUE_SUPERCHARGE_THRESHOLD
            else -> LevelGenerator.superchargeThresholdForRings(playableRingCount)
        }
        finalRingY = rings.lastOrNull()?.worldY ?: 24f

        debris.clear()
        fallingVillains.clear()
        flyingCoins.clear()
        shockwaves.clear()
        popups.clear()

        heroWorldY = 0f
        diveSpeed = baseSpeedForLevel(level)
        towerAngleDeg = 0f
        angularVelocity = 0f
        screenShake = 0f
        combo = 0
        gapStreak = 0
        superchargeMaxCharges = currentSuperMaxCharges()
        superchargeCharges = 0
        hitstopTimer = 0f
        pendingLevelComplete = false
        pendingRescueComplete = false
        pendingHeroCelebrate = true
        finishDelayTimer = 0f
        pendingCrash = false
        crashDelayTimer = 0f
        crashType = CrashType.NONE
        crashImpactWorldY = 0f
        crashedByBossPending = false
        laserActive = false
        laserTargetWorldY = 0f
        laserHitPulse = 0f
        heroSuperAbilityActive = false
        abilityTargetWorldY = 0f
        abilityPulse = 0f
        phoenixBurnedRingIds.clear()
        heroAnimator.reset()
        startIntroShowcase()
    }

    private fun baseSpeedForLevel(lvl: Int): Float =
        (3.15f + (lvl - 1) * 0.14f).coerceAtMost(5.2f)

    private fun autoRotationSpeedForLevel(lvl: Int): Float =
        (82f + (lvl - 1) * 7.5f).coerceAtMost(145f)

    fun onHorizontalDrag(deltaXPx: Float, viewportWidthPx: Float) {
        if (viewportWidthPx <= 1f) return
        val degPerPx = 290f / viewportWidthPx
        val deltaDeg = deltaXPx * degPerPx
        towerAngleDeg = normalizeDeg(towerAngleDeg + deltaDeg)
        angularVelocity = (deltaDeg / 0.016f).coerceIn(-760f, 760f)
    }

    fun step(
        dtRaw: Float,
        phase: GamePhase,
        isPressingScreen: Boolean = true
    ): Pair<WorldRenderSnapshot, EngineStepEvents> {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        frameTick++

        var smashedBreakable = false
        var smashedSuper = false
        var laserSmashed = false
        var superAbilityTriggered = false
        var passedGap = false
        var activatedSuper = false
        var crashStarted = false
        var crashed = false
        var crashedByBoss = false
        var completed = false
        var finalBlow = false
        var rescueHit = false
        var scoreDelta = 0
        var diamondsDelta = 0
        var coinsDelta = 0
        var coinsCollected = 0

        val autoSpinDegPerSec = autoRotationSpeedForLevel(level)

        if (phase == GamePhase.READY) {
            laserActive = false
            heroSuperAbilityActive = false
            var introTrigger = IntroAudioTrigger.NONE
            var heroCallout = false
            if (introPanActive) {
                val hasVillain = rings.any { r -> r.villains.any { !it.kind.isRescueTarget } }
                val hasRescueTarget = rings.any { r -> r.villains.any { it.kind.isRescueTarget } }
                if (introAudioPending) {
                    introAudioPending = false
                    introTrigger = when {
                        stageTheme == StageTheme.BANK_HEIST && hasRescueTarget -> IntroAudioTrigger.CIVILIAN_CRY
                        stageTheme == StageTheme.SUPERVILLAINS && hasVillain -> IntroAudioTrigger.VILLAIN_LAUGH
                        else -> IntroAudioTrigger.NONE
                    }
                    when (introTrigger) {
                        IntroAudioTrigger.VILLAIN_LAUGH -> popups.add(
                            FloatingPopup(
                                xOffset = 0f,
                                yWorld = finalRingY - 1.35f,
                                text = "MWAHAHA!",
                                color = Color(0xFFFF4D6D),
                                age = 0f,
                                maxAge = 2.35f
                            )
                        )
                        IntroAudioTrigger.CIVILIAN_CRY -> popups.add(
                            FloatingPopup(
                                xOffset = 0f,
                                yWorld = finalRingY - 1.15f,
                                text = when (rings.lastOrNull()?.villains
                                    ?.firstOrNull { it.kind.isRescueTarget }?.kind) {
                                    BarrierOccupantKind.RESCUE_KITTEN -> "MEOW!"
                                    else -> "HELP!"
                                },
                                color = Color(0xFFFF82B2),
                                age = 0f,
                                maxAge = 2.35f
                            )
                        )
                        IntroAudioTrigger.NONE -> Unit
                    }
                }
                introPanTimer += dt
                val holdSec = if (hasVillain || hasRescueTarget) 1.55f else 0.35f
                val bottomCamY = (finalRingY - 1.25f).coerceAtLeast(0.85f)
                val topCamY = 0.85f
                val travelDist = kotlin.math.abs(bottomCamY - topCamY)
                val panSec = (1.85f + travelDist * 0.042f).coerceIn(2.0f, 3.4f)
                var panSpinFactor = 1f
                if (introPanTimer <= holdSec) {
                    cameraWorldY = bottomCamY
                } else {
                    val rawT = ((introPanTimer - holdSec) / panSec).coerceIn(0f, 1f)
                    // Quintic smootherstep: zero acceleration jerk at start and end, eye-friendly glide
                    val smoothT = rawT * rawT * rawT * (rawT * (rawT * 6f - 15f) + 10f)
                    cameraWorldY = bottomCamY + (topCamY - bottomCamY) * smoothT
                    // Gently calm tower spin during peak vertical camera travel to avoid eye strain
                    val midBell = sin(rawT * PI.toFloat())
                    panSpinFactor = 1f - 0.38f * midBell
                    if (rawT >= 1f) {
                        introPanActive = false
                        heroCallout = true
                        heroAnimator.triggerHypeReaction()
                    }
                }
                val effectiveSpin = autoSpinDegPerSec * panSpinFactor
                val pose = heroAnimator.update(
                    dt = dt,
                    isPressingScreen = false,
                    isHighSpeedDive = false,
                    isSupercharged = false,
                    isVictory = false,
                    isDefeated = false,
                    approachingBreakableFactor = 0f,
                    towerAngularVelocity = effectiveSpin
                )
                towerAngleDeg = normalizeDeg(towerAngleDeg + effectiveSpin * dt)
                scrollBgDistance += 0.32f * dt
                updatePopups(dt)
                updateSpeedLines(dt, 0.14f, false)

                return snapshot(pose) to EngineStepEvents(
                    introAudioTrigger = introTrigger,
                    heroIntroCallout = heroCallout,
                    superchargeTarget = superchargeThreshold,
                    progress = 0f
                )
            }
            val pose = heroAnimator.update(
                dt = dt,
                isPressingScreen = false,
                isHighSpeedDive = false,
                isSupercharged = false,
                isVictory = false,
                isDefeated = false,
                approachingBreakableFactor = 0f,
                towerAngularVelocity = autoSpinDegPerSec
            )
            towerAngleDeg = normalizeDeg(towerAngleDeg + autoSpinDegPerSec * dt)
            scrollBgDistance += 0.32f * dt
            updatePopups(dt)
            updateSpeedLines(dt, 0.14f, false)

            return snapshot(pose) to EngineStepEvents(
                introAudioTrigger = introTrigger,
                heroIntroCallout = heroCallout,
                superchargeTarget = superchargeThreshold,
                progress = 0f
            )
        }

        if (phase == GamePhase.PAUSED) {
            val hasSuper = superchargeCharges > 0
            val pose = heroAnimator.update(
                dt = 0f,
                isPressingScreen = isPressingScreen,
                isHighSpeedDive = gapStreak >= 2,
                isSupercharged = hasSuper,
                isVictory = false,
                isDefeated = false,
                approachingBreakableFactor = 0f,
                towerAngularVelocity = 0f
            )
            return snapshot(pose) to EngineStepEvents(
                combo = combo,
                superchargeTarget = superchargeThreshold,
                superchargeFraction = currentSuperFraction(),
                superchargeRemaining = superchargeCharges,
                superchargeMax = superchargeMaxCharges,
                isSupercharged = hasSuper,
                progress = (heroWorldY / finalRingY).coerceIn(0f, 1f)
            )
        }

        if (phase == GamePhase.LEVEL_COMPLETE || phase == GamePhase.CRASHED) {
            laserActive = false
            heroSuperAbilityActive = false
            updateParticles(dt)
            updateFallingVillains(dt)
            updateFlyingCoins(dt)
            updateShockwaves(dt)
            updatePopups(dt)
            screenShake = (screenShake - dt * 2.6f).coerceAtLeast(0f)
            val isDefeatedPhase = phase == GamePhase.CRASHED
            val finalCrashType = if (isDefeatedPhase) crashType else CrashType.NONE
            val pose = heroAnimator.update(
                dt = dt,
                isPressingScreen = false,
                isHighSpeedDive = false,
                isSupercharged = phase == GamePhase.LEVEL_COMPLETE,
                isVictory = phase == GamePhase.LEVEL_COMPLETE,
                isDefeated = isDefeatedPhase,
                approachingBreakableFactor = 0f,
                towerAngularVelocity = 0f,
                crashType = finalCrashType,
                crashProgress = if (isDefeatedPhase) 1f else 0f
            )
            return snapshot(pose) to EngineStepEvents(
                combo = combo,
                superchargeTarget = superchargeThreshold,
                isSupercharged = false,
                progress = (heroWorldY / finalRingY).coerceIn(0f, 1f)
            )
        }

        // === PLAYING STATE ===
        if (introPanActive || introAudioPending) {
            skipIntroToHero()
        }
        if (pendingCrash) {
            laserActive = false
            heroSuperAbilityActive = false
            crashDelayTimer = (crashDelayTimer - dt).coerceAtLeast(0f)
            val cp = (1f - (crashDelayTimer / crashDuration)).coerceIn(0f, 1f)
            val recoilAmp = if (crashType == CrashType.BOSS) 1.12f else 0.72f
            val recoilPhase = ((cp - 0.08f) / 0.45f).coerceIn(0f, 1f)
            heroWorldY = (crashImpactWorldY - sin(recoilPhase * PI.toFloat() * 0.78f) * recoilAmp).coerceAtLeast(0f)
            val targetCamY = heroWorldY + 1.15f
            cameraWorldY += (targetCamY - cameraWorldY) * (1f - exp(-6.8f * dt))
            screenShake = (screenShake - dt * 2.4f).coerceAtLeast(0f)
            updateParticles(dt)
            updateFallingVillains(dt)
            updateFlyingCoins(dt)
            updateShockwaves(dt)
            updatePopups(dt)
            updateSpeedLines(dt, 0.05f, false)

            if (crashDelayTimer <= 0f) {
                pendingCrash = false
                crashed = true
                crashedByBoss = crashedByBossPending
            }
            val pose = heroAnimator.update(
                dt = dt,
                isPressingScreen = false,
                isHighSpeedDive = false,
                isSupercharged = false,
                isVictory = false,
                isDefeated = true,
                approachingBreakableFactor = 0f,
                towerAngularVelocity = 0f,
                crashType = crashType,
                crashProgress = cp
            )
            return snapshot(pose, cp) to EngineStepEvents(
                crashed = crashed,
                crashedByBoss = crashedByBoss,
                combo = combo,
                superchargeTarget = superchargeThreshold,
                superchargeFraction = 0f,
                isSupercharged = false,
                progress = (heroWorldY / finalRingY).coerceIn(0f, 1f)
            )
        }

        towerAngleDeg = normalizeDeg(towerAngleDeg + autoSpinDegPerSec * dt)
        angularVelocity = autoSpinDegPerSec

        if (pendingLevelComplete) {
            laserActive = false
            heroSuperAbilityActive = false
            finishDelayTimer = (finishDelayTimer - dt).coerceAtLeast(0f)
            if (finishDelayTimer <= 0f) {
                pendingLevelComplete = false
                completed = true
            }
            screenShake = (screenShake - dt * 3.2f).coerceAtLeast(0f)
            updateParticles(dt)
            updateFallingVillains(dt)
            updateFlyingCoins(dt)
            updateShockwaves(dt)
            updatePopups(dt)
            updateSpeedLines(dt, 0.3f, true)
            val pose = heroAnimator.update(
                dt = dt,
                isPressingScreen = finishDelayTimer > 1.75f && !pendingRescueComplete,
                isHighSpeedDive = false,
                isSupercharged = pendingHeroCelebrate,
                isVictory = pendingHeroCelebrate && (finishDelayTimer <= 1.75f || completed),
                isDefeated = false,
                approachingBreakableFactor = 0f,
                towerAngularVelocity = autoSpinDegPerSec
            )
            return snapshot(pose) to EngineStepEvents(
                smashedSuper = false,
                levelCompleted = completed,
                combo = combo,
                superchargeTarget = superchargeThreshold,
                superchargeFraction = currentSuperFraction(),
                superchargeRemaining = superchargeCharges,
                superchargeMax = superchargeMaxCharges,
                isSupercharged = true,
                progress = 1f
            )
        }

        // When NOT pressing on the screen: hero hovers safely above the next platform.
        // Super Power is purely usage-based, so it stays 100% preserved while hovering!
        if (!isPressingScreen) {
            val hasRemainingSuper = superchargeCharges > 0
            if (!hasRemainingSuper) {
                combo = 0
                gapStreak = 0
            }
            laserActive = false
            laserHitPulse = 0f
            heroSuperAbilityActive = false
            abilityPulse = 0f

            val upcomingRing = rings.firstOrNull { !it.cleared }
            if (upcomingRing != null) {
                val safeHoverY = (upcomingRing.worldY - 0.85f).coerceAtLeast(0f)
                val hoverRate = if (heroWorldY < safeHoverY) 4.5f else 6.0f
                heroWorldY += (safeHoverY - heroWorldY) * (1f - exp(-hoverRate * dt))
            }
            val targetCamY = heroWorldY + 1.15f
            val camLerpRate = if (fastSkipToHero) 6.5f else 6.2f
            cameraWorldY += (targetCamY - cameraWorldY) * (1f - exp(-camLerpRate * dt))
            if (fastSkipToHero && kotlin.math.abs(cameraWorldY - targetCamY) < 0.04f) {
                cameraWorldY = targetCamY
                fastSkipToHero = false
            }
            scrollBgDistance += 0.35f * dt
            diveSpeed = baseSpeedForLevel(level) * 0.45f
            screenShake = (screenShake - dt * 3.2f).coerceAtLeast(0f)
            for (ring in rings) {
                if (ring.smashFlash > 0f) {
                    ring.smashFlash = (ring.smashFlash - dt * 4f).coerceAtLeast(0f)
                }
            }
            updateParticles(dt)
            updateFallingVillains(dt)
            updateFlyingCoins(dt)
            updateShockwaves(dt)
            updatePopups(dt)
            updateSpeedLines(dt, if (hasRemainingSuper) 0.42f else 0.22f, hasRemainingSuper)

            val pose = heroAnimator.update(
                dt = dt,
                isPressingScreen = false,
                isHighSpeedDive = false,
                isSupercharged = hasRemainingSuper,
                isVictory = false,
                isDefeated = false,
                approachingBreakableFactor = 0f,
                towerAngularVelocity = autoSpinDegPerSec
            )
            return snapshot(pose) to EngineStepEvents(
                combo = if (hasRemainingSuper) combo else 0,
                superchargeTarget = superchargeThreshold,
                superchargeFraction = currentSuperFraction(),
                superchargeRemaining = superchargeCharges,
                superchargeMax = superchargeMaxCharges,
                isSupercharged = hasRemainingSuper,
                progress = (heroWorldY / finalRingY).coerceIn(0f, 1f)
            )
        }

        // Super Power is strictly usage-based: NEVER drains with time (dt), only when smashing a barrier!
        val isSupercharged = superchargeCharges > 0

        val effectiveMoveDt = if (hitstopTimer > 0f) {
            hitstopTimer = (hitstopTimer - dt).coerceAtLeast(0f)
            dt * 0.25f
        } else {
            dt
        }

        val baseSpeed = baseSpeedForLevel(level)
        val targetSpeed = when {
            isSupercharged && heroSkin == HeroSkin.BALD_PUNCH -> baseSpeed * 1.72f
            isSupercharged && heroSkin == HeroSkin.FLAME_PHOENIX -> baseSpeed * 1.68f
            isSupercharged -> baseSpeed * 1.62f
            gapStreak >= 3 -> baseSpeed * 1.52f
            combo >= 3 -> baseSpeed * 1.46f
            combo == 2 || gapStreak == 2 -> baseSpeed * 1.32f
            else -> baseSpeed
        }
        diveSpeed += (targetSpeed - diveSpeed) * (1f - exp(-6f * dt))

        val prevY = heroWorldY
        heroWorldY += diveSpeed * effectiveMoveDt
        scrollBgDistance += diveSpeed * effectiveMoveDt

        val targetCamY = heroWorldY + 1.15f
        val camRate = if (fastSkipToHero) 6.8f else 8.2f
        cameraWorldY += (targetCamY - cameraWorldY) * (1f - exp(-camRate * dt))
        if (fastSkipToHero && kotlin.math.abs(cameraWorldY - targetCamY) < 0.04f) {
            cameraWorldY = targetCamY
            fastSkipToHero = false
        }

        laserHitPulse = (laserHitPulse - dt * 5.2f).coerceAtLeast(0f)
        abilityPulse = (abilityPulse - dt * 4.5f).coerceAtLeast(0f)

        val nextBeforeAbilities = rings.firstOrNull { !it.cleared && it.worldY >= heroWorldY - 0.05f }
        val approachingRescueOnly = nextBeforeAbilities != null &&
            nextBeforeAbilities.isFinish &&
            nextBeforeAbilities.villains.any { it.kind.isRescueTarget }

        if (isSupercharged && !approachingRescueOnly) {
            heroSuperAbilityActive = true
            val upcomingRing = nextBeforeAbilities
            when (heroSkin) {
                HeroSkin.CLASSIC_BLUE -> {
                    laserActive = true
                    laserTargetWorldY = if (upcomingRing != null) {
                        minOf(heroWorldY + CLASSIC_LASER_RANGE_WORLD, upcomingRing.worldY)
                    } else {
                        heroWorldY + CLASSIC_LASER_RANGE_WORLD
                    }
                    abilityTargetWorldY = laserTargetWorldY
                    if (upcomingRing != null && !upcomingRing.isFinish && (upcomingRing.worldY - heroWorldY) <= CLASSIC_LASER_RANGE_WORLD) {
                        var blackBroken = 0
                        upcomingRing.segments.forEach { seg ->
                            if (!seg.destroyed && seg.type == SegmentType.DANGER) {
                                blackBroken++
                            }
                            if (seg.type != SegmentType.GAP) {
                                seg.destroyed = true
                            }
                        }
                        upcomingRing.cleared = true
                        upcomingRing.smashFlash = 1f
                        gapStreak = 0
                        combo++
                        consumeSuperchargeUse()
                        val knockedVillains = collapseVillainsOnDestroyedSegments(upcomingRing)
                        val collectedCoins = collectCoinsOnDestroyedSegments(upcomingRing, collectAll = false)
                        if (knockedVillains > 0) {
                            scoreDelta += knockedVillains * 25
                            coinsDelta += knockedVillains * 2
                        }
                        if (collectedCoins > 0) {
                            coinsDelta += collectedCoins
                            coinsCollected += collectedCoins
                            scoreDelta += collectedCoins * 15
                        }
                        val blackBonus = if (blackBroken > 0) 55 + blackBroken * 20 else 0
                        val pts = 40 * combo.coerceAtLeast(1) + blackBonus
                        scoreDelta += pts
                        diamondsDelta += if (blackBroken > 0) 3 else 2
                        smashedSuper = true
                        laserSmashed = true
                        laserTargetWorldY = upcomingRing.worldY
                        laserHitPulse = 1f
                        abilityTargetWorldY = upcomingRing.worldY
                        abilityPulse = 1f
                        screenShake = maxOf(screenShake, if (blackBroken > 0) 0.82f else 0.64f)
                        spawnExplosion(
                            upcomingRing.worldY,
                            palette.primaryTop,
                            palette.primarySide,
                            count = 9,
                            isSuper = true
                        )
                        showCombatPopup(
                            text = if (collectedCoins > 0) "LASER +$collectedCoins!" else "LASER +$pts!",
                            color = Color(0xFFFF6B6B),
                            yWorld = upcomingRing.worldY + 0.55f
                        )
                    }
                }
                HeroSkin.BALD_PUNCH -> {
                    laserActive = false
                    abilityTargetWorldY = upcomingRing?.worldY?.coerceAtMost(heroWorldY + 2.4f) ?: (heroWorldY + 1.9f)
                }
                HeroSkin.CYBER_NEON -> {
                    laserActive = false
                    val empRings = rings.filter {
                        !it.cleared && !it.isFinish && it.worldY >= heroWorldY && (it.worldY - heroWorldY) <= EMP_RANGE_WORLD
                    }
                    abilityTargetWorldY = empRings.firstOrNull()?.worldY ?: (heroWorldY + 1.85f)
                    for (empRing in empRings) {
                        var hackedCount = 0
                        empRing.segments.forEach { seg ->
                            if (!seg.destroyed && seg.type == SegmentType.DANGER) {
                                seg.type = SegmentType.BREAKABLE
                                seg.crackAmount = 0.65f
                                hackedCount++
                            }
                        }
                        if (hackedCount > 0) {
                            abilityTargetWorldY = empRing.worldY
                            abilityPulse = 1f
                            superAbilityTriggered = true
                            scoreDelta += hackedCount * 20
                            coinsDelta += hackedCount
                            spawnExplosion(
                                empRing.worldY,
                                palette.dangerHighlight,
                                palette.dangerSide,
                                count = 7,
                                isSuper = false
                            )
                            showCombatPopup(
                                text = "EMP HACK!",
                                color = Color(0xFF2EF2FF),
                                yWorld = empRing.worldY + 0.55f
                            )
                        }
                    }
                }
                HeroSkin.FLAME_PHOENIX -> {
                    laserActive = false
                    abilityTargetWorldY = upcomingRing?.worldY?.coerceAtMost(heroWorldY + PHOENIX_INFERNO_RANGE_WORLD)
                        ?: (heroWorldY + 1.75f)
                    if (upcomingRing != null &&
                        !upcomingRing.isFinish &&
                        (upcomingRing.worldY - heroWorldY) in 0.15f..PHOENIX_INFERNO_RANGE_WORLD &&
                        upcomingRing.index !in phoenixBurnedRingIds
                    ) {
                        phoenixBurnedRingIds.add(upcomingRing.index)
                        var burnedSegments = 0
                        upcomingRing.villains.filter { it.alive && !it.kind.isRescueTarget }.forEach { v ->
                            upcomingRing.segments.getOrNull(v.sectorIndex)?.let { seg ->
                                if (!seg.destroyed && seg.type != SegmentType.GAP) {
                                    seg.destroyed = true
                                    burnedSegments++
                                }
                            }
                        }
                        val extraToBurn = upcomingRing.segments.filter { !it.destroyed && it.type == SegmentType.BREAKABLE }.take(2)
                        extraToBurn.forEach { seg ->
                            seg.destroyed = true
                            burnedSegments++
                        }
                        val burnedVillains = collapseVillainsOnDestroyedSegments(upcomingRing)
                        val burnedCoins = collectCoinsOnDestroyedSegments(upcomingRing, collectAll = false)
                        if (burnedSegments > 0 || burnedVillains > 0) {
                            abilityTargetWorldY = upcomingRing.worldY
                            abilityPulse = 1f
                            superAbilityTriggered = true
                            upcomingRing.smashFlash = 0.85f
                            val pts = 45 + burnedVillains * 35 + burnedCoins * 15
                            scoreDelta += pts
                            diamondsDelta += 1
                            coinsDelta += burnedVillains * 2 + burnedCoins
                            coinsCollected += burnedCoins
                            spawnExplosion(
                                upcomingRing.worldY,
                                palette.primaryTop,
                                palette.primarySide,
                                count = 8,
                                isSuper = true
                            )
                            showCombatPopup(
                                text = "INFERNO +$pts!",
                                color = Color(0xFFFF9100),
                                yWorld = upcomingRing.worldY + 0.55f
                            )
                            if (upcomingRing.segments.none { !it.destroyed && it.type != SegmentType.GAP }) {
                                upcomingRing.cleared = true
                                consumeSuperchargeUse()
                            }
                        }
                    }
                }
            }
        } else {
            laserActive = false
            heroSuperAbilityActive = false
            if (approachingRescueOnly) {
                laserHitPulse = 0f
                abilityPulse = 0f
            }
        }

        var approachingBreakable = 0f

        val nextRing = rings.firstOrNull { !it.cleared && it.worldY >= prevY - 0.1f }
        if (nextRing != null) {
            val dist = nextRing.worldY - heroWorldY
            if (dist in 0f..0.75f) {
                val hitType = inspectFrontCollision(nextRing)
                val isRescueFinish = nextRing.isFinish && nextRing.villains.any { it.kind.isRescueTarget }
                if ((nextRing.isFinish && !isRescueFinish) ||
                    hitType == SegmentType.BREAKABLE ||
                    (isSupercharged && hitType == SegmentType.DANGER)
                ) {
                    approachingBreakable = (1f - (dist / 0.75f)).coerceIn(0f, 1f)
                }
            }
        }

        for (ring in rings) {
            if (ring.cleared) continue
            if (ring.worldY <= heroWorldY + 0.04f) {
                if (ring.isFinish) {
                    val hasRescueTarget = ring.villains.any { it.kind.isRescueTarget }
                    ring.cleared = true
                    when {
                        hasRescueTarget -> {
                            // Hero arrives at the white barrier and rescues the girl, boy, or pet! Keep platform intact for celebration.
                            var rescueLabel = "RESCUED!"
                            ring.villains.forEach { v ->
                                if (v.kind.isRescueTarget) {
                                    v.rescued = true
                                    rescueLabel = when (v.kind) {
                                        BarrierOccupantKind.RESCUE_PET -> "PUPPY SAVED!"
                                        BarrierOccupantKind.RESCUE_KITTEN -> "KITTEN SAVED!"
                                        else -> "RESCUED!"
                                    }
                                }
                            }
                            heroWorldY = ring.worldY - 0.65f
                            screenShake = 0.45f
                            scoreDelta += 150 + level * 20
                            diamondsDelta += 15 + (combo * 2)
                            coinsDelta += 25
                            spawnExplosion(
                                ring.worldY - 0.15f,
                                Color(0xFFFF82B2),
                                Color(0xFFFFD54F),
                                count = 12,
                                isSuper = true
                            )
                            popups.clear()
                            popups.add(
                                FloatingPopup(
                                    xOffset = 0f,
                                    yWorld = ring.worldY + 0.35f,
                                    text = rescueLabel,
                                    color = Color(0xFFFF82B2),
                                    age = 0f,
                                    maxAge = 1.25f
                                )
                            )
                            pendingLevelComplete = true
                            pendingRescueComplete = true
                            rescueHit = true
                            pendingHeroCelebrate = ring.villains.any { it.kind.isAnimalRescue }
                            finishDelayTimer = 2.25f
                            smashedSuper = false
                        }
                        stageTheme == StageTheme.GOLD_BONUS -> {
                            // Keep the white finish barrier intact while collecting all finish coins
                            val bonusCoins = collectCoinsOnDestroyedSegments(ring, collectAll = true) + 25
                            heroWorldY = ring.worldY - 0.65f
                            screenShake = 0.92f
                            scoreDelta += 150 + level * 20 + bonusCoins * 10
                            diamondsDelta += 12 + combo
                            coinsDelta += bonusCoins
                            spawnExplosion(
                                ring.worldY,
                                Color(0xFFFFE55C),
                                Color(0xFFFF9800),
                                count = 14,
                                isSuper = true
                            )
                            popups.clear()
                            popups.add(
                                FloatingPopup(
                                    xOffset = 0f,
                                    yWorld = ring.worldY + 0.35f,
                                    text = "JACKPOT +$bonusCoins!",
                                    color = Color(0xFFFFE04A),
                                    age = 0f,
                                    maxAge = 1.25f
                                )
                            )
                            heroAnimator.triggerImpact(isSuper = true)
                            pendingLevelComplete = true
                            pendingHeroCelebrate = true
                            finishDelayTimer = 2.05f
                            smashedBreakable = true
                            smashedSuper = false
                            finalBlow = true
                        }
                        else -> {
                            // Keep the white finish barrier intact while knocking the Boss off defeated
                            val knockedBoss = collapseVillainsOnDestroyedSegments(ring, collapseAll = true)
                            heroWorldY = ring.worldY - 0.65f
                            screenShake = 0.92f
                            scoreDelta += 100 + level * 20 + knockedBoss * 50
                            diamondsDelta += 10 + (combo * 2)
                            coinsDelta += 15
                            spawnExplosion(
                                ring.worldY,
                                Color(0xFFFFD54F),
                                Color(0xFF2B223C),
                                count = 12,
                                isSuper = true
                            )
                            popups.clear()
                            popups.add(
                                FloatingPopup(
                                    xOffset = 0f,
                                    yWorld = ring.worldY + 0.35f,
                                    text = if (level == 1) "GREAT DIVE!" else "BOSS SMASH!",
                                    color = Color(0xFFFFD54F),
                                    age = 0f,
                                    maxAge = 1.25f
                                )
                            )
                            heroAnimator.triggerImpact(isSuper = true)
                            pendingLevelComplete = true
                            pendingHeroCelebrate = true
                            finishDelayTimer = 2.05f
                            smashedBreakable = true
                            smashedSuper = false
                            finalBlow = true
                        }
                    }
                    break
                }

                val resolution = resolveRingCollision(ring, isSupercharged)
                when (resolution.outcome) {
                    CollisionOutcome.CRASH -> {
                        val centerLocal = normalizeDeg(-towerAngleDeg)
                        val hitDangerIdx = sectorAtLocalDeg(ring, centerLocal)
                        ring.segments.getOrNull(hitDangerIdx)?.let { seg ->
                            if (seg.type == SegmentType.DANGER) seg.crackAmount = 1f
                        }
                        ring.smashFlash = 0.75f
                        pendingCrash = true
                        crashType = CrashType.WALL
                        crashDuration = 1.95f
                        crashDelayTimer = crashDuration
                        crashImpactWorldY = ring.worldY - 0.14f
                        crashedByBossPending = false
                        crashStarted = true
                        screenShake = 1.0f
                        heroWorldY = crashImpactWorldY
                        spawnExplosion(
                            ring.worldY,
                            palette.dangerHighlight,
                            palette.dangerSide,
                            count = 8,
                            isSuper = false
                        )
                        popups.clear()
                        popups.add(
                            FloatingPopup(
                                xOffset = 0f,
                                yWorld = ring.worldY + 0.45f,
                                text = "CRASH!",
                                color = Color(0xFFFF6E40),
                                age = 0f,
                                maxAge = 0.95f
                            )
                        )
                        heroAnimator.triggerImpact(isSuper = false)
                        break
                    }
                    CollisionOutcome.SMASH_BREAKABLE, CollisionOutcome.SMASH_SUPER -> {
                        val wasSuper = resolution.outcome == CollisionOutcome.SMASH_SUPER
                        ring.cleared = true
                        ring.smashFlash = 1f
                        gapStreak = 0
                        combo++
                        if (combo >= superchargeThreshold && !isSupercharged) {
                            superchargeMaxCharges = currentSuperMaxCharges()
                            superchargeCharges = superchargeMaxCharges
                            activatedSuper = true
                        }
                        val knockedVillains = collapseVillainsOnDestroyedSegments(ring)
                        val collectedCoins = collectCoinsOnDestroyedSegments(ring, collectAll = false)
                        if (knockedVillains > 0) {
                            scoreDelta += knockedVillains * 25
                            coinsDelta += knockedVillains * 2
                        }
                        if (collectedCoins > 0) {
                            coinsDelta += collectedCoins
                            coinsCollected += collectedCoins
                            scoreDelta += collectedCoins * 15
                        }
                        if (wasSuper) {
                            consumeSuperchargeUse()
                            smashedSuper = true
                            screenShake = if (resolution.hitBlackDirectly) 0.88f else 0.72f
                            hitstopTimer = 0f
                            val blackBonus = when {
                                resolution.hitBlackDirectly -> 55 + resolution.blackBlocksBroken * 20
                                resolution.blackBlocksBroken > 0 -> 25 + resolution.blackBlocksBroken * 10
                                else -> 0
                            }
                            var pts = 40 * combo.coerceAtLeast(1) + blackBonus
                            if (heroSkin == HeroSkin.FLAME_PHOENIX) {
                                pts = (pts * 1.35f).toInt()
                            }
                            scoreDelta += pts
                            diamondsDelta += if (resolution.hitBlackDirectly) 3 else 2

                            // Hero-exclusive Super Dive smash bonuses
                            when (heroSkin) {
                                HeroSkin.BALD_PUNCH -> {
                                    abilityPulse = 1f
                                    superAbilityTriggered = true
                                    val followRing = rings.firstOrNull {
                                        !it.cleared && !it.isFinish && it.worldY > ring.worldY && (it.worldY - ring.worldY) <= 2.65f
                                    }
                                    if (followRing != null) {
                                        followRing.cleared = true
                                        followRing.smashFlash = 1f
                                        followRing.segments.forEach { seg ->
                                            if (seg.type != SegmentType.GAP) seg.destroyed = true
                                        }
                                        consumeSuperchargeUse()
                                        val shockVillains = collapseVillainsOnDestroyedSegments(followRing)
                                        val shockCoins = collectCoinsOnDestroyedSegments(followRing, collectAll = false)
                                        val shockPts = 80 + shockVillains * 30 + shockCoins * 15
                                        scoreDelta += shockPts
                                        diamondsDelta += 1
                                        coinsDelta += shockVillains * 2 + shockCoins
                                        coinsCollected += shockCoins
                                        screenShake = 1.0f
                                        spawnExplosion(
                                            followRing.worldY,
                                            palette.primaryTop,
                                            palette.primarySide,
                                            count = 10,
                                            isSuper = true
                                        )
                                        showCombatPopup(
                                            text = "SERIOUS PUNCH +$shockPts!",
                                            color = Color(0xFFFFE04A),
                                            yWorld = followRing.worldY + 0.55f
                                        )
                                    } else {
                                        showCombatPopup(
                                            text = "SERIOUS +$pts!",
                                            color = Color(0xFFFFE066),
                                            yWorld = ring.worldY + 0.55f
                                        )
                                    }
                                }
                                HeroSkin.CYBER_NEON -> {
                                    // Cyber Magnet Loot Surge on every super ring shatter
                                    diamondsDelta += 1
                                    coinsDelta += 2
                                    abilityPulse = 1f
                                    showCombatPopup(
                                        text = "CYBER +$pts!",
                                        color = Color(0xFF2EF2FF),
                                        yWorld = ring.worldY + 0.55f
                                    )
                                }
                                HeroSkin.FLAME_PHOENIX -> {
                                    abilityPulse = 1f
                                    showCombatPopup(
                                        text = "PHOENIX +$pts!",
                                        color = Color(0xFFFF9100),
                                        yWorld = ring.worldY + 0.55f
                                    )
                                }
                                HeroSkin.CLASSIC_BLUE -> {
                                    showCombatPopup(
                                        text = when {
                                            resolution.hitBlackDirectly -> "BLACK +$pts!"
                                            collectedCoins > 0 -> "+$collectedCoins COINS!"
                                            else -> "SUPER +$pts"
                                        },
                                        color = if (resolution.hitBlackDirectly) Color(0xFFFFD83B) else Color(0xFFFFE066),
                                        yWorld = ring.worldY + 0.55f
                                    )
                                }
                            }
                        } else {
                            smashedBreakable = true
                            screenShake = 0.48f
                            hitstopTimer = 0.055f
                            val pts = 25 * combo.coerceAtLeast(1)
                            scoreDelta += pts
                            if (combo % 2 == 1) diamondsDelta += 1
                            showCombatPopup(
                                text = when {
                                    collectedCoins > 0 -> "+$collectedCoins COINS!"
                                    combo >= 2 -> "x$combo SMASH!"
                                    else -> "+$pts"
                                },
                                color = if (collectedCoins > 0 || combo >= 2) Color(0xFFFFD54F) else Color.White,
                                yWorld = ring.worldY + 0.55f
                            )
                        }
                        heroAnimator.triggerImpact(isSuper = wasSuper || superchargeCharges > 0)
                    }
                    CollisionOutcome.GAP_DIVE -> {
                        ring.cleared = true
                        passedGap = true
                        gapStreak++
                        if (stageTheme == StageTheme.GOLD_BONUS && ring.segments.none { it.destroyed }) {
                            if (!isSupercharged) combo = 0
                        } else {
                            // Break the barrier when passing through its gap in non-gold stages, awarding fewer points
                            ring.smashFlash = 0.72f
                            ring.segments.forEach { seg ->
                                if (seg.type != SegmentType.GAP) seg.destroyed = true
                            }
                            val knockedVillains = collapseVillainsOnDestroyedSegments(ring)
                            val collectedCoins = collectCoinsOnDestroyedSegments(ring, collectAll = false)
                            if (knockedVillains > 0) {
                                scoreDelta += knockedVillains * 5
                                coinsDelta += knockedVillains
                            }
                            if (collectedCoins > 0) {
                                coinsDelta += collectedCoins
                                coinsCollected += collectedCoins
                                scoreDelta += collectedCoins * 5
                            }
                            spawnExplosion(
                                ring.worldY,
                                palette.primaryTop,
                                palette.primarySide,
                                count = 6,
                                isSuper = false
                            )
                            screenShake = 0.28f
                            val pts = 6 + gapStreak.coerceAtMost(4)
                            scoreDelta += pts
                            showCombatPopup(
                                text = if (gapStreak >= 2) "GAP +$pts" else "+$pts",
                                color = Color(0xFF7BE8FF),
                                yWorld = ring.worldY + 0.52f
                            )
                        }
                    }
                }
            }
        }

        for (ring in rings) {
            if (ring.smashFlash > 0f) {
                ring.smashFlash = (ring.smashFlash - dt * 4f).coerceAtLeast(0f)
            }
        }
        val nextAfterStep = rings.firstOrNull { !it.cleared && it.worldY >= heroWorldY - 0.05f }
        if (nextAfterStep != null &&
            nextAfterStep.isFinish &&
            nextAfterStep.villains.any { it.kind.isRescueTarget }
        ) {
            laserActive = false
            heroSuperAbilityActive = false
        }
        screenShake = (screenShake - dt * 3.2f).coerceAtLeast(0f)
        updateParticles(dt)
        updateFallingVillains(dt)
        updateFlyingCoins(dt)
        updateShockwaves(dt)
        updatePopups(dt)

        val nowSuper = superchargeCharges > 0
        val highSpeedDive = gapStreak >= 2 || diveSpeed > baseSpeed * 1.18f
        val isMaxSpeedDive = nowSuper || combo >= 3 || gapStreak >= 3 || diveSpeed >= baseSpeed * 1.42f
        updateSpeedLines(
            dt,
            if (pendingCrash) 0.05f else if (nowSuper || isMaxSpeedDive) 1f else if (highSpeedDive) 0.78f else 0.35f,
            nowSuper && !pendingCrash
        )

        val pose = heroAnimator.update(
            dt = dt,
            isPressingScreen = !pendingCrash,
            isHighSpeedDive = highSpeedDive && !pendingCrash,
            isSupercharged = nowSuper && !pendingCrash,
            isVictory = completed,
            isDefeated = pendingCrash || crashed,
            approachingBreakableFactor = if (pendingCrash) 0f else approachingBreakable,
            towerAngularVelocity = if (pendingCrash) 0f else autoSpinDegPerSec,
            isMaxSpeedDive = isMaxSpeedDive && !pendingCrash,
            crashType = if (pendingCrash) crashType else CrashType.NONE,
            crashProgress = 0f
        )

        val progress = (heroWorldY / finalRingY).coerceIn(0f, 1f)
        val superFrac = currentSuperFraction()
        return snapshot(pose, if (pendingCrash) 0f else 0f) to EngineStepEvents(
            smashedBreakable = smashedBreakable,
            smashedSuper = smashedSuper,
            laserSmashed = laserSmashed,
            superAbilityTriggered = superAbilityTriggered,
            passedGap = passedGap,
            activatedSuperCombo = activatedSuper,
            crashStarted = crashStarted,
            crashed = crashed,
            crashedByBoss = crashedByBoss,
            levelCompleted = completed,
            finalBlow = finalBlow,
            rescueHit = rescueHit,
            scoreDelta = scoreDelta,
            diamondsDelta = diamondsDelta,
            coinsDelta = coinsDelta,
            coinsCollected = coinsCollected,
            combo = combo,
            superchargeTarget = superchargeThreshold,
            superchargeFraction = superFrac,
            superchargeRemaining = superchargeCharges,
            superchargeMax = superchargeMaxCharges,
            isSupercharged = nowSuper,
            progress = progress
        )
    }

    private enum class CollisionOutcome {
        GAP_DIVE,
        SMASH_BREAKABLE,
        SMASH_SUPER,
        CRASH
    }

    private data class CollisionResolution(
        val outcome: CollisionOutcome,
        val hitBlackDirectly: Boolean = false,
        val blackBlocksBroken: Int = 0
    )

    private fun normalizeDeg(deg: Float): Float {
        val m = deg % 360f
        return if (m < 0f) m + 360f else m
    }

    private fun sectorAtLocalDeg(ring: PlatformRing, localDeg: Float): Int {
        val shifted = normalizeDeg(localDeg + LevelGenerator.SECTOR_SWEEP_DEG / 2f)
        return (shifted / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
    }

    private fun inspectFrontCollision(ring: PlatformRing): SegmentType {
        val centerLocal = normalizeDeg(-towerAngleDeg)
        val leftLocal = normalizeDeg(centerLocal - 10f)
        val rightLocal = normalizeDeg(centerLocal + 10f)

        val cType = ring.segments[sectorAtLocalDeg(ring, centerLocal)].type
        val lType = ring.segments[sectorAtLocalDeg(ring, leftLocal)].type
        val rType = ring.segments[sectorAtLocalDeg(ring, rightLocal)].type

        if (cType == SegmentType.DANGER) return SegmentType.DANGER
        if (cType == SegmentType.BREAKABLE || lType == SegmentType.BREAKABLE || rType == SegmentType.BREAKABLE) {
            return SegmentType.BREAKABLE
        }
        return SegmentType.GAP
    }

    private fun resolveRingCollision(
        ring: PlatformRing,
        isSupercharged: Boolean
    ): CollisionResolution {
        val centerLocal = normalizeDeg(-towerAngleDeg)
        val centerIdx = sectorAtLocalDeg(ring, centerLocal)
        val leftIdx = sectorAtLocalDeg(ring, centerLocal - 11f)
        val rightIdx = sectorAtLocalDeg(ring, centerLocal + 11f)

        val centerSeg = ring.segments[centerIdx]
        val leftSeg = ring.segments[leftIdx]
        val rightSeg = ring.segments[rightIdx]

        if (isSupercharged) {
            val touchedAnySolid = (!centerSeg.destroyed && centerSeg.type != SegmentType.GAP) ||
                (!leftSeg.destroyed && leftSeg.type != SegmentType.GAP) ||
                (!rightSeg.destroyed && rightSeg.type != SegmentType.GAP)

            if (touchedAnySolid) {
                val hitBlackDirectly = (!centerSeg.destroyed && centerSeg.type == SegmentType.DANGER) ||
                    (!leftSeg.destroyed && leftSeg.type == SegmentType.DANGER) ||
                    (!rightSeg.destroyed && rightSeg.type == SegmentType.DANGER)
                var blackBroken = 0
                ring.segments.forEach { seg ->
                    if (!seg.destroyed && seg.type == SegmentType.DANGER) {
                        blackBroken++
                    }
                    if (seg.type != SegmentType.GAP) seg.destroyed = true
                }
                spawnExplosion(
                    ring.worldY,
                    palette.primaryTop,
                    palette.primarySide,
                    count = if (hitBlackDirectly) 10 else 8,
                    isSuper = true
                )
                return CollisionResolution(
                    outcome = CollisionOutcome.SMASH_SUPER,
                    hitBlackDirectly = hitBlackDirectly,
                    blackBlocksBroken = blackBroken
                )
            }
            return CollisionResolution(CollisionOutcome.GAP_DIVE)
        }

        if (!centerSeg.destroyed && centerSeg.type == SegmentType.DANGER) {
            return CollisionResolution(CollisionOutcome.CRASH)
        }

        val hitBreakableIdx = when {
            !centerSeg.destroyed && centerSeg.type == SegmentType.BREAKABLE -> centerIdx
            !leftSeg.destroyed && leftSeg.type == SegmentType.BREAKABLE -> leftIdx
            !rightSeg.destroyed && rightSeg.type == SegmentType.BREAKABLE -> rightIdx
            else -> -1
        }

        if (hitBreakableIdx >= 0) {
            ring.segments.forEach { seg ->
                if (seg.type != SegmentType.GAP) seg.destroyed = true
            }
            spawnExplosion(ring.worldY, palette.primaryTop, palette.primarySide, count = 8, isSuper = false)
            return CollisionResolution(CollisionOutcome.SMASH_BREAKABLE)
        }

        if ((!leftSeg.destroyed && leftSeg.type == SegmentType.DANGER) &&
            (!rightSeg.destroyed && rightSeg.type == SegmentType.DANGER)
        ) {
            return CollisionResolution(CollisionOutcome.CRASH)
        }

        return CollisionResolution(CollisionOutcome.GAP_DIVE)
    }

    private fun collapseVillainsOnDestroyedSegments(ring: PlatformRing, collapseAll: Boolean = false): Int {
        var collapsed = 0
        for (villain in ring.villains) {
            if (!villain.alive || villain.kind.isRescueTarget) continue
            val seg = ring.segments.getOrNull(villain.sectorIndex) ?: continue
            if (collapseAll || seg.destroyed) {
                villain.alive = false
                collapsed++
                val worldRad = if (villain.isBoss) {
                    0f
                } else {
                    Math.toRadians((villain.angleDeg + towerAngleDeg).toDouble()).toFloat()
                }
                val midRadiusRatio = 0.77f
                val xNorm = sin(worldRad) * midRadiusRatio
                val depthCos = cos(worldRad)
                fallingVillains.add(
                    FallingVillain(
                        id = villain.id,
                        xNorm = xNorm,
                        worldY = ring.worldY,
                        depthCos = depthCos,
                        vx = if (villain.isBoss) (rng.nextFloat() - 0.5f) * 0.9f else xNorm * 1.45f + (rng.nextFloat() - 0.5f) * 0.8f,
                        vy = if (villain.isBoss) -2.8f else -2.2f - rng.nextFloat() * 1.1f,
                        rotDeg = 0f,
                        vRot = if (villain.isBoss) 260f else (if (xNorm >= 0f) 1f else -1f) * (240f + rng.nextFloat() * 180f),
                        age = 0f,
                        maxAge = if (villain.isBoss) 0.82f else 0.75f,
                        flipX = if (xNorm < 0f) -1f else 1f,
                        isBoss = villain.isBoss,
                        kind = villain.kind,
                        skinIndex = villain.skinIndex,
                        requiresMaxSpeed = villain.requiresMaxSpeed
                    )
                )
            }
        }
        return collapsed
    }

    private fun collectCoinsOnDestroyedSegments(ring: PlatformRing, collectAll: Boolean): Int {
        var earned = 0
        for (coin in ring.coins) {
            if (coin.collected) continue
            val seg = ring.segments.getOrNull(coin.sectorIndex)
            if (collectAll || (seg != null && seg.destroyed)) {
                coin.collected = true
                earned++
                val worldRad = Math.toRadians((coin.angleDeg + towerAngleDeg).toDouble()).toFloat()
                val xNorm = sin(worldRad) * 0.77f
                flyingCoins.add(
                    FlyingCoin(
                        xNorm = xNorm,
                        worldY = ring.worldY - 0.15f,
                        vx = xNorm * 1.3f + (rng.nextFloat() - 0.5f) * 0.9f,
                        vy = -2.8f - rng.nextFloat() * 1.4f,
                        spinPhase = rng.nextFloat() * 6.28f
                    )
                )
            }
        }
        // Bonus shower of extra gleaming coins when smashing golden barriers
        if (stageTheme == StageTheme.GOLD_BONUS && earned > 0) {
            repeat(3) {
                flyingCoins.add(
                    FlyingCoin(
                        xNorm = (rng.nextFloat() - 0.5f) * 0.8f,
                        worldY = ring.worldY - 0.1f,
                        vx = (rng.nextFloat() - 0.5f) * 2.2f,
                        vy = -3.2f - rng.nextFloat() * 1.6f,
                        spinPhase = rng.nextFloat() * 6.28f
                    )
                )
            }
            earned += 2
        }
        return earned
    }

    private fun showCombatPopup(
        text: String,
        color: Color,
        yWorld: Float,
        maxAge: Float = 0.62f
    ) {
        popups.removeAll { it.text != "MWAHAHA!" && it.text != "HELP!" }
        popupSideSign = -popupSideSign
        popups.add(
            FloatingPopup(
                xOffset = popupSideSign * 0.62f,
                yWorld = yWorld,
                text = text,
                color = color,
                age = 0f,
                maxAge = maxAge
            )
        )
    }

    private fun spawnExplosion(
        worldY: Float,
        topColor: Color,
        sideColor: Color,
        count: Int,
        isSuper: Boolean
    ) {
        shockwaves.add(
            ShockwaveEffect(
                worldY = worldY,
                age = 0f,
                maxAge = if (isSuper) 0.34f else 0.26f,
                color = if (isSuper) heroSkin.superCore else heroSkin.auraSecondary,
                isSuper = isSuper,
                rayCount = if (isSuper) 12 else 8
            )
        )

        val effectiveCount = count.coerceIn(4, 14)
        repeat(effectiveCount) { i ->
            val angle = (i.toFloat() / effectiveCount) * 360f + rng.nextFloat() * 20f
            val rad = Math.toRadians(angle.toDouble()).toFloat()
            val outwardSpeed = (1.65f + rng.nextFloat() * 2.15f) * if (isSuper) 1.15f else 1f
            val isSpark = isSuper && (i == 0 || i == effectiveCount / 2)
            val startR = 0.66f + rng.nextFloat() * 0.16f
            debris.add(
                DebrisParticle(
                    x = cos(rad) * startR,
                    y = worldY + 0.04f,
                    z = sin(rad) * 0.35f + 0.35f,
                    vx = cos(rad) * outwardSpeed,
                    vy = -0.35f + rng.nextFloat() * 0.95f,
                    vz = (rng.nextFloat() - 0.5f) * 1.1f,
                    rotDeg = rng.nextFloat() * 360f,
                    vRot = (rng.nextFloat() - 0.5f) * 380f,
                    size = if (isSpark) 0.65f + rng.nextFloat() * 0.30f else 0.58f + rng.nextFloat() * 0.38f,
                    topColor = if (isSpark) heroSkin.superCore else topColor,
                    sideColor = if (isSpark) heroSkin.auraPrimary else sideColor,
                    life = 0f,
                    maxLife = 0.34f + rng.nextFloat() * 0.18f,
                    isSpark = isSpark
                )
            )
        }
        while (debris.size > MAX_DEBRIS_PARTICLES) {
            debris.removeAt(0)
        }
    }

    private fun updateParticles(dt: Float) {
        val iterator = debris.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.life += dt
            if (p.life >= p.maxLife) {
                iterator.remove()
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.vy += 13.5f * dt
            p.rotDeg += p.vRot * dt
        }
    }

    private fun updateFallingVillains(dt: Float) {
        val iterator = fallingVillains.iterator()
        while (iterator.hasNext()) {
            val v = iterator.next()
            v.age += dt
            if (v.age >= v.maxAge) {
                iterator.remove()
                continue
            }
            v.xNorm += v.vx * dt
            v.worldY += v.vy * dt
            v.vy += 12.8f * dt
            v.rotDeg += v.vRot * dt
        }
    }

    private fun updateFlyingCoins(dt: Float) {
        val iterator = flyingCoins.iterator()
        while (iterator.hasNext()) {
            val c = iterator.next()
            c.age += dt
            if (c.age >= c.maxAge) {
                iterator.remove()
                continue
            }
            c.xNorm += c.vx * dt
            c.worldY += c.vy * dt
            c.vy += 9.5f * dt
            c.spinPhase += 14f * dt
        }
    }

    private fun updateShockwaves(dt: Float) {
        val iterator = shockwaves.iterator()
        while (iterator.hasNext()) {
            val s = iterator.next()
            s.age += dt
            if (s.age >= s.maxAge) {
                iterator.remove()
            }
        }
    }

    private fun updatePopups(dt: Float) {
        val iterator = popups.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.age += dt
            p.yWorld += 0.32f * dt
            if (p.age >= p.maxAge) {
                iterator.remove()
            }
        }
    }

    private fun updateSpeedLines(dt: Float, intensity: Float, isSuper: Boolean) {
        val speedScale = 0.8f + intensity * 2.2f
        for (line in speedLines) {
            line.yNorm -= line.speed * speedScale * dt
            if (line.yNorm < -0.2f) {
                line.yNorm = 1.15f + rng.nextFloat() * 0.25f
                line.xOffset = rng.nextFloat() * 2f - 1f
                line.isGold = isSuper && rng.nextFloat() < 0.65f
            }
        }
    }

    private fun snapshot(
        pose: com.example.game.model.HeroPoseState,
        crashProg: Float = if (crashType != CrashType.NONE) 1f else 0f
    ): WorldRenderSnapshot {
        return WorldRenderSnapshot(
            frameTick = frameTick,
            level = level,
            stageTheme = stageTheme,
            backdropTheme = backdropTheme,
            barrierShape = barrierShape,
            palette = palette,
            heroWorldY = heroWorldY,
            cameraWorldY = cameraWorldY,
            towerAngleDeg = normalizeDeg(towerAngleDeg),
            screenShake = screenShake,
            scrollBgDistance = scrollBgDistance,
            rings = rings,
            debris = if (debris.isEmpty()) emptyList() else debris.toList(),
            fallingVillains = if (fallingVillains.isEmpty()) emptyList() else fallingVillains.toList(),
            flyingCoins = if (flyingCoins.isEmpty()) emptyList() else flyingCoins.toList(),
            shockwaves = if (shockwaves.isEmpty()) emptyList() else shockwaves.toList(),
            speedLines = speedLines,
            popups = if (popups.isEmpty()) emptyList() else popups.toList(),
            heroPose = pose,
            heroSpeedNormalized = (diveSpeed / 6f).coerceIn(0f, 1.5f),
            superchargeTarget = superchargeThreshold,
            superchargeFraction = currentSuperFraction(),
            crashType = if (pendingCrash || crashType != CrashType.NONE) crashType else CrashType.NONE,
            crashProgress = crashProg,
            laserActive = laserActive,
            laserTargetWorldY = laserTargetWorldY,
            laserHitPulse = laserHitPulse,
            activeHeroSkin = heroSkin,
            heroSuperAbilityActive = heroSuperAbilityActive,
            abilityTargetWorldY = abilityTargetWorldY,
            abilityPulse = abilityPulse
        )
    }
}
