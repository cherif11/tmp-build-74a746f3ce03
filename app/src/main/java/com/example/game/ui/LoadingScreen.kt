package com.example.game.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.BackdropTheme
import com.example.game.model.HeroSkin
import com.example.game.model.StageTheme
import com.example.game.render.BackdropSpriteSet
import com.example.game.render.HeroSpriteSet
import com.example.ui.theme.HudActionBlue
import com.example.ui.theme.HudCrimson
import com.example.ui.theme.HudEmerald
import com.example.ui.theme.HudGold
import com.example.ui.theme.HudGoldDeep
import com.example.ui.theme.HudNavyDark
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun StartupLoadingScreen(
    isStorageReady: Boolean,
    selectedHero: HeroSkin,
    heroRoster: Map<HeroSkin, HeroSpriteSet>,
    onLoadingFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progressAnim = remember { Animatable(0f) }
    val currentStorageReady by rememberUpdatedState(isStorageReady)

    LaunchedEffect(Unit) {
        progressAnim.animateTo(
            targetValue = 0.36f,
            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
        )
        progressAnim.animateTo(
            targetValue = 0.72f,
            animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing)
        )
        progressAnim.animateTo(
            targetValue = 0.92f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
        while (!currentStorageReady) {
            delay(50L)
        }
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
        )
        delay(1500L)
        onLoadingFinished()
    }

    val p = progressAnim.value.coerceIn(0f, 1f)
    val percent = (p * 100f).roundToInt()

    val statusRes = when {
        p < 0.34f -> R.string.loading_step_engine
        p < 0.68f -> R.string.loading_step_heroes
        p < 0.96f -> R.string.loading_step_worlds
        else -> R.string.loading_step_ready
    }

    val textShadow = Shadow(
        color = Color(0xD9040B1A),
        offset = Offset(0f, 2f),
        blurRadius = 8f
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF061128))
            .testTag("startup_loading_screen")
    ) {
        // Full-bleed game key art splash background
        Image(
            painter = painterResource(id = R.drawable.img_splash_key_art),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle bottom scrim so the progress bar and labels remain crystal clear over bright art
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.30f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.42f to Color(0x66061128),
                            0.78f to Color(0xBA061128),
                            1.0f to Color(0xE0061128)
                        )
                    )
                )
        )

        // Bottom Progressive Loading Bar + Step Text
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 22.dp)
                .padding(bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedContent(
                    targetState = statusRes,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "loading_status_text"
                ) { resId ->
                    Text(
                        text = stringResource(resId),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            shadow = textShadow
                        ),
                        color = Color.White
                    )
                }
                Text(
                    text = stringResource(R.string.loading_percent, percent),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        shadow = textShadow
                    ),
                    color = HudGold
                )
            }

            Spacer(Modifier.height(10.dp))

            ArcadeLoadingProgressBar(
                progress = p,
                accentColor = HudGold,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .testTag("startup_loading_progress")
            )
        }
    }
}

