package com.example.game.engine

import androidx.compose.ui.graphics.Color
import com.example.game.model.BackdropTheme
import com.example.game.model.BarrierOccupantKind
import com.example.game.model.LevelPalette
import com.example.game.model.PlatformCoin
import com.example.game.model.PlatformRing
import com.example.game.model.PlatformVillain
import com.example.game.model.SegmentType
import com.example.game.model.StageTheme
import com.example.game.model.TowerSegment
import kotlin.random.Random

object LevelGenerator {

    const val SECTORS_PER_RING = 12
    const val SECTOR_SWEEP_DEG = 360f / SECTORS_PER_RING
    const val RING_SPACING_WORLD = 2.2f
    const val BOSS_GUARD_COUNT = 3
    const val BOSS_GUARD_SPACING_WORLD = 0.42f
    const val BOSS_TO_GUARD_CLEARANCE_WORLD = 1.62f
    const val TUTORIAL_SLAB_COUNT = 32
    const val TUTORIAL_SUPERCHARGE_FINAL_SLABS = 7
    const val PET_RESCUE_SUPERCHARGE_THRESHOLD = 10

    private val villainPalettes = listOf(
        LevelPalette(
            name = "Crimson Tower",
            primaryTop = Color(0xFFFF2F3B),
            primarySide = Color(0xFFBD0D1B),
            primaryHighlight = Color(0xFFFF7A82),
            dangerTop = Color(0xFF2D2B38),
            dangerSide = Color(0xFF17161F),
            dangerHighlight = Color(0xFF565368),
            pillarLight = Color(0xFFF6F7FF),
            pillarShadow = Color(0xFFCAD4EC)
        ),
        LevelPalette(
            name = "Violet Spire",
            primaryTop = Color(0xFFA83BFF),
            primarySide = Color(0xFF6A16B8),
            primaryHighlight = Color(0xFFD28BFF),
            dangerTop = Color(0xFF2D2B38),
            dangerSide = Color(0xFF17161F),
            dangerHighlight = Color(0xFF565368),
            pillarLight = Color(0xFFF6F5FF),
            pillarShadow = Color(0xFFC8C5E8)
        ),
        LevelPalette(
            name = "Cyber Cyan",
            primaryTop = Color(0xFF00B8FF),
            primarySide = Color(0xFF0072B5),
            primaryHighlight = Color(0xFF7BE0FF),
            dangerTop = Color(0xFF2B2C3A),
            dangerSide = Color(0xFF151620),
            dangerHighlight = Color(0xFF55586E),
            pillarLight = Color(0xFFF4FAFF),
            pillarShadow = Color(0xFFC3D7EB)
        ),
        LevelPalette(
            name = "Toxic Emerald",
            primaryTop = Color(0xFF22D975),
            primarySide = Color(0xFF0D8F49),
            primaryHighlight = Color(0xFF8CFFBE),
            dangerTop = Color(0xFF262E2C),
            dangerSide = Color(0xFF131817),
            dangerHighlight = Color(0xFF4C5E59),
            pillarLight = Color(0xFFF2FFF8),
            pillarShadow = Color(0xFFBFE2CE)
        ),
        LevelPalette(
            name = "Blazing Sunset",
            primaryTop = Color(0xFFFF7722),
            primarySide = Color(0xFFB84300),
            primaryHighlight = Color(0xFFFFBA7A),
            dangerTop = Color(0xFF33292D),
            dangerSide = Color(0xFF1A1417),
            dangerHighlight = Color(0xFF614D56),
            pillarLight = Color(0xFFFFF7F2),
            pillarShadow = Color(0xFFE6C8BA)
        ),
        LevelPalette(
            name = "Neon Magenta",
            primaryTop = Color(0xFFFF2FA8),
            primarySide = Color(0xFFB00E6C),
            primaryHighlight = Color(0xFFFF88CE),
            dangerTop = Color(0xFF2F2636),
            dangerSide = Color(0xFF18121C),
            dangerHighlight = Color(0xFF5C4B69),
            pillarLight = Color(0xFFFFF4FA),
            pillarShadow = Color(0xFFE3C2D6)
        ),
        LevelPalette(
            name = "Cobalt Frost",
            primaryTop = Color(0xFF3B6EFF),
            primarySide = Color(0xFF1A3DA8),
            primaryHighlight = Color(0xFF8FB0FF),
            dangerTop = Color(0xFF262A3A),
            dangerSide = Color(0xFF131620),
            dangerHighlight = Color(0xFF4F5773),
            pillarLight = Color(0xFFF2F6FF),
            pillarShadow = Color(0xFFC2CEE8)
        ),
        LevelPalette(
            name = "Coral Reef",
            primaryTop = Color(0xFFFF5277),
            primarySide = Color(0xFFB82144),
            primaryHighlight = Color(0xFFFF9EB3),
            dangerTop = Color(0xFF2D2832),
            dangerSide = Color(0xFF161319),
            dangerHighlight = Color(0xFF584E62),
            pillarLight = Color(0xFFFFF5F7),
            pillarShadow = Color(0xFFE6C5CD)
        ),
        LevelPalette(
            name = "Glacier Frost",
            primaryTop = Color(0xFF39D7FF),
            primarySide = Color(0xFF007EA8),
            primaryHighlight = Color(0xFFBAF4FF),
            dangerTop = Color(0xFF21303E),
            dangerSide = Color(0xFF101921),
            dangerHighlight = Color(0xFF47637A),
            pillarLight = Color(0xFFF2FBFF),
            pillarShadow = Color(0xFFBDD8E8)
        ),
        LevelPalette(
            name = "Molten Obsidian",
            primaryTop = Color(0xFFFF5E1A),
            primarySide = Color(0xFFA82400),
            primaryHighlight = Color(0xFFFFC178),
            dangerTop = Color(0xFF2B2323),
            dangerSide = Color(0xFF141010),
            dangerHighlight = Color(0xFF5E4742),
            pillarLight = Color(0xFFFFF5EE),
            pillarShadow = Color(0xFFE3C0AE)
        ),
        LevelPalette(
            name = "Solar Jade",
            primaryTop = Color(0xFF14D9B8),
            primarySide = Color(0xFF00806D),
            primaryHighlight = Color(0xFF8CFFEB),
            dangerTop = Color(0xFF222E2D),
            dangerSide = Color(0xFF101716),
            dangerHighlight = Color(0xFF475E5C),
            pillarLight = Color(0xFFF2FFFC),
            pillarShadow = Color(0xFFBADED8)
        ),
        LevelPalette(
            name = "Royal Indigo",
            primaryTop = Color(0xFF6B5BFF),
            primarySide = Color(0xFF3624B8),
            primaryHighlight = Color(0xFFB3AAFF),
            dangerTop = Color(0xFF242336),
            dangerSide = Color(0xFF12111C),
            dangerHighlight = Color(0xFF4E4B6E),
            pillarLight = Color(0xFFF6F5FF),
            pillarShadow = Color(0xFFC4C2E8)
        )
    )

