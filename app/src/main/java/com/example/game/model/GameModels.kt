package com.example.game.model

import androidx.compose.ui.graphics.Color

enum class HeroFlightState {
    NORMAL_FLYING,
    HIGH_SPEED_DIVING,
    IMPACT,
    SMASH_COMBO,
    VICTORY,
    DEFEATED
}

enum class SegmentType {
    BREAKABLE,
    DANGER,
    GAP,
    FINISH
}

enum class GamePhase {
    READY,
    PLAYING,
    PAUSED,
    LEVEL_COMPLETE,
    CRASHED
}

enum class AppScreen {
    LOADING,
    STAGE_LOADING,
    MENU,
    GAME
}

enum class CrashType {
    NONE,
    WALL,
    BOSS
}

enum class StageTheme {
    SUPERVILLAINS,
    BANK_HEIST,
    GOLD_BONUS
}

enum class BackdropTheme {
    SKY_CITY,
    FLOATING_ISLANDS,
    SUNSET_SKYLINE,
    CLOUD_TEMPLES,
    SNOW_PEAKS,
    VOLCANO_CITADEL
}

enum class BarrierShape {
    CIRCLE,
    HEXAGON,
    SQUARE,
    STAR,
    OCTAGON,
    FLOWER,
    GEAR,
    DIAMOND;

    fun outerRadiusScale(localAngleRad: Float): Float {
        val twoPi = (Math.PI * 2.0).toFloat()
        fun positiveMod(v: Float, m: Float): Float = ((v % m) + m) % m
        return when (this) {
            CIRCLE -> 1.0f
            HEXAGON -> {
                val seg = twoPi / 6f
                val rel = positiveMod(localAngleRad, seg) - seg * 0.5f
                (0.92f / kotlin.math.cos(rel.toDouble()).toFloat()).coerceAtMost(1.08f)
            }
            SQUARE -> {
                val seg = twoPi / 4f
                val rel = positiveMod(localAngleRad + seg * 0.5f, seg) - seg * 0.5f
                (0.84f / kotlin.math.cos(rel.toDouble()).toFloat()).coerceAtMost(1.13f)
            }
            DIAMOND -> {
                val seg = twoPi / 4f
                val rel = positiveMod(localAngleRad, seg) - seg * 0.5f
                (0.84f / kotlin.math.cos(rel.toDouble()).toFloat()).coerceAtMost(1.13f)
            }
            OCTAGON -> {
                val seg = twoPi / 8f
                val rel = positiveMod(localAngleRad, seg) - seg * 0.5f
                (0.96f / kotlin.math.cos(rel.toDouble()).toFloat()).coerceAtMost(1.06f)
            }
            STAR -> {
                val seg = twoPi / 6f
                val norm = positiveMod(localAngleRad, seg) / seg
                val tri = 1f - kotlin.math.abs(norm * 2f - 1f)
                0.82f + tri * 0.29f
            }
            FLOWER -> {
                0.96f + 0.13f * kotlin.math.cos((localAngleRad * 6f).toDouble()).toFloat()
            }
            GEAR -> {
                val seg = twoPi / 8f
                val u = positiveMod(localAngleRad, seg) / seg // 0..1 across one 45-deg tooth
                when {
                    u < 0.34f -> 1.09f
                    u < 0.48f -> 1.09f - ((u - 0.34f) / 0.14f) * 0.22f
                    u < 0.84f -> 0.87f
                    else -> 0.87f + ((u - 0.84f) / 0.16f) * 0.22f
                }
            }
        }
    }