@Composable
fun StageLoadingScreen(
    level: Int,
    stageTheme: StageTheme,
    backdropTheme: BackdropTheme,
    selectedHero: HeroSkin,
    backdropSprites: BackdropSpriteSet,
    heroRoster: Map<HeroSkin, HeroSpriteSet>,
    onStageReady: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progressAnim = remember { Animatable(0f) }

    LaunchedEffect(level) {
        progressAnim.snapTo(0f)
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 880, easing = FastOutSlowInEasing)
        )
        delay(120L)
        onStageReady()
    }

    val p = progressAnim.value.coerceIn(0f, 1f)
    val percent = (p * 100f).roundToInt()

    val infiniteTransition = rememberInfiniteTransition(label = "stage_loading")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_pulse"
    )
    val bob by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_bob"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF061128), Color(0xFF0E2556), Color(0xFF1B458F))
                )
            )
            .testTag("stage_loading_screen")
    ) {
        // Animated sky streaks & subtle tower rings canvas behind
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.42f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        selectedHero.auraPrimary.copy(alpha = 0.28f),
                        HudActionBlue.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = w * 0.55f
                ),
                radius = w * 0.55f,
                center = Offset(cx, cy)
            )

            // Rotating ring arcs
            val ringRadius = w * 0.34f
            for (i in 0 until 3) {
                val startAngle = pulse * 360f + i * 120f
                drawArc(
                    color = if (i % 2 == 0) HudGold.copy(alpha = 0.36f) else selectedHero.auraPrimary.copy(alpha = 0.38f),
                    startAngle = startAngle,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(cx - ringRadius, cy - ringRadius),
                    size = androidx.compose.ui.geometry.Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
            }

            // Rising energy streaks
            for (i in 0 until 14) {
                val x = w * ((i * 0.073f + 0.04f) % 1f)
                val yOffset = ((pulse + i * 0.17f) % 1f)
                val yStart = h * (1.1f - yOffset * 1.25f)
                drawLine(
                    color = (if (i % 3 == 0) HudGold else Color(0xFF7EC8FF)).copy(alpha = 0.24f),
                    start = Offset(x, yStart),
                    end = Offset(x, yStart + 70f),
                    strokeWidth = if (i % 2 == 0) 4f else 2.5f,
                    cap = StrokeCap.Round
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Game Brand Title + H-Shield Crest
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 18.dp)
            ) {
                HeroCrestEmblem(
                    heroSkin = selectedHero,
                    modifier = Modifier.size(66.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 38.sp,
                        letterSpacing = 1.5.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.loading_subtitle),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.8.sp),
                    color = HudGold,
                    textAlign = TextAlign.Center
                )
            }

            // Centerpiece Hero Showcase
            val heroSprite = heroRoster[selectedHero]?.hoverSprite
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(220.dp)
            ) {
                if (heroSprite != null) {
                    Image(
                        bitmap = heroSprite,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(185.dp)
                            .offset { IntOffset(0, bob.roundToInt()) }
                    )
                }
            }

            // Bottom Progressive Loading Bar + Stage Preparing Label
            Column(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.loading_stage_preparing, level),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = Color(0xFFD8E6FF)
                    )
                    Text(
                        text = stringResource(R.string.loading_percent, percent),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = HudGold
                    )
                }

                Spacer(Modifier.height(10.dp))

                ArcadeLoadingProgressBar(
                    progress = p,
                    accentColor = HudGold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .testTag("stage_loading_progress")
                )
            }
        }
    }
}