    private val bankHeistPalettes = listOf(
        LevelPalette(
            name = "City Bank Vault",
            primaryTop = Color(0xFF0EC98A),
            primarySide = Color(0xFF007D53),
            primaryHighlight = Color(0xFF79F7CA),
            dangerTop = Color(0xFF252834),
            dangerSide = Color(0xFF12141C),
            dangerHighlight = Color(0xFF4D5268),
            pillarLight = Color(0xFFF3F8FF),
            pillarShadow = Color(0xFFC2D0E6)
        ),
        LevelPalette(
            name = "Sapphire Safe",
            primaryTop = Color(0xFF1FA4FF),
            primarySide = Color(0xFF005EA8),
            primaryHighlight = Color(0xFF8AD4FF),
            dangerTop = Color(0xFF252A36),
            dangerSide = Color(0xFF12151E),
            dangerHighlight = Color(0xFF4E576E),
            pillarLight = Color(0xFFF2F8FF),
            pillarShadow = Color(0xFFBFD0E6)
        ),
        LevelPalette(
            name = "Ruby Reserve",
            primaryTop = Color(0xFFE83A63),
            primarySide = Color(0xFF9C1637),
            primaryHighlight = Color(0xFFFF8AA6),
            dangerTop = Color(0xFF2B2630),
            dangerSide = Color(0xFF16131A),
            dangerHighlight = Color(0xFF574C61),
            pillarLight = Color(0xFFFFF3F6),
            pillarShadow = Color(0xFFE3C2CB)
        ),
        LevelPalette(
            name = "Mint Treasury",
            primaryTop = Color(0xFF2BD6C4),
            primarySide = Color(0xFF0C877B),
            primaryHighlight = Color(0xFF91FFF3),
            dangerTop = Color(0xFF252E30),
            dangerSide = Color(0xFF121718),
            dangerHighlight = Color(0xFF4D5E62),
            pillarLight = Color(0xFFF2FFFD),
            pillarShadow = Color(0xFFBEDCD8)
        ),
        LevelPalette(
            name = "Amber Vault",
            primaryTop = Color(0xFFFFA726),
            primarySide = Color(0xFFBF5F00),
            primaryHighlight = Color(0xFFFFE082),
            dangerTop = Color(0xFF2C2724),
            dangerSide = Color(0xFF161312),
            dangerHighlight = Color(0xFF5E524A),
            pillarLight = Color(0xFFFFFAF2),
            pillarShadow = Color(0xFFE8CEAF)
        ),
        LevelPalette(
            name = "Amethyst Safe",
            primaryTop = Color(0xFFAB47BC),
            primarySide = Color(0xFF6A1B9A),
            primaryHighlight = Color(0xFFE1BEE7),
            dangerTop = Color(0xFF2A2430),
            dangerSide = Color(0xFF151218),
            dangerHighlight = Color(0xFF594B66),
            pillarLight = Color(0xFFFCF5FF),
            pillarShadow = Color(0xFFDFC7E8)
        )
    )

    private val goldBonusPalettes = listOf(
        LevelPalette(
            name = "Golden Treasury",
            primaryTop = Color(0xFFFFD028),
            primarySide = Color(0xFFC27A00),
            primaryHighlight = Color(0xFFFFF49A),
            dangerTop = Color(0xFF2A2935),
            dangerSide = Color(0xFF15141C),
            dangerHighlight = Color(0xFF535065),
            pillarLight = Color(0xFFFFFBF0),
            pillarShadow = Color(0xFFE7D18E)
        ),
        LevelPalette(
            name = "Amber Bullion",
            primaryTop = Color(0xFFFFB21E),
            primarySide = Color(0xFFB86300),
            primaryHighlight = Color(0xFFFFE485),
            dangerTop = Color(0xFF2A2935),
            dangerSide = Color(0xFF15141C),
            dangerHighlight = Color(0xFF535065),
            pillarLight = Color(0xFFFFFAF0),
            pillarShadow = Color(0xFFE8C995)
        ),
        LevelPalette(
            name = "Royal Sunburst",
            primaryTop = Color(0xFFFFE138),
            primarySide = Color(0xFFC48E00),
            primaryHighlight = Color(0xFFFFFFB3),
            dangerTop = Color(0xFF2A2935),
            dangerSide = Color(0xFF15141C),
            dangerHighlight = Color(0xFF535065),
            pillarLight = Color(0xFFFFFDF2),
            pillarShadow = Color(0xFFE8D99B)
        )
    )

    private fun stageCycleForLevel(level: Int): Int {
        val safeLevel = level.coerceAtLeast(1)
        return if (safeLevel <= 1) 0 else (safeLevel - 2) / 3
    }

    fun themeForLevel(level: Int): StageTheme {
        val safeLevel = level.coerceAtLeast(1)
        if (safeLevel == 1) return StageTheme.SUPERVILLAINS // Dedicated Tutorial Tower
        return when ((safeLevel - 2) % 3) {
            0 -> StageTheme.SUPERVILLAINS
            1 -> StageTheme.BANK_HEIST
            else -> StageTheme.GOLD_BONUS
        }
    }