    fun cornerAnglesDeg(): FloatArray = when (this) {
        CIRCLE, FLOWER -> FloatArray(0)
        HEXAGON -> floatArrayOf(0f, 60f, 120f, 180f, 240f, 300f)
        SQUARE -> floatArrayOf(45f, 135f, 225f, 315f)
        DIAMOND -> floatArrayOf(0f, 90f, 180f, 270f)
        OCTAGON -> floatArrayOf(0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f)
        STAR -> floatArrayOf(0f, 30f, 60f, 90f, 120f, 150f, 180f, 210f, 240f, 270f, 300f, 330f)
        GEAR -> FloatArray(32) { i ->
            val tooth = i / 4
            val offset = when (i % 4) {
                0 -> 0f
                1 -> 15.3f
                2 -> 21.6f
                else -> 37.8f
            }
            tooth * 45f + offset
        }
    }
}

enum class HeroSkin(
    val id: String,
    val accentColor: Color,
    val auraPrimary: Color,
    val auraSecondary: Color,
    val superCore: Color
) {
    CLASSIC_BLUE(
        id = "classic",
        accentColor = Color(0xFF2196F3),
        auraPrimary = Color(0xFF70BAFF),
        auraSecondary = Color(0xFFFFD84D),
        superCore = Color(0xFFFFF49C)
    ),
    BALD_PUNCH(
        id = "bald_punch",
        accentColor = Color(0xFFFFC107),
        auraPrimary = Color(0xFFFFE55C),
        auraSecondary = Color(0xFFFF4D2E),
        superCore = Color(0xFFFFF7B8)
    ),
    CYBER_NEON(
        id = "cyber_neon",
        accentColor = Color(0xFF00E5FF),
        auraPrimary = Color(0xFF2EF2FF),
        auraSecondary = Color(0xFF7C4DFF),
        superCore = Color(0xFFD6FFFF)
    ),
    FLAME_PHOENIX(
        id = "flame_phoenix",
        accentColor = Color(0xFFFF5722),
        auraPrimary = Color(0xFFFFD54F),
        auraSecondary = Color(0xFFFF3D00),
        superCore = Color(0xFFFFF3B0)
    );

    companion object {
        fun fromId(id: String?): HeroSkin = entries.firstOrNull { it.id == id } ?: CLASSIC_BLUE
    }
}

object HeroUnlockRules {
    const val PROGRESS_PER_WIN_PCT = 5
    const val MAX_PROGRESS_PCT = 100

    val defaultUnlocked: Set<HeroSkin> = setOf(HeroSkin.CLASSIC_BLUE)

    fun nextLockedHero(unlocked: Set<HeroSkin>): HeroSkin? =
        HeroSkin.entries.firstOrNull { it !in unlocked }

    fun unlockPriceForHero(hero: HeroSkin): Int = when (hero) {
        HeroSkin.CLASSIC_BLUE -> 0
        HeroSkin.BALD_PUNCH -> 2_500
        HeroSkin.CYBER_NEON -> 5_000
        HeroSkin.FLAME_PHOENIX -> 10_000
    }

    fun unlockWithCoins(
        hero: HeroSkin,
        currentUnlocked: Set<HeroSkin>,
        currentProgressPct: Int
    ): Pair<Set<HeroSkin>, Int> {
        val normalizedUnlocked = if (currentUnlocked.isEmpty()) defaultUnlocked else currentUnlocked
        val wasNextTarget = nextLockedHero(normalizedUnlocked) == hero
        val updatedUnlocked = normalizedUnlocked + hero
        val nextProgress = if (wasNextTarget) 0 else currentProgressPct.coerceIn(0, MAX_PROGRESS_PCT - PROGRESS_PER_WIN_PCT)
        return updatedUnlocked to nextProgress
    }

    data class WinAdvanceResult(
        val targetHero: HeroSkin?,
        val previousPct: Int,
        val newPct: Int,
        val unlockedNewHero: Boolean,
        val updatedUnlocked: Set<HeroSkin>,
        val storedProgressPct: Int
    )

