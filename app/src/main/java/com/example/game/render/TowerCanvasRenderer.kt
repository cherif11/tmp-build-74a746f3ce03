package com.example.game.render

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.model.BarrierOccupantKind
import com.example.game.model.BarrierShape
import com.example.game.model.CrashType
import com.example.game.model.DebrisParticle
import com.example.game.model.FallingVillain
import com.example.game.model.FloatingPopup
import com.example.game.model.FlyingCoin
import com.example.game.model.LevelPalette
import com.example.game.model.PlatformCoin
import com.example.game.model.PlatformRing
import com.example.game.model.PlatformVillain
import com.example.game.model.SegmentType
import com.example.game.model.ShockwaveEffect
import com.example.game.model.TowerSegment
import com.example.game.model.WorldRenderSnapshot
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class VillainSpriteSet(
    val standSprite: ImageBitmap,
    val fallSprite: ImageBitmap,
    val bossStandSprite: ImageBitmap,
    val bossFallSprite: ImageBitmap,
    val robberStandSprite: ImageBitmap,
    val robberFallSprite: ImageBitmap,
    val girlRescueSprite: ImageBitmap,
    val girlSavedSprite: ImageBitmap,
    val mechStandSprite: ImageBitmap,
    val ninjaStandSprite: ImageBitmap,
    val monsterBossStandSprite: ImageBitmap,
    val skyGolemStandSprite: ImageBitmap,
    val cyberBossStandSprite: ImageBitmap,
    val templeBossStandSprite: ImageBitmap,
    val petPuppySprite: ImageBitmap,
    val girlBlondeSprite: ImageBitmap,
    val girlAltSprite: ImageBitmap,
    val robberArmedStandSprite: ImageBitmap,
    val robberBossStandSprite: ImageBitmap,
    val whiteSuitBossStandSprite: ImageBitmap,
    val bankEmployeeSprite: ImageBitmap,
    val iceKnightStandSprite: ImageBitmap,
    val magmaBruteStandSprite: ImageBitmap,
    val petKittenSprite: ImageBitmap,
    val civilianBoySprite: ImageBitmap
)

object TowerCanvasRenderer {