@Composable
fun HeroCrestEmblem(
    heroSkin: HeroSkin = HeroSkin.CLASSIC_BLUE,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shield = Path().apply {
            moveTo(w * 0.20f, h * 0.14f)
            lineTo(w * 0.80f, h * 0.14f)
            lineTo(w * 0.94f, h * 0.42f)
            lineTo(w * 0.50f, h * 0.92f)
            lineTo(w * 0.06f, h * 0.42f)
            close()
        }

        when (heroSkin) {
            HeroSkin.CLASSIC_BLUE -> {
                drawPath(
                    path = shield,
                    brush = Brush.verticalGradient(listOf(Color(0xFFFF4658), HudCrimson, Color(0xFF9C0A24)))
                )
                drawPath(
                    path = shield,
                    color = HudGold,
                    style = Stroke(width = w * 0.08f)
                )
                val strokeW = w * 0.11f
                val barTop = h * 0.30f
                val barBot = h * 0.68f
                val midY = h * 0.49f
                val leftX = w * 0.36f
                val rightX = w * 0.64f
                drawLine(HudGold, Offset(leftX, barTop), Offset(leftX, barBot), strokeWidth = strokeW, cap = StrokeCap.Round)
                drawLine(HudGold, Offset(rightX, barTop), Offset(rightX, barBot), strokeWidth = strokeW, cap = StrokeCap.Round)
                drawLine(HudGold, Offset(leftX, midY), Offset(rightX, midY), strokeWidth = strokeW, cap = StrokeCap.Round)
            }

            HeroSkin.BALD_PUNCH -> {
                // Star Valkyrie: Crimson-magenta shield with radiant sunburst golden star
                drawPath(
                    path = shield,
                    brush = Brush.verticalGradient(listOf(Color(0xFFE91E63), Color(0xFF9C1252), Color(0xFF5C0634)))
                )
                drawPath(
                    path = shield,
                    color = Color(0xFFFFD84D),
                    style = Stroke(width = w * 0.08f)
                )
                val star = Path().apply {
                    val cx = w * 0.50f
                    val cy = h * 0.49f
                    val rOuter = w * 0.25f
                    val rInner = w * 0.11f
                    for (i in 0 until 10) {
                        val angle = -Math.PI / 2.0 + i * Math.PI / 5.0
                        val r = if (i % 2 == 0) rOuter else rInner
                        val px = cx + (cos(angle) * r).toFloat()
                        val py = cy + (sin(angle) * r).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(
                    path = star,
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFF59D), HudGold, HudGoldDeep))
                )
            }

            HeroSkin.CYBER_NEON -> {
                // Cyber Knight: Dark titanium shield with electric cyan visor chevron
                drawPath(
                    path = shield,
                    brush = Brush.verticalGradient(listOf(Color(0xFF2B4368), Color(0xFF14243D), Color(0xFF0A1426)))
                )
                drawPath(
                    path = shield,
                    color = Color(0xFF2EF2FF),
                    style = Stroke(width = w * 0.08f)
                )
                val visor = Path().apply {
                    moveTo(w * 0.24f, h * 0.37f)
                    lineTo(w * 0.50f, h * 0.44f)
                    lineTo(w * 0.76f, h * 0.37f)
                    lineTo(w * 0.68f, h * 0.58f)
                    lineTo(w * 0.50f, h * 0.66f)
                    lineTo(w * 0.32f, h * 0.58f)
                    close()
                }
                drawPath(
                    path = visor,
                    brush = Brush.verticalGradient(listOf(Color(0xFFD6FFFF), Color(0xFF00E5FF)))
                )
            }

            HeroSkin.FLAME_PHOENIX -> {
                // Flame Titan: Obsidian-crimson shield with golden-orange Phoenix flame crest
                drawPath(
                    path = shield,
                    brush = Brush.verticalGradient(listOf(Color(0xFF7B1113), Color(0xFF3A090B), Color(0xFF1F0406)))
                )
                drawPath(
                    path = shield,
                    color = Color(0xFFFF9100),
                    style = Stroke(width = w * 0.08f)
                )
                val phoenix = Path().apply {
                    moveTo(w * 0.50f, h * 0.27f)
                    lineTo(w * 0.57f, h * 0.40f)
                    lineTo(w * 0.76f, h * 0.34f)
                    lineTo(w * 0.62f, h * 0.52f)
                    lineTo(w * 0.56f, h * 0.68f)
                    lineTo(w * 0.50f, h * 0.62f)
                    lineTo(w * 0.44f, h * 0.68f)
                    lineTo(w * 0.38f, h * 0.52f)
                    lineTo(w * 0.24f, h * 0.34f)
                    lineTo(w * 0.43f, h * 0.40f)
                    close()
                }
                drawPath(
                    path = phoenix,
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFF59D), Color(0xFFFFD54F), Color(0xFFFF5722)))
                )
            }
        }
    }
}

@Composable
private fun ArcadeLoadingProgressBar(
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .shadow(6.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(HudNavyDark.copy(alpha = 0.92f))
            .border(2.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.CenterStart
    ) {
        if (clamped > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(HudActionBlue, accentColor, HudGold)
                        )
                    )
            )
            // Top glossy shine highlight
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(7.dp)
                    .align(Alignment.TopStart)
                    .alpha(0.40f)
                    .background(Color.White)
            )
        }
    }
}