    fun advanceAfterWin(
        currentUnlocked: Set<HeroSkin>,
        currentProgressPct: Int
    ): WinAdvanceResult {
        val normalizedUnlocked = if (currentUnlocked.isEmpty()) defaultUnlocked else currentUnlocked
        val target = nextLockedHero(normalizedUnlocked)
            ?: return WinAdvanceResult(
                targetHero = null,
                previousPct = MAX_PROGRESS_PCT,
                newPct = MAX_PROGRESS_PCT,
                unlockedNewHero = false,
                updatedUnlocked = normalizedUnlocked,
                storedProgressPct = 0
            )
        val clampedPrev = currentProgressPct.coerceIn(0, MAX_PROGRESS_PCT - PROGRESS_PER_WIN_PCT)
        val nextPct = (clampedPrev + PROGRESS_PER_WIN_PCT).coerceAtMost(MAX_PROGRESS_PCT)
        val unlockedNow = nextPct >= MAX_PROGRESS_PCT
        return WinAdvanceResult(
            targetHero = target,
            previousPct = clampedPrev,
            newPct = nextPct,
            unlockedNewHero = unlockedNow,
            updatedUnlocked = if (unlockedNow) normalizedUnlocked + target else normalizedUnlocked,
            storedProgressPct = if (unlockedNow) 0 else nextPct
        )
    }
}

enum class BarrierOccupantKind {
    SUPERVILLAIN,
    BOSS,
    ROBBER,
    RESCUE_GIRL,
    MECH_VILLAIN,
    NINJA_VILLAIN,
    MONSTER_BOSS,
    SKY_GOLEM,
    CYBER_BOSS,
    TEMPLE_BOSS,
    RESCUE_GIRL_BLONDE,
    RESCUE_GIRL_ALT,
    RESCUE_PET,
    ROBBER_ARMED,
    ROBBER_BOSS,
    WHITE_SUIT_BOSS,
    RESCUE_BANK_EMPLOYEE,
    ICE_KNIGHT,
    MAGMA_BRUTE,
    RESCUE_KITTEN,
    RESCUE_BOY;

    val isRescueTarget: Boolean
        get() = this == RESCUE_GIRL ||
            this == RESCUE_GIRL_BLONDE ||
            this == RESCUE_GIRL_ALT ||
            this == RESCUE_PET ||
            this == RESCUE_KITTEN ||
            this == RESCUE_BOY ||
            this == RESCUE_BANK_EMPLOYEE

    val isAnimalRescue: Boolean
        get() = this == RESCUE_PET || this == RESCUE_KITTEN

    val isHumanCivilianRescue: Boolean
        get() = isRescueTarget && !isAnimalRescue

    val isBossType: Boolean
        get() = this == BOSS ||
            this == MONSTER_BOSS ||
            this == CYBER_BOSS ||
            this == TEMPLE_BOSS ||
            this == ROBBER_BOSS ||
            this == WHITE_SUIT_BOSS
}

data class LevelPalette(
    val name: String,
    val primaryTop: Color,
    val primarySide: Color,
    val primaryHighlight: Color,
    val dangerTop: Color,
    val dangerSide: Color,
    val dangerHighlight: Color,
    val pillarLight: Color,
    val pillarShadow: Color
)

data class TowerSegment(
    val id: Int,
    val sectorIndex: Int,
    val startDeg: Float,
    val sweepDeg: Float,
    var type: SegmentType,
    var destroyed: Boolean = false,
    var crackAmount: Float = 0f
)

data class PlatformVillain(
    val id: Int,
    val ringIndex: Int,
    val sectorIndex: Int,
    val angleDeg: Float,
    val animPhase: Float,
    val scaleFactor: Float = 1f,
    var alive: Boolean = true,
    val isBoss: Boolean = false,
    val kind: BarrierOccupantKind = BarrierOccupantKind.SUPERVILLAIN,
    var rescued: Boolean = false,
    val skinIndex: Int = 0,
    val requiresMaxSpeed: Boolean = false
)