    fun paletteForLevel(level: Int): LevelPalette {
        if (level == 1) return villainPalettes[2] // Bright friendly Cyber Cyan for Level 1 Tutorial
        val theme = themeForLevel(level)
        val backdrop = backdropForLevel(level)
        val cycle = stageCycleForLevel(level)
        return when (theme) {
            StageTheme.GOLD_BONUS -> when (backdrop) {
                BackdropTheme.CLOUD_TEMPLES -> goldBonusPalettes[2] // Royal Sunburst
                BackdropTheme.FLOATING_ISLANDS -> goldBonusPalettes[0] // Golden Treasury
                BackdropTheme.VOLCANO_CITADEL -> goldBonusPalettes[1] // Amber Bullion
                else -> goldBonusPalettes[cycle % goldBonusPalettes.size]
            }
            StageTheme.BANK_HEIST -> bankHeistPalettes[cycle % bankHeistPalettes.size]
            StageTheme.SUPERVILLAINS -> when (backdrop) {
                BackdropTheme.SKY_CITY -> listOf(villainPalettes[0], villainPalettes[6], villainPalettes[11])[cycle % 3]
                BackdropTheme.FLOATING_ISLANDS -> listOf(villainPalettes[3], villainPalettes[10], villainPalettes[2])[cycle % 3]
                BackdropTheme.SUNSET_SKYLINE -> listOf(villainPalettes[4], villainPalettes[5], villainPalettes[7])[cycle % 3]
                BackdropTheme.CLOUD_TEMPLES -> listOf(villainPalettes[2], villainPalettes[1], villainPalettes[11])[cycle % 3]
                BackdropTheme.SNOW_PEAKS -> listOf(villainPalettes[8], villainPalettes[6], villainPalettes[10])[cycle % 3]
                BackdropTheme.VOLCANO_CITADEL -> listOf(villainPalettes[9], villainPalettes[4], villainPalettes[0])[cycle % 3]
            }
        }
    }

    fun backdropForLevel(level: Int): BackdropTheme {
        val safeLevel = level.coerceAtLeast(1)
        if (safeLevel == 1) return BackdropTheme.CLOUD_TEMPLES // Bright welcoming sky for the Tutorial Tower
        val theme = themeForLevel(safeLevel)
        val cycle = stageCycleForLevel(safeLevel)
        return when (theme) {
            // Bank Heist stays in the classic Sky City metropolis (daytime city banks & masked robbers)
            StageTheme.BANK_HEIST -> BackdropTheme.SKY_CITY
            // Gold Rush rotates through all 6 scenic worlds, offset so consecutive levels stay visually fresh
            StageTheme.GOLD_BONUS -> when (cycle % 6) {
                0 -> BackdropTheme.SUNSET_SKYLINE
                1 -> BackdropTheme.CLOUD_TEMPLES
                2 -> BackdropTheme.SNOW_PEAKS
                3 -> BackdropTheme.VOLCANO_CITADEL
                4 -> BackdropTheme.FLOATING_ISLANDS
                else -> BackdropTheme.SKY_CITY
            }
            // Supervillains cycle cleanly across all 6 themed worlds right from Level 2
            StageTheme.SUPERVILLAINS -> when (cycle % 6) {
                0 -> BackdropTheme.SNOW_PEAKS
                1 -> BackdropTheme.VOLCANO_CITADEL
                2 -> BackdropTheme.FLOATING_ISLANDS
                3 -> BackdropTheme.SUNSET_SKYLINE
                4 -> BackdropTheme.CLOUD_TEMPLES
                else -> BackdropTheme.SKY_CITY
            }
        }
    }

    fun shapeForLevel(level: Int): com.example.game.model.BarrierShape {
        val safeLevel = level.coerceAtLeast(1)
        if (safeLevel == 1) return com.example.game.model.BarrierShape.CIRCLE
        val rotation = listOf(
            com.example.game.model.BarrierShape.HEXAGON,
            com.example.game.model.BarrierShape.SQUARE,
            com.example.game.model.BarrierShape.STAR,
            com.example.game.model.BarrierShape.OCTAGON,
            com.example.game.model.BarrierShape.FLOWER,
            com.example.game.model.BarrierShape.GEAR,
            com.example.game.model.BarrierShape.DIAMOND,
            com.example.game.model.BarrierShape.CIRCLE
        )
        return rotation[(safeLevel - 2) % rotation.size]
    }

    fun isBankEmployeeHeist(level: Int): Boolean {
        if (themeForLevel(level) != StageTheme.BANK_HEIST) return false
        return stageCycleForLevel(level) % 2 == 0
    }

    fun isPetRescueLevel(level: Int): Boolean {
        if (themeForLevel(level) != StageTheme.BANK_HEIST) return false
        if (isBankEmployeeHeist(level)) return false
        val nonEmployeeCycle = stageCycleForLevel(level) / 2
        val slot = nonEmployeeCycle % 6
        return slot == 0 || slot == 2
    }

    fun superchargeThresholdForRings(playableRingCount: Int): Int = when {
        playableRingCount <= 12 -> 3
        playableRingCount <= 18 -> 4
        else -> 5
    }

    private fun generateTutorialTower(): List<PlatformRing> {
        val tutorialSlabs = TUTORIAL_SLAB_COUNT
        val rings = ArrayList<PlatformRing>(tutorialSlabs + 1)
        var currentWorldY = 0f
        for (ringIdx in 0 until tutorialSlabs) {
            currentWorldY += if (ringIdx == 0) RING_SPACING_WORLD else BOSS_GUARD_SPACING_WORLD
            val segments = (0 until SECTORS_PER_RING).map { sectorIdx ->
                TowerSegment(
                    id = ringIdx * SECTORS_PER_RING + sectorIdx,
                    sectorIndex = sectorIdx,
                    startDeg = sectorIdx * SECTOR_SWEEP_DEG - SECTOR_SWEEP_DEG / 2f,
                    sweepDeg = SECTOR_SWEEP_DEG,
                    type = SegmentType.BREAKABLE
                )
            }
            rings.add(
                PlatformRing(
                    index = ringIdx,
                    worldY = currentWorldY,
                    segments = segments,
                    villains = emptyList(),
                    coins = emptyList(),
                    isFinish = false,
                    isBossGuard = false
                )
            )
        }
        val finishSegments = (0 until SECTORS_PER_RING).map { sectorIdx ->
            TowerSegment(
                id = tutorialSlabs * SECTORS_PER_RING + sectorIdx,
                sectorIndex = sectorIdx,
                startDeg = sectorIdx * SECTOR_SWEEP_DEG - SECTOR_SWEEP_DEG / 2f,
                sweepDeg = SECTOR_SWEEP_DEG,
                type = SegmentType.FINISH
            )
        }
        rings.add(
            PlatformRing(
                index = tutorialSlabs,
                worldY = currentWorldY + BOSS_TO_GUARD_CLEARANCE_WORLD,
                segments = finishSegments,
                villains = emptyList(),
                coins = emptyList(),
                isFinish = true
            )
        )
        return rings
    }

