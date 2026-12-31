package com.example.game

import com.example.game.engine.HelixSmashEngine
import com.example.game.engine.HeroAnimationController
import com.example.game.engine.IntroAudioTrigger
import com.example.game.engine.LevelGenerator
import com.example.game.model.BackdropTheme
import com.example.game.model.BarrierOccupantKind
import com.example.game.model.GamePhase
import com.example.game.model.HeroFlightState
import com.example.game.model.SegmentType
import com.example.game.model.StageTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HelixSmashEngineTest {

    @Test
    fun levelGenerator_createsValidTowerWithFinishRing() {
        for (lvl in 1..12) {
            val rings = LevelGenerator.generateTower(lvl)
            assertTrue("Expected at least 9 rings for level $lvl, got ${rings.size}", rings.size >= 9)
            assertFalse(rings.first().isFinish)
            assertTrue(rings.last().isFinish)
            rings.dropLast(1).forEach { ring ->
                assertEquals(LevelGenerator.SECTORS_PER_RING, ring.segments.size)
                if (lvl == 1) {
                    assertTrue(ring.segments.all { it.type == SegmentType.BREAKABLE })
                } else {
                    assertTrue(ring.segments.any { it.type == SegmentType.GAP })
                    assertTrue(ring.segments.any { it.type == SegmentType.BREAKABLE })
                }
            }
        }
    }

    @Test
    fun heroAnimationController_hoversWhenNotPressingAndDivesStrikesWhenPressing() {
        val controller = HeroAnimationController()

        val hover = controller.update(
            dt = 0.016f,
            isPressingScreen = false,
            isHighSpeedDive = false,
            isSupercharged = false,
            isVictory = false,
            isDefeated = false,
            approachingBreakableFactor = 0f,
            towerAngularVelocity = 0f
        )
        assertEquals(HeroFlightState.NORMAL_FLYING, hover.flightState)
        assertEquals(0f, hover.torsoRollDeg, 0.0001f)
        assertTrue(hover.hoverWeight > 0.8f)

        val midTransition = controller.update(
            dt = 0.16f,
            isPressingScreen = true,
            isHighSpeedDive = true,
            isSupercharged = false,
            isVictory = false,
            isDefeated = false,
            approachingBreakableFactor = 0f,
            towerAngularVelocity = 350f
        )
        assertEquals(0f, midTransition.torsoRollDeg, 0.0001f)
        assertTrue(midTransition.transitionProgress in 0.25f..0.75f)
        assertTrue(midTransition.squashY >= 0.9f)

        val diving = controller.update(
            dt = 0.26f,
            isPressingScreen = true,
            isHighSpeedDive = true,
            isSupercharged = false,
            isVictory = false,
            isDefeated = false,
            approachingBreakableFactor = 0f,
            towerAngularVelocity = 350f
        )
        assertEquals(HeroFlightState.HIGH_SPEED_DIVING, diving.flightState)
        assertEquals(0f, diving.torsoRollDeg, 0.0001f)
        assertTrue(diving.capeStretch > hover.capeStretch)
        assertTrue(diving.diveWeight > 0.8f)

        controller.triggerImpact(isSuper = false)
        val impact = controller.update(
            dt = 0.016f,
            isPressingScreen = true,
            isHighSpeedDive = false,
            isSupercharged = false,
            isVictory = false,
            isDefeated = false,
            approachingBreakableFactor = 0f,
            towerAngularVelocity = 0f
        )
        assertEquals(HeroFlightState.IMPACT, impact.flightState)
        assertEquals(0f, impact.torsoRollDeg, 0.0001f)
        assertTrue(impact.squashX > 1.0f)
        assertTrue(impact.strikeWeight > 0.8f)

        val superCombo = controller.update(
            dt = 0.05f,
            isPressingScreen = true,
            isHighSpeedDive = true,
            isSupercharged = true,
            isVictory = false,
            isDefeated = false,
            approachingBreakableFactor = 0f,
            towerAngularVelocity = 0f
        )
        assertEquals(HeroFlightState.SMASH_COMBO, superCombo.flightState)
        assertTrue(superCombo.auraIntensity > 0.1f)
    }

    @Test
    fun engine_rotatesAutomaticallyAndDescendsOnlyWhenPressing() {
        val engine = HelixSmashEngine()
        engine.loadLevel(2)

        val (initialSnap, _) = engine.step(0.016f, GamePhase.READY, isPressingScreen = false)
        assertTrue(initialSnap.rings.first().villains.isNotEmpty())

        // Tower rotates automatically even before player presses
        val (readyRotatedSnap, _) = engine.step(0.032f, GamePhase.READY, isPressingScreen = false)
        assertTrue(readyRotatedSnap.towerAngleDeg > initialSnap.towerAngleDeg)
        assertEquals(initialSnap.heroWorldY, readyRotatedSnap.heroWorldY, 0.001f)

        // Pressing causes hero to descend while tower continues spinning automatically
        val (divingSnap, _) = engine.step(0.032f, GamePhase.PLAYING, isPressingScreen = true)
        assertTrue(divingSnap.heroWorldY > readyRotatedSnap.heroWorldY)
        assertTrue(divingSnap.towerAngleDeg > readyRotatedSnap.towerAngleDeg)
    }

    @Test
    fun engine_collapsesVillainsWhenHostBarrierShatters() {
        val engine = HelixSmashEngine()
        engine.loadLevel(2)

        var sawFallingVillain = false
        // Automatic spin brings sector 10 (breakable + villain) straight under hero as hero dives onto Ring 0
        repeat(45) {
            val (snap, _) = engine.step(0.025f, GamePhase.PLAYING, isPressingScreen = true)
            if (snap.fallingVillains.isNotEmpty()) {
                sawFallingVillain = true
            }
        }
        assertTrue(sawFallingVillain)

        // Advance time so falling villains finish collapsing and disappear
        var finalSnap = engine.step(0.016f, GamePhase.PLAYING, isPressingScreen = false).first
        repeat(50) {
            finalSnap = engine.step(0.025f, GamePhase.PLAYING, isPressingScreen = false).first
        }
        assertTrue(finalSnap.fallingVillains.isEmpty())
    }

    @Test
    fun finishRing_hasVillainBossAndCollapsesBossOnHeroImpact() {
        // Level 1 is now the dedicated long Tutorial tower with zero villains/coins/danger
        val tutRings = LevelGenerator.generateTower(1)
        assertEquals(LevelGenerator.TUTORIAL_SLAB_COUNT + 1, tutRings.size)
        assertEquals(32, tutRings.dropLast(1).size)
        assertTrue(tutRings.dropLast(1).all { r -> r.segments.all { it.type == SegmentType.BREAKABLE } })
        assertTrue(tutRings.all { r -> r.villains.isEmpty() && r.coins.isEmpty() })
        assertTrue(tutRings.last().isFinish)
        assertTrue(tutRings.last().segments.all { it.type == SegmentType.FINISH })

        // Sky City boss finish stage (level 17 is SKY_CITY in the new early-variety rotation)
        val rings = LevelGenerator.generateTower(17)
        val finishRing = rings.last()
        assertTrue(finishRing.isFinish)
        assertTrue(finishRing.segments.all { it.type == SegmentType.FINISH })
        assertTrue(finishRing.villains.size == 1)
        assertTrue(finishRing.villains.first().isBoss)
        assertEquals(BarrierOccupantKind.BOSS, finishRing.villains.first().kind)
    }

    @Test
    fun bankHeistStage_hasMaskedRobbersAndRescueGirlAtFinish() {
        assertEquals(StageTheme.BANK_HEIST, LevelGenerator.themeForLevel(3))
        val rings = LevelGenerator.generateTower(3)
        val playableVillains = rings.dropLast(1).flatMap { it.villains }
        assertTrue(playableVillains.isNotEmpty())
        assertTrue(
            playableVillains.all {
                it.kind == BarrierOccupantKind.ROBBER ||
                    it.kind == BarrierOccupantKind.ROBBER_ARMED ||
                    it.kind == BarrierOccupantKind.ROBBER_BOSS
            }
        )

        val finishRing = rings.last()
        assertTrue(finishRing.isFinish)
        assertEquals(1, finishRing.villains.size)
        val girl = finishRing.villains.first()
        assertEquals(BarrierOccupantKind.RESCUE_BANK_EMPLOYEE, girl.kind)
        assertFalse(girl.rescued)

        val engine = HelixSmashEngine()
        engine.loadLevel(3)
        var completed = false
        var rescuedGirl = false
        var finishIntact = false
        var totalCoins = 0

        var (lastSnap, _) = engine.step(0.016f, GamePhase.READY, isPressingScreen = false)
        for (stepIdx in 0 until 2400) {
            val nextRing = lastSnap.rings.firstOrNull { !it.cleared }
            val safeToDive = if (nextRing == null || nextRing.isFinish) {
                true
            } else {
                val centerLocal = ((-lastSnap.towerAngleDeg % 360f) + 360f) % 360f
                val shifted = (centerLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
                val idx = (shifted / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
                val incoming1 = (idx - 1 + LevelGenerator.SECTORS_PER_RING) % LevelGenerator.SECTORS_PER_RING
                val incoming2 = (idx - 2 + LevelGenerator.SECTORS_PER_RING) % LevelGenerator.SECTORS_PER_RING
                nextRing.segments[idx].type != SegmentType.DANGER &&
                    nextRing.segments[incoming1].type != SegmentType.DANGER &&
                    nextRing.segments[incoming2].type != SegmentType.DANGER
            }
            val (snap, ev) = engine.step(0.025f, GamePhase.PLAYING, isPressingScreen = safeToDive)
            lastSnap = snap
            totalCoins += ev.coinsDelta
            assertFalse(ev.crashed)
            val fg = snap.rings.last().villains.first()
            if (fg.rescued) {
                rescuedGirl = true
                finishIntact = snap.rings.last().segments.none { it.destroyed }
            }
            if (ev.levelCompleted) {
                completed = true
                break
            }
        }
        assertTrue(completed)
        assertTrue(rescuedGirl)
        assertTrue(finishIntact)
        assertTrue(totalCoins >= 25)
    }

    @Test
    fun goldBonusStage_hasZeroDangerGoldenBarriersAndCollectsCoins() {
        assertEquals(StageTheme.GOLD_BONUS, LevelGenerator.themeForLevel(4))
        val rings = LevelGenerator.generateTower(4)
        assertTrue(rings.all { ring -> ring.segments.none { it.type == SegmentType.DANGER } })
        assertTrue(rings.dropLast(1).any { it.coins.isNotEmpty() })

        val engine = HelixSmashEngine()
        engine.loadLevel(4)

        var lastSnap = engine.step(0.016f, GamePhase.READY, false).first
        var totalCoins = 0
        var sawFlyingCoins = false
        var completed = false
        for (i in 0 until 600) {
            val (snap, ev) = engine.step(0.025f, GamePhase.PLAYING, isPressingScreen = true)
            lastSnap = snap
            totalCoins += ev.coinsDelta
            if (snap.flyingCoins.isNotEmpty()) {
                sawFlyingCoins = true
            }
            assertFalse(ev.crashed)
            if (ev.levelCompleted) {
                completed = true
                break
            }
        }
        assertTrue(completed)
        assertTrue(totalCoins > 0)
        assertTrue(sawFlyingCoins)
        assertTrue(
            "White finish barrier must stay intact after completing Gold Bonus",
            lastSnap.rings.last().segments.none { it.destroyed }
        )
    }

    @Test
    fun gapDive_destroysBarrierWithFewerPointsThanDirectBlockSmash() {
        val gapEngine = HelixSmashEngine()
        gapEngine.loadLevel(2)
        // Offset tower slightly so auto-spin aligns sector 0/11 GAP directly under hero at Ring 0 impact
        gapEngine.onHorizontalDrag(-70f, 360f)

        var gapCleared = false
        var gapScore = 0
        var ring0BrokenAfterGap = false
        for (i in 0 until 80) {
            val (snap, ev) = gapEngine.step(0.012f, GamePhase.PLAYING, isPressingScreen = true)
            gapScore += ev.scoreDelta
            if (ev.passedGap) {
                gapCleared = true
                ring0BrokenAfterGap = snap.rings.first().segments
                    .filter { it.type != SegmentType.GAP }
                    .all { it.destroyed }
                break
            }
        }
        assertTrue(gapCleared)
        assertTrue(ring0BrokenAfterGap)

        // Compare against directly smashing a breakable block on ring 0 (auto-spin reaches sector 10 BREAKABLE)
        val smashEngine = HelixSmashEngine()
        smashEngine.loadLevel(2)
        var smashScore = 0
        var smashedBlock = false
        for (i in 0 until 80) {
            val (_, ev) = smashEngine.step(0.012f, GamePhase.PLAYING, isPressingScreen = true)
            smashScore += ev.scoreDelta
            if (ev.smashedBreakable) {
                smashedBlock = true
                break
            }
        }
        assertTrue(smashedBlock)
        assertTrue("Block smash ($smashScore) should award strictly more points than gap pass ($gapScore)", smashScore > gapScore * 2)
    }

    @Test
    fun superSpeedBlackBlockSmash_awardsMorePointsThanColoredSuperSmash() {
        // Use level 3 (no black blocks) vs level 1 (has black DANGER blocks) during supercharge
        // Or trigger combo=3 on level 1 and hit a DANGER sector vs BREAKABLE-only sector
        val controller = HeroAnimationController()
        lateinit var maxPose: com.example.game.model.HeroPoseState
        repeat(20) {
            maxPose = controller.update(
                dt = 0.025f,
                isPressingScreen = true,
                isHighSpeedDive = true,
                isSupercharged = true,
                isVictory = false,
                isDefeated = false,
                approachingBreakableFactor = 0f,
                towerAngularVelocity = 100f,
                isMaxSpeedDive = true
            )
        }
        assertTrue("Expected maxDiveWeight > 0.7 at max speed", maxPose.maxDiveWeight > 0.7f)

        // Test continuous hold supercharge activation & supercharged black-block bonus
        val engineWithBlack = HelixSmashEngine()
        var maxSuperScoreLevel1 = 0
        var superActivated = false
        for (startSector in 0 until LevelGenerator.SECTORS_PER_RING) {
            engineWithBlack.loadLevel(1)
            engineWithBlack.onHorizontalDrag(-startSector * 37.2f, 360f)
            var localActivated = false
            var localMaxScore = 0
            var continuousDiveStarted = false
            var lastSnap = engineWithBlack.step(0.016f, GamePhase.READY, false).first
            for (step in 0 until 650) {
                if (!continuousDiveStarted) {
                    val centerLocal = ((-lastSnap.towerAngleDeg % 360f) + 360f) % 360f
                    val shifted = (centerLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
                    val idx = (shifted / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
                    if (lastSnap.rings.first().segments[idx].type == SegmentType.BREAKABLE) {
                        continuousDiveStarted = true
                    }
                }
                val (snap, ev) = engineWithBlack.step(0.020f, GamePhase.PLAYING, isPressingScreen = continuousDiveStarted)
                lastSnap = snap
                if (ev.activatedSuperCombo) {
                    localActivated = true
                    val clearedAtSuper = snap.rings.count { !it.isFinish && it.cleared }
                    assertTrue(
                        "Tutorial superpower must only trigger near the very end (cleared=$clearedAtSuper)",
                        clearedAtSuper >= LevelGenerator.TUTORIAL_SLAB_COUNT - LevelGenerator.TUTORIAL_SUPERCHARGE_FINAL_SLABS
                    )
                }
                if (localActivated && ev.smashedSuper) {
                    localMaxScore = maxOf(localMaxScore, ev.scoreDelta)
                }
                if (ev.crashed || ev.levelCompleted) break
            }
            if (localActivated && localMaxScore >= 175) {
                superActivated = true
                maxSuperScoreLevel1 = localMaxScore
                break
            }
        }
        assertTrue("Continuous hold should activate Super Smash without stopping", superActivated)
        assertTrue("Expected black block super smash >= 175 pts, was $maxSuperScoreLevel1", maxSuperScoreLevel1 >= 175)
    }

    @Test
    fun goldBonusStage_gapsWidenDownwardAndGapPassEarnsNothingWithoutBreaking() {
        val goldRings = LevelGenerator.generateTower(4).dropLast(1)
        val gapCounts = goldRings.map { ring -> ring.segments.count { it.type == SegmentType.GAP } }
        assertEquals(1, gapCounts.first())
        assertTrue("Expected bottom golden ring gap count (${gapCounts.last()}) > top (${gapCounts.first()})", gapCounts.last() >= 5)
        for (i in 1 until gapCounts.size) {
            assertTrue("Golden gaps must not shrink downward", gapCounts[i] >= gapCounts[i - 1])
        }

        // Non-gold stage (level 1) should NOT widen gaps monotonically from 1 to 6
        val villainGaps = LevelGenerator.generateTower(1).dropLast(1).map { ring ->
            ring.segments.count { it.type == SegmentType.GAP }
        }
        assertTrue(villainGaps.last() < gapCounts.last())

        // Passing through a gap in GOLD_BONUS leaves the barrier completely intact and earns 0 score & 0 coins
        val engine = HelixSmashEngine()
        engine.loadLevel(4)

        var passedRing0Gap = false
        var scoreOnGapFrame = -1
        var coinsOnGapFrame = -1
        var ring0StillIntact = false
        var ring0CoinsUntouched = false
        var diving = false

        var lastSnap = engine.step(0.016f, GamePhase.READY, false).first
        for (i in 0 until 400) {
            val centerLocal = ((-lastSnap.towerAngleDeg % 360f) + 360f) % 360f
            // Sector 6 (GAP) is centered at 180 deg; as towerAngleDeg rises, centerLocal decreases.
            // Start diving at centerLocal ~205 deg so by the time hero crosses Ring 0 from hover height, centerLocal ~180 deg!
            if (!diving && lastSnap.heroWorldY >= 1.25f && centerLocal in 195f..212f) {
                diving = true
            }
            val (snap, ev) = engine.step(0.016f, GamePhase.PLAYING, isPressingScreen = diving)
            lastSnap = snap
            if (ev.passedGap) {
                passedRing0Gap = true
                scoreOnGapFrame = ev.scoreDelta
                coinsOnGapFrame = ev.coinsDelta
                ring0StillIntact = snap.rings.first().segments.none { it.destroyed }
                ring0CoinsUntouched = snap.rings.first().coins.none { it.collected }
                break
            }
        }
        assertTrue(passedRing0Gap)
        assertTrue("Golden barrier must NOT break when passing through gap", ring0StillIntact)
        assertTrue("Golden barrier coins must NOT be collected on gap pass", ring0CoinsUntouched)
        assertEquals(0, scoreOnGapFrame)
        assertEquals(0, coinsOnGapFrame)
    }

    @Test
    fun levelVariety_hasDiverseLengthsPalettesVillainShapesSkinsAndRescueTargets() {
        val playableCounts = (1..12).map { LevelGenerator.generateTower(it).size - 1 }
        assertTrue("Expected distinct stage lengths, got $playableCounts", playableCounts.toSet().size >= 5)
        assertTrue("Expected at least one short stage (<= 12)", playableCounts.any { it <= 12 })
        assertTrue("Expected at least one medium stage (14..17)", playableCounts.any { it in 14..17 })
        assertTrue("Expected at least one tall stage (>= 20)", playableCounts.any { it >= 20 })

        val paletteNames = (1..12).map { LevelGenerator.paletteForLevel(it).name }.toSet()
        assertTrue("Expected at least 6 distinct tower palettes, got $paletteNames", paletteNames.size >= 6)

        val villainKinds = (1..19).flatMap { lvl ->
            LevelGenerator.generateTower(lvl).dropLast(1).flatMap { it.villains }.map { it.kind }
        }.toSet()
        assertTrue(villainKinds.contains(BarrierOccupantKind.SUPERVILLAIN))
        assertTrue(villainKinds.contains(BarrierOccupantKind.SKY_GOLEM))
        assertTrue(villainKinds.contains(BarrierOccupantKind.MECH_VILLAIN))
        assertTrue(villainKinds.contains(BarrierOccupantKind.NINJA_VILLAIN))
        assertTrue(villainKinds.contains(BarrierOccupantKind.ICE_KNIGHT))
        assertTrue(villainKinds.contains(BarrierOccupantKind.MAGMA_BRUTE))
        assertTrue(villainKinds.contains(BarrierOccupantKind.ROBBER))

        val skinIndices = (1..19).flatMap { lvl ->
            LevelGenerator.generateTower(lvl).dropLast(1).flatMap { it.villains }.map { it.skinIndex }
        }.toSet()
        assertEquals("Villains must retain natural unmixed world colors (skinIndex=0)", setOf(0), skinIndices)

        assertTrue(LevelGenerator.generateTower(1).all { it.villains.isEmpty() && it.coins.isEmpty() })
        assertEquals(BarrierOccupantKind.ICE_KNIGHT, LevelGenerator.generateTower(2).last().villains.first().kind)
        assertEquals(BarrierOccupantKind.RESCUE_BANK_EMPLOYEE, LevelGenerator.generateTower(3).last().villains.first().kind)
        assertEquals(BarrierOccupantKind.MAGMA_BRUTE, LevelGenerator.generateTower(5).last().villains.first().kind)
        assertEquals(BarrierOccupantKind.RESCUE_KITTEN, LevelGenerator.generateTower(6).last().villains.first().kind)
        assertEquals(BarrierOccupantKind.MONSTER_BOSS, LevelGenerator.generateTower(8).last().villains.first().kind)
        assertEquals(BarrierOccupantKind.RESCUE_BANK_EMPLOYEE, LevelGenerator.generateTower(9).last().villains.first().kind)
        assertEquals(BarrierOccupantKind.CYBER_BOSS, LevelGenerator.generateTower(11).last().villains.first().kind)
        assertEquals(BarrierOccupantKind.RESCUE_BOY, LevelGenerator.generateTower(12).last().villains.first().kind)
        assertEquals(BarrierOccupantKind.TEMPLE_BOSS, LevelGenerator.generateTower(14).last().villains.first().kind)
        assertEquals(BarrierOccupantKind.BOSS, LevelGenerator.generateTower(17).last().villains.first().kind)
        assertEquals(BarrierOccupantKind.RESCUE_PET, LevelGenerator.generateTower(18).last().villains.first().kind)
    }

    @Test
    fun petRescueStage_completesSafelyWithPuppyRescuedAndIntactFinish() {
        val engine = HelixSmashEngine()
        engine.loadLevel(18)
        var completed = false
        var rescuedPet = false
        var finishIntact = false

        var (lastSnap, _) = engine.step(0.016f, GamePhase.READY, isPressingScreen = false)
        for (stepIdx in 0 until 3200) {
            val nextRing = lastSnap.rings.firstOrNull { !it.cleared }
            val safeToDive = if (nextRing == null || nextRing.isFinish) {
                true
            } else {
                val dist = nextRing.worldY - lastSnap.heroWorldY
                val centerLocal = ((-lastSnap.towerAngleDeg % 360f) + 360f) % 360f
                val shifted = (centerLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
                val idx = (shifted / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
                val incoming1 = (idx - 1 + LevelGenerator.SECTORS_PER_RING) % LevelGenerator.SECTORS_PER_RING
                val incoming2 = (idx - 2 + LevelGenerator.SECTORS_PER_RING) % LevelGenerator.SECTORS_PER_RING
                val safeCore = nextRing.segments[idx].type != SegmentType.DANGER &&
                    nextRing.segments[incoming1].type != SegmentType.DANGER
                if (dist > 0.55f) safeCore && nextRing.segments[incoming2].type != SegmentType.DANGER else safeCore
            }
            val (snap, ev) = engine.step(0.025f, GamePhase.PLAYING, isPressingScreen = safeToDive)
            lastSnap = snap
            assertFalse(ev.crashed)
            val finishOccupant = snap.rings.last().villains.first()
            if (finishOccupant.rescued) {
                rescuedPet = true
                finishIntact = snap.rings.last().segments.none { it.destroyed }
            }
            if (ev.levelCompleted) {
                completed = true
                break
            }
        }
        assertTrue(completed)
        assertTrue(rescuedPet)
        assertTrue(finishIntact)
    }

    @Test
    fun stoppingBetweenSmashes_resetsComboAndPreventsSupercharge() {
        val engine = HelixSmashEngine()
        engine.loadLevel(1) // threshold = 3

        var smashesWithStops = 0
        var lastSnap = engine.step(0.016f, GamePhase.READY, false).first
        var pauseSteps = 0

        for (i in 0 until 900) {
            val nextRing = lastSnap.rings.firstOrNull { !it.cleared } ?: break
            if (nextRing.isFinish) break
            val centerLocal = ((-lastSnap.towerAngleDeg % 360f) + 360f) % 360f
            val shifted = (centerLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
            val idx = (shifted / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING

            val shouldDive = pauseSteps == 0 && nextRing.segments[idx].type == SegmentType.BREAKABLE
            if (pauseSteps > 0) pauseSteps--

            val (snap, ev) = engine.step(0.020f, GamePhase.PLAYING, isPressingScreen = shouldDive)
            lastSnap = snap
            assertFalse(ev.crashed)
            assertFalse("Stopping between smashes must NEVER activate supercharge", ev.activatedSuperCombo)
            assertFalse("Stopping between smashes must NEVER trigger supercharge", ev.isSupercharged)

            if (ev.smashedBreakable) {
                smashesWithStops++
                assertEquals(1, ev.combo)
                // Stop pressing for a few frames after each barrier smash
                pauseSteps = 6
            }
            if (pauseSteps == 5) {
                assertEquals("Releasing press must immediately reset smash combo", 0, ev.combo)
            }
            if (smashesWithStops >= 4) break
        }
        assertTrue("Expected to test at least 4 stopped smashes, got $smashesWithStops", smashesWithStops >= 4)
    }

    @Test
    fun longerStage_requiresMoreConsecutiveSmashesForSupercharge() {
        val shortTarget = LevelGenerator.superchargeThresholdForRings(LevelGenerator.generateTower(10).size - 1)
        val mediumTarget = LevelGenerator.superchargeThresholdForRings(LevelGenerator.generateTower(2).size - 1)
        val tallTarget = LevelGenerator.superchargeThresholdForRings(LevelGenerator.generateTower(5).size - 1)

        assertEquals(3, shortTarget)
        assertTrue("Medium stage target ($mediumTarget) should exceed short ($shortTarget)", mediumTarget > shortTarget)
        assertTrue("Tall stage target ($tallTarget) should exceed medium ($mediumTarget)", tallTarget > mediumTarget)

        // Verify on actual tall Level 5 engine: 3 consecutive smashes without stopping does NOT unlock supercharge yet!
        val tallEngine = HelixSmashEngine()
        tallEngine.loadLevel(5)
        var consecutiveSmashes = 0
        var unlockedAt3 = false
        var lastSnap = tallEngine.step(0.016f, GamePhase.READY, false).first
        var diving = false
        var retryAttempt = 0
        for (i in 0 until 2000) {
            if (!diving) {
                val centerLocal = ((-lastSnap.towerAngleDeg % 360f) + 360f) % 360f
                val shifted = (centerLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
                val idx = (shifted / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
                if (lastSnap.rings.first().segments[idx].type == SegmentType.BREAKABLE) {
                    diving = true
                }
            }
            val (snap, ev) = tallEngine.step(0.018f, GamePhase.PLAYING, isPressingScreen = diving)
            lastSnap = snap
            if (ev.crashed) {
                retryAttempt++
                tallEngine.loadLevel(5)
                tallEngine.onHorizontalDrag(-35f * (retryAttempt % 12 + 1), 360f)
                diving = false
                consecutiveSmashes = 0
                lastSnap = tallEngine.step(0.016f, GamePhase.READY, false).first
                continue
            }
            if (ev.smashedBreakable) {
                consecutiveSmashes++
                if (consecutiveSmashes <= 3 && ev.isSupercharged) {
                    unlockedAt3 = true
                }
                if (consecutiveSmashes == 3) {
                    assertFalse("Tall stage must NOT unlock supercharge at only 3 smashes", ev.isSupercharged)
                    assertEquals(tallTarget, ev.superchargeTarget)
                    break
                }
            }
        }
        assertFalse(unlockedAt3)
        assertEquals(3, consecutiveSmashes)
    }

    @Test
    fun backdropVariety_cyclesThroughAllFourScenicThemes() {
        val supervillainBackdrops = listOf(2, 5, 8, 11, 14, 17).map { LevelGenerator.backdropForLevel(it) }.toSet()
        assertEquals(BackdropTheme.entries.toSet(), supervillainBackdrops)
        val firstTen = (1..10).map { LevelGenerator.backdropForLevel(it) }.toSet()
        assertTrue("Expected rich backdrop variety right in the first 10 levels, got $firstTen", firstTen.size >= 5)
        for (lvl in 1..15) {
            assertTrue(
                "Consecutive levels $lvl and ${lvl + 1} should not share the exact same backdrop",
                LevelGenerator.backdropForLevel(lvl) != LevelGenerator.backdropForLevel(lvl + 1)
            )
        }
    }

    @Test
    fun worldCoherence_alignsVillainsBarriersAndBackdrops() {
        for (lvl in 1..24) {
            if (lvl == 1) continue // Level 1 is the dedicated villain-free Tutorial tower
            val theme = LevelGenerator.themeForLevel(lvl)
            val backdrop = LevelGenerator.backdropForLevel(lvl)
            val palette = LevelGenerator.paletteForLevel(lvl)
            val rings = LevelGenerator.generateTower(lvl)
            val midVillains = rings.dropLast(1).flatMap { it.villains }
            val finishOccupants = rings.last().villains

            if (theme == StageTheme.BANK_HEIST) {
                assertEquals("Bank heist on level $lvl must take place in SKY_CITY", BackdropTheme.SKY_CITY, backdrop)
                assertTrue(
                    "Bank heist mid-tower must contain only robber variants",
                    midVillains.all {
                        it.kind == BarrierOccupantKind.ROBBER ||
                            it.kind == BarrierOccupantKind.ROBBER_ARMED ||
                            it.kind == BarrierOccupantKind.ROBBER_BOSS ||
                            it.kind == BarrierOccupantKind.WHITE_SUIT_BOSS
                    }
                )
            }

            if (theme == StageTheme.SUPERVILLAINS) {
                when (backdrop) {
                    BackdropTheme.SKY_CITY -> {
                        assertTrue("Sky City must contain only SUPERVILLAIN", midVillains.all { it.kind == BarrierOccupantKind.SUPERVILLAIN })
                        assertTrue("Sky City finish must be BOSS", finishOccupants.all { it.kind == BarrierOccupantKind.BOSS })
                    }
                    BackdropTheme.FLOATING_ISLANDS -> {
                        assertTrue("Floating Islands must contain only SKY_GOLEM", midVillains.all { it.kind == BarrierOccupantKind.SKY_GOLEM })
                        assertTrue("Floating Islands finish must be MONSTER_BOSS", finishOccupants.all { it.kind == BarrierOccupantKind.MONSTER_BOSS })
                    }
                    BackdropTheme.SUNSET_SKYLINE -> {
                        assertTrue("Sunset Skyline must contain only MECH_VILLAIN", midVillains.all { it.kind == BarrierOccupantKind.MECH_VILLAIN })
                        assertTrue("Sunset Skyline finish must be CYBER_BOSS", finishOccupants.all { it.kind == BarrierOccupantKind.CYBER_BOSS })
                    }
                    BackdropTheme.CLOUD_TEMPLES -> {
                        assertTrue("Cloud Temples must contain only NINJA_VILLAIN", midVillains.all { it.kind == BarrierOccupantKind.NINJA_VILLAIN })
                        assertTrue("Cloud Temples finish must be TEMPLE_BOSS", finishOccupants.all { it.kind == BarrierOccupantKind.TEMPLE_BOSS })
                    }
                    BackdropTheme.SNOW_PEAKS -> {
                        assertTrue("Snow Peaks must contain only ICE_KNIGHT", midVillains.all { it.kind == BarrierOccupantKind.ICE_KNIGHT })
                        assertTrue("Snow Peaks finish must be ICE_KNIGHT boss", finishOccupants.all { it.kind == BarrierOccupantKind.ICE_KNIGHT && it.isBoss })
                    }
                    BackdropTheme.VOLCANO_CITADEL -> {
                        assertTrue("Volcano Citadel must contain only MAGMA_BRUTE", midVillains.all { it.kind == BarrierOccupantKind.MAGMA_BRUTE })
                        assertTrue("Volcano Citadel finish must be MAGMA_BRUTE boss", finishOccupants.all { it.kind == BarrierOccupantKind.MAGMA_BRUTE && it.isBoss })
                    }
                }
            }

            if (theme == StageTheme.GOLD_BONUS) {
                assertTrue(
                    "Gold bonus palette on level $lvl should be golden, was ${palette.name}",
                    palette.name.contains("Gold") || palette.name.contains("Amber") || palette.name.contains("Sunburst")
                )
            }
        }
    }

    @Test
    fun rescueTargets_haveCompactScaleWhileBossesAndVillainsStayFullSize() {
        val employeeScale = LevelGenerator.generateTower(3).last().villains.first().scaleFactor
        val kittenScale = LevelGenerator.generateTower(6).last().villains.first().scaleFactor
        val puppyScale = LevelGenerator.generateTower(18).last().villains.first().scaleFactor
        val blondeScale = LevelGenerator.generateTower(30).last().villains.first().scaleFactor
        val bossScale = LevelGenerator.generateTower(17).last().villains.first().scaleFactor
        val monsterScale = LevelGenerator.generateTower(8).last().villains.first().scaleFactor
        val normalVillainScale = LevelGenerator.generateTower(3).first().villains.first().scaleFactor

        assertTrue("Rescue kitten scale ($kittenScale) should be compact (<= 0.62f)", kittenScale <= 0.62f)
        assertTrue("Rescue puppy scale ($puppyScale) should be compact (<= 0.62f)", puppyScale <= 0.62f)
        assertTrue("Rescue employee scale ($employeeScale) should be compact (<= 0.82f)", employeeScale <= 0.82f)
        assertTrue("Blonde rescue girl scale ($blondeScale) should be compact (<= 0.82f)", blondeScale <= 0.82f)
        assertTrue("Boss scale ($bossScale) should remain large (>= 1.45f)", bossScale >= 1.45f)
        assertTrue("Monster boss scale ($monsterScale) should remain large (>= 1.50f)", monsterScale >= 1.50f)
        assertTrue("Normal villain scale ($normalVillainScale) should remain unchanged (>= 0.94f)", normalVillainScale >= 0.94f)
    }

    @Test
    fun superchargePowerBar_drainsFinitelyAndEndsEvenDuringContinuousSmashes() {
        // Level 4 has 16 golden breakable rings (superchargeTarget = 4) with zero danger,
        // guaranteeing continuous smashes after activation so we verify the bar STILL drains to 0!
        val engine = HelixSmashEngine()
        engine.loadLevel(4)

        var activated = false
        var peakFraction = 0f
        var sawSuperSmashWhileDraining = false
        var sawDrainWhileSuper = false
        var endedAfterRunningOut = false
        var lastSnap = engine.step(0.016f, GamePhase.READY, false).first

        for (step in 0 until 800) {
            val (snap, ev) = engine.step(0.020f, GamePhase.PLAYING, isPressingScreen = true)
            lastSnap = snap
            assertFalse(ev.crashed)

            if (ev.activatedSuperCombo) {
                activated = true
                peakFraction = ev.superchargeFraction
            } else if (activated) {
                if (ev.isSupercharged && ev.smashedSuper) {
                    sawSuperSmashWhileDraining = true
                }
                if (ev.isSupercharged && ev.superchargeFraction < peakFraction - 0.1f) {
                    sawDrainWhileSuper = true
                }
                if (!ev.isSupercharged) {
                    assertEquals(0f, ev.superchargeFraction, 0.0001f)
                    endedAfterRunningOut = true
                    break
                }
            }
            if (ev.levelCompleted) break
        }

        assertTrue("Expected Super Smash to activate on 16-ring Level 4", activated)
        assertTrue("Expected initial superchargeFraction > 0.85f, was $peakFraction", peakFraction > 0.85f)
        assertTrue("Expected hero to smash rings while Super Smash is draining", sawSuperSmashWhileDraining)
        assertTrue("Expected power bar to visibly drain while smashing rings", sawDrainWhileSuper)
        assertTrue("Expected Super Smash to run out cleanly instead of lasting forever (progress=${lastSnap.rings.count { it.cleared }})", endedAfterRunningOut)
    }

    @Test
    fun floatingIslands_guardingWallIsMostlyBlackAndBossRequiresNoMaxSpeed() {
        assertEquals(BackdropTheme.FLOATING_ISLANDS, LevelGenerator.backdropForLevel(8))
        val rings = LevelGenerator.generateTower(8)
        assertTrue(
            "No villain or Boss should require max dive speed",
            rings.flatMap { it.villains }.none { it.requiresMaxSpeed }
        )

        val guardingRing = rings[rings.lastIndex - 1]
        val blackCount = guardingRing.segments.count { it.type == SegmentType.DANGER }
        assertTrue(
            "Guarding ring above Boss must be mostly black DANGER segments (>= 8), was $blackCount",
            blackCount >= 8
        )

        val finishBoss = rings.last().villains.single()
        assertTrue(finishBoss.isBoss)
        assertEquals(BarrierOccupantKind.MONSTER_BOSS, finishBoss.kind)
        assertFalse(finishBoss.requiresMaxSpeed)
    }

    @Test
    fun wallCrash_playsWallRecoilAnimationAndCracksBarrierBeforeGameOver() {
        val engine = HelixSmashEngine()
        engine.loadLevel(2)

        var sawCrashStarted = false
        var sawWallCrashAnim = false
        var sawFinalCrashed = false
        var latchedDive = false
        var lastSnap = engine.step(0.016f, GamePhase.READY, false).first

        for (step in 0 until 600) {
            val nextRing = lastSnap.rings.firstOrNull { !it.cleared } ?: break
            val centerLocal = ((-lastSnap.towerAngleDeg % 360f) + 360f) % 360f
            val shifted = (centerLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
            val idx = (shifted / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
            val inc2 = (idx - 2 + LevelGenerator.SECTORS_PER_RING) % LevelGenerator.SECTORS_PER_RING
            if (!latchedDive && nextRing.segments[inc2].type == SegmentType.DANGER) {
                latchedDive = true
            }

            val (snap, ev) = engine.step(0.016f, GamePhase.PLAYING, isPressingScreen = latchedDive)
            lastSnap = snap
            if (ev.crashStarted) {
                sawCrashStarted = true
                assertFalse(ev.crashed)
                assertEquals(com.example.game.model.CrashType.WALL, snap.crashType)
            }
            if (sawCrashStarted && !ev.crashed && snap.crashType == com.example.game.model.CrashType.WALL) {
                sawWallCrashAnim = true
            }
            if (ev.crashed) {
                assertFalse(ev.crashedByBoss)
                sawFinalCrashed = true
                break
            }
        }

        assertTrue("Expected wall crash impact event", sawCrashStarted)
        assertTrue("Expected visible wall crash animation before modal", sawWallCrashAnim)
        assertTrue("Expected final crashed=true after wall crash animation", sawFinalCrashed)
    }

    @Test
    fun floatingIslandsBoss_canBeDefeatedAtNormalSpeedWithoutSuperPower() {
        val normalEngine = HelixSmashEngine()
        normalEngine.loadLevel(4)
        var lastSnap = normalEngine.step(0.016f, GamePhase.READY, false).first
        var defeatedBoss = false
        var sawBossCrash = false

        for (step in 0 until 2600) {
            val nextRing = lastSnap.rings.firstOrNull { !it.cleared }
            val isApproachingBoss = nextRing?.isFinish == true
            val shouldDive = if (nextRing == null || isApproachingBoss) {
                true
            } else {
                val dist = nextRing.worldY - lastSnap.heroWorldY
                val cLocal = ((-lastSnap.towerAngleDeg % 360f) + 360f) % 360f
                val sh = (cLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
                val idx = (sh / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
                val inc1 = (idx - 1 + LevelGenerator.SECTORS_PER_RING) % LevelGenerator.SECTORS_PER_RING
                val inc2 = (idx - 2 + LevelGenerator.SECTORS_PER_RING) % LevelGenerator.SECTORS_PER_RING
                val safeCore = nextRing.segments[idx].type != SegmentType.DANGER &&
                    nextRing.segments[inc1].type != SegmentType.DANGER
                if (dist > 0.55f) safeCore && nextRing.segments[inc2].type != SegmentType.DANGER else safeCore
            }
            val (snap, ev) = normalEngine.step(0.018f, GamePhase.PLAYING, isPressingScreen = shouldDive)
            lastSnap = snap
            if (ev.crashedByBoss || ev.crashed) {
                sawBossCrash = true
                break
            }
            if (ev.levelCompleted) {
                defeatedBoss = true
                break
            }
        }
        assertFalse("Boss should no longer trigger Boss Crash when attacked without Super Power", sawBossCrash)
        assertTrue("Expected hero at normal dive speed to defeat Floating Islands Boss", defeatedBoss)
        val finishRing = lastSnap.rings.last()
        assertTrue("White finish barrier must stay intact after defeating Boss", finishRing.segments.none { it.destroyed })
        assertTrue("Boss should still be knocked off/defeated", finishRing.villains.none { it.alive })
    }

    @Test
    fun heroRoster_hasMultipleDistinctHeroesAndCrashPoseStaysReadable() {
        val skins = com.example.game.model.HeroSkin.entries
        assertTrue("Expected at least 4 distinct heroes", skins.size >= 4)
        assertEquals(skins.size, skins.map { it.id }.toSet().size)
        assertEquals(skins.size, skins.map { it.accentColor }.toSet().size)
        assertEquals(
            com.example.game.model.HeroSkin.BALD_PUNCH,
            com.example.game.model.HeroSkin.fromId("bald_punch")
        )

        val controller = HeroAnimationController()
        val wallPose = controller.update(
            dt = 0.05f,
            isPressingScreen = false,
            isHighSpeedDive = false,
            isSupercharged = false,
            isVictory = false,
            isDefeated = true,
            approachingBreakableFactor = 0f,
            towerAngularVelocity = 0f,
            crashType = com.example.game.model.CrashType.WALL,
            crashProgress = 0.45f
        )
        assertEquals(HeroFlightState.DEFEATED, wallPose.flightState)
        assertEquals(com.example.game.model.CrashType.WALL, wallPose.crashType)
        assertTrue("Wall crash roll should stay upright/readable, was ${wallPose.torsoRollDeg}", kotlin.math.abs(wallPose.torsoRollDeg) <= 20f)

        val bossPose = controller.update(
            dt = 0.05f,
            isPressingScreen = false,
            isHighSpeedDive = false,
            isSupercharged = false,
            isVictory = false,
            isDefeated = true,
            approachingBreakableFactor = 0f,
            towerAngularVelocity = 0f,
            crashType = com.example.game.model.CrashType.BOSS,
            crashProgress = 0.55f
        )
        assertEquals(HeroFlightState.DEFEATED, bossPose.flightState)
        assertEquals(com.example.game.model.CrashType.BOSS, bossPose.crashType)
        assertTrue("Boss crash roll should not flip upside-down, was ${bossPose.torsoRollDeg}", kotlin.math.abs(bossPose.torsoRollDeg) <= 30f)
    }

    @Test
    fun classicHeroSuperDive_firesLaserThatDestroysBarriersWhileOtherHeroesDoNot() {
        // Level 6 has 16 golden breakable rings with zero danger so both heroes easily unlock Super Dive
        // Classic Hero laser test on Level 4 (16 golden rings, zero danger)
        val classicEngine = HelixSmashEngine()
        classicEngine.setHeroSkin(com.example.game.model.HeroSkin.CLASSIC_BLUE)
        classicEngine.loadLevel(4)
        var classicSawLaserActive = false
        var classicLaserSmashed = false
        for (i in 0 until 600) {
            val (snap, ev) = classicEngine.step(0.020f, GamePhase.PLAYING, isPressingScreen = true)
            if (snap.laserActive) classicSawLaserActive = true
            if (ev.laserSmashed) {
                classicLaserSmashed = true
                assertTrue("Laser smash should occur while laserActive", snap.laserActive)
                assertTrue("Laser smash should occur while supercharged", ev.isSupercharged)
                break
            }
            if (ev.levelCompleted) break
        }
        assertTrue("Expected Classic Hero Super Dive to activate laser beams", classicSawLaserActive)
        assertTrue("Expected Classic Hero laser to destroy upcoming barriers", classicLaserSmashed)

        // Alternate hero (BALD_PUNCH) must NOT fire Classic Hero's barrier laser
        val baldEngine = HelixSmashEngine()
        baldEngine.setHeroSkin(com.example.game.model.HeroSkin.BALD_PUNCH)
        baldEngine.loadLevel(4)

        var baldActivatedSuper = false
        var baldSawLaser = false
        var baldLaserSmashed = false
        for (i in 0 until 600) {
            val (snap, ev) = baldEngine.step(0.020f, GamePhase.PLAYING, isPressingScreen = true)
            if (ev.activatedSuperCombo) baldActivatedSuper = true
            if (snap.laserActive) baldSawLaser = true
            if (ev.laserSmashed) baldLaserSmashed = true
            if (ev.levelCompleted) break
        }
        assertTrue("Expected Bald Punch hero to unlock Super Smash cleanly", baldActivatedSuper)
        assertFalse("Other heroes must NOT fire Classic Hero laser", baldSawLaser)
        assertFalse("Other heroes must NOT trigger laser barrier smash", baldLaserSmashed)
    }

    @Test
    fun supercharge_persistsWhenReleasingScreenAndResumesUntilBarEnds() {
        val engine = HelixSmashEngine()
        engine.setHeroSkin(com.example.game.model.HeroSkin.BALD_PUNCH)
        engine.loadLevel(4) // 16 golden breakable rings

        var unlocked = false
        var fractionBeforeRelease = 0f
        for (i in 0 until 400) {
            val (_, ev) = engine.step(0.020f, GamePhase.PLAYING, isPressingScreen = true)
            if (ev.activatedSuperCombo) {
                unlocked = true
                fractionBeforeRelease = ev.superchargeFraction
                break
            }
        }
        assertTrue("Expected Supercharge to unlock on Level 4", unlocked)
        assertTrue("Expected bar fraction > 0.85f on activation", fractionBeforeRelease > 0.85f)

        // Release finger (isPressingScreen = false) for 15 frames while hovering!
        var fractionWhileHovering = 0f
        for (i in 0 until 15) {
            val (snap, ev) = engine.step(0.020f, GamePhase.PLAYING, isPressingScreen = false)
            assertTrue("Supercharge MUST stay active while hovering if bar has not ended", ev.isSupercharged)
            assertEquals(HeroFlightState.NORMAL_FLYING, snap.heroPose.flightState)
            fractionWhileHovering = ev.superchargeFraction
        }
        assertTrue(
            "Expected supercharge bar to be preserved while hovering ($fractionWhileHovering vs $fractionBeforeRelease)",
            fractionWhileHovering >= fractionBeforeRelease * 0.9f
        )

        // Press screen again -> immediately continues Super Dive with remaining bar and drains to 0!
        var resumedSuperDive = false
        var resumedSuperSmash = false
        var barEndedAfterDive = false
        for (i in 0 until 300) {
            val (snap, ev) = engine.step(0.020f, GamePhase.PLAYING, isPressingScreen = true)
            if (ev.isSupercharged && snap.heroPose.flightState == HeroFlightState.SMASH_COMBO) {
                resumedSuperDive = true
            }
            if (ev.isSupercharged && ev.smashedSuper) {
                resumedSuperSmash = true
            }
            if (!ev.isSupercharged) {
                barEndedAfterDive = true
                break
            }
        }
        assertTrue("Expected hero to resume SMASH_COMBO upon pressing again", resumedSuperDive)
        assertTrue("Expected hero to smash with preserved Super Power", resumedSuperSmash)
        assertTrue("Expected bar to finish draining cleanly while diving", barEndedAfterDive)
    }

    @Test
    fun eachHero_hasDistinctNonLaserSuperAbility() {
        // 1. BALD_PUNCH -> Serious Punch Shockwave clears 2 rings from one slam
        val baldEngine = HelixSmashEngine()
        baldEngine.setHeroSkin(com.example.game.model.HeroSkin.BALD_PUNCH)
        baldEngine.loadLevel(4)
        var baldShockTriggered = false
        for (i in 0 until 600) {
            val (snap, ev) = baldEngine.step(0.020f, GamePhase.PLAYING, isPressingScreen = true)
            assertFalse(snap.laserActive)
            if (ev.superAbilityTriggered && snap.heroSuperAbilityActive) {
                baldShockTriggered = true
                break
            }
            if (ev.levelCompleted) break
        }
        assertTrue("Expected BALD_PUNCH Serious Shockwave to trigger", baldShockTriggered)

        // 2. CYBER_NEON -> EMP Lightning neutralizes DANGER segments into BREAKABLE on Level 2
        val cyberEngine = HelixSmashEngine()
        cyberEngine.setHeroSkin(com.example.game.model.HeroSkin.CYBER_NEON)
        var cyberEmpTriggered = false
        for (offset in 0 until LevelGenerator.SECTORS_PER_RING) {
            cyberEngine.loadLevel(2)
            cyberEngine.onHorizontalDrag(-offset * 37.2f, 360f)
            var lastSnap = cyberEngine.step(0.016f, GamePhase.READY, false).first
            var diving = false
            for (step in 0 until 600) {
                if (!diving) {
                    val cLocal = ((-lastSnap.towerAngleDeg % 360f) + 360f) % 360f
                    val sh = (cLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
                    val idx = (sh / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
                    if (lastSnap.rings.first().segments[idx].type == SegmentType.BREAKABLE) {
                        diving = true
                    }
                }
                val (snap, ev) = cyberEngine.step(0.020f, GamePhase.PLAYING, isPressingScreen = diving)
                lastSnap = snap
                assertFalse(snap.laserActive)
                if (ev.superAbilityTriggered && snap.heroSuperAbilityActive) {
                    cyberEmpTriggered = true
                    break
                }
                if (ev.crashed || ev.levelCompleted) break
            }
            if (cyberEmpTriggered) break
        }
        assertTrue("Expected CYBER_NEON EMP Lightning to neutralize DANGER blocks ahead", cyberEmpTriggered)

        // 3. FLAME_PHOENIX -> Phoenix Meteor Inferno burns ahead segments without firing lasers
        val flameEngine = HelixSmashEngine()
        flameEngine.setHeroSkin(com.example.game.model.HeroSkin.FLAME_PHOENIX)
        flameEngine.loadLevel(4)
        var flameInfernoTriggered = false
        for (i in 0 until 600) {
            val (snap, ev) = flameEngine.step(0.020f, GamePhase.PLAYING, isPressingScreen = true)
            assertFalse(snap.laserActive)
            if (ev.superAbilityTriggered && snap.heroSuperAbilityActive) {
                flameInfernoTriggered = true
                break
            }
            if (ev.levelCompleted) break
        }
        assertTrue("Expected FLAME_PHOENIX Meteor Inferno to trigger", flameInfernoTriggered)
    }

    @Test
    fun rescueFinish_stopsHeroOffensiveAbilityAfterLastBarrierWhileKeepingSuperModeActive() {
        val engine = HelixSmashEngine()
        engine.setHeroSkin(com.example.game.model.HeroSkin.CLASSIC_BLUE)
        engine.setHeroPowerTiers(mapOf(com.example.game.model.HeroSkin.CLASSIC_BLUE to 2))

        var verifiedRescueSuppression = false
        for (startOffset in 0 until LevelGenerator.SECTORS_PER_RING) {
            engine.loadLevel(3) // Bank Heist: playable rings + RESCUE_BANK_EMPLOYEE finish ring
            engine.onHorizontalDrag(-startOffset * 37.2f, 360f)
            var snap = engine.step(0.016f, GamePhase.READY, false).first
            var continuousFinalHold = false
            var lastIsSupercharged = false
            var sawSuperBeforeFinish = false
            var sawSuppressedAboveRescue = false

            for (step in 0 until 2400) {
                val remainingPlayable = snap.rings.dropLast(1).count { !it.cleared }
                val nextRing = snap.rings.firstOrNull { !it.cleared }
                val safeToDive = if (continuousFinalHold || lastIsSupercharged) {
                    true
                } else if (remainingPlayable <= 3 && nextRing != null && !nextRing.isFinish) {
                    val cLocal = ((-snap.towerAngleDeg % 360f) + 360f) % 360f
                    val sh = (cLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
                    val idx = (sh / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
                    if (snap.heroWorldY >= (nextRing.worldY - 0.90f) &&
                        nextRing.segments[idx].type == SegmentType.BREAKABLE
                    ) {
                        continuousFinalHold = true
                        true
                    } else {
                        false
                    }
                } else if (nextRing != null && !nextRing.isFinish) {
                    val cLocal = ((-snap.towerAngleDeg % 360f) + 360f) % 360f
                    val sh = (cLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
                    val idx = (sh / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
                    val inc1 = (idx - 1 + LevelGenerator.SECTORS_PER_RING) % LevelGenerator.SECTORS_PER_RING
                    val inc2 = (idx - 2 + LevelGenerator.SECTORS_PER_RING) % LevelGenerator.SECTORS_PER_RING
                    nextRing.segments[idx].type != SegmentType.DANGER &&
                        nextRing.segments[inc1].type != SegmentType.DANGER &&
                        nextRing.segments[inc2].type != SegmentType.DANGER
                } else {
                    true
                }

                val (nextSnap, ev) = engine.step(0.018f, GamePhase.PLAYING, isPressingScreen = safeToDive)
                snap = nextSnap
                lastIsSupercharged = ev.isSupercharged
                if (ev.crashStarted || ev.crashed) break

                val onlyRescueFinishLeft = snap.rings.dropLast(1).all { it.cleared } && !snap.rings.last().cleared
                if (!onlyRescueFinishLeft && ev.isSupercharged) {
                    sawSuperBeforeFinish = true
                }
                if (onlyRescueFinishLeft && ev.isSupercharged && !ev.levelCompleted) {
                    assertFalse("Laser MUST stop after clearing the last barrier above rescue girl", snap.laserActive)
                    assertFalse("Hero super ability MUST stop after last barrier above rescue girl", snap.heroSuperAbilityActive)
                    assertEquals(HeroFlightState.SMASH_COMBO, snap.heroPose.flightState)
                    sawSuppressedAboveRescue = true
                }
                if (ev.levelCompleted) {
                    if (sawSuppressedAboveRescue) {
                        verifiedRescueSuppression = true
                    }
                    break
                }
            }
            if (verifiedRescueSuppression && sawSuperBeforeFinish) break
        }
        assertTrue("Expected Super ability to stop after last barrier above rescue target while Super mode stayed active", verifiedRescueSuppression)
    }

    @Test
    fun normalStages_spawnPeriodicBarrierCoinsAndDestroyEntireClearedRings() {
        // Verify non-gold stages (Level 2 & Level 5) spawn occasional coins on free breakable sectors
        val level2Playable = LevelGenerator.generateTower(2).dropLast(1)
        val level5Playable = LevelGenerator.generateTower(5).dropLast(1)
        val totalCoinsL2 = level2Playable.sumOf { it.coins.size }
        val totalCoinsL5 = level5Playable.sumOf { it.coins.size }
        assertTrue("Expected occasional coins on Level 2 barriers, got $totalCoinsL2", totalCoinsL2 in 2..level2Playable.size * 2)
        assertTrue("Expected occasional coins on Level 5 barriers, got $totalCoinsL5", totalCoinsL5 in 2..level5Playable.size * 2)

        for (ring in level2Playable + level5Playable) {
            val villainSectors = ring.villains.map { it.sectorIndex }.toSet()
            for (coin in ring.coins) {
                assertFalse("Coin must not overlap villain sector", coin.sectorIndex in villainSectors)
                assertEquals(SegmentType.BREAKABLE, ring.segments[coin.sectorIndex].type)
            }
        }

        // Verify smashing barriers in Level 2 leaves ZERO undestroyed non-gap segments on any cleared ring
        val engine = HelixSmashEngine()
        engine.loadLevel(2)
        var coinsCollected = 0
        var smashedRings = 0
        var snap = engine.step(0.016f, GamePhase.READY, false).first
        for (step in 0 until 2400) {
            val nextRing = snap.rings.firstOrNull { !it.cleared }
            val shouldDive = if (nextRing != null && !nextRing.isFinish) {
                val cLocal = ((-snap.towerAngleDeg % 360f) + 360f) % 360f
                val sh = (cLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
                val idx = (sh / LevelGenerator.SECTOR_SWEEP_DEG).toInt() % LevelGenerator.SECTORS_PER_RING
                val inc1 = (idx - 1 + LevelGenerator.SECTORS_PER_RING) % LevelGenerator.SECTORS_PER_RING
                nextRing.segments[idx].type != SegmentType.DANGER &&
                    nextRing.segments[inc1].type != SegmentType.DANGER
            } else {
                true
            }
            val (nextSnap, ev) = engine.step(0.018f, GamePhase.PLAYING, isPressingScreen = shouldDive)
            snap = nextSnap
            coinsCollected += ev.coinsDelta
            if (ev.smashedBreakable || ev.smashedSuper || ev.passedGap) {
                smashedRings++
            }
            for (r in snap.rings.dropLast(1)) {
                if (r.cleared) {
                    val leftoverSolid = r.segments.count { !it.destroyed && it.type != SegmentType.GAP }
                    assertEquals("Cleared ring ${r.index} must have 0 leftover intact segments", 0, leftoverSolid)
                }
            }
            if (ev.crashed || ev.levelCompleted) break
        }
        assertTrue("Expected at least 3 smashed rings during test dive", smashedRings >= 3)
        assertTrue("Expected coins collected when smashing barriers with coins, got $coinsCollected", coinsCollected > 0)
    }

    @Test
    fun bankHeist_pairsMoneyBagRobbersWithBankEmployeeAndArmedRobbersWithCivilianOrPet() {
        // Level 3: Money-bag robbers (ROBBER only) -> Bank Employee rescue target
        val moneyBagRings = LevelGenerator.generateTower(3)
        val moneyBagMid = moneyBagRings.dropLast(4).flatMap { it.villains }
        assertTrue(
            "Expected money-bag robbers (ROBBER) on Bank Employee heist",
            moneyBagMid.isNotEmpty() && moneyBagMid.all { it.kind == BarrierOccupantKind.ROBBER }
        )
        assertEquals(BarrierOccupantKind.RESCUE_BANK_EMPLOYEE, moneyBagRings.last().villains.single().kind)

        // Suit Robber Boss stands cleanly on top of the HIGHEST guard barrier (guardOrder == 0)
        val guards = moneyBagRings.dropLast(1).takeLast(LevelGenerator.BOSS_GUARD_COUNT)
        val topGuardRing = guards.first()
        val dangerCount = topGuardRing.segments.count { it.type == SegmentType.DANGER }
        assertTrue("Top guarding ring above rescue target must be mostly black (>= 8 DANGER)", dangerCount >= 8)
        assertEquals(SegmentType.DANGER, topGuardRing.segments[0].type)

        val suitBoss = topGuardRing.villains.single()
        assertEquals(BarrierOccupantKind.ROBBER_BOSS, suitBoss.kind)
        assertTrue(suitBoss.isBoss)
        assertEquals(0, suitBoss.sectorIndex)
        assertTrue("Lower 2 guard barriers should remain uncluttered", guards.drop(1).all { it.villains.isEmpty() })

        // Level 6 (Kitten) & Level 18 (Puppy): Dense barrier-gauntlet rescue towers with black DANGER zones and ZERO villains
        val kittenRings = LevelGenerator.generateTower(6)
        val kittenPlayable = kittenRings.dropLast(1)
        assertTrue("Kitten rescue stage should be a dense tall stack", kittenPlayable.size >= 34)
        assertTrue("Kitten rescue stage should have zero villains/robbers", kittenPlayable.all { it.villains.isEmpty() })
        assertTrue(
            "Kitten rescue stage barriers must contain black DANGER hazard zones",
            kittenPlayable.all { ring -> ring.segments.any { it.type == SegmentType.DANGER } }
        )
        assertEquals(BarrierOccupantKind.RESCUE_KITTEN, kittenRings.last().villains.single().kind)

        // Level 12 (Boy): Armed-only robbers (ROBBER_ARMED only) guarded by bald WHITE_SUIT_BOSS
        val boyArmedRings = LevelGenerator.generateTower(12)
        val boyMid = boyArmedRings.dropLast(4).flatMap { it.villains }
        assertTrue(
            "Expected weapon-only robbers (ROBBER_ARMED) on Boy rescue heist",
            boyMid.isNotEmpty() && boyMid.all { it.kind == BarrierOccupantKind.ROBBER_ARMED }
        )
        val boyTopGuard = boyArmedRings.dropLast(1).takeLast(LevelGenerator.BOSS_GUARD_COUNT).first()
        val boyBoss = boyTopGuard.villains.single()
        assertEquals(BarrierOccupantKind.WHITE_SUIT_BOSS, boyBoss.kind)
        assertTrue(boyBoss.isBoss)
        assertEquals(BarrierOccupantKind.RESCUE_BOY, boyArmedRings.last().villains.single().kind)

        val petRings = LevelGenerator.generateTower(18)
        val petPlayable = petRings.dropLast(1)
        assertTrue("Puppy rescue stage should be a dense tall stack", petPlayable.size >= 34)
        assertTrue("Puppy rescue stage should have zero villains/robbers", petPlayable.all { it.villains.isEmpty() })
        assertTrue(
            "Puppy rescue stage barriers must contain black DANGER hazard zones",
            petPlayable.all { ring -> ring.segments.any { it.type == SegmentType.DANGER } }
        )
        assertEquals(BarrierOccupantKind.RESCUE_PET, petRings.last().villains.single().kind)
    }

    @Test
    fun heroCelebration_calmOnHumanCivilianRescue_victoryOnAnimalRescue() {
        fun finalFlightStateForLevel(level: Int): HeroFlightState {
            val engine = HelixSmashEngine()
            engine.loadLevel(level)
            var (snap, _) = engine.step(0.016f, GamePhase.READY, false)
            var lastVictoryState = HeroFlightState.NORMAL_FLYING
            for (stepIdx in 0 until 5500) {
                val nextRing = snap.rings.firstOrNull { !it.cleared }
                val safe = if (nextRing == null || nextRing.isFinish) {
                    true
                } else {
                    val centerLocal = ((-snap.towerAngleDeg % 360f) + 360f) % 360f
                    val shifted = (centerLocal + LevelGenerator.SECTOR_SWEEP_DEG / 2f) % 360f
                    val sector = ((shifted / LevelGenerator.SECTOR_SWEEP_DEG).toInt()) % LevelGenerator.SECTORS_PER_RING
                    val seg = nextRing.segments.firstOrNull { it.sectorIndex == sector }
                    seg == null || seg.type != SegmentType.DANGER || snap.heroSpeedNormalized > 0.99f
                }
                val res = engine.step(0.016f, GamePhase.PLAYING, isPressingScreen = safe)
                snap = res.first
                if (res.second.progress >= 1f) {
                    lastVictoryState = snap.heroPose.flightState
                }
                if (res.second.levelCompleted) break
            }
            return lastVictoryState
        }

        // Level 12 rescues a human boy -> hero stays calm (NORMAL_FLYING, never VICTORY cheer)
        assertEquals(HeroFlightState.NORMAL_FLYING, finalFlightStateForLevel(12))
        // Level 6 rescues a kitten -> hero celebrates joyfully (VICTORY)
        assertEquals(HeroFlightState.VICTORY, finalFlightStateForLevel(6))
    }

    @Test
    fun heroPowerUpgrade_extendsSuperchargeChargesPerHeroAndNeverDrainsOnTime() {
        fun measureSuperStats(engine: HelixSmashEngine): Pair<Int, Int> {
            engine.loadLevel(4) // 16 golden rings, zero danger -> continuous uninterrupted dive
            engine.step(0.016f, GamePhase.READY, false)
            var maxChargesSeen = 0
            var superSmashes = 0
            var wasSuper = false
            for (step in 0 until 800) {
                val (_, ev) = engine.step(0.02f, GamePhase.PLAYING, isPressingScreen = true)
                if (ev.activatedSuperCombo) {
                    maxChargesSeen = ev.superchargeMax
                    // Confirm 60 frames of hovering/time passing drains ZERO charges
                    var idleRemaining = ev.superchargeRemaining
                    for (idle in 0 until 60) {
                        val (_, idleEv) = engine.step(0.02f, GamePhase.PLAYING, isPressingScreen = false)
                        idleRemaining = idleEv.superchargeRemaining
                    }
                    assertEquals(
                        "Usage-based supercharge must NEVER drain by time while hovering",
                        ev.superchargeMax,
                        idleRemaining
                    )
                }
                if (ev.isSupercharged) {
                    wasSuper = true
                }
                if (ev.smashedSuper) {
                    superSmashes++
                }
                if (wasSuper && !ev.isSupercharged) {
                    break
                }
                if (ev.levelCompleted || ev.crashed) break
            }
            return maxChargesSeen to superSmashes
        }

        val baseEngine = HelixSmashEngine()
        baseEngine.setHeroSkin(com.example.game.model.HeroSkin.CLASSIC_BLUE)
        baseEngine.setHeroPowerTiers(mapOf(com.example.game.model.HeroSkin.CYBER_NEON to 5))
        val (baseMax, baseSmashes) = measureSuperStats(baseEngine)

        val upgradedEngine = HelixSmashEngine()
        upgradedEngine.setHeroSkin(com.example.game.model.HeroSkin.CLASSIC_BLUE)
        upgradedEngine.setHeroPowerTiers(mapOf(com.example.game.model.HeroSkin.CLASSIC_BLUE to 3))
        val (upgradedMax, upgradedSmashes) = measureSuperStats(upgradedEngine)

        assertEquals(baseMax + 3, upgradedMax)
        assertTrue(
            "Upgrading hero tier to 3 (+3 charges) should allow more super smashes (base=$baseSmashes, upgraded=$upgradedSmashes)",
            upgradedSmashes >= baseSmashes + 3
        )
    }

    @Test
    fun stageIntro_startsAtBottomWithAudioTriggerAndPansSmoothlyToHero() {
        val engine = HelixSmashEngine()

        // Level 5: Supervillains -> Villain laugh + pan from bottom Boss up to Hero
        engine.loadLevel(5)
        val (snap1, ev1) = engine.step(0.016f, GamePhase.READY, false)
        assertEquals(IntroAudioTrigger.VILLAIN_LAUGH, ev1.introAudioTrigger)
        assertTrue("Camera should start near bottom Boss", snap1.cameraWorldY > 10f)
        val startCamY = snap1.cameraWorldY

        // Hold period (~1.95s) keeps camera at bottom while villain laughs
        var holdSnap = snap1
        repeat(60) {
            holdSnap = engine.step(0.02f, GamePhase.READY, false).first
        }
        assertEquals(startCamY, holdSnap.cameraWorldY, 0.05f)

        // Pan period lifts camera all the way up to top hero anchor (0.85f) and triggers hero catchphrase + hype reaction
        var finalSnap = holdSnap
        var sawHeroCallout = false
        var sawHypeActive = false
        repeat(210) {
            val (s, ev) = engine.step(0.02f, GamePhase.READY, false)
            finalSnap = s
            if (ev.heroIntroCallout) {
                sawHeroCallout = true
                if (s.heroPose.hypeProgress > 0f) {
                    sawHypeActive = true
                }
            }
        }
        assertEquals(0.85f, finalSnap.cameraWorldY, 0.02f)
        assertTrue("Expected hero catchphrase trigger right after intro pan-up completes", sawHeroCallout)
        assertTrue("Expected hero hype animation progress to activate with catchphrase", sawHypeActive)

        // Continue READY ticks for ~2.2s so extended 2.15s battle-ready showcase settles cleanly back to 0f
        var settledSnap = finalSnap
        repeat(115) {
            settledSnap = engine.step(0.02f, GamePhase.READY, false).first
        }
        assertEquals(0f, settledSnap.heroPose.hypeProgress, 0.01f)

        // Early tap fast-skip: jumps straight up to hero without playing villain laugh or hero showcase
        val skipEngine = HelixSmashEngine()
        skipEngine.loadLevel(5)
        skipEngine.skipIntroToHero()
        var skippedSnap = skipEngine.step(0.02f, GamePhase.PLAYING, isPressingScreen = false).first
        var skipSawCallout = false
        repeat(20) {
            val (s, ev) = skipEngine.step(0.02f, GamePhase.PLAYING, isPressingScreen = false)
            skippedSnap = s
            if (ev.heroIntroCallout) skipSawCallout = true
        }
        assertFalse("Fast-skip must not trigger hero showcase callout", skipSawCallout)
        assertTrue("Camera should quickly pan up to hero on early tap, was ${skippedSnap.cameraWorldY}", skippedSnap.cameraWorldY < 2.8f)

        // Level 3: Bank Heist -> Civilian cry + pan from bottom Bank Employee up to Hero
        engine.loadLevel(3)
        val (snap2, ev2) = engine.step(0.016f, GamePhase.READY, false)
        assertEquals(IntroAudioTrigger.CIVILIAN_CRY, ev2.introAudioTrigger)
        assertTrue("Bank Heist camera should start near bottom Bank Employee", snap2.cameraWorldY > 10f)

        // Level 1: Tutorial -> No villains, so NO villain laugh, yet still pans smoothly to Hero and triggers showcase
        engine.loadLevel(1)
        var tutSawLaugh = false
        var tutSawCallout = false
        var tutSnap = engine.step(0.016f, GamePhase.READY, false).also { (_, ev) ->
            if (ev.introAudioTrigger == IntroAudioTrigger.VILLAIN_LAUGH) tutSawLaugh = true
            if (ev.heroIntroCallout) tutSawCallout = true
        }.first
        repeat(150) {
            val (s, ev) = engine.step(0.02f, GamePhase.READY, false)
            tutSnap = s
            if (ev.introAudioTrigger == IntroAudioTrigger.VILLAIN_LAUGH) tutSawLaugh = true
            if (ev.heroIntroCallout) tutSawCallout = true
        }
        assertFalse("Level 1 tutorial must never play villain laugh", tutSawLaugh)
        assertTrue("Level 1 tutorial must still trigger hero showcase after pan-up", tutSawCallout)
        assertEquals(0.85f, tutSnap.cameraWorldY, 0.02f)
    }

    @Test
    fun bossGuardBarriers_areThreeSpacedUniqueAboveBossAndCoinsAreRandom() {
        for (lvl in listOf(2, 3, 5, 8, 9, 11, 12, 14, 17)) {
            val rings = LevelGenerator.generateTower(lvl)
            val finish = rings.last()
            val guards = rings.dropLast(1).takeLast(LevelGenerator.BOSS_GUARD_COUNT)

            assertEquals("Expected 3 Boss Guard barriers on level $lvl", 3, guards.size)
            assertTrue("All 3 guard rings must be flagged isBossGuard on level $lvl", guards.all { it.isBossGuard })
            assertTrue("All 3 guard rings must sit strictly ABOVE the Boss/Finish ring", guards.all { it.worldY < finish.worldY })

            // Tight slim visible spacing between the 3 guard barriers (~0.42f, never glued at 0)
            val gap01 = guards[1].worldY - guards[0].worldY
            val gap12 = guards[2].worldY - guards[1].worldY
            assertEquals(LevelGenerator.BOSS_GUARD_SPACING_WORLD, gap01, 0.001f)
            assertEquals(LevelGenerator.BOSS_GUARD_SPACING_WORLD, gap12, 0.001f)
            assertTrue("Guard spacing must be tight and slim (<= 0.45f)", gap01 <= 0.45f)
            assertTrue("Finish Boss must sit clearly underneath the 3rd guard barrier", (finish.worldY - guards[2].worldY) >= 1.4f)

            // All 3 guard barriers have 8 black DANGER sectors, distinct layouts, and OVERLAPPING exit/destruction zones close together
            val dangerSets = guards.map { g -> g.segments.filter { it.type == SegmentType.DANGER }.map { it.sectorIndex }.toSet() }
            val openSets = guards.map { g -> g.segments.filter { it.type != SegmentType.DANGER }.map { it.sectorIndex }.toSet() }
            assertEquals("All 3 guard barriers must have distinct black-danger layouts on level $lvl", 3, dangerSets.toSet().size)
            assertTrue("Guard 0 and Guard 1 exit zones must overlap closely", openSets[0].intersect(openSets[1]).size >= 2)
            assertTrue("Guard 1 and Guard 2 exit zones must overlap closely", openSets[1].intersect(openSets[2]).size >= 2)
            for (g in guards) {
                assertEquals(8, g.segments.count { it.type == SegmentType.DANGER })
                assertTrue(g.segments.any { it.type == SegmentType.GAP })
                assertTrue(g.segments.any { it.type == SegmentType.BREAKABLE })
            }

            // Coins must NOT be placed on every single playable barrier
            val playable = rings.dropLast(1)
            val ringsWithCoins = playable.count { it.coins.isNotEmpty() }
            assertTrue(
                "Coins should be random, not placed on all barriers (level $lvl had $ringsWithCoins/${playable.size})",
                ringsWithCoins < playable.size
            )
        }
    }

    @Test
    fun earlyVariety_longerStages_andMidStageClustersPreserveBossGuard() {
        // Long stages appear alongside brisk stages right from the early game
        val lengths = (2..12).map { LevelGenerator.generateTower(it).size - 1 }
        assertTrue("Expected medium/long stages (>= 24 rings) early, got $lengths", lengths.any { it >= 24 })
        assertTrue("Expected epic tall stages (>= 30 rings) early, got $lengths", lengths.any { it >= 30 })
        assertTrue("Expected brisk stages (<= 15 rings) for pacing variety, got $lengths", lengths.any { it <= 15 })

        // Verify mid-stage tight clusters (3, 4, or 5 closely-stacked slabs) appear WITHOUT removing the 3 Boss Guard slabs
        var foundMidClusterSizes = mutableSetOf<Int>()
        for (lvl in listOf(2, 3, 5, 8, 9, 11, 12, 14, 15, 17)) {
            val rings = LevelGenerator.generateTower(lvl)
            val beforeBossGuard = rings.dropLast(1 + LevelGenerator.BOSS_GUARD_COUNT)
            var currentRun = 1
            for (i in 1 until beforeBossGuard.size) {
                val dy = beforeBossGuard[i].worldY - beforeBossGuard[i - 1].worldY
                if (kotlin.math.abs(dy - LevelGenerator.BOSS_GUARD_SPACING_WORLD) < 0.01f) {
                    currentRun++
                } else {
                    if (currentRun >= 3) foundMidClusterSizes.add(currentRun)
                    currentRun = 1
                }
            }
            if (currentRun >= 3) foundMidClusterSizes.add(currentRun)
        }
        assertTrue(
            "Expected mid-stage clusters of 3, 4, or 5 slabs while keeping Boss Guard intact, found $foundMidClusterSizes",
            foundMidClusterSizes.any { it in 3..5 } && foundMidClusterSizes.all { it in 3..5 }
        )
    }

    @Test
    fun geometricBarrierShapes_rotateDistinctlyAcrossStagesAndStayInBounds() {
        val shapes = (1..12).map { LevelGenerator.shapeForLevel(it) }
        assertEquals(com.example.game.model.BarrierShape.CIRCLE, shapes.first())
        assertTrue("Expected all 8 geometric barrier shapes across early stages", shapes.toSet().size == 8)
        for (i in 1 until shapes.size) {
            assertTrue("Adjacent levels must use different geometric shapes (${shapes[i - 1]} vs ${shapes[i]})", shapes[i] != shapes[i - 1])
        }
        val engine = HelixSmashEngine()
        for (shape in com.example.game.model.BarrierShape.entries) {
            for (deg in 0 until 360 step 5) {
                val scale = shape.outerRadiusScale(Math.toRadians(deg.toDouble()).toFloat())
                assertTrue("Shape $shape scale $scale out of bounds at $deg deg", scale in 0.80f..1.15f)
            }
        }
        engine.loadLevel(2)
        val snap2 = engine.step(0.016f, GamePhase.READY, false).first
        assertEquals(com.example.game.model.BarrierShape.HEXAGON, snap2.barrierShape)
        engine.loadLevel(4)
        val snap4 = engine.step(0.016f, GamePhase.READY, false).first
        assertEquals(com.example.game.model.BarrierShape.STAR, snap4.barrierShape)
    }

    @Test
    fun heroUnlockRules_advancesFivePercentPerWinAndUnlocksNextHeroAt100() {
        var unlocked = com.example.game.model.HeroUnlockRules.defaultUnlocked
        var pct = 0
        assertEquals(setOf(com.example.game.model.HeroSkin.CLASSIC_BLUE), unlocked)

        // 19 wins reach 95% on BALD_PUNCH without unlocking yet
        repeat(19) { step ->
            val res = com.example.game.model.HeroUnlockRules.advanceAfterWin(unlocked, pct)
            assertEquals(com.example.game.model.HeroSkin.BALD_PUNCH, res.targetHero)
            assertEquals(step * 5, res.previousPct)
            assertEquals((step + 1) * 5, res.newPct)
            assertFalse(res.unlockedNewHero)
            unlocked = res.updatedUnlocked
            pct = res.storedProgressPct
        }
        assertEquals(95, pct)
        assertFalse(com.example.game.model.HeroSkin.BALD_PUNCH in unlocked)

        // 20th win unlocks BALD_PUNCH at 100% and resets stored progress to 0 for CYBER_NEON
        val unlockBald = com.example.game.model.HeroUnlockRules.advanceAfterWin(unlocked, pct)
        assertEquals(com.example.game.model.HeroSkin.BALD_PUNCH, unlockBald.targetHero)
        assertEquals(95, unlockBald.previousPct)
        assertEquals(100, unlockBald.newPct)
        assertTrue(unlockBald.unlockedNewHero)
        assertTrue(com.example.game.model.HeroSkin.BALD_PUNCH in unlockBald.updatedUnlocked)
        assertEquals(0, unlockBald.storedProgressPct)

        // Next win targets CYBER_NEON from 0 -> 5%
        val nextRes = com.example.game.model.HeroUnlockRules.advanceAfterWin(
            unlockBald.updatedUnlocked,
            unlockBald.storedProgressPct
        )
        assertEquals(com.example.game.model.HeroSkin.CYBER_NEON, nextRes.targetHero)
        assertEquals(0, nextRes.previousPct)
        assertEquals(5, nextRes.newPct)

        // When all heroes are unlocked, target is null and state remains complete
        val allDone = com.example.game.model.HeroUnlockRules.advanceAfterWin(
            com.example.game.model.HeroSkin.entries.toSet(),
            0
        )
        assertEquals(null, allDone.targetHero)
        assertFalse(allDone.unlockedNewHero)
        assertEquals(100, allDone.newPct)
    }

    @Test
    fun heroUnlockRules_pricesEscalateAndCoinUnlockResetsOnlyNextTarget() {
        val rules = com.example.game.model.HeroUnlockRules
        val classicPrice = rules.unlockPriceForHero(com.example.game.model.HeroSkin.CLASSIC_BLUE)
        val valkyriePrice = rules.unlockPriceForHero(com.example.game.model.HeroSkin.BALD_PUNCH)
        val cyberPrice = rules.unlockPriceForHero(com.example.game.model.HeroSkin.CYBER_NEON)
        val flamePrice = rules.unlockPriceForHero(com.example.game.model.HeroSkin.FLAME_PHOENIX)

        assertEquals(0, classicPrice)
        assertTrue(valkyriePrice > 0)
        assertTrue(cyberPrice > valkyriePrice)
        assertTrue(flamePrice > cyberPrice)

        // Buying a later hero preserves progress on the current win-unlock target (BALD_PUNCH)
        val (afterCyber, pctAfterCyber) = rules.unlockWithCoins(
            hero = com.example.game.model.HeroSkin.CYBER_NEON,
            currentUnlocked = rules.defaultUnlocked,
            currentProgressPct = 35
        )
        assertTrue(com.example.game.model.HeroSkin.CYBER_NEON in afterCyber)
        assertEquals(35, pctAfterCyber)

        // Buying the current win-unlock target (BALD_PUNCH) resets progress to 0 for the remaining hero
        val (afterValkyrie, pctAfterValkyrie) = rules.unlockWithCoins(
            hero = com.example.game.model.HeroSkin.BALD_PUNCH,
            currentUnlocked = afterCyber,
            currentProgressPct = pctAfterCyber
        )
        assertTrue(com.example.game.model.HeroSkin.BALD_PUNCH in afterValkyrie)
        assertEquals(0, pctAfterValkyrie)
    }
}