data class FallingVillain(
    val id: Int,
    var xNorm: Float,
    var worldY: Float,
    var depthCos: Float,
    var vx: Float,
    var vy: Float,
    var rotDeg: Float,
    var vRot: Float,
    var age: Float = 0f,
    val maxAge: Float = 0.78f,
    val flipX: Float = 1f,
    val isBoss: Boolean = false,
    val kind: BarrierOccupantKind = BarrierOccupantKind.SUPERVILLAIN,
    val skinIndex: Int = 0,
    val requiresMaxSpeed: Boolean = false
)

data class PlatformCoin(
    val id: Int,
    val ringIndex: Int,
    val sectorIndex: Int,
    val angleDeg: Float,
    val animPhase: Float,
    var collected: Boolean = false
)

data class FlyingCoin(
    var xNorm: Float,
    var worldY: Float,
    var vx: Float,
    var vy: Float,
    var spinPhase: Float,
    var age: Float = 0f,
    val maxAge: Float = 0.85f
)

data class PlatformRing(
    val index: Int,
    val worldY: Float,
    val segments: List<TowerSegment>,
    val villains: List<PlatformVillain> = emptyList(),
    val coins: List<PlatformCoin> = emptyList(),
    val isFinish: Boolean = false,
    val isBossGuard: Boolean = false,
    var cleared: Boolean = false,
    var smashFlash: Float = 0f
)

data class DebrisParticle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var rotDeg: Float,
    var vRot: Float,
    var size: Float,
    var topColor: Color,
    var sideColor: Color,
    var life: Float,
    var maxLife: Float,
    val isSpark: Boolean = false
)

data class ShockwaveEffect(
    var worldY: Float,
    var age: Float,
    val maxAge: Float,
    val color: Color,
    val isSuper: Boolean,
    val rayCount: Int = 12
)

data class SpeedLine(
    var xOffset: Float,
    var yNorm: Float,
    var length: Float,
    var speed: Float,
    var alpha: Float,
    var isGold: Boolean = false
)

data class FloatingPopup(
    var xOffset: Float,
    var yWorld: Float,
    val text: String,
    val color: Color,
    var age: Float,
    val maxAge: Float = 0.85f
)

data class HeroPoseState(
    val flightState: HeroFlightState = HeroFlightState.NORMAL_FLYING,
    val animTime: Float = 0f,
    val hoverWeight: Float = 1f,
    val diveWeight: Float = 0f,
    val strikeWeight: Float = 0f,
    val maxDiveWeight: Float = 0f,
    val transitionProgress: Float = 0f,
    val transitionBurst: Float = 0f,
    val punchSide: Float = 1f,
    val armSpread: Float = 0.52f,
    val armReach: Float = 0.86f,
    val leftPunch: Float = 0f,
    val rightPunch: Float = 0f,
    val legSpread: Float = 0.34f,
    val legKickPhase: Float = 0f,
    val legTrailBend: Float = 0.25f,
    val squashX: Float = 1f,
    val squashY: Float = 1f,
    val torsoRollDeg: Float = 0f,
    val bodyBobOffset: Float = 0f,
    val headTiltDeg: Float = 0f,
    val capeWavePhase: Float = 0f,
    val capeStretch: Float = 1f,
    val capeFlutterAmp: Float = 1f,
    val capeFlare: Float = 0.9f,
    val auraIntensity: Float = 0f,
    val glowRadius: Float = 1f,
    val speedLineIntensity: Float = 0.3f,
    val impactFlash: Float = 0f,
    val crashType: CrashType = CrashType.NONE,
    val crashProgress: Float = 0f,
    val crashKnockX: Float = 0f,
    val hypeProgress: Float = 0f
)