    /**
     * Builds an Animal Rescue endurance tower inspired by the tutorial stack:
     * - Zero villains or robbers anywhere on the tower
     * - Many closely-stacked barriers (38..48 slabs) with rhythmic breathing spaces
     * - Black DANGER zones on every barrier requiring timing and hovering
     * - Lost kitten or puppy waiting safely on the white platform at the bottom
     */
    private fun generatePetRescueTower(level: Int): List<PlatformRing> {
        val rng = Random(level * 7919 + 55109)
        val stageCycle = stageCycleForLevel(level)
        val nonEmployeeCycle = stageCycle / 2
        val rescueKind = if (nonEmployeeCycle % 6 == 0) {
            BarrierOccupantKind.RESCUE_KITTEN
        } else {
            BarrierOccupantKind.RESCUE_PET
        }
        val slabCount = when (nonEmployeeCycle % 3) {
            0 -> 38
            1 -> 44
            else -> 48
        }
        val rings = ArrayList<PlatformRing>(slabCount + 1)
        var currentWorldY = 0f
        var safeAnchor = 0

        for (ringIdx in 0 until slabCount) {
            val isBreatherSpacing = ringIdx == 0 || (ringIdx % 9 == 0)
            currentWorldY += if (isBreatherSpacing) RING_SPACING_WORLD else BOSS_GUARD_SPACING_WORLD
            val sectorTypes = MutableList(SECTORS_PER_RING) { SegmentType.BREAKABLE }

            if (ringIdx == 0) {
                // Friendly entry slab showing colored zones, gap, and first black danger cue clearly
                sectorTypes[0] = SegmentType.BREAKABLE
                sectorTypes[1] = SegmentType.BREAKABLE
                sectorTypes[2] = SegmentType.GAP
                sectorTypes[3] = SegmentType.GAP
                sectorTypes[6] = SegmentType.DANGER
                sectorTypes[7] = SegmentType.DANGER
                safeAnchor = 0
            } else {
                // Gentle drifting safe window so dense stacks feel rhythmic and always solvable
                val shift = rng.nextInt(-1, 2)
                safeAnchor = ((safeAnchor + shift) % SECTORS_PER_RING + SECTORS_PER_RING) % SECTORS_PER_RING
                val gapSector = (safeAnchor + rng.nextInt(1, 3)) % SECTORS_PER_RING
                sectorTypes[gapSector] = SegmentType.GAP
                if (ringIdx % 4 == 0) {
                    sectorTypes[(gapSector + 6) % SECTORS_PER_RING] = SegmentType.GAP
                }

                // Scale black hazard segments gradually from 3 up to 5 across the tall stack
                val progress = ringIdx.toFloat() / (slabCount - 1).coerceAtLeast(1)
                val dangerTarget = when {
                    progress < 0.25f -> 3
                    progress < 0.65f -> 4
                    else -> rng.nextInt(4, 6)
                }
                var placedDanger = 0
                var cursor = (gapSector + 3) % SECTORS_PER_RING
                var guard = 0
                while (placedDanger < dangerTarget && guard < SECTORS_PER_RING * 2) {
                    if (cursor != safeAnchor &&
                        cursor != (safeAnchor + 1) % SECTORS_PER_RING &&
                        sectorTypes[cursor] == SegmentType.BREAKABLE &&
                        sectorTypes.count { it == SegmentType.BREAKABLE } > 4
                    ) {
                        sectorTypes[cursor] = SegmentType.DANGER
                        placedDanger++
                    }
                    cursor = (cursor + 1) % SECTORS_PER_RING
                    guard++
                }
            }

            val segments = sectorTypes.mapIndexed { sectorIdx, type ->
                TowerSegment(
                    id = ringIdx * SECTORS_PER_RING + sectorIdx,
                    sectorIndex = sectorIdx,
                    startDeg = sectorIdx * SECTOR_SWEEP_DEG - SECTOR_SWEEP_DEG / 2f,
                    sweepDeg = SECTOR_SWEEP_DEG,
                    type = type
                )
            }
            val breakableSectors = segments.filter { it.type == SegmentType.BREAKABLE }
            val coins = if (breakableSectors.isNotEmpty() && ringIdx > 0 && rng.nextFloat() < 0.24f) {
                breakableSectors.shuffled(rng).take(1).mapIndexed { cIdx, seg ->
                    PlatformCoin(
                        id = ringIdx * 100 + cIdx,
                        ringIndex = ringIdx,
                        sectorIndex = seg.sectorIndex,
                        angleDeg = seg.startDeg + seg.sweepDeg * 0.5f,
                        animPhase = rng.nextFloat() * 6.28f,
                        collected = false
                    )
                }
            } else {
                emptyList()
            }

            rings.add(
                PlatformRing(
                    index = ringIdx,
                    worldY = currentWorldY,
                    segments = segments,
                    villains = emptyList(),
                    coins = coins,
                    isFinish = false,
                    isBossGuard = false
                )
            )
        }

        val finishSegments = (0 until SECTORS_PER_RING).map { sectorIdx ->
            TowerSegment(
                id = slabCount * SECTORS_PER_RING + sectorIdx,
                sectorIndex = sectorIdx,
                startDeg = sectorIdx * SECTOR_SWEEP_DEG - SECTOR_SWEEP_DEG / 2f,
                sweepDeg = SECTOR_SWEEP_DEG,
                type = SegmentType.FINISH
            )
        }
        rings.add(
            PlatformRing(
                index = slabCount,
                worldY = currentWorldY + BOSS_TO_GUARD_CLEARANCE_WORLD,
                segments = finishSegments,
                villains = listOf(
                    PlatformVillain(
                        id = slabCount * 100 + 99,
                        ringIndex = slabCount,
                        sectorIndex = 0,
                        angleDeg = 0f,
                        animPhase = 0f,
                        scaleFactor = 0.56f,
                        alive = true,
                        isBoss = false,
                        kind = rescueKind,
                        rescued = false,
                        skinIndex = 0
                    )
                ),
                coins = emptyList(),
                isFinish = true
            )
        )
        return rings
    }