    private const val PERSPECTIVE_TILT = 0.35f

    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val popupStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        style = Paint.Style.STROKE
        color = android.graphics.Color.rgb(18, 26, 62)
    }

    data class TowerGeometry(
        val cx: Float,
        val cameraAnchorY: Float,
        val pixelsPerUnit: Float,
        val innerRx: Float,
        val outerRx: Float,
        val slabHeightPx: Float
    )

    fun computeGeometry(size: Size): TowerGeometry {
        val minDim = minOf(size.width, size.height)
        val outerRx = (size.width * 0.37f).coerceAtMost(minDim * 0.41f)
        val innerRx = outerRx * 0.54f
        return TowerGeometry(
            cx = size.width * 0.5f,
            cameraAnchorY = size.height * 0.54f,
            pixelsPerUnit = size.height * 0.155f,
            innerRx = innerRx,
            outerRx = outerRx,
            slabHeightPx = outerRx * 0.24f
        )
    }

    fun worldYToFrontScreenY(worldY: Float, cameraWorldY: Float, geom: TowerGeometry): Float {
        val frontEdgeOffsetY = ((geom.innerRx + geom.outerRx) * 0.54f) * PERSPECTIVE_TILT * 0.65f
        return geom.cameraAnchorY + (worldY - cameraWorldY) * geom.pixelsPerUnit + frontEdgeOffsetY
    }

    fun heroScreenCenter(snapshot: WorldRenderSnapshot, geom: TowerGeometry): Offset {
        return Offset(geom.cx, worldYToFrontScreenY(snapshot.heroWorldY, snapshot.cameraWorldY, geom))
    }

    private var cachedPillarKey: Long = -1L
    private var cachedPillarBrush: Brush? = null

    // Reusable single-threaded UI-draw scratch buffers to avoid per-frame Path & ArrayList GC stalls
    private val scratchPathA = Path()
    private val scratchPathB = Path()
    private val innerQuadsScratch = ArrayList<WallQuad>(48)
    private val cutQuadsScratch = ArrayList<CutWallQuad>(12)
    private val outerQuadsScratch = ArrayList<WallQuad>(64)
    private val verticalCutEdgesScratch = ArrayList<Offset>(12)
    private val preparedArcsScratch = ArrayList<PreparedArcGeometry>(8)
    private val allSampleRadsScratch = ArrayList<Float>(192)
    private val facingOuterPairsScratch = ArrayList<Pair<Offset, Offset>>(64)
    private val sampleDegScratch = ArrayList<Float>(64)
    private val finishWallQuadsScratch = ArrayList<WallQuad>(64)
    private val visibleVillainsScratch = ArrayList<Triple<PlatformVillain, Float, Float>>(8)
    private val visibleCoinsScratch = ArrayList<Triple<PlatformCoin, Float, Float>>(12)
    private val mergedArcsScratch = ArrayList<MergedArc>(8)
    private val clippedPiecesScratch = ArrayList<ClippedArcPiece>(8)
    private val crackScratch = ArrayList<TowerSegment>(12)

    fun drawBackTowerSegments(
        scope: DrawScope,
        snapshot: WorldRenderSnapshot,
        geom: TowerGeometry,
        villainSprites: VillainSpriteSet
    ) {
        val h = scope.size.height
        val rings = snapshot.rings
        val minY = -geom.outerRx * 1.4f
        val maxY = h + geom.outerRx * 1.4f
        val bossCrashProgress = if (snapshot.crashType == CrashType.BOSS) snapshot.crashProgress else 0f
        // Rings are stored ascending by worldY; iterate in reverse to draw bottom-to-top with zero allocations
        for (i in rings.lastIndex downTo 0) {
            val ring = rings[i]
            val ringY = geom.cameraAnchorY + (ring.worldY - snapshot.cameraWorldY) * geom.pixelsPerUnit
            if (ringY <= minY || ringY >= maxY) continue
            drawRingHalf(
                scope = scope,
                ring = ring,
                towerAngleDeg = snapshot.towerAngleDeg,
                barrierShape = snapshot.barrierShape,
                palette = snapshot.palette,
                geom = geom,
                ringY = ringY,
                frontHalf = false,
                animTime = snapshot.heroPose.animTime,
                villainSprites = villainSprites,
                bossCrashProgress = bossCrashProgress
            )
        }
    }

    fun drawCentralPillar(
        scope: DrawScope,
        palette: LevelPalette,
        geom: TowerGeometry
    ) {
        val h = scope.size.height
        val left = geom.cx - geom.innerRx
        val width = geom.innerRx * 2f

        val key = (palette.pillarLight.value.toLong() * 31L) xor
            (palette.pillarShadow.value.toLong() * 17L) xor
            (left.roundToInt().toLong() shl 16) xor
            width.roundToInt().toLong()
        val pillarBrush = cachedPillarBrush?.takeIf { cachedPillarKey == key } ?: Brush.horizontalGradient(
            colorStops = arrayOf(
                0.00f to palette.pillarShadow,
                0.20f to Color.White,
                0.38f to palette.pillarLight,
                0.72f to palette.pillarShadow,
                1.00f to lerp(palette.pillarShadow, Color(0xFF8A99BE), 0.45f)
            ),
            startX = left,
            endX = left + width
        ).also {
            cachedPillarKey = key
            cachedPillarBrush = it
        }

        scope.drawRect(
            brush = pillarBrush,
            topLeft = Offset(left, 0f),
            size = Size(width, h)
        )

        // Subtle crisp vertical specular highlight ribbon
        scope.drawRect(
            color = Color.White.copy(alpha = 0.52f),
            topLeft = Offset(left + width * 0.17f, 0f),
            size = Size(width * 0.08f, h)
        )
    }

    fun drawFrontTowerSegments(
        scope: DrawScope,
        snapshot: WorldRenderSnapshot,
        geom: TowerGeometry,
        villainSprites: VillainSpriteSet
    ) {
        val h = scope.size.height
        val rings = snapshot.rings
        val minY = -geom.outerRx * 1.4f
        val maxY = h + geom.outerRx * 1.4f
        val bossCrashProgress = if (snapshot.crashType == CrashType.BOSS) snapshot.crashProgress else 0f
        for (i in rings.lastIndex downTo 0) {
            val ring = rings[i]
            val ringY = geom.cameraAnchorY + (ring.worldY - snapshot.cameraWorldY) * geom.pixelsPerUnit
            if (ringY <= minY || ringY >= maxY) continue
            drawRingHalf(
                scope = scope,
                ring = ring,
                towerAngleDeg = snapshot.towerAngleDeg,
                barrierShape = snapshot.barrierShape,
                palette = snapshot.palette,
                geom = geom,
                ringY = ringY,
                frontHalf = true,
                animTime = snapshot.heroPose.animTime,
                villainSprites = villainSprites,
                bossCrashProgress = bossCrashProgress
            )
        }
    }

    private data class MergedArc(
        val type: SegmentType,
        val localStartDeg: Float,
        val sweepDeg: Float,
        val hasStartCut: Boolean,
        val hasEndCut: Boolean,
        val crackSegments: List<TowerSegment>
    )

    private fun buildMergedArcsInto(ring: PlatformRing, out: ArrayList<MergedArc>) {
        out.clear()
        val segs = ring.segments
        val n = segs.size
        if (n == 0) return
        fun isSolid(s: TowerSegment) = !s.destroyed && s.type != SegmentType.GAP
        var anySolid = false
        var allSameSolid = true
        val firstType = segs[0].type
        for (i in 0 until n) {
            val s = segs[i]
            if (isSolid(s)) {
                anySolid = true
                if (s.type != firstType) allSameSolid = false
            } else {
                allSameSolid = false
            }
        }
        if (!anySolid) return

        if (allSameSolid) {
            crackScratch.clear()
            for (i in 0 until n) {
                if (segs[i].crackAmount > 0.05f) crackScratch.add(segs[i])
            }
            out.add(
                MergedArc(
                    type = firstType,
                    localStartDeg = segs[0].startDeg,
                    sweepDeg = 360f,
                    hasStartCut = false,
                    hasEndCut = false,
                    crackSegments = if (crackScratch.isEmpty()) emptyList() else ArrayList(crackScratch)
                )
            )
            return
        }

        var firstBoundary = 0
        for (i in 0 until n) {
            val cur = segs[i]
            val prev = segs[(i - 1 + n) % n]
            if (!isSolid(cur) || !isSolid(prev) || prev.type != cur.type) {
                firstBoundary = i
                break
            }
        }

        var visited = 0
        while (visited < n) {
            val idx = (firstBoundary + visited) % n
            val startSeg = segs[idx]
            if (!isSolid(startSeg)) {
                visited++
                continue
            }
            var sweep = startSeg.sweepDeg
            crackScratch.clear()
            if (startSeg.crackAmount > 0.05f) crackScratch.add(startSeg)
            var count = 1
            while (visited + count < n) {
                val nextSeg = segs[(idx + count) % n]
                if (!isSolid(nextSeg) || nextSeg.type != startSeg.type) break
                sweep += nextSeg.sweepDeg
                if (nextSeg.crackAmount > 0.05f) crackScratch.add(nextSeg)
                count++
            }
            val prevSeg = segs[(idx - 1 + n) % n]
            val nextSeg = segs[(idx + count) % n]
            out.add(
                MergedArc(
                    type = startSeg.type,
                    localStartDeg = startSeg.startDeg,
                    sweepDeg = sweep,
                    // Only draw radial cut walls when exposed to an empty GAP or destroyed segment —
                    // never draw hidden interior walls between two adjacent solid colors.
                    hasStartCut = !isSolid(prevSeg),
                    hasEndCut = !isSolid(nextSeg),
                    crackSegments = if (crackScratch.isEmpty()) emptyList() else ArrayList(crackScratch)
                )
            )
            visited += count
        }
    }

    private fun normalizeDeg360(deg: Float): Float = ((deg % 360f) + 360f) % 360f

    private fun appendClippedArcPieces(
        arc: MergedArc,
        towerAngleDeg: Float,
        rangeStartWorldDeg: Float,
        rangeEndWorldDeg: Float,
        out: ArrayList<ClippedArcPiece>
    ) {
        val normTowerDeg = normalizeDeg360(towerAngleDeg)
        val normLocalStart = normalizeDeg360(arc.localStartDeg)
        val rawWorldStart = normLocalStart + normTowerDeg
        val rawWorldEnd = rawWorldStart + arc.sweepDeg
        for (k in -3..1) {
            val shift = k * 360f
            val ws = rawWorldStart + shift
            val we = rawWorldEnd + shift
            val cs = maxOf(ws, rangeStartWorldDeg)
            val ce = minOf(we, rangeEndWorldDeg)
            if (ce - cs > 0.05f) {
                val cutS = arc.hasStartCut && abs(cs - ws) < 0.05f
                val cutE = arc.hasEndCut && abs(ce - we) < 0.05f
                out.add(
                    ClippedArcPiece(
                        segType = arc.type,
                        localStartDeg = cs - normTowerDeg,
                        sweepDeg = ce - cs,
                        hasStartCut = cutS,
                        hasEndCut = cutE,
                        crackSegments = arc.crackSegments
                    )
                )
            }
        }
    }

    private fun appendLocalAnglesRad(
        shape: BarrierShape,
        localStartDeg: Float,
        sweepDeg: Float,
        baseSteps: Int,
        out: ArrayList<Float>
    ): Int {
        val startIdx = out.size
        val normStart = normalizeDeg360(localStartDeg)
        sampleDegScratch.clear()
        for (i in 0..baseSteps) {
            sampleDegScratch.add(normStart + sweepDeg * (i.toFloat() / baseSteps))
        }
        val corners = shape.cornerAnglesDeg()
        if (corners.isNotEmpty()) {
            val endDeg = normStart + sweepDeg
            for (base in corners) {
                for (k in 0..2) {
                    val c = base + k * 360f
                    if (c > normStart + 0.05f && c < endDeg - 0.05f) {
                        sampleDegScratch.add(c)
                    }
                }
            }
            sampleDegScratch.sort()
        }
        var lastDeg = Float.NaN
        for (i in 0 until sampleDegScratch.size) {
            val deg = sampleDegScratch[i]
            if (lastDeg.isNaN() || deg - lastDeg > 0.02f) {
                out.add((deg * (Math.PI / 180.0)).toFloat())
                lastDeg = deg
            }
        }
        return out.size - startIdx
    }

    private fun drawRingHalf(
        scope: DrawScope,
        ring: PlatformRing,
        towerAngleDeg: Float,
        barrierShape: BarrierShape,
        palette: LevelPalette,
        geom: TowerGeometry,
        ringY: Float,
        frontHalf: Boolean,
        animTime: Float,
        villainSprites: VillainSpriteSet,
        bossCrashProgress: Float
    ) {
        if (ring.isFinish && ring.segments.all { !it.destroyed && it.type == SegmentType.FINISH }) {
            // Render the finish platform as one continuous, seamless white geometric slab with zero radial grid lines
            drawSeamlessFinishRingHalf(
                scope = scope,
                geom = geom,
                ringY = ringY,
                towerAngleDeg = towerAngleDeg,
                barrierShape = barrierShape,
                frontHalf = frontHalf,
                smashFlash = ring.smashFlash
            )
        } else {
            // Clip merged same-type arcs to front [-90.2, 90.2] or back [89.8, 270.2] with a tiny
            // seam-seal overlap, then draw EVERY face layer globally back-to-front across all arcs
            // so rotating solid colors never draw internal walls or back faces over closer slabs.
            val rangeStart = if (frontHalf) -90.2f else 89.8f
            val rangeEnd = if (frontHalf) 90.2f else 270.2f
            buildMergedArcsInto(ring, mergedArcsScratch)
            clippedPiecesScratch.clear()
            for (i in 0 until mergedArcsScratch.size) {
                appendClippedArcPieces(
                    arc = mergedArcsScratch[i],
                    towerAngleDeg = towerAngleDeg,
                    rangeStartWorldDeg = rangeStart,
                    rangeEndWorldDeg = rangeEnd,
                    out = clippedPiecesScratch
                )
            }
            if (clippedPiecesScratch.isNotEmpty()) {
                drawClippedArcsUnified25D(
                    scope = scope,
                    pieces = clippedPiecesScratch,
                    smashFlash = ring.smashFlash,
                    towerAngleDeg = towerAngleDeg,
                    barrierShape = barrierShape,
                    palette = palette,
                    geom = geom,
                    ringY = ringY
                )
            }
        }

        // Draw villains/robbers/rescue girl standing on intact segments in back-to-front depth order
        if (ring.villains.isNotEmpty()) {
            val visibleVillains = visibleVillainsScratch
            visibleVillains.clear()
            for (v in ring.villains) {
                if (!v.alive) continue
                val hostSeg = ring.segments.getOrNull(v.sectorIndex)
                if (hostSeg == null || hostSeg.destroyed || hostSeg.type == SegmentType.GAP) continue
                val rad = when {
                    ring.isFinish && v.isBoss -> sin(animTime * 1.8f) * 0.14f
                    ring.isFinish && v.kind.isRescueTarget -> sin(animTime * 2.2f) * 0.10f
                    else -> {
                        val worldDeg = v.angleDeg + towerAngleDeg
                        (worldDeg * (Math.PI / 180.0)).toFloat()
                    }
                }
                val depthCos = cos(rad)
                if (frontHalf && depthCos < -0.06f) continue
                if (!frontHalf && depthCos >= -0.06f) continue
                visibleVillains.add(Triple(v, rad, depthCos))
            }
            if (visibleVillains.size > 1) visibleVillains.sortBy { it.third }

            for ((villain, rad, depthCos) in visibleVillains) {
                val sprite = when (villain.kind) {
                    BarrierOccupantKind.BOSS -> villainSprites.bossStandSprite
                    BarrierOccupantKind.MONSTER_BOSS -> villainSprites.monsterBossStandSprite
                    BarrierOccupantKind.CYBER_BOSS -> villainSprites.cyberBossStandSprite
                    BarrierOccupantKind.TEMPLE_BOSS -> villainSprites.templeBossStandSprite
                    BarrierOccupantKind.ROBBER_BOSS -> villainSprites.robberBossStandSprite
                    BarrierOccupantKind.WHITE_SUIT_BOSS -> villainSprites.whiteSuitBossStandSprite
                    BarrierOccupantKind.SKY_GOLEM -> villainSprites.skyGolemStandSprite
                    BarrierOccupantKind.ROBBER -> villainSprites.robberStandSprite
                    BarrierOccupantKind.ROBBER_ARMED -> villainSprites.robberArmedStandSprite
                    BarrierOccupantKind.MECH_VILLAIN -> villainSprites.mechStandSprite
                    BarrierOccupantKind.NINJA_VILLAIN -> villainSprites.ninjaStandSprite
                    BarrierOccupantKind.RESCUE_GIRL ->
                        if (villain.rescued) villainSprites.girlSavedSprite else villainSprites.girlRescueSprite
                    BarrierOccupantKind.RESCUE_GIRL_BLONDE -> villainSprites.girlBlondeSprite
                    BarrierOccupantKind.RESCUE_GIRL_ALT -> villainSprites.girlAltSprite
                    BarrierOccupantKind.RESCUE_PET -> villainSprites.petPuppySprite
                    BarrierOccupantKind.RESCUE_KITTEN -> villainSprites.petKittenSprite
                    BarrierOccupantKind.RESCUE_BOY -> villainSprites.civilianBoySprite
                    BarrierOccupantKind.RESCUE_BANK_EMPLOYEE -> villainSprites.bankEmployeeSprite
                    BarrierOccupantKind.ICE_KNIGHT -> villainSprites.iceKnightStandSprite
                    BarrierOccupantKind.MAGMA_BRUTE -> villainSprites.magmaBruteStandSprite
                    BarrierOccupantKind.SUPERVILLAIN -> villainSprites.standSprite
                }
                val shapeScale = if (ring.isFinish) 0.94f else {
                    barrierShape.outerRadiusScale(Math.toRadians(villain.angleDeg.toDouble()).toFloat())
                }
                drawStandingVillain(
                    scope = scope,
                    villain = villain,
                    rad = rad,
                    depthCos = depthCos,
                    geom = geom,
                    ringY = ringY,
                    animTime = animTime,
                    sprite = sprite,
                    bossCrashProgress = bossCrashProgress,
                    outerScale = shapeScale
                )
            }
        }

        // Draw spinning gold coins standing on intact segments
        if (ring.coins.isNotEmpty()) {
            val visibleCoins = visibleCoinsScratch
            visibleCoins.clear()
            for (coin in ring.coins) {
                if (coin.collected) continue
                val hostSeg = ring.segments.getOrNull(coin.sectorIndex)
                if (hostSeg == null || hostSeg.destroyed || hostSeg.type == SegmentType.GAP) continue
                val worldDeg = coin.angleDeg + towerAngleDeg
                val rad = (worldDeg * (Math.PI / 180.0)).toFloat()
                val depthCos = cos(rad)
                if (frontHalf && depthCos < -0.06f) continue
                if (!frontHalf && depthCos >= -0.06f) continue
                visibleCoins.add(Triple(coin, rad, depthCos))
            }
            if (visibleCoins.size > 1) visibleCoins.sortBy { it.third }

            for ((coin, rad, depthCos) in visibleCoins) {
                val shapeScale = barrierShape.outerRadiusScale(Math.toRadians(coin.angleDeg.toDouble()).toFloat())
                drawStandingCoin(
                    scope = scope,
                    coin = coin,
                    rad = rad,
                    depthCos = depthCos,
                    geom = geom,
                    ringY = ringY,
                    animTime = animTime,
                    outerScale = shapeScale
                )
            }
        }
    }

    private fun drawStandingCoin(
        scope: DrawScope,
        coin: PlatformCoin,
        rad: Float,
        depthCos: Float,
        geom: TowerGeometry,
        ringY: Float,
        animTime: Float,
        outerScale: Float = 1f
    ) {
        val midRx = (geom.innerRx + geom.outerRx * outerScale) * 0.50f
        val midRy = midRx * PERSPECTIVE_TILT
        val cx = geom.cx + sin(rad) * midRx
        val groundY = ringY + cos(rad) * midRy

        val depthScale = 0.82f + ((depthCos + 1f) * 0.5f) * 0.20f
        val bobY = sin(animTime * 4.2f + coin.animPhase) * (geom.outerRx * 0.035f)
        val radiusY = geom.outerRx * 0.145f * depthScale
        val spinWidthRatio = abs(cos(animTime * 4.5f + coin.animPhase)).coerceAtLeast(0.24f)
        val radiusX = radiusY * spinWidthRatio
        val cy = groundY - radiusY * 1.15f + bobY

        // Soft shadow on golden platform surface
        scope.drawOval(
            color = Color(0xFF6B4100).copy(alpha = 0.34f),
            topLeft = Offset(cx - radiusY * 0.55f, groundY - radiusY * 0.16f),
            size = Size(radiusY * 1.10f, radiusY * 0.32f)
        )

        drawSpinningGoldCoin(scope, cx, cy, radiusX, radiusY, spinWidthRatio)
    }

    private fun drawSpinningGoldCoin(
        scope: DrawScope,
        cx: Float,
        cy: Float,
        radiusX: Float,
        radiusY: Float,
        spinWidthRatio: Float,
        alpha: Float = 1f
    ) {
        // Outer metallic gold rim (flat layered colors avoid per-coin shader allocations every frame)
        scope.drawOval(
            color = Color(0xFFD98300).copy(alpha = alpha),
            topLeft = Offset(cx - radiusX - 2f, cy - radiusY),
            size = Size((radiusX * 2f) + 4f, radiusY * 2f)
        )
        // Bright gleaming gold face
        scope.drawOval(
            color = Color(0xFFFFCA28).copy(alpha = alpha),
            topLeft = Offset(cx - radiusX, cy - radiusY),
            size = Size(radiusX * 2f, radiusY * 2f)
        )
        // Upper specular highlight sheen
        scope.drawOval(
            color = Color(0xFFFFF39A).copy(alpha = alpha * 0.80f),
            topLeft = Offset(cx - radiusX * 0.72f, cy - radiusY * 0.82f),
            size = Size(radiusX * 1.44f, radiusY * 0.86f)
        )
        // Crisp inner embossed ring
        scope.drawOval(
            color = Color(0xFFFFF8C2).copy(alpha = alpha * 0.85f),
            topLeft = Offset(cx - radiusX * 0.72f, cy - radiusY * 0.72f),
            size = Size(radiusX * 1.44f, radiusY * 1.44f),
            style = Stroke(width = (radiusY * 0.12f).coerceAtLeast(1.5f))
        )
        // Vertical inner bar detail when facing front
        if (spinWidthRatio > 0.42f) {
            scope.drawRect(
                color = Color(0xFFFFF4A8).copy(alpha = alpha * 0.9f),
                topLeft = Offset(cx - radiusX * 0.14f, cy - radiusY * 0.44f),
                size = Size(radiusX * 0.28f, radiusY * 0.88f)
            )
        }
        // Subtle dark outline for high readability against golden blocks
        scope.drawOval(
            color = Color(0xFF7A4400).copy(alpha = alpha * 0.65f),
            topLeft = Offset(cx - radiusX, cy - radiusY),
            size = Size(radiusX * 2f, radiusY * 2f),
            style = Stroke(width = 1.6f)
        )
    }

    fun drawFlyingCoins(
        scope: DrawScope,
        flyingCoins: List<FlyingCoin>,
        cameraWorldY: Float,
        geom: TowerGeometry
    ) {
        if (flyingCoins.isEmpty()) return
        val frontYOffset = ((geom.innerRx + geom.outerRx) * 0.54f) * PERSPECTIVE_TILT * 0.65f
        for (fc in flyingCoins) {
            val p = (fc.age / fc.maxAge).coerceIn(0f, 1f)
            val alpha = (1f - p * p).coerceIn(0f, 1f)
            val sx = geom.cx + fc.xNorm * geom.outerRx
            val sy = geom.cameraAnchorY + (fc.worldY - cameraWorldY) * geom.pixelsPerUnit + frontYOffset
            val radiusY = geom.outerRx * 0.135f * (1f - 0.35f * p)
            val spinRatio = abs(cos(fc.spinPhase)).coerceAtLeast(0.24f)
            drawSpinningGoldCoin(scope, sx, sy, radiusY * spinRatio, radiusY, spinRatio, alpha = alpha)
        }
    }

    private fun drawStandingVillain(
        scope: DrawScope,
        villain: PlatformVillain,
        rad: Float,
        depthCos: Float,
        geom: TowerGeometry,
        ringY: Float,
        animTime: Float,
        sprite: ImageBitmap,
        bossCrashProgress: Float,
        outerScale: Float = 1f
    ) {
        val midRx = (geom.innerRx + geom.outerRx * outerScale) * 0.50f
        val midRy = midRx * PERSPECTIVE_TILT
        val footX = geom.cx + sin(rad) * midRx
        val footY = ringY + cos(rad) * midRy

        val depthScale = 0.84f + ((depthCos + 1f) * 0.5f) * 0.18f
        val targetHeight = geom.outerRx * 0.72f * villain.scaleFactor * depthScale
        val targetWidth = targetHeight * (sprite.width.toFloat() / sprite.height.toFloat())

        val isRescuedTarget = villain.kind.isRescueTarget && villain.rescued
        val isHumanHappy = isRescuedTarget && villain.kind.isHumanCivilianRescue
        val isBossCounter = villain.isBoss && bossCrashProgress > 0f
        val hopOffset = when {
            isHumanHappy -> abs(sin(animTime * 9.5f)) * targetHeight * 0.24f
            isRescuedTarget -> abs(sin(animTime * 8.5f)) * targetHeight * 0.16f
            isBossCounter -> {
                val p = bossCrashProgress.coerceIn(0f, 1f)
                if (p < 0.45f) sin((p / 0.45f) * Math.PI.toFloat()) * targetHeight * 0.24f else 0f
            }
            else -> 0f
        }
        val bossCounterShakeX = if (isBossCounter && bossCrashProgress < 0.5f) {
            sin(bossCrashProgress * 55f) * targetWidth * 0.08f
        } else {
            0f
        }

        // Battle-guard, boss counter-slam, or joyful rescue bounce pulse (NO shield around boss!)
        val idlePulse = sin(animTime * 5.2f + villain.animPhase)
        val happyBouncePulse = sin(animTime * 9.5f)
        val scaleY = when {
            isBossCounter && bossCrashProgress < 0.28f -> 1.16f
            isBossCounter && bossCrashProgress < 0.48f -> 0.88f
            isHumanHappy -> 1.07f + happyBouncePulse * 0.07f
            isRescuedTarget -> 1.04f
            else -> 1f + idlePulse * 0.025f
        }
        val scaleX = when {
            isBossCounter && bossCrashProgress < 0.28f -> 0.92f
            isBossCounter && bossCrashProgress < 0.48f -> 1.15f
            isHumanHappy -> 1.03f - happyBouncePulse * 0.05f
            isRescuedTarget -> 1.0f
            else -> 1f - idlePulse * 0.015f
        }

        if (isBossCounter) {
            val counterAlpha = (1f - bossCrashProgress * 0.9f).coerceIn(0f, 1f)
            val strikeR = targetHeight * (0.45f + bossCrashProgress * 0.85f)
            // Crimson counter-impact shockwave at Boss position (no shield, purely an attack blast)
            scope.drawOval(
                color = Color(0xFFFF3366).copy(alpha = counterAlpha * 0.80f),
                topLeft = Offset(footX + bossCounterShakeX - strikeR, footY - strikeR * 0.34f),
                size = Size(strikeR * 2f, strikeR * 0.68f),
                style = Stroke(width = (targetHeight * 0.055f * counterAlpha).coerceAtLeast(2f))
            )
        }

        if (isRescuedTarget) {
            val glowRadius = if (isHumanHappy) targetHeight * 0.92f else targetHeight * 0.74f
            scope.drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFE066).copy(alpha = if (isHumanHappy) 0.72f else 0.55f),
                        Color(0xFFFF82B2).copy(alpha = if (isHumanHappy) 0.44f else 0.34f),
                        Color.Transparent
                    ),
                    center = Offset(footX, footY - targetHeight * 0.52f - hopOffset),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(footX, footY - targetHeight * 0.52f - hopOffset)
            )
            // Floating celebration hearts above rescued civilian or pet
            val heartY = footY - targetHeight * 1.14f - hopOffset - abs(sin(animTime * 4.5f)) * targetHeight * 0.10f
            val heartSize = if (isHumanHappy) targetHeight * 0.21f else targetHeight * 0.18f
            drawRescueHeart(scope, Offset(footX - heartSize * 1.25f, heartY + heartSize * 0.2f), heartSize * 0.85f)
            drawRescueHeart(scope, Offset(footX + heartSize * 1.25f, heartY), heartSize)
            if (isHumanHappy) {
                // Extra joyful golden sparkle burst + center heart for rescued civilian
                drawRescueHeart(scope, Offset(footX, heartY - heartSize * 0.85f), heartSize * 0.72f)
                for (sp in 0 until 6) {
                    val ang = animTime * 3.2f + sp * (Math.PI.toFloat() * 2f / 6f)
                    val sr = targetHeight * (0.58f + 0.12f * sin(animTime * 6f + sp))
                    val sx = footX + sin(ang) * sr
                    val sy = footY - targetHeight * 0.62f - hopOffset + cos(ang) * sr * 0.55f
                    scope.drawCircle(
                        color = Color(0xFFFFF08A).copy(alpha = 0.90f),
                        radius = targetHeight * 0.045f,
                        center = Offset(sx, sy)
                    )
                }
            }
        }

        // Crisp dark ground contact shadow right under boots/shoes/paws
        scope.drawOval(
            color = Color.Black.copy(alpha = if (isRescuedTarget) 0.22f else 0.34f),
            topLeft = Offset(footX + bossCounterShakeX - targetWidth * 0.42f, footY - targetWidth * 0.12f),
            size = Size(targetWidth * 0.84f, targetWidth * 0.24f)
        )

        val drawW = (targetWidth * scaleX).roundToInt().coerceAtLeast(1)
        val drawH = (targetHeight * scaleY).roundToInt().coerceAtLeast(1)
        val dstOffset = IntOffset(
            (footX + bossCounterShakeX - drawW * 0.5f).roundToInt(),
            (footY - drawH + targetHeight * 0.03f - hopOffset).roundToInt()
        )
        scope.drawImage(
            image = sprite,
            dstOffset = dstOffset,
            dstSize = IntSize(drawW, drawH),
            alpha = 1f,
            colorFilter = if (villain.kind.isRescueTarget) null else skinColorFilter(villain.skinIndex)
        )
    }

    private fun drawRescueHeart(scope: DrawScope, center: Offset, sizePx: Float) {
        val path = scratchPathA
        path.reset()
        path.moveTo(center.x, center.y + sizePx * 0.45f)
        path.cubicTo(
            center.x - sizePx * 0.85f, center.y - sizePx * 0.05f,
            center.x - sizePx * 0.55f, center.y - sizePx * 0.75f,
            center.x, center.y - sizePx * 0.28f
        )
        path.cubicTo(
            center.x + sizePx * 0.55f, center.y - sizePx * 0.75f,
            center.x + sizePx * 0.85f, center.y - sizePx * 0.05f,
            center.x, center.y + sizePx * 0.45f
        )
        path.close()
        scope.drawPath(path, color = Color(0xFFFF5C93))
        scope.drawPath(path, color = Color.White.copy(alpha = 0.7f), style = Stroke(width = 1.8f))
    }

    private val skinMatrices = arrayOf(
        null, // 0 = Original colors
        hueRotateColorFilter(72f),   // 1 = Toxic Emerald / Lime armor
        hueRotateColorFilter(145f),  // 2 = Cyber Cobalt / Ice armor
        hueRotateColorFilter(215f),  // 3 = Royal Violet / Neon plasma
        hueRotateColorFilter(285f),  // 4 = Crimson Fury / Ruby armor
        hueRotateColorFilter(42f)    // 5 = Solar Gold / Amber armor
    )

    private fun skinColorFilter(skinIndex: Int): ColorFilter? {
        val idx = ((skinIndex % skinMatrices.size) + skinMatrices.size) % skinMatrices.size
        return skinMatrices[idx]
    }

    private fun hueRotateColorFilter(degrees: Float): ColorFilter {
        val rad = Math.toRadians(degrees.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val matrix = ColorMatrix(
            floatArrayOf(
                0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
                0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
                0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        return ColorFilter.colorMatrix(matrix)
    }

    fun drawFallingVillains(
        scope: DrawScope,
        fallingVillains: List<FallingVillain>,
        cameraWorldY: Float,
        geom: TowerGeometry,
        villainSprites: VillainSpriteSet
    ) {
        if (fallingVillains.isEmpty()) return
        val frontYOffset = ((geom.innerRx + geom.outerRx) * 0.54f) * PERSPECTIVE_TILT * 0.65f

        for (fv in fallingVillains) {
            val sprite = when (fv.kind) {
                BarrierOccupantKind.BOSS -> villainSprites.bossFallSprite
                BarrierOccupantKind.MONSTER_BOSS -> villainSprites.monsterBossStandSprite
                BarrierOccupantKind.CYBER_BOSS -> villainSprites.cyberBossStandSprite
                BarrierOccupantKind.TEMPLE_BOSS -> villainSprites.templeBossStandSprite
                BarrierOccupantKind.ROBBER_BOSS -> villainSprites.robberBossStandSprite
                BarrierOccupantKind.WHITE_SUIT_BOSS -> villainSprites.whiteSuitBossStandSprite
                BarrierOccupantKind.SKY_GOLEM -> villainSprites.skyGolemStandSprite
                BarrierOccupantKind.ROBBER -> villainSprites.robberFallSprite
                BarrierOccupantKind.ROBBER_ARMED -> villainSprites.robberArmedStandSprite
                BarrierOccupantKind.MECH_VILLAIN -> villainSprites.mechStandSprite
                BarrierOccupantKind.NINJA_VILLAIN -> villainSprites.ninjaStandSprite
                BarrierOccupantKind.ICE_KNIGHT -> villainSprites.iceKnightStandSprite
                BarrierOccupantKind.MAGMA_BRUTE -> villainSprites.magmaBruteStandSprite
                else -> if (fv.isBoss) villainSprites.bossFallSprite else villainSprites.fallSprite
            }
            val baseHeight = geom.outerRx * (if (fv.isBoss) 1.02f else 0.70f)
            val p = (fv.age / fv.maxAge).coerceIn(0f, 1f)
            val alpha = (1f - p * p).coerceIn(0f, 1f)
            val shrink = (1f - 0.55f * p).coerceIn(0.35f, 1f)
            val sx = geom.cx + fv.xNorm * geom.outerRx
            val sy = geom.cameraAnchorY + (fv.worldY - cameraWorldY) * geom.pixelsPerUnit + frontYOffset
            val drawH = (baseHeight * shrink).roundToInt().coerceAtLeast(1)
            val drawW = (drawH * (sprite.width.toFloat() / sprite.height.toFloat())).roundToInt().coerceAtLeast(1)

            scope.rotate(degrees = fv.rotDeg, pivot = Offset(sx, sy)) {
                scale(scaleX = fv.flipX, scaleY = 1f, pivot = Offset(sx, sy)) {
                    drawImage(
                        image = sprite,
                        dstOffset = IntOffset((sx - drawW * 0.5f).roundToInt(), (sy - drawH * 0.55f).roundToInt()),
                        dstSize = IntSize(drawW, drawH),
                        alpha = alpha,
                        colorFilter = skinColorFilter(fv.skinIndex)
                    )
                }
            }
        }
    }

    private data class ClippedArcPiece(
        val segType: SegmentType,
        val localStartDeg: Float,
        val sweepDeg: Float,
        val hasStartCut: Boolean,
        val hasEndCut: Boolean,
        val crackSegments: List<TowerSegment>
    )

    private data class WallQuad(
        val p0: Offset,
        val p1: Offset,
        val midY: Float,
        val tint: Color
    )

    private data class CutWallQuad(
        val pInTop: Offset,
        val pOutTop: Offset,
        val midY: Float,
        val tint: Color
    )

    private data class PreparedArcGeometry(
        val piece: ClippedArcPiece,
        val sampleStart: Int,
        val sampleCount: Int,
        val baseTop: Color,
        val baseHi: Color,
        val topColor: Color,
        val outerPairStart: Int,
        val outerPairCount: Int
    )

    /**
     * Renders all clipped solid arcs of one ring half in a single globally depth-sorted 2.5D pass:
     *   1. Inner cylindrical walls (back-to-front)
     *   2. True exposed gap cut walls only (back-to-front; never between touching solid colors)
     *   3. Camera-facing outer vertical walls across ALL arcs (back-to-front)
     *   4. Unified top surfaces + outer contours + specular rims + crash cracks
     *
     * Because every point on the flat top plane (z=0) is strictly closer to the camera than any
     * vertical wall dropping below it in a tilted-down orthographic view, drawing all walls before
     * all top faces guarantees zero bleed-through or false transparency while rotating.
     */
    private fun drawClippedArcsUnified25D(
        scope: DrawScope,
        pieces: List<ClippedArcPiece>,
        smashFlash: Float,
        towerAngleDeg: Float,
        barrierShape: BarrierShape,
        palette: LevelPalette,
        geom: TowerGeometry,
        ringY: Float
    ) {
        val towerAngleRad = (towerAngleDeg * (Math.PI / 180.0)).toFloat()
        val innerRy = geom.innerRx * PERSPECTIVE_TILT
        val outerRy = geom.outerRx * PERSPECTIVE_TILT
        val slab = geom.slabHeightPx
        val flashMix = (smashFlash * 0.5f).coerceIn(0f, 0.5f)

        fun ellipsePoint(rx: Float, ry: Float, rad: Float, yOff: Float = 0f): Offset =
            Offset(geom.cx + sin(rad) * rx, ringY + cos(rad) * ry + yOff)

        fun outerPoint(localRad: Float, insetPx: Float = 0f, yOff: Float = 0f): Offset {
            val sc = barrierShape.outerRadiusScale(localRad)
            val rx = (geom.outerRx * sc - insetPx).coerceAtLeast(geom.innerRx + 2f)
            val ry = (outerRy * sc - insetPx * PERSPECTIVE_TILT).coerceAtLeast(innerRy + 1f)
            return ellipsePoint(rx, ry, localRad + towerAngleRad, yOff)
        }

        val innerQuads = innerQuadsScratch
        val cutQuads = cutQuadsScratch
        val outerQuads = outerQuadsScratch
        val verticalCutEdges = verticalCutEdgesScratch
        val preparedArcs = preparedArcsScratch
        val allSampleRads = allSampleRadsScratch
        val facingOuterPairs = facingOuterPairsScratch
        innerQuads.clear()
        cutQuads.clear()
        outerQuads.clear()
        verticalCutEdges.clear()
        preparedArcs.clear()
        allSampleRads.clear()
        facingOuterPairs.clear()

        for (pieceIdx in 0 until pieces.size) {
            val piece = pieces[pieceIdx]
            val baseTop: Color
            val baseSide: Color
            val baseHi: Color
            when (piece.segType) {
                SegmentType.BREAKABLE -> {
                    baseTop = palette.primaryTop
                    baseSide = palette.primarySide
                    baseHi = palette.primaryHighlight
                }
                SegmentType.DANGER -> {
                    baseTop = palette.dangerTop
                    baseSide = palette.dangerSide
                    baseHi = palette.dangerHighlight
                }
                SegmentType.FINISH -> {
                    baseTop = Color(0xFFFFFFFF)
                    baseSide = Color(0xFFD5DEF0)
                    baseHi = Color(0xFFFFFFFF)
                }
                else -> continue
            }
            val baseSteps = ((piece.sweepDeg / 45f) * if (barrierShape == BarrierShape.CIRCLE) 6f else 10f)
                .toInt()
                .coerceAtLeast(6)
            val sampleStart = allSampleRads.size
            val sampleCount = appendLocalAnglesRad(
                shape = barrierShape,
                localStartDeg = piece.localStartDeg,
                sweepDeg = piece.sweepDeg,
                baseSteps = baseSteps,
                out = allSampleRads
            )
            if (sampleCount < 2) continue
            val sampleEnd = sampleStart + sampleCount

            val topColor = lerp(baseTop, Color.White, flashMix)
            val sideColor = lerp(baseSide, Color.White, flashMix * 0.5f)
            val outerPairStart = facingOuterPairs.size

            // Collect inner walls (strictly camera-facing: p1.x < p0.x)
            for (i in sampleStart until sampleEnd - 1) {
                val p0 = ellipsePoint(geom.innerRx, innerRy, allSampleRads[i] + towerAngleRad, 0f)
                val p1 = ellipsePoint(geom.innerRx, innerRy, allSampleRads[i + 1] + towerAngleRad, 0f)
                if (p1.x < p0.x - 0.01f) {
                    innerQuads.add(
                        WallQuad(
                            p0 = p0,
                            p1 = p1,
                            midY = (p0.y + p1.y) * 0.5f,
                            tint = lerp(sideColor, Color.Black, 0.22f)
                        )
                    )
                }
            }

            // Collect exposed cut walls strictly at true GAP/destroyed boundaries
            fun collectCutWall(localRad: Float, isStart: Boolean) {
                val worldRad = localRad + towerAngleRad
                val sinA = sin(worldRad)
                val facingViewer = if (isStart) sinA > 0.01f else sinA < -0.01f
                if (!facingViewer) return
                val pInTop = ellipsePoint(geom.innerRx, innerRy, worldRad, 0f)
                val pOutTop = outerPoint(localRad, yOff = 0f)
                cutQuads.add(
                    CutWallQuad(
                        pInTop = pInTop,
                        pOutTop = pOutTop,
                        midY = (pInTop.y + pOutTop.y) * 0.5f,
                        tint = lerp(sideColor, Color.Black, 0.16f)
                    )
                )
            }
            if (piece.hasStartCut) {
                val firstRad = allSampleRads[sampleStart]
                collectCutWall(firstRad, isStart = true)
                verticalCutEdges.add(outerPoint(firstRad, yOff = 0f))
            }
            if (piece.hasEndCut) {
                val lastRad = allSampleRads[sampleEnd - 1]
                collectCutWall(lastRad, isStart = false)
                verticalCutEdges.add(outerPoint(lastRad, yOff = 0f))
            }

            // Collect outer walls (strictly camera-facing: p1.x > p0.x; no back-facing tolerance)
            for (i in sampleStart until sampleEnd - 1) {
                val p0 = outerPoint(allSampleRads[i], yOff = 0f)
                val p1 = outerPoint(allSampleRads[i + 1], yOff = 0f)
                if (p1.x > p0.x + 0.01f) {
                    val dx = p1.x - p0.x
                    val dy = p1.y - p0.y
                    val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
                    val shadeFactor = ((dx / len) * 0.5f + 0.5f).coerceIn(0f, 1f)
                    val sideBias = ((dy / len) * 0.25f).coerceIn(-0.22f, 0.22f)
                    val wallTint = lerp(sideColor, topColor, (shadeFactor * 0.26f + sideBias).coerceIn(0f, 0.42f))
                    outerQuads.add(
                        WallQuad(
                            p0 = p0,
                            p1 = p1,
                            midY = (p0.y + p1.y) * 0.5f,
                            tint = wallTint
                        )
                    )
                    facingOuterPairs.add(p0 to p1)
                }
            }

            preparedArcs.add(
                PreparedArcGeometry(
                    piece = piece,
                    sampleStart = sampleStart,
                    sampleCount = sampleCount,
                    baseTop = baseTop,
                    baseHi = baseHi,
                    topColor = topColor,
                    outerPairStart = outerPairStart,
                    outerPairCount = facingOuterPairs.size - outerPairStart
                )
            )
        }

        val pathA = scratchPathA
        val pathB = scratchPathB

        // Layer 1: Inner cylindrical walls (back-to-front)
        if (innerQuads.isNotEmpty()) {
            innerQuads.sortBy { it.midY }
            pathB.reset()
            for (i in 0 until innerQuads.size) {
                val q = innerQuads[i]
                pathA.reset()
                pathA.moveTo(q.p0.x, q.p0.y)
                pathA.lineTo(q.p1.x, q.p1.y)
                pathA.lineTo(q.p1.x, q.p1.y + slab)
                pathA.lineTo(q.p0.x, q.p0.y + slab)
                pathA.close()
                scope.drawPath(pathA, color = q.tint)
                pathB.moveTo(q.p0.x, q.p0.y + slab)
                pathB.lineTo(q.p1.x, q.p1.y + slab)
            }
            scope.drawPath(pathB, color = Color.Black.copy(alpha = 0.26f), style = Stroke(width = 1.4f))
        }

        // Layer 2: Exposed radial cut walls at true gap boundaries (back-to-front)
        if (cutQuads.isNotEmpty()) {
            cutQuads.sortBy { it.midY }
            for (i in 0 until cutQuads.size) {
                val cw = cutQuads[i]
                pathA.reset()
                pathA.moveTo(cw.pInTop.x, cw.pInTop.y)
                pathA.lineTo(cw.pOutTop.x, cw.pOutTop.y)
                pathA.lineTo(cw.pOutTop.x, cw.pOutTop.y + slab)
                pathA.lineTo(cw.pInTop.x, cw.pInTop.y + slab)
                pathA.close()
                scope.drawPath(pathA, color = cw.tint)
                scope.drawPath(pathA, color = Color.Black.copy(alpha = 0.30f), style = Stroke(width = 1.6f))
            }
        }

        // Layer 3: Camera-facing outer vertical walls across ALL arcs (back-to-front)
        if (outerQuads.isNotEmpty()) {
            outerQuads.sortBy { it.midY }
            for (i in 0 until outerQuads.size) {
                val q = outerQuads[i]
                val dx = q.p1.x - q.p0.x
                val dy = q.p1.y - q.p0.y
                val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
                val padX = (dx / len) * 0.45f
                val padY = (dy / len) * 0.45f
                pathA.reset()
                pathA.moveTo(q.p0.x - padX, q.p0.y - padY)
                pathA.lineTo(q.p1.x + padX, q.p1.y + padY)
                pathA.lineTo(q.p1.x + padX, q.p1.y + padY + slab)
                pathA.lineTo(q.p0.x - padX, q.p0.y - padY + slab)
                pathA.close()
                scope.drawPath(pathA, color = q.tint)
                scope.drawLine(
                    color = Color.Black.copy(alpha = 0.34f),
                    start = Offset(q.p0.x, q.p0.y + slab),
                    end = Offset(q.p1.x, q.p1.y + slab),
                    strokeWidth = 1.8f
                )
            }
            for (i in 0 until verticalCutEdges.size) {
                val pEdge = verticalCutEdges[i]
                scope.drawLine(
                    color = Color.Black.copy(alpha = 0.30f),
                    start = pEdge,
                    end = Offset(pEdge.x, pEdge.y + slab),
                    strokeWidth = 1.6f
                )
            }
        }

        // Layer 4: Disjoint top surfaces, outer contours, glossy top rim highlights & cracks
        for (aIdx in 0 until preparedArcs.size) {
            val arc = preparedArcs[aIdx]
            val sStart = arc.sampleStart
            val sEnd = sStart + arc.sampleCount
            pathA.reset()
            pathB.reset()
            val pFirst = outerPoint(allSampleRads[sStart], yOff = 0f)
            pathA.moveTo(pFirst.x, pFirst.y)
            pathB.moveTo(pFirst.x, pFirst.y)
            for (i in sStart + 1 until sEnd) {
                val p = outerPoint(allSampleRads[i], yOff = 0f)
                pathA.lineTo(p.x, p.y)
                pathB.lineTo(p.x, p.y)
            }
            for (i in sEnd - 1 downTo sStart) {
                val p = ellipsePoint(geom.innerRx, innerRy, allSampleRads[i] + towerAngleRad, 0f)
                pathA.lineTo(p.x, p.y)
            }
            pathA.close()

            val midLocal = (allSampleRads[sStart] + allSampleRads[sEnd - 1]) * 0.5f
            val midCos = cos(midLocal + towerAngleRad).coerceIn(0f, 1f)
            val topLit = lerp(arc.topColor, arc.baseHi, midCos * 0.28f)
            scope.drawPath(pathA, color = topLit)
            scope.drawPath(pathB, color = Color.Black.copy(alpha = 0.22f), style = Stroke(width = 1.4f))

            val pairEnd = arc.outerPairStart + arc.outerPairCount
            for (i in arc.outerPairStart until pairEnd) {
                val pair = facingOuterPairs[i]
                scope.drawLine(
                    color = arc.baseHi.copy(alpha = 0.65f),
                    start = pair.first,
                    end = pair.second,
                    strokeWidth = 2.2f
                )
            }

            // Impact crack lines on struck DANGER segments during wall crash animation
            val piece = arc.piece
            val cracks = piece.crackSegments
            if (cracks.isNotEmpty()) {
                val clipEndDeg = piece.localStartDeg + piece.sweepDeg
                for (cIdx in 0 until cracks.size) {
                    val seg = cracks[cIdx]
                    val segMidDeg = seg.startDeg + seg.sweepDeg * 0.5f
                    var inArc = false
                    for (k in -2..2) {
                        val shifted = segMidDeg + k * 360f
                        if (shifted in piece.localStartDeg..clipEndDeg) {
                            inArc = true
                            break
                        }
                    }
                    if (!inArc) continue
                    val segStartRad = (seg.startDeg * (Math.PI / 180.0)).toFloat()
                    val segEndRad = ((seg.startDeg + seg.sweepDeg) * (Math.PI / 180.0)).toFloat()
                    val segMidRad = (segStartRad + segEndRad) * 0.5f
                    val midScale = barrierShape.outerRadiusScale(segMidRad)
                    val pCenter = ellipsePoint(
                        (geom.innerRx + geom.outerRx * midScale) * 0.52f,
                        (innerRy + outerRy * midScale) * 0.52f,
                        segMidRad + towerAngleRad
                    )
                    val pOutL = outerPoint(segStartRad + (segEndRad - segStartRad) * 0.25f, insetPx = geom.outerRx * 0.04f)
                    val pOutR = outerPoint(segStartRad + (segEndRad - segStartRad) * 0.78f, insetPx = geom.outerRx * 0.04f)
                    val pInL = ellipsePoint(geom.innerRx * 1.06f, innerRy * 1.06f, segStartRad + (segEndRad - segStartRad) * 0.32f + towerAngleRad)
                    val crackColor = Color(0xFFFF7A45).copy(alpha = seg.crackAmount.coerceIn(0f, 1f))
                    scope.drawLine(crackColor, pCenter, pOutL, strokeWidth = 2.8f)
                    scope.drawLine(crackColor, pCenter, pOutR, strokeWidth = 2.4f)
                    scope.drawLine(crackColor, pCenter, pInL, strokeWidth = 2.2f)
                }
            }
        }
    }

    private fun drawSeamlessFinishRingHalf(
        scope: DrawScope,
        geom: TowerGeometry,
        ringY: Float,
        towerAngleDeg: Float,
        barrierShape: BarrierShape,
        frontHalf: Boolean,
        smashFlash: Float
    ) {
        val worldStartDeg = if (frontHalf) -90.2f else 89.8f
        val normTowerDeg = normalizeDeg360(towerAngleDeg)
        val towerAngleRad = (normTowerDeg * (Math.PI / 180.0)).toFloat()
        val allSampleRads = allSampleRadsScratch
        allSampleRads.clear()
        val sampleCount = appendLocalAnglesRad(
            shape = barrierShape,
            localStartDeg = worldStartDeg - normTowerDeg,
            sweepDeg = 180.4f,
            baseSteps = if (barrierShape == BarrierShape.CIRCLE) 28 else 36,
            out = allSampleRads
        )
        if (sampleCount < 2) return
        val innerRy = geom.innerRx * PERSPECTIVE_TILT
        val outerRy = geom.outerRx * PERSPECTIVE_TILT
        val slab = geom.slabHeightPx

        fun ellipsePoint(rx: Float, ry: Float, rad: Float, yOff: Float = 0f): Offset =
            Offset(geom.cx + sin(rad) * rx, ringY + cos(rad) * ry + yOff)

        fun outerPoint(localRad: Float, yOff: Float = 0f): Offset {
            val sc = barrierShape.outerRadiusScale(localRad)
            return ellipsePoint(geom.outerRx * sc, outerRy * sc, localRad + towerAngleRad, yOff)
        }

        val flashMix = (smashFlash * 0.45f).coerceIn(0f, 0.45f)
        val topColor = lerp(Color(0xFFFFFFFF), Color.White, flashMix)
        val pathA = scratchPathA
        val pathB = scratchPathB

        // Draw camera-facing outer walls on BOTH halves (depth-sorted) so protruding geometric corners never go hollow!
        val wallQuads = finishWallQuadsScratch
        wallQuads.clear()
        for (i in 0 until sampleCount - 1) {
            val p0 = outerPoint(allSampleRads[i], yOff = 0f)
            val p1 = outerPoint(allSampleRads[i + 1], yOff = 0f)
            if (p1.x > p0.x + 0.01f) {
                val midXNorm = (((p0.x + p1.x) * 0.5f - (geom.cx - geom.outerRx)) / (geom.outerRx * 2f)).coerceIn(0f, 1f)
                val tint = lerp(Color(0xFFE7EEF9), Color(0xFFCDD8EC), midXNorm)
                wallQuads.add(WallQuad(p0, p1, (p0.y + p1.y) * 0.5f, tint))
            }
        }
        wallQuads.sortBy { it.midY }
        for (i in 0 until wallQuads.size) {
            val q = wallQuads[i]
            val dx = q.p1.x - q.p0.x
            val dy = q.p1.y - q.p0.y
            val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            val padX = (dx / len) * 0.45f
            val padY = (dy / len) * 0.45f
            pathA.reset()
            pathA.moveTo(q.p0.x - padX, q.p0.y - padY)
            pathA.lineTo(q.p1.x + padX, q.p1.y + padY)
            pathA.lineTo(q.p1.x + padX, q.p1.y + padY + slab)
            pathA.lineTo(q.p0.x - padX, q.p0.y - padY + slab)
            pathA.close()
            scope.drawPath(pathA, color = q.tint)
            scope.drawLine(
                color = Color(0xFFAAB8D3).copy(alpha = 0.68f),
                start = Offset(q.p0.x, q.p0.y + slab),
                end = Offset(q.p1.x, q.p1.y + slab),
                strokeWidth = 2.0f
            )
        }

        // Smooth continuous pure white geometric top surface + outer contour
        pathA.reset()
        pathB.reset()
        val p0 = outerPoint(allSampleRads[0], yOff = 0f)
        pathA.moveTo(p0.x, p0.y)
        pathB.moveTo(p0.x, p0.y)
        for (i in 1 until sampleCount) {
            val p = outerPoint(allSampleRads[i], yOff = 0f)
            pathA.lineTo(p.x, p.y)
            pathB.lineTo(p.x, p.y)
        }
        for (i in sampleCount - 1 downTo 0) {
            val p = ellipsePoint(geom.innerRx, innerRy, allSampleRads[i] + towerAngleRad, 0f)
            pathA.lineTo(p.x, p.y)
        }
        pathA.close()
        scope.drawPath(pathA, color = topColor)
        scope.drawPath(pathB, color = Color(0xFFC8D4EA).copy(alpha = 0.55f), style = Stroke(width = 1.6f))
    }

    fun drawShockwaves(
        scope: DrawScope,
        shockwaves: List<ShockwaveEffect>,
        cameraWorldY: Float,
        geom: TowerGeometry
    ) {
        if (shockwaves.isEmpty()) return
        val frontYOffset = ((geom.innerRx + geom.outerRx) * 0.54f) * PERSPECTIVE_TILT * 0.65f
        val path = scratchPathA
        for (sw in shockwaves) {
            val progress = (sw.age / sw.maxAge).coerceIn(0f, 1f)
            val sy = geom.cameraAnchorY + (sw.worldY - cameraWorldY) * geom.pixelsPerUnit + frontYOffset
            val easeOut = 1f - (1f - progress) * (1f - progress)
            val alpha = ((1f - progress) * (1f - progress * 0.35f)).coerceIn(0f, 1f)
            val maxR = geom.outerRx * (if (sw.isSuper) 1.65f else 1.24f)
            val radius = maxR * (0.22f + easeOut * 0.78f)

            val rayCount = sw.rayCount
            for (i in 0 until rayCount) {
                val angle = (i.toFloat() / rayCount) * 360f + progress * 22f
                val rad = (angle * (Math.PI / 180.0)).toFloat()
                val cosA = cos(rad)
                val sinA = sin(rad)
                val perpX = -sinA
                val perpY = cosA * 0.62f
                val innerR = radius * 0.22f
                val outerR = radius * (if (i % 2 == 0) 1.22f else 0.80f)
                val baseHalfW = (if (sw.isSuper) 9f else 6f) * (1f - progress * 0.7f)
                path.reset()
                path.moveTo(geom.cx + cosA * innerR + perpX * baseHalfW, sy + sinA * innerR * 0.62f + perpY * baseHalfW)
                path.lineTo(geom.cx + cosA * outerR, sy + sinA * outerR * 0.62f)
                path.lineTo(geom.cx + cosA * innerR - perpX * baseHalfW, sy + sinA * innerR * 0.62f - perpY * baseHalfW)
                path.close()
                scope.drawPath(path, color = sw.color.copy(alpha = alpha * 0.92f))
                if (i % 2 == 0) {
                    scope.drawLine(
                        color = Color.White.copy(alpha = alpha * 0.85f),
                        start = Offset(geom.cx + cosA * innerR, sy + sinA * innerR * 0.62f),
                        end = Offset(geom.cx + cosA * (outerR * 0.84f), sy + sinA * (outerR * 0.84f) * 0.62f),
                        strokeWidth = (if (sw.isSuper) 3.8f else 2.5f) * (1f - progress * 0.6f)
                    )
                }
            }

            // Snapping central flash core using layered soft circles (avoids per-frame RadialGradient shader compile)
            val coreAlpha = (1f - progress * 1.45f).coerceIn(0f, 1f)
            if (coreAlpha > 0.02f) {
                val center = Offset(geom.cx, sy)
                val coreR = radius * 0.72f
                scope.drawCircle(color = sw.color.copy(alpha = coreAlpha * 0.34f), radius = coreR, center = center)
                scope.drawCircle(color = sw.color.copy(alpha = coreAlpha * 0.56f), radius = coreR * 0.60f, center = center)
                scope.drawCircle(color = Color.White.copy(alpha = coreAlpha * 0.85f), radius = coreR * 0.32f, center = center)
            }

            scope.drawOval(
                color = sw.color.copy(alpha = alpha * 0.90f),
                topLeft = Offset(geom.cx - radius, sy - radius * PERSPECTIVE_TILT),
                size = Size(radius * 2f, radius * 2f * PERSPECTIVE_TILT),
                style = Stroke(width = (if (sw.isSuper) 9.5f else 6.0f) * (1f - progress * 0.85f))
            )
            val innerRingR = radius * 0.76f
            scope.drawOval(
                color = Color.White.copy(alpha = alpha * 0.72f),
                topLeft = Offset(geom.cx - innerRingR, sy - innerRingR * PERSPECTIVE_TILT),
                size = Size(innerRingR * 2f, innerRingR * 2f * PERSPECTIVE_TILT),
                style = Stroke(width = (if (sw.isSuper) 4.0f else 2.6f) * (1f - progress))
            )
        }
    }

    fun drawDebrisParticles(
        scope: DrawScope,
        debris: List<DebrisParticle>,
        cameraWorldY: Float,
        geom: TowerGeometry
    ) {
        if (debris.isEmpty()) return
        val frontYOffset = ((geom.innerRx + geom.outerRx) * 0.54f) * PERSPECTIVE_TILT * 0.65f
        val pathA = scratchPathA
        val pathB = scratchPathB
        for (p in debris) {
            val t = (p.life / p.maxLife).coerceIn(0f, 1f)
            val alpha = ((1f - t * t) * 0.98f).coerceIn(0f, 1f)
            val sx = geom.cx + p.x * geom.outerRx * 1.02f
            val sy = geom.cameraAnchorY + (p.y - cameraWorldY) * geom.pixelsPerUnit + frontYOffset
            val depthScale = (0.72f + p.z * 0.24f).coerceIn(0.6f, 1.18f)

            scope.rotate(degrees = p.rotDeg, pivot = Offset(sx, sy)) {
                if (p.isSpark) {
                    val sparkLen = geom.outerRx * 0.125f * p.size * depthScale
                    val sparkW = sparkLen * 0.34f
                    pathA.reset()
                    pathA.moveTo(sx, sy - sparkLen)
                    pathA.lineTo(sx + sparkW, sy)
                    pathA.lineTo(sx, sy + sparkLen)
                    pathA.lineTo(sx - sparkW, sy)
                    pathA.close()
                    scope.drawPath(pathA, color = p.topColor.copy(alpha = alpha * 0.95f))
                    scope.drawCircle(
                        color = Color.White.copy(alpha = alpha * 0.90f),
                        radius = sparkW * 0.65f,
                        center = Offset(sx, sy)
                    )
                } else {
                    val wOuter = geom.outerRx * 0.30f * p.size * depthScale
                    val wInner = wOuter * 0.56f
                    val topH = geom.slabHeightPx * 0.34f * p.size * depthScale
                    val sideH = geom.slabHeightPx * 0.48f * p.size * depthScale

                    pathA.reset()
                    pathA.moveTo(sx - wInner * 0.5f, sy - topH * 0.5f)
                    pathA.lineTo(sx + wInner * 0.5f, sy - topH * 0.5f)
                    pathA.lineTo(sx + wOuter * 0.5f, sy + topH * 0.5f)
                    pathA.lineTo(sx - wOuter * 0.5f, sy + topH * 0.5f)
                    pathA.close()

                    pathB.reset()
                    pathB.moveTo(sx - wOuter * 0.5f, sy + topH * 0.5f)
                    pathB.lineTo(sx + wOuter * 0.5f, sy + topH * 0.5f)
                    pathB.lineTo(sx + wOuter * 0.44f, sy + topH * 0.5f + sideH)
                    pathB.lineTo(sx - wOuter * 0.44f, sy + topH * 0.5f + sideH)
                    pathB.close()

                    scope.drawPath(pathB, color = p.sideColor.copy(alpha = alpha))
                    scope.drawPath(pathA, color = p.topColor.copy(alpha = alpha))
                    scope.drawPath(pathB, color = Color.Black.copy(alpha = alpha * 0.24f), style = Stroke(width = 1.4f))
                    scope.drawPath(pathA, color = Color.Black.copy(alpha = alpha * 0.18f), style = Stroke(width = 1.2f))
                    scope.drawLine(
                        color = Color.White.copy(alpha = alpha * 0.55f),
                        start = Offset(sx - wInner * 0.44f, sy - topH * 0.44f),
                        end = Offset(sx + wInner * 0.44f, sy - topH * 0.44f),
                        strokeWidth = 2.0f
                    )
                }
            }
        }
    }

    fun drawFloatingPopups(
        scope: DrawScope,
        popups: List<FloatingPopup>,
        cameraWorldY: Float,
        geom: TowerGeometry
    ) {
        if (popups.isEmpty()) return
        val baseTextSize = geom.outerRx * 0.145f
        val minSafeTopY = scope.size.height * 0.34f
        val maxSafeBottomY = scope.size.height * 0.84f
        val minSafeX = scope.size.width * 0.22f
        val maxSafeX = scope.size.width * 0.78f
        scope.drawIntoCanvas { canvas ->
            for (pop in popups) {
                val p = (pop.age / pop.maxAge).coerceIn(0f, 1f)
                val alpha = ((1f - p * p) * 1.15f).coerceIn(0f, 1f)
                val rawX = geom.cx + pop.xOffset * geom.outerRx
                val rawY = geom.cameraAnchorY + (pop.yWorld - cameraWorldY) * geom.pixelsPerUnit
                val sx = rawX.coerceIn(minSafeX, maxSafeX)
                val sy = rawY.coerceIn(minSafeTopY, maxSafeBottomY)
                val scale = if (p < 0.18f) 0.78f + (p / 0.18f) * 0.32f else 1.10f - p * 0.12f

                popupStrokePaint.textSize = baseTextSize * scale
                popupStrokePaint.strokeWidth = baseTextSize * 0.16f
                popupStrokePaint.alpha = (alpha * 255).toInt()

                popupPaint.textSize = baseTextSize * scale
                popupPaint.color = pop.color.copy(alpha = alpha).toArgb()

                canvas.nativeCanvas.drawText(pop.text, sx, sy, popupStrokePaint)
                canvas.nativeCanvas.drawText(pop.text, sx, sy, popupPaint)
            }
        }
    }
}