data class GameHudState(
    val level: Int = 1,
    val stageTheme: StageTheme = StageTheme.SUPERVILLAINS,
    val backdropTheme: BackdropTheme = BackdropTheme.SKY_CITY,
    val appScreen: AppScreen = AppScreen.LOADING,
    val isStorageReady: Boolean = false,
    val score: Int = 0,
    val bestScore: Int = 0,
    val diamonds: Int = 120,
    val coins: Int = 0,
    val levelDiamondsEarned: Int = 0,
    val levelCoinsEarned: Int = 0,
    val progress: Float = 0f,
    val combo: Int = 0,
    val superchargeTarget: Int = 3,
    val superchargeFraction: Float = 0f,
    val superchargeRemaining: Int = 0,
    val superchargeMax: Int = 7,
    val isSupercharged: Boolean = false,
    val flightState: HeroFlightState = HeroFlightState.NORMAL_FLYING,
    val phase: GamePhase = GamePhase.READY,
    val crashedByBoss: Boolean = false,
    val showDragHint: Boolean = true,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.85f,
    val hapticsEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val showSettingsDialog: Boolean = false,
    val selectedHero: HeroSkin = HeroSkin.CLASSIC_BLUE,
    val unlockedHeroes: Set<HeroSkin> = HeroUnlockRules.defaultUnlocked,
    val heroUnlockProgressPct: Int = 0,
    val lastWinUnlockTarget: HeroSkin? = null,
    val lastWinPrevUnlockPct: Int = 0,
    val lastWinNewUnlockPct: Int = 0,
    val lastWinUnlockedNewHero: Boolean = false,
    val heroPowerTiers: Map<HeroSkin, Int> = HeroSkin.entries.associateWith { 0 },
    val noAdsEnabled: Boolean = false,
    val showNoAdsDialog: Boolean = false,
    val showHeroDialogue: Boolean = false,
    val showIdleHandHint: Boolean = false,
    val activeTutorialTip: TutorialTipSpec? = null,
    val seenTutorialTips: Set<String> = emptySet()
)

enum class AppLanguage(
    val code: String,
    val shortLabel: String,
    val nativeLabel: String,
    val isRtl: Boolean
) {
    ENGLISH("en", "EN", "English", false),
    ARABIC("ar", "AR", "العربية", true),
    FRENCH("fr", "FR", "Français", false),
    SPANISH("es", "ES", "Español", false);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class TutorialTipKind {
    FLIGHT_HOVER,
    SUPERPOWER,
    VILLAIN_INTRO,
    CIVILIAN_INTRO
}

data class TutorialTipSpec(
    val id: String,
    val kind: TutorialTipKind,
    val occupantKind: BarrierOccupantKind? = null
)

data class WorldRenderSnapshot(
    val frameTick: Long = 0L,
    val level: Int = 1,
    val stageTheme: StageTheme = StageTheme.SUPERVILLAINS,
    val backdropTheme: BackdropTheme = BackdropTheme.SKY_CITY,
    val barrierShape: BarrierShape = BarrierShape.CIRCLE,
    val palette: LevelPalette,
    val heroWorldY: Float = 0f,
    val cameraWorldY: Float = 0f,
    val towerAngleDeg: Float = 0f,
    val screenShake: Float = 0f,
    val scrollBgDistance: Float = 0f,
    val rings: List<PlatformRing> = emptyList(),
    val debris: List<DebrisParticle> = emptyList(),
    val fallingVillains: List<FallingVillain> = emptyList(),
    val flyingCoins: List<FlyingCoin> = emptyList(),
    val shockwaves: List<ShockwaveEffect> = emptyList(),
    val speedLines: List<SpeedLine> = emptyList(),
    val popups: List<FloatingPopup> = emptyList(),
    val heroPose: HeroPoseState = HeroPoseState(),
    val heroSpeedNormalized: Float = 0f,
    val superchargeTarget: Int = 3,
    val superchargeFraction: Float = 0f,
    val crashType: CrashType = CrashType.NONE,
    val crashProgress: Float = 0f,
    val laserActive: Boolean = false,
    val laserTargetWorldY: Float = 0f,
    val laserHitPulse: Float = 0f,
    val activeHeroSkin: HeroSkin = HeroSkin.CLASSIC_BLUE,
    val heroSuperAbilityActive: Boolean = false,
    val abilityTargetWorldY: Float = 0f,
    val abilityPulse: Float = 0f
)