    fun generateTower(level: Int): List<PlatformRing> {
        if (level == 1) return generateTutorialTower()
        if (isPetRescueLevel(level)) return generatePetRescueTower(level)
        val theme = themeForLevel(level)
        val backdrop = backdropForLevel(level)
        val rng = Random(level * 7919 + 104729)
        val stageCycle = stageCycleForLevel(level)
        // Vary stage lengths with richer medium/long towers alongside brisk sprints
        val totalPlayableRings = when {
            level == 1 -> TUTORIAL_SLAB_COUNT
            theme == StageTheme.GOLD_BONUS -> when (stageCycle % 4) {
                0 -> 16  // Generous golden rush
                1 -> 24  // Long golden cascade
                2 -> 12  // Brisk golden sprint
                else -> 20 // Rich golden tower
            }
            else -> when (stageCycle % 4) {
                0 -> 16 + rng.nextInt(0, 3)   // Solid medium tower (16-18)
                1 -> 24 + rng.nextInt(0, 4)   // Long gauntlet (24-27)
                2 -> 30 + rng.nextInt(0, 5)   // Epic tall tower (30-34)
                else -> 13 + rng.nextInt(0, 3) // Brisk tower (13-15)
            }
        }
        val rings = ArrayList<PlatformRing>(totalPlayableRings + 1)

        var lastSafeSector = 0
        var currentWorldY = 0f
        val bossGuardStartIdx = if (theme != StageTheme.GOLD_BONUS && totalPlayableRings >= BOSS_GUARD_COUNT + 1) {
            totalPlayableRings - BOSS_GUARD_COUNT
        } else {
            totalPlayableRings
        }
        // Single anchor for the 3 Boss Guard exit zones so their destruction/exit windows sit right near each other
        val bossGuardBaseExit = if (theme == StageTheme.BANK_HEIST) {
            4 // Keeps sector 0 as DANGER across all 3 guard rings (ROBBER_BOSS stands on sector 0)
        } else {
            rng.nextInt(0, SECTORS_PER_RING)
        }

        // Optional mid-stage tight barrier clusters (3, 4, or 5 closely-stacked slabs) — never removes the 3 Boss Guard slabs!
        data class MidCluster(val startIdx: Int, val size: Int, val baseExit: Int)
        val midClusters = ArrayList<MidCluster>()
        if (theme != StageTheme.GOLD_BONUS) {
            val minStart = 3
            val maxEnd = bossGuardStartIdx - 3 // Keep >= 3 normal slabs before the Boss Guard stack
            if (totalPlayableRings >= 28 && maxEnd - minStart >= 13) {
                val firstSize = intArrayOf(3, 4)[rng.nextInt(0, 2)]
                val secondSize = intArrayOf(4, 5)[rng.nextInt(0, 2)]
                val firstStart = minStart + rng.nextInt(0, 3)
                val secondStart = (firstStart + firstSize + 4 + rng.nextInt(0, 3))
                    .coerceAtMost(maxEnd - secondSize)
                midClusters.add(MidCluster(firstStart, firstSize, rng.nextInt(0, SECTORS_PER_RING)))
                if (secondStart >= firstStart + firstSize + 3) {
                    midClusters.add(MidCluster(secondStart, secondSize, rng.nextInt(0, SECTORS_PER_RING)))
                }
            } else if (totalPlayableRings >= 18 && maxEnd - minStart >= 6) {
                val clusterSize = intArrayOf(3, 4, 5)[(stageCycle + rng.nextInt(0, 3)) % 3]
                val safeSize = clusterSize.coerceAtMost(maxEnd - minStart)
                val startRange = (maxEnd - safeSize - minStart).coerceAtLeast(0)
                val startIdx = minStart + if (startRange > 0) rng.nextInt(0, startRange + 1) else 0
                midClusters.add(MidCluster(startIdx, safeSize, rng.nextInt(0, SECTORS_PER_RING)))
            } else if (level >= 3 && maxEnd - minStart >= 4 && rng.nextFloat() < 0.65f) {
                val clusterSize = intArrayOf(3, 4)[rng.nextInt(0, 2)].coerceAtMost(maxEnd - minStart)
                val startRange = (maxEnd - clusterSize - minStart).coerceAtLeast(0)
                val startIdx = minStart + if (startRange > 0) rng.nextInt(0, startRange + 1) else 0
                midClusters.add(MidCluster(startIdx, clusterSize, rng.nextInt(0, SECTORS_PER_RING)))
            }
        }

        for (ringIdx in 0 until totalPlayableRings) {
            val isBossGuard = theme != StageTheme.GOLD_BONUS && ringIdx >= bossGuardStartIdx
            val guardOrder = ringIdx - bossGuardStartIdx // 0 (top), 1 (middle), 2 (bottom closest to boss)
            val midCluster = if (!isBossGuard) {
                midClusters.firstOrNull { ringIdx >= it.startIdx && ringIdx < it.startIdx + it.size }
            } else {
                null
            }
            val midClusterOrder = if (midCluster != null) ringIdx - midCluster.startIdx else -1
            val isTopOfMidCluster = midCluster != null && midClusterOrder == 0
            val isLowerMidCluster = midCluster != null && midClusterOrder > 0

            val stepSpacing = when {
                ringIdx == 0 -> RING_SPACING_WORLD
                isBossGuard && guardOrder == 0 -> RING_SPACING_WORLD
                isBossGuard -> BOSS_GUARD_SPACING_WORLD
                isTopOfMidCluster -> RING_SPACING_WORLD
                isLowerMidCluster -> BOSS_GUARD_SPACING_WORLD
                else -> RING_SPACING_WORLD
            }
            currentWorldY += stepSpacing
            val worldY = currentWorldY
            val isTopGuardRing = theme != StageTheme.GOLD_BONUS && isBossGuard && guardOrder == 0
            val sectorTypes = MutableList(SECTORS_PER_RING) { SegmentType.BREAKABLE }

            if (isBossGuard) {
                // Build 3 slim Boss guard rings directly ABOVE the Boss/Finish ring:
                // - Narrow gap between them (BOSS_GUARD_SPACING_WORLD) so they read as a tight 3-slab fortress with clear thin separation
                // - 8/12 black DANGER sectors, with the 3 destruction/exit zones clustered close together (shifted by just 1 sector each)
                for (s in 0 until SECTORS_PER_RING) {
                    sectorTypes[s] = SegmentType.DANGER
                }
                val exitStart = (bossGuardBaseExit + guardOrder) % SECTORS_PER_RING
                val gapOffset = when (guardOrder) {
                    0 -> 1
                    1 -> 2
                    else -> 1
                }
                for (offset in 0..3) {
                    val idx = (exitStart + offset) % SECTORS_PER_RING
                    sectorTypes[idx] = if (offset == gapOffset) SegmentType.GAP else SegmentType.BREAKABLE
                }
            } else if (midCluster != null) {
                // Mid-stage tight fortress cluster (3, 4, or 5 closely-stacked slabs):
                // - 7/12 black DANGER sectors, 5-sector safe zone (1 GAP + 4 BREAKABLE) kept tightly aligned
                for (s in 0 until SECTORS_PER_RING) {
                    sectorTypes[s] = SegmentType.DANGER
                }
                val gentleShift = when (midClusterOrder % 3) {
                    0 -> 0
                    1 -> 1
                    else -> 0
                }
                val exitStart = (midCluster.baseExit + gentleShift) % SECTORS_PER_RING
                val gapOffset = if (midClusterOrder % 2 == 0) 2 else 1
                for (offset in 0..4) {
                    val idx = (exitStart + offset) % SECTORS_PER_RING
                    sectorTypes[idx] = if (offset == gapOffset) SegmentType.GAP else SegmentType.BREAKABLE
                }
                lastSafeSector = (exitStart + gapOffset) % SECTORS_PER_RING
            } else {
                // Carve clean gap openings; in GOLD_BONUS only, gaps widen progressively as hero descends
                val gapWidth = when {
                    theme == StageTheme.GOLD_BONUS -> {
                        val progress = ringIdx.toFloat() / (totalPlayableRings - 1).coerceAtLeast(1)
                        (1 + (progress * 5f).toInt()).coerceIn(1, 6)
                    }
                    level <= 2 && ringIdx % 2 == 0 -> 3
                    else -> 2
                }
                val shift = if (ringIdx == 0) 0 else rng.nextInt(-2, 3)
                val gapStart = ((lastSafeSector + shift) % SECTORS_PER_RING + SECTORS_PER_RING) % SECTORS_PER_RING
                for (g in 0 until gapWidth) {
                    sectorTypes[(gapStart + g) % SECTORS_PER_RING] = SegmentType.GAP
                }
                lastSafeSector = gapStart

                if (theme != StageTheme.GOLD_BONUS && (ringIdx % 3 == 1 || level <= 3)) {
                    val oppStart = (gapStart + 6) % SECTORS_PER_RING
                    sectorTypes[oppStart] = SegmentType.GAP
                    if (level <= 2) {
                        sectorTypes[(oppStart + 1) % SECTORS_PER_RING] = SegmentType.GAP
                    }
                }

                // Gold Bonus stage has ZERO danger segments — pure golden barrier smashing & coin rush!
                val dangerCount = when {
                    theme == StageTheme.GOLD_BONUS -> 0
                    ringIdx == 0 -> 2
                    level <= 2 -> rng.nextInt(2, 4)
                    level <= 6 -> rng.nextInt(3, 5)
                    else -> rng.nextInt(3, 5)
                }

                var placedDanger = 0
                val dangerAnchor = (gapStart + gapWidth + rng.nextInt(1, 3)) % SECTORS_PER_RING
                var cursor = dangerAnchor
                var guard = 0
                while (placedDanger < dangerCount && guard < SECTORS_PER_RING * 2) {
                    if (sectorTypes[cursor] == SegmentType.BREAKABLE) {
                        val remainingBreakable = sectorTypes.count { it == SegmentType.BREAKABLE }
                        if (remainingBreakable > 3) {
                            sectorTypes[cursor] = SegmentType.DANGER
                            placedDanger++
                        }
                    }
                    cursor = (cursor + 1) % SECTORS_PER_RING
                    guard++
                }

                if (ringIdx == 0) {
                    if (theme == StageTheme.GOLD_BONUS) {
                        sectorTypes[0] = SegmentType.BREAKABLE
                        sectorTypes[1] = SegmentType.BREAKABLE
                        sectorTypes[2] = SegmentType.BREAKABLE
                        sectorTypes[6] = SegmentType.GAP
                    } else {
                        sectorTypes[0] = SegmentType.GAP
                        sectorTypes[11] = SegmentType.GAP
                        sectorTypes[1] = SegmentType.BREAKABLE
                        sectorTypes[2] = SegmentType.BREAKABLE
                    }
                }
            }

            val segments = sectorTypes.mapIndexed { sectorIdx, type ->
                TowerSegment(
                    id = ringIdx * SECTORS_PER_RING + sectorIdx,
                    sectorIndex = sectorIdx,
                    startDeg = sectorIdx * SECTOR_SWEEP_DEG - SECTOR_SWEEP_DEG / 2f,
                    sweepDeg = SECTOR_SWEEP_DEG,
                    type = type
                )
            }

            val breakableSectors = segments.filter { it.type == SegmentType.BREAKABLE }

            // Place world-exclusive villains / robbers / guarding Suit Robber Boss
            val villains = when {
                theme == StageTheme.GOLD_BONUS -> emptyList()
                isTopGuardRing && theme == StageTheme.BANK_HEIST -> {
                    // Bank employee heist (money-bag robbers) keeps masked black-suit ROBBER_BOSS;
                    // armed masked robber stages exclusively use the bald unmasked WHITE_SUIT_BOSS.
                    val bossSeg = segments[0]
                    val bossKind = if (isBankEmployeeHeist(level)) {
                        BarrierOccupantKind.ROBBER_BOSS
                    } else {
                        BarrierOccupantKind.WHITE_SUIT_BOSS
                    }
                    listOf(
                        PlatformVillain(
                            id = ringIdx * 100 + 88,
                            ringIndex = ringIdx,
                            sectorIndex = bossSeg.sectorIndex,
                            angleDeg = bossSeg.startDeg + bossSeg.sweepDeg * 0.5f,
                            animPhase = 0f,
                            scaleFactor = 1.34f,
                            alive = true,
                            isBoss = true,
                            kind = bossKind,
                            skinIndex = 0,
                            requiresMaxSpeed = false
                        )
                    )
                }
                isTopGuardRing -> {
                    // Supervillain guard stands cleanly on top of the HIGHEST guard barrier
                    breakableSectors.take(1).mapIndexed { vIdx, seg ->
                        val occupantKind = when (backdrop) {
                            BackdropTheme.SKY_CITY -> BarrierOccupantKind.SUPERVILLAIN
                            BackdropTheme.SUNSET_SKYLINE -> BarrierOccupantKind.MECH_VILLAIN
                            BackdropTheme.FLOATING_ISLANDS -> BarrierOccupantKind.SKY_GOLEM
                            BackdropTheme.CLOUD_TEMPLES -> BarrierOccupantKind.NINJA_VILLAIN
                            BackdropTheme.SNOW_PEAKS -> BarrierOccupantKind.ICE_KNIGHT
                            BackdropTheme.VOLCANO_CITADEL -> BarrierOccupantKind.MAGMA_BRUTE
                        }
                        PlatformVillain(
                            id = ringIdx * 100 + vIdx,
                            ringIndex = ringIdx,
                            sectorIndex = seg.sectorIndex,
                            angleDeg = seg.startDeg + seg.sweepDeg * 0.5f,
                            animPhase = rng.nextFloat() * 6.28f,
                            scaleFactor = 1.05f,
                            alive = true,
                            isBoss = false,
                            kind = occupantKind,
                            skinIndex = 0,
                            requiresMaxSpeed = false
                        )
                    }
                }
                (isBossGuard && !isTopGuardRing) || isLowerMidCluster -> {
                    // Keep lower slabs of tight stacks uncluttered so the top villain stands cleanly above the whole stack
                    emptyList()
                }
                else -> {
                    val villainTargetCount = when {
                        isTopOfMidCluster -> 1
                        ringIdx == 0 -> 2
                        level <= 2 -> rng.nextInt(1, 3)
                        else -> rng.nextInt(2, 4)
                    }.coerceAtMost(breakableSectors.size)

                    val chosenSegments = if (ringIdx == 0) {
                        listOfNotNull(
                            segments.getOrNull(1)?.takeIf { it.type == SegmentType.BREAKABLE },
                            segments.getOrNull(10)?.takeIf { it.type == SegmentType.BREAKABLE },
                            segments.getOrNull(2)?.takeIf { it.type == SegmentType.BREAKABLE }
                        ).take(villainTargetCount)
                    } else {
                        breakableSectors.shuffled(rng).distinctBy { it.sectorIndex / 2 }.take(villainTargetCount)
                    }

                    val bankEmployeeHeist = isBankEmployeeHeist(level)
                    chosenSegments.mapIndexed { vIdx, seg ->
                        val occupantKind = when (theme) {
                            // Bank Heist in Sky City:
                            // - Money-bag robbers (ROBBER) when rescuing a Bank Employee
                            // - Weapon-only robbers (ROBBER_ARMED) when rescuing a civilian or pet
                            StageTheme.BANK_HEIST -> if (bankEmployeeHeist) {
                                BarrierOccupantKind.ROBBER
                            } else {
                                BarrierOccupantKind.ROBBER_ARMED
                            }
                            // Strict 1-to-1 world-to-enemy binding so villains never appear in mismatched worlds
                            StageTheme.SUPERVILLAINS -> when (backdrop) {
                                BackdropTheme.SKY_CITY -> BarrierOccupantKind.SUPERVILLAIN
                                BackdropTheme.SUNSET_SKYLINE -> BarrierOccupantKind.MECH_VILLAIN
                                BackdropTheme.FLOATING_ISLANDS -> BarrierOccupantKind.SKY_GOLEM
                                BackdropTheme.CLOUD_TEMPLES -> BarrierOccupantKind.NINJA_VILLAIN
                                BackdropTheme.SNOW_PEAKS -> BarrierOccupantKind.ICE_KNIGHT
                                BackdropTheme.VOLCANO_CITADEL -> BarrierOccupantKind.MAGMA_BRUTE
                            }
                            StageTheme.GOLD_BONUS -> BarrierOccupantKind.SUPERVILLAIN
                        }
                        val baseScale = when (occupantKind) {
                            BarrierOccupantKind.SKY_GOLEM -> 1.06f
                            BarrierOccupantKind.MECH_VILLAIN -> 1.08f
                            BarrierOccupantKind.ICE_KNIGHT -> 1.08f
                            BarrierOccupantKind.MAGMA_BRUTE -> 1.06f
                            BarrierOccupantKind.NINJA_VILLAIN -> 1.02f
                            BarrierOccupantKind.ROBBER -> 1.02f
                            BarrierOccupantKind.ROBBER_ARMED -> 1.06f
                            else -> 0.96f + rng.nextFloat() * 0.08f
                        }
                        PlatformVillain(
                            id = ringIdx * 100 + vIdx,
                            ringIndex = ringIdx,
                            sectorIndex = seg.sectorIndex,
                            angleDeg = seg.startDeg + seg.sweepDeg * 0.5f,
                            animPhase = rng.nextFloat() * 6.28f,
                            scaleFactor = baseScale,
                            alive = true,
                            isBoss = false,
                            kind = occupantKind,
                            skinIndex = 0,
                            requiresMaxSpeed = false
                        )
                    }
                }
            }

            val coins = if (theme == StageTheme.GOLD_BONUS) {
                // Randomize gold coins across golden barriers instead of placing them uniformly on every single ring
                if (breakableSectors.isNotEmpty() && (ringIdx == 0 || rng.nextFloat() < 0.58f)) {
                    val maxCoins = minOf(5, breakableSectors.size)
                    val coinCount = rng.nextInt(1, maxCoins + 1)
                    breakableSectors.shuffled(rng)
                        .take(coinCount)
                        .mapIndexed { cIdx, seg ->
                            PlatformCoin(
                                id = ringIdx * 100 + cIdx,
                                ringIndex = ringIdx,
                                sectorIndex = seg.sectorIndex,
                                angleDeg = seg.startDeg + seg.sweepDeg * 0.5f,
                                animPhase = rng.nextFloat() * 6.28f + cIdx * 0.65f,
                                collected = false
                            )
                        }
                } else {
                    emptyList()
                }
            } else {
                // Randomly place coins only on a subset of normal barriers (never uniformly on every ring)
                val occupiedSectors = villains.map { it.sectorIndex }.toSet()
                val freeBreakable = breakableSectors.filter { it.sectorIndex !in occupiedSectors }
                val spawnChance = if (isBossGuard || midCluster != null) 0.25f else 0.38f
                if (freeBreakable.isNotEmpty() && rng.nextFloat() < spawnChance) {
                    val coinCount = if (freeBreakable.size >= 4 && rng.nextFloat() < 0.30f) 2 else 1
                    freeBreakable.shuffled(rng)
                        .distinctBy { it.sectorIndex / 2 }
                        .take(coinCount)
                        .mapIndexed { cIdx, seg ->
                            PlatformCoin(
                                id = ringIdx * 100 + cIdx,
                                ringIndex = ringIdx,
                                sectorIndex = seg.sectorIndex,
                                angleDeg = seg.startDeg + seg.sweepDeg * 0.5f,
                                animPhase = rng.nextFloat() * 6.28f + cIdx * 0.8f,
                                collected = false
                            )
                        }
                } else {
                    emptyList()
                }
            }

            rings.add(
                PlatformRing(
                    index = ringIdx,
                    worldY = worldY,
                    segments = segments,
                    villains = villains,
                    coins = coins,
                    isFinish = false,
                    isBossGuard = isBossGuard
                )
            )
        }

        // === FINAL WHITE / BOSS ARENA BARRIER ===
        val finishWorldY = currentWorldY + if (theme != StageTheme.GOLD_BONUS) {
            BOSS_TO_GUARD_CLEARANCE_WORLD
        } else {
            RING_SPACING_WORLD
        }
        val finishSegments = (0 until SECTORS_PER_RING).map { sectorIdx ->
            TowerSegment(
                id = totalPlayableRings * SECTORS_PER_RING + sectorIdx,
                sectorIndex = sectorIdx,
                startDeg = sectorIdx * SECTOR_SWEEP_DEG - SECTOR_SWEEP_DEG / 2f,
                sweepDeg = SECTOR_SWEEP_DEG,
                type = SegmentType.FINISH
            )
        }

        val finishVillains = when (theme) {
            StageTheme.SUPERVILLAINS -> {
                // Match finish Boss strictly 1-to-1 to the world backdrop (defeatable without Super Power; guarded by fortress above)
                val finishKind = when (backdrop) {
                    BackdropTheme.SKY_CITY -> BarrierOccupantKind.BOSS
                    BackdropTheme.FLOATING_ISLANDS -> BarrierOccupantKind.MONSTER_BOSS
                    BackdropTheme.SUNSET_SKYLINE -> BarrierOccupantKind.CYBER_BOSS
                    BackdropTheme.CLOUD_TEMPLES -> BarrierOccupantKind.TEMPLE_BOSS
                    BackdropTheme.SNOW_PEAKS -> BarrierOccupantKind.ICE_KNIGHT
                    BackdropTheme.VOLCANO_CITADEL -> BarrierOccupantKind.MAGMA_BRUTE
                }
                listOf(
                    PlatformVillain(
                        id = totalPlayableRings * 100 + 99,
                        ringIndex = totalPlayableRings,
                        sectorIndex = 0,
                        angleDeg = 0f,
                        animPhase = 0f,
                        scaleFactor = when (finishKind) {
                            BarrierOccupantKind.MONSTER_BOSS -> 1.54f
                            BarrierOccupantKind.CYBER_BOSS -> 1.54f
                            BarrierOccupantKind.TEMPLE_BOSS -> 1.52f
                            BarrierOccupantKind.ICE_KNIGHT -> 1.54f
                            BarrierOccupantKind.MAGMA_BRUTE -> 1.52f
                            BarrierOccupantKind.BOSS -> 1.48f
                            BarrierOccupantKind.RESCUE_PET,
                            BarrierOccupantKind.RESCUE_KITTEN -> 0.56f
                            else -> 0.78f
                        },
                        alive = true,
                        isBoss = true,
                        kind = finishKind,
                        rescued = false,
                        skinIndex = 0,
                        requiresMaxSpeed = false
                    )
                )
            }
            StageTheme.BANK_HEIST -> {
                val rescueKind = if (isBankEmployeeHeist(level)) {
                    BarrierOccupantKind.RESCUE_BANK_EMPLOYEE
                } else {
                    val nonEmployeeCycle = (stageCycle / 2)
                    when (nonEmployeeCycle % 6) {
                        0 -> BarrierOccupantKind.RESCUE_KITTEN
                        1 -> BarrierOccupantKind.RESCUE_BOY
                        2 -> BarrierOccupantKind.RESCUE_PET
                        3 -> BarrierOccupantKind.RESCUE_GIRL
                        4 -> BarrierOccupantKind.RESCUE_GIRL_BLONDE
                        else -> BarrierOccupantKind.RESCUE_GIRL_ALT
                    }
                }
                listOf(
                    PlatformVillain(
                        id = totalPlayableRings * 100 + 99,
                        ringIndex = totalPlayableRings,
                        sectorIndex = 0,
                        angleDeg = 0f,
                        animPhase = 0f,
                        scaleFactor = if (rescueKind == BarrierOccupantKind.RESCUE_PET || rescueKind == BarrierOccupantKind.RESCUE_KITTEN) 0.56f else 0.78f,
                        alive = true,
                        isBoss = false,
                        kind = rescueKind,
                        rescued = false,
                        skinIndex = 0
                    )
                )
            }
            StageTheme.GOLD_BONUS -> emptyList()
        }

        val finishCoins = if (theme == StageTheme.GOLD_BONUS) {
            (0 until SECTORS_PER_RING step 2).mapIndexed { cIdx, sectorIdx ->
                val seg = finishSegments[sectorIdx]
                PlatformCoin(
                    id = totalPlayableRings * 100 + cIdx,
                    ringIndex = totalPlayableRings,
                    sectorIndex = sectorIdx,
                    angleDeg = seg.startDeg + seg.sweepDeg * 0.5f,
                    animPhase = cIdx * 0.5f,
                    collected = false
                )
            }
        } else {
            emptyList()
        }

        rings.add(
            PlatformRing(
                index = totalPlayableRings,
                worldY = finishWorldY,
                segments = finishSegments,
                villains = finishVillains,
                coins = finishCoins,
                isFinish = true
            )
        )

        return rings
    }
}
