package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import com.example.R
import com.example.game.model.AppLanguage
import com.example.game.model.BarrierOccupantKind
import com.example.game.model.GameHudState
import com.example.game.model.GamePhase
import com.example.game.model.HeroFlightState
import com.example.game.model.HeroSkin
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.clipRect
import com.example.game.model.HeroUnlockRules
import com.example.game.model.StageTheme
import com.example.game.model.TutorialTipKind
import com.example.game.model.TutorialTipSpec
import com.example.game.render.HeroSpriteSet
import com.example.game.render.VillainSpriteSet
import com.example.ui.theme.HudActionBlue
import com.example.ui.theme.HudActionBlueDark
import com.example.ui.theme.HudCrimson
import com.example.ui.theme.HudEmerald
import com.example.ui.theme.HudGold
import com.example.ui.theme.HudGoldDeep
import com.example.ui.theme.HudNavy
import com.example.ui.theme.HudNavyDark
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun GameHudOverlay(
    hud: GameHudState,
    heroRoster: Map<HeroSkin, HeroSpriteSet>,
    villainSprites: VillainSpriteSet? = null,
    onPauseClick: () -> Unit,
    onStartTap: () -> Unit,
    onRetryClick: () -> Unit,
    onNextLevelClick: () -> Unit,
    onToggleSound: () -> Unit,
    onSoundVolumeChange: (Float) -> Unit = {},
    onToggleHaptics: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onSelectLevel: (Int) -> Unit,
    onMainMenuClick: () -> Unit,
    onDismissHeroDialogue: () -> Unit = {},
    onDismissTutorialTip: () -> Unit = {},
    onVictoryDialogShown: () -> Unit = {},
    onHeroUnlockWindowShown: () -> Unit = {},
    onRewardedAdClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LaunchedEffect(hud.showHeroDialogue, hud.phase) {
        if (hud.phase == GamePhase.READY && hud.showHeroDialogue) {
            delay(2550L)
            onDismissHeroDialogue()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val bubbleTopOffset = (maxHeight * 0.218f).coerceAtLeast(148.dp)
        // === TOP ARCADE HUD BAR ===
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Blue Glossy Pause Button pinned to start
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(48.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF3DA2FF), HudActionBlue, HudActionBlueDark))
                        )
                        .border(2.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        .clickable(onClick = onPauseClick)
                        .testTag("pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Pause,
                        contentDescription = stringResource(R.string.cd_pause_game),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Level Pill pinned strictly to the horizontal center (never shifts when coin digits grow)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .shadow(5.dp, RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))
                        .background(HudNavy.copy(alpha = 0.92f))
                        .border(2.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(22.dp))
                        .clickable(onClick = onPauseClick)
                        .padding(horizontal = 22.dp, vertical = 7.dp)
                        .testTag("level_badge")
                ) {
                    Text(
                        text = stringResource(R.string.level_title, hud.level),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1
                    )
                }

                // Gold Coins Counter pinned to end
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .shadow(6.dp, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.verticalGradient(listOf(HudNavy, HudNavyDark))
                        )
                        .border(2.dp, HudGold.copy(alpha = 0.78f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("coin_counter"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GoldCoinIcon(modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = formatCompactCoins(hud.coins),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = HudGold,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Hero Emoji -> Gold Fill -> Checkered Flag Progress Bar
            LevelProgressTrack(
                progress = hud.progress,
                modifier = Modifier
                    .fillMaxWidth(0.74f)
                    .height(30.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Segmented Usage-Based Super Power Bar (drains per ring smashed, never by clock time)
            AnimatedVisibility(
                visible = hud.phase == GamePhase.PLAYING && hud.isSupercharged,
                enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.72f)),
                exit = fadeOut(tween(160))
            ) {
                DivePowerBar(
                    combo = hud.combo,
                    target = hud.superchargeTarget,
                    isSupercharged = hud.isSupercharged,
                    remainingFraction = hud.superchargeFraction,
                    remainingCharges = hud.superchargeRemaining,
                    maxCharges = hud.superchargeMax,
                    modifier = Modifier
                        .fillMaxWidth(0.66f)
                        .testTag("dive_power_bar")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Dynamic unboxed kinetic smash callout in app's Blue + Red + White identity
            AnimatedVisibility(
                visible = hud.phase == GamePhase.PLAYING && (hud.combo >= 1 || hud.isSupercharged || hud.flightState == HeroFlightState.HIGH_SPEED_DIVING),
                enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.72f, animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium)),
                exit = fadeOut(tween(150))
            ) {
                SmashStatusCallout(
                    combo = hud.combo,
                    isSupercharged = hud.isSupercharged,
                    modifier = Modifier.testTag("combo_badge")
                )
            }
        }

        // === HERO CATCHPHRASE SPEECH BUBBLE (ABOVE HERO HEAD, AUTO-DISMISSES) ===
        AnimatedVisibility(
            visible = hud.phase == GamePhase.READY && hud.showHeroDialogue,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.8f, animationSpec = spring(dampingRatio = 0.68f)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = bubbleTopOffset)
        ) {
            HeroIntroSpeechBubble(
                hero = hud.selectedHero,
                stageTheme = hud.stageTheme
            )
        }

        // === CLEAN HAND + YELLOW ARROWS OVERLAY (IMMEDIATE ON LEVEL 1, IDLE-DELAYED ON LEVELS 2+) ===
        AnimatedVisibility(
            visible = hud.activeTutorialTip == null &&
                hud.phase == GamePhase.READY &&
                hud.showIdleHandHint,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 110.dp)
        ) {
            PubgStyleTutorialOverlay()
        }

        // === PRO-GAME BRIEF FLOATING TIP BANNER (NO FULL-SCREEN MODAL, AUTO-DISMISSES) ===
        val activeTip = hud.activeTutorialTip
        AnimatedVisibility(
            visible = activeTip != null && hud.phase != GamePhase.PAUSED && hud.phase != GamePhase.CRASHED && hud.phase != GamePhase.LEVEL_COMPLETE,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = 0.78f)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 28.dp)
        ) {
            if (activeTip != null) {
                ProFloatingTipBanner(
                    tip = activeTip,
                    selectedHero = hud.selectedHero,
                    heroRoster = heroRoster,
                    villainSprites = villainSprites,
                    onDismiss = onDismissTutorialTip
                )
            }
        }

        // === MODAL OVERLAYS ===
        when (hud.phase) {
            GamePhase.PAUSED -> {
                PauseMenuDialog(
                    onResume = onPauseClick,
                    onRestart = onRetryClick,
                    onMainMenu = onMainMenuClick
                )
            }
            GamePhase.CRASHED -> {
                CrashedDialog(
                    hud = hud,
                    onRetry = onRetryClick,
                    onMainMenu = onMainMenuClick
                )
            }
            GamePhase.LEVEL_COMPLETE -> {
                LevelCompleteDialog(
                    hud = hud,
                    heroRoster = heroRoster,
                    onVictoryShown = onVictoryDialogShown,
                    onHeroUnlockWindowShown = onHeroUnlockWindowShown,
                    onNextLevel = onNextLevelClick,
                    onRewardedAd = onRewardedAdClick,
                    onMainMenu = onMainMenuClick
                )
            }
            else -> Unit
        }
    }
}

@Composable
private fun LevelProgressTrack(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 90),
        label = "level_progress"
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Track bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp)
                .height(16.dp)
                .shadow(4.dp, RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp))
                .background(HudNavy.copy(alpha = 0.92f))
                .border(2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress.coerceAtLeast(0.03f))
                    .height(16.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFFFFE568), HudGold, HudGoldDeep))
                    )
            )
        }

        // Left Superhero Emoji Badge
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(30.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "🦸🏻",
                fontSize = 21.sp
            )
        }
    }
}

@Composable
private fun DivePowerBar(
    combo: Int,
    target: Int,
    isSupercharged: Boolean,
    remainingFraction: Float,
    remainingCharges: Int,
    maxCharges: Int,
    modifier: Modifier = Modifier
) {
    val safeTarget = target.coerceAtLeast(1)
    val safeMax = maxCharges.coerceAtLeast(1)
    val safeRemaining = remainingCharges.coerceIn(0, safeMax)
    val rawFraction = if (isSupercharged) {
        remainingFraction.coerceIn(0f, 1f)
    } else {
        (combo.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f)
    }
    val animatedFill by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
        label = "dive_power_fill"
    )
    val barShape = RoundedCornerShape(12.dp)
    val fillBrush = if (isSupercharged) {
        Brush.horizontalGradient(listOf(Color(0xFFFFE97D), HudGold, HudGoldDeep))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF42B2FF), HudActionBlue))
    }
    val borderColor = if (isSupercharged) HudGold else Color.White.copy(alpha = 0.48f)

    Box(
        modifier = modifier
            .height(24.dp)
            .shadow(6.dp, barShape)
            .clip(barShape)
            .background(HudNavyDark.copy(alpha = 0.90f))
            .border(1.8.dp, borderColor, barShape),
        contentAlignment = Alignment.CenterStart
    ) {
        if (animatedFill > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFill)
                    .height(24.dp)
                    .background(fillBrush)
            ) {
                // Crisp top specular gloss highlight matching app bevel identity
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = 2.dp, start = 4.dp, end = 4.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.34f))
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(HudNavyDark.copy(alpha = 0.68f))
                    .padding(horizontal = 7.dp, vertical = 1.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.Bolt,
                        contentDescription = null,
                        tint = if (isSupercharged) HudGold else Color(0xFF42B2FF),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isSupercharged) {
                            stringResource(R.string.dive_power_active, safeRemaining, safeMax)
                        } else {
                            stringResource(R.string.dive_power_label, combo.coerceAtMost(safeTarget), safeTarget)
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = 0.4.sp
                        ),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SmashStatusCallout(
    combo: Int,
    isSupercharged: Boolean,
    modifier: Modifier = Modifier
) {
    val label = when {
        isSupercharged -> stringResource(R.string.status_super_smash)
        combo >= 4 -> stringResource(R.string.status_combo_great)
        combo >= 1 -> stringResource(R.string.status_combo)
        else -> stringResource(R.string.status_high_speed_dive)
    }

    val outlineColor = when {
        isSupercharged -> HudCrimson
        combo >= 4 -> Color(0xFFD6142C)
        else -> HudActionBlueDark
    }
    val shadowColor = Color(0xCC071433)
    val badgeTop = if (isSupercharged || combo >= 4) Color(0xFFFF5A6B) else Color(0xFF42B2FF)
    val badgeBottom = if (isSupercharged || combo >= 4) HudCrimson else HudActionBlue

    val scaleAnim = remember { Animatable(1f) }
    val tiltAnim = remember { Animatable(-2f) }
    val hopAnim = remember { Animatable(0f) }

    LaunchedEffect(combo, isSupercharged) {
        val targetRestTilt = if (combo % 2 == 0) -2.2f else 2.2f
        val punchTilt = if (combo % 2 == 0) -7.5f else 7.5f
        launch {
            scaleAnim.snapTo(if (isSupercharged) 1.32f else 1.24f)
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            tiltAnim.snapTo(punchTilt)
            tiltAnim.animateTo(
                targetValue = targetRestTilt,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            hopAnim.snapTo(-12f)
            hopAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium)
            )
        }
    }

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
                rotationZ = tiltAnim.value
                translationY = hopAnim.value
            }
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Floating kinetic comic typography with crisp shadow + thick blue/red outline + white fill
        val textSize = if (isSupercharged) 24.sp else if (combo >= 4) 22.sp else 20.sp
        val baseStyle = MaterialTheme.typography.headlineSmall.copy(
            fontSize = textSize,
            fontWeight = FontWeight.Black
        )
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = baseStyle.copy(
                    drawStyle = Stroke(width = 11f, join = StrokeJoin.Round)
                ),
                color = shadowColor,
                modifier = Modifier.offset(x = 1.dp, y = 3.dp),
                maxLines = 1
            )
            Text(
                text = label,
                style = baseStyle.copy(
                    drawStyle = Stroke(width = 9f, join = StrokeJoin.Round)
                ),
                color = outlineColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = baseStyle,
                color = Color.White,
                maxLines = 1
            )
        }

        if (combo >= 1) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        rotationZ = if (combo % 2 == 0) 6f else -6f
                    }
                    .shadow(6.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.verticalGradient(listOf(badgeTop, badgeBottom)))
                    .border(2.dp, Color.White, RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "×$combo",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun GoldCoinIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.5f
        val c = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFF49C), HudGold, HudGoldDeep)),
            radius = r,
            center = c
        )
        drawCircle(
            color = Color(0xFFFFF8C9),
            radius = r * 0.72f,
            center = c,
            style = Stroke(width = r * 0.16f)
        )
        drawCircle(
            color = Color(0xFF7A4400),
            radius = r,
            center = c,
            style = Stroke(width = r * 0.14f)
        )
    }
}

@Composable
private fun HeroIntroSpeechBubble(
    hero: HeroSkin,
    stageTheme: StageTheme
) {
    val isRescue = stageTheme == StageTheme.BANK_HEIST
    val quoteRes = when (hero) {
        HeroSkin.CLASSIC_BLUE -> if (isRescue) R.string.hero_quote_classic_rescue else R.string.hero_quote_classic_boss
        HeroSkin.BALD_PUNCH -> if (isRescue) R.string.hero_quote_valkyrie_rescue else R.string.hero_quote_valkyrie_boss
        HeroSkin.CYBER_NEON -> if (isRescue) R.string.hero_quote_cyber_rescue else R.string.hero_quote_cyber_boss
        HeroSkin.FLAME_PHOENIX -> if (isRescue) R.string.hero_quote_flame_rescue else R.string.hero_quote_flame_boss
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .testTag("hero_speech_bubble")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .shadow(6.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF3F7FF)))
                )
                .border(2.dp, hero.accentColor, RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Text(
                text = stringResource(quoteRes),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = HudNavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        // Subtle speech pointer tail above hero's head
        Canvas(modifier = Modifier.size(width = 12.dp, height = 7.dp)) {
            val w = size.width
            val h = size.height
            val tri = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w * 0.5f, h)
                close()
            }
            drawPath(tri, color = Color(0xFFF3F7FF))
            drawLine(hero.accentColor, Offset(0f, 0f), Offset(w * 0.5f, h), strokeWidth = 4f)
            drawLine(hero.accentColor, Offset(w, 0f), Offset(w * 0.5f, h), strokeWidth = 4f)
        }
    }
}

@Composable
private fun PubgStyleTutorialOverlay() {
    val infinite = rememberInfiniteTransition(label = "tutorial_pubg")
    val pressProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "finger_press"
    )
    val arrowBounce by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrow_bounce"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.testTag("tutorial_overlay")
    ) {
        // Animated PUBG-style triple glowing downward chevron arrows
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .size(width = 72.dp, height = 68.dp)
                .offset(y = arrowBounce.dp)
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..2) {
                val topY = i * (h * 0.24f) + h * 0.08f
                val alpha = 0.45f + i * 0.27f
                val path = Path().apply {
                    moveTo(w * 0.16f, topY)
                    lineTo(w * 0.5f, topY + h * 0.22f)
                    lineTo(w * 0.84f, topY)
                }
                drawPath(
                    path = path,
                    color = Color(0xFF121A3E).copy(alpha = alpha * 0.65f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 14f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    )
                )
                drawPath(
                    path = path,
                    color = Color(0xFFFFD84D).copy(alpha = alpha),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 8f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Pulsing touch target ring + pressing finger icon
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(92.dp)
        ) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val r1 = size.minDimension * (0.24f + pressProgress * 0.26f)
                val r2 = size.minDimension * (0.14f + pressProgress * 0.18f)
                val alpha = (1f - pressProgress).coerceIn(0f, 1f)
                drawCircle(
                    color = Color(0xFFFFD84D).copy(alpha = alpha * 0.45f),
                    radius = r1,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.68f),
                    radius = r2,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f)
                )
                drawCircle(
                    color = Color(0xFFFFD84D).copy(alpha = 0.26f),
                    radius = size.minDimension * 0.19f
                )
            }
            val fingerScale = 1f - 0.14f * kotlin.math.sin(pressProgress * Math.PI).toFloat()
            val fingerLift = -8f * (1f - kotlin.math.sin(pressProgress * Math.PI).toFloat())
            Icon(
                imageVector = AppIcons.TouchApp,
                contentDescription = null,
                tint = Color(0xFF121A3E),
                modifier = Modifier
                    .offset(x = 2.dp, y = (fingerLift + 2f).dp)
                    .size((54f * fingerScale).dp)
            )
            Icon(
                imageVector = AppIcons.TouchApp,
                contentDescription = stringResource(R.string.tutorial_hold_title),
                tint = Color(0xFFFFE55C),
                modifier = Modifier
                    .offset(y = fingerLift.dp)
                    .size((52f * fingerScale).dp)
            )
        }
    }
}

@Composable
private fun ProFloatingTipBanner(
    tip: TutorialTipSpec,
    selectedHero: HeroSkin,
    heroRoster: Map<HeroSkin, HeroSpriteSet>,
    villainSprites: VillainSpriteSet?,
    onDismiss: () -> Unit
) {
    val autoDurationMs = when (tip.kind) {
        TutorialTipKind.SUPERPOWER -> 2400
        TutorialTipKind.FLIGHT_HOVER -> 2400
        TutorialTipKind.VILLAIN_INTRO, TutorialTipKind.CIVILIAN_INTRO -> 2800
    }
    val progressAnim = androidx.compose.runtime.remember(tip.id) {
        androidx.compose.animation.core.Animatable(1f)
    }
    LaunchedEffect(tip.id) {
        progressAnim.snapTo(1f)
        progressAnim.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = autoDurationMs,
                easing = androidx.compose.animation.core.LinearEasing
            )
        )
        onDismiss()
    }

    val accent = when (tip.kind) {
        TutorialTipKind.FLIGHT_HOVER -> HudActionBlue
        TutorialTipKind.SUPERPOWER -> HudGold
        TutorialTipKind.VILLAIN_INTRO -> HudCrimson
        TutorialTipKind.CIVILIAN_INTRO -> HudEmerald
    }
    val badgeRes = when (tip.kind) {
        TutorialTipKind.FLIGHT_HOVER -> R.string.tip_badge_flight
        TutorialTipKind.SUPERPOWER -> R.string.tip_badge_super
        TutorialTipKind.VILLAIN_INTRO -> R.string.tip_badge_villain
        TutorialTipKind.CIVILIAN_INTRO -> R.string.tip_badge_civilian
    }
    val titleRes = when (tip.kind) {
        TutorialTipKind.FLIGHT_HOVER -> R.string.tip_title_flight
        TutorialTipKind.SUPERPOWER -> R.string.tip_title_super
        TutorialTipKind.VILLAIN_INTRO -> R.string.tip_title_villain_group
        TutorialTipKind.CIVILIAN_INTRO -> R.string.tip_title_rescue_group
    }
    val descRes = when (tip.kind) {
        TutorialTipKind.FLIGHT_HOVER -> R.string.tip_desc_flight
        TutorialTipKind.SUPERPOWER -> R.string.tip_desc_super
        TutorialTipKind.VILLAIN_INTRO -> R.string.tip_desc_villain_group
        TutorialTipKind.CIVILIAN_INTRO -> R.string.tip_desc_rescue_group
    }
    val portraitBitmap = when (tip.kind) {
        TutorialTipKind.FLIGHT_HOVER -> heroRoster[selectedHero]?.hoverSprite
        TutorialTipKind.SUPERPOWER -> heroRoster[selectedHero]?.diveSprite
        TutorialTipKind.VILLAIN_INTRO, TutorialTipKind.CIVILIAN_INTRO -> if (villainSprites != null) {
            when (tip.occupantKind) {
                BarrierOccupantKind.ICE_KNIGHT -> villainSprites.iceKnightStandSprite
                BarrierOccupantKind.MAGMA_BRUTE -> villainSprites.magmaBruteStandSprite
                BarrierOccupantKind.SKY_GOLEM -> villainSprites.skyGolemStandSprite
                BarrierOccupantKind.MONSTER_BOSS -> villainSprites.monsterBossStandSprite
                BarrierOccupantKind.MECH_VILLAIN -> villainSprites.mechStandSprite
                BarrierOccupantKind.CYBER_BOSS -> villainSprites.cyberBossStandSprite
                BarrierOccupantKind.NINJA_VILLAIN -> villainSprites.ninjaStandSprite
                BarrierOccupantKind.TEMPLE_BOSS -> villainSprites.templeBossStandSprite
                BarrierOccupantKind.ROBBER -> villainSprites.robberStandSprite
                BarrierOccupantKind.ROBBER_ARMED -> villainSprites.robberArmedStandSprite
                BarrierOccupantKind.ROBBER_BOSS -> villainSprites.robberBossStandSprite
                BarrierOccupantKind.WHITE_SUIT_BOSS -> villainSprites.whiteSuitBossStandSprite
                BarrierOccupantKind.RESCUE_BANK_EMPLOYEE -> villainSprites.bankEmployeeSprite
                BarrierOccupantKind.RESCUE_KITTEN -> villainSprites.petKittenSprite
                BarrierOccupantKind.RESCUE_PET -> villainSprites.petPuppySprite
                BarrierOccupantKind.RESCUE_BOY -> villainSprites.civilianBoySprite
                BarrierOccupantKind.RESCUE_GIRL -> villainSprites.girlRescueSprite
                BarrierOccupantKind.RESCUE_GIRL_BLONDE -> villainSprites.girlBlondeSprite
                BarrierOccupantKind.RESCUE_GIRL_ALT -> villainSprites.girlAltSprite
                BarrierOccupantKind.BOSS -> villainSprites.bossStandSprite
                else -> villainSprites.standSprite
            }
        } else {
            null
        }
    }

    Column(
        modifier = Modifier
            .widthIn(max = 360.dp)
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xE80C1838), Color(0xE8132652))
                )
            )
            .border(1.8.dp, accent.copy(alpha = 0.88f), RoundedCornerShape(18.dp))
            .clickable(onClick = onDismiss)
            .testTag("tutorial_coach_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f))
                    .border(1.5.dp, accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (portraitBitmap != null) {
                    Image(
                        bitmap = portraitBitmap,
                        contentDescription = stringResource(titleRes),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(40.dp)
                            .padding(2.dp)
                    )
                } else {
                    Icon(
                        imageVector = AppIcons.Bolt,
                        contentDescription = stringResource(titleRes),
                        tint = accent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${stringResource(badgeRes)}  ${stringResource(titleRes)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    ),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(descRes),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    ),
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Sleek shrinking auto-dismiss progress hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progressAnim.value.coerceIn(0f, 1f))
                    .height(3.dp)
                    .background(accent)
            )
        }
    }
}

@Composable
internal fun HeroSelectorStrip(
    selectedHero: HeroSkin,
    previewedHero: HeroSkin = selectedHero,
    unlockedHeroes: Set<HeroSkin> = HeroUnlockRules.defaultUnlocked,
    coins: Int = 0,
    heroRoster: Map<HeroSkin, HeroSpriteSet>,
    onSelectHero: (HeroSkin) -> Unit,
    onPreviewLockedHero: (HeroSkin) -> Unit = {},
    compact: Boolean
) {
    Column(
        modifier = Modifier
            .widthIn(max = 360.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(HudNavy.copy(alpha = 0.90f))
            .border(1.5.dp, previewedHero.accentColor.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = if (compact) 8.dp else 10.dp)
            .testTag(if (compact) "hero_selector_pause" else "hero_selector_ready"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.hero_section_title),
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFFD9E3FF)
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HeroSkin.entries.forEach { hero ->
                val isUnlocked = hero in unlockedHeroes
                val isFocused = hero == previewedHero
                val price = HeroUnlockRules.unlockPriceForHero(hero)
                val canAfford = !isUnlocked && coins >= price
                val spriteSet = heroRoster[hero]
                val labelRes = when (hero) {
                    HeroSkin.CLASSIC_BLUE -> R.string.hero_classic
                    HeroSkin.BALD_PUNCH -> R.string.hero_bald_punch
                    HeroSkin.CYBER_NEON -> R.string.hero_cyber
                    HeroSkin.FLAME_PHOENIX -> R.string.hero_flame
                }
                val heroLabel = stringResource(labelRes)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = if (compact) 68.dp else 78.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isFocused) {
                                hero.accentColor.copy(alpha = 0.24f)
                            } else {
                                HudNavyDark.copy(alpha = 0.72f)
                            }
                        )
                        .border(
                            width = if (isFocused) 2.5.dp else 1.dp,
                            color = if (isFocused) hero.accentColor else Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            if (isUnlocked) onSelectHero(hero) else onPreviewLockedHero(hero)
                        }
                        .padding(horizontal = 4.dp, vertical = 5.dp)
                        .testTag("hero_chip_${hero.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    if (spriteSet != null) {
                        Image(
                            bitmap = spriteSet.hoverSprite,
                            contentDescription = if (isUnlocked) {
                                stringResource(R.string.cd_select_hero, heroLabel)
                            } else {
                                stringResource(R.string.hero_price_cd, heroLabel, price)
                            },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .padding(bottom = if (isUnlocked) 0.dp else 16.dp)
                                .size(if (compact) 40.dp else 48.dp)
                        )
                    }
                    if (!isUnlocked) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (canAfford) {
                                        Brush.verticalGradient(listOf(Color(0xFF42B2FF), HudActionBlue))
                                    } else {
                                        Brush.verticalGradient(listOf(HudNavy.copy(alpha = 0.92f), HudNavyDark.copy(alpha = 0.96f)))
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (canAfford) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.24f),
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("hero_price_${hero.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            GoldCoinIcon(modifier = Modifier.size(11.dp))
                            Text(
                                text = formatCompactCoins(price),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (canAfford) Color.White else Color(0xFFC8D6F5),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun PauseMenuDialog(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit
) {
    ModalScrim {
        ArcadeModalCard(
            title = stringResource(R.string.paused_title),
            accentColor = HudActionBlue
        ) {
            ArcadeBevelButton(
                text = stringResource(R.string.resume_game),
                topColor = Color(0xFF42B2FF),
                bottomColor = HudActionBlue,
                lipColor = HudActionBlueDark,
                icon = Icons.Rounded.PlayArrow,
                height = 56.dp,
                fontSizeSp = 17f,
                onClick = onResume,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resume_button")
            )

            Spacer(Modifier.height(10.dp))

            ArcadeBevelButton(
                text = stringResource(R.string.restart_level),
                topColor = Color(0xFFFF5A6B),
                bottomColor = HudCrimson,
                lipColor = Color(0xFFAD0E23),
                icon = Icons.Rounded.Refresh,
                height = 52.dp,
                fontSizeSp = 16f,
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("restart_button")
            )

            Spacer(Modifier.height(10.dp))

            ArcadeBevelButton(
                text = stringResource(R.string.main_menu),
                topColor = Color(0xFF33477A),
                bottomColor = HudNavy,
                lipColor = HudNavyDark,
                icon = Icons.Rounded.Home,
                borderColor = Color.White.copy(alpha = 0.55f),
                height = 50.dp,
                fontSizeSp = 15f,
                onClick = onMainMenu,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pause_main_menu_button")
            )
        }
    }
}

@Composable
private fun CrashedDialog(
    hud: GameHudState,
    onRetry: () -> Unit,
    onMainMenu: () -> Unit
) {
    ModalScrim {
        ArcadeModalCard(
            title = stringResource(
                if (hud.crashedByBoss) R.string.crash_boss_title else R.string.crash_title
            ),
            accentColor = HudCrimson
        ) {
            ScoreSummaryRow(score = hud.score, bestScore = hud.bestScore)
            Spacer(Modifier.height(18.dp))
            ArcadeBevelButton(
                text = stringResource(R.string.retry_level),
                topColor = Color(0xFFFF5A6B),
                bottomColor = HudCrimson,
                lipColor = Color(0xFFAD0E23),
                icon = Icons.Rounded.Refresh,
                height = 58.dp,
                fontSizeSp = 18f,
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("retry_button")
            )
            Spacer(Modifier.height(10.dp))
            ArcadeBevelButton(
                text = stringResource(R.string.main_menu),
                topColor = Color(0xFF33477A),
                bottomColor = HudNavy,
                lipColor = HudNavyDark,
                icon = Icons.Rounded.Home,
                borderColor = Color.White.copy(alpha = 0.55f),
                height = 50.dp,
                fontSizeSp = 15f,
                onClick = onMainMenu,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("crashed_main_menu_button")
            )
        }
    }
}

@Composable
private fun LevelCompleteDialog(
    hud: GameHudState,
    heroRoster: Map<HeroSkin, HeroSpriteSet>,
    onVictoryShown: () -> Unit,
    onHeroUnlockWindowShown: () -> Unit = {},
    onNextLevel: () -> Unit,
    onRewardedAd: () -> Unit = {},
    onMainMenu: () -> Unit
) {
    LaunchedEffect(hud.level) {
        onVictoryShown()
    }

    val coinsEarned = hud.levelCoinsEarned.coerceAtLeast(10)
    val phraseRes = when {
        hud.lastWinUnlockedNewHero || coinsEarned >= 30 || hud.score >= 300 -> R.string.victory_phrase_legendary
        coinsEarned >= 18 || hud.score >= 160 -> R.string.victory_phrase_hero
        else -> R.string.victory_phrase_great
    }

    val targetHero = hud.lastWinUnlockTarget
    val prevPct = hud.lastWinPrevUnlockPct.coerceIn(0, HeroUnlockRules.MAX_PROGRESS_PCT)
    val newPct = hud.lastWinNewUnlockPct.coerceIn(prevPct, HeroUnlockRules.MAX_PROGRESS_PCT)
    val displayHero = targetHero ?: hud.selectedHero
    val displaySprite = heroRoster[displayHero]?.hoverSprite
    val displayHeroNameRes = when (displayHero) {
        HeroSkin.CLASSIC_BLUE -> R.string.hero_classic
        HeroSkin.BALD_PUNCH -> R.string.hero_bald_punch
        HeroSkin.CYBER_NEON -> R.string.hero_cyber
        HeroSkin.FLAME_PHOENIX -> R.string.hero_flame
    }
    val displayHeroName = stringResource(displayHeroNameRes)

    var animateUnlock by remember(hud.level) { mutableStateOf(false) }
    var showUnlockWindow by remember(hud.level) { mutableStateOf(false) }
    LaunchedEffect(hud.level) {
        if (hud.lastWinUnlockedNewHero) {
            delay(2350L)
            showUnlockWindow = true
            onHeroUnlockWindowShown()
        }
    }
    LaunchedEffect(hud.level) {
        delay(160L)
        animateUnlock = true
    }

    val animatedPct by animateFloatAsState(
        targetValue = if (animateUnlock) newPct.toFloat() else prevPct.toFloat(),
        animationSpec = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
        label = "hero_unlock_pct"
    )
    val unlockPop by animateFloatAsState(
        targetValue = if (animateUnlock && hud.lastWinUnlockedNewHero) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "hero_unlock_pop"
    )

    // True neutral gray silhouette (zero blue tint, zero yellow rays)
    val neutralGrayFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix().apply { setToSaturation(0f) }
        )
    }

    val revealFraction = (animatedPct / HeroUnlockRules.MAX_PROGRESS_PCT.toFloat()).coerceIn(0f, 1f)
    val shownPctInt = animatedPct.roundToInt().coerceIn(0, HeroUnlockRules.MAX_PROGRESS_PCT)
    val unlockCd = if (targetHero != null) {
        stringResource(R.string.hero_unlock_cd, displayHeroName, newPct)
    } else {
        stringResource(R.string.all_heroes_unlocked)
    }

    ModalScrim {
        ArcadeModalCard(
            title = stringResource(R.string.level_complete_title, hud.level),
            accentColor = HudActionBlue
        ) {
            // Minimal, clean Hero Unlock Reveal: strictly colored up to % and neutral gray above
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .semantics { contentDescription = unlockCd }
                    .testTag("victory_hero_unlock_panel"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (displaySprite != null) {
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .graphicsLayer {
                                scaleX = unlockPop
                                scaleY = unlockPop
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (targetHero != null && !hud.lastWinUnlockedNewHero) {
                            Image(
                                bitmap = displaySprite,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                colorFilter = neutralGrayFilter,
                                alpha = 0.62f,
                                modifier = Modifier.fillMaxSize()
                            )
                            Image(
                                bitmap = displaySprite,
                                contentDescription = displayHeroName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawWithContent {
                                        val clipTop = size.height * (1f - revealFraction)
                                        clipRect(top = clipTop) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                            )
                        } else {
                            Image(
                                bitmap = displaySprite,
                                contentDescription = displayHeroName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = if (hud.lastWinUnlockedNewHero) {
                        stringResource(R.string.hero_unlocked_banner)
                    } else if (targetHero == null) {
                        stringResource(R.string.all_heroes_unlocked)
                    } else {
                        displayHeroName
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (targetHero != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(revealFraction)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (hud.lastWinUnlockedNewHero) {
                                            Brush.horizontalGradient(listOf(Color(0xFFFF5A6B), HudCrimson))
                                        } else {
                                            Brush.horizontalGradient(listOf(HudActionBlue, Color(0xFF5FC6FF)))
                                        }
                                    )
                            )
                        }
                        Text(
                            text = "$shownPctInt%",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.testTag("victory_unlock_percent")
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Victory phrase pill in app's Red & White secondary accents
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFFFF5A6B), HudCrimson)))
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 22.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(phraseRes),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(12.dp))

            // Coins Earned panel in Navy & White chrome (coin icon itself stays golden)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(HudNavyDark.copy(alpha = 0.85f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                GoldCoinIcon(modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.coins_earned, coinsEarned),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White
                )
            }

            Spacer(Modifier.height(10.dp))

            ScoreSummaryRow(score = hud.score, bestScore = hud.bestScore)

            Spacer(Modifier.height(16.dp))

            ArcadeBevelButton(
                text = stringResource(R.string.next_level),
                topColor = Color(0xFF42B2FF),
                bottomColor = HudActionBlue,
                lipColor = HudActionBlueDark,
                icon = Icons.Rounded.PlayArrow,
                height = 58.dp,
                fontSizeSp = 18f,
                onClick = onNextLevel,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("next_level_button")
            )

            Spacer(Modifier.height(10.dp))

            if (!hud.noAdsEnabled) {
                Spacer(Modifier.height(10.dp))

                ArcadeBevelButton(
                    text = "Watch ad  +100 coins",
                    topColor = Color(0xFFFFD54F),
                    bottomColor = HudGoldDeep,
                    lipColor = Color(0xFF8D6E00),
                    icon = Icons.Rounded.PlayArrow,
                    height = 52.dp,
                    fontSizeSp = 16f,
                    onClick = onRewardedAd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rewarded_ad_button")
                )
            }

            ArcadeBevelButton(
                text = stringResource(R.string.main_menu),
                topColor = Color(0xFF33477A),
                bottomColor = HudNavy,
                lipColor = HudNavyDark,
                icon = Icons.Rounded.Home,
                borderColor = Color.White.copy(alpha = 0.65f),
                height = 50.dp,
                fontSizeSp = 15f,
                onClick = onMainMenu,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("complete_main_menu_button")
            )
        }
    }

    if (showUnlockWindow && hud.lastWinUnlockedNewHero) {
        HeroUnlockWindow(
            heroName = displayHeroName,
            spriteSet = heroRoster[displayHero],
            onNextLevel = onNextLevel,
            onClose = { showUnlockWindow = false }
        )
    }
}

@Composable
private fun HeroUnlockWindow(
    heroName: String,
    spriteSet: HeroSpriteSet?,
    onNextLevel: () -> Unit,
    onClose: () -> Unit
) {
    val frames = remember(spriteSet) {
        listOfNotNull(
            spriteSet?.hoverSprite,
            spriteSet?.turn1Sprite,
            spriteSet?.turn2Sprite,
            spriteSet?.diveSprite,
            spriteSet?.strikeSprite,
            spriteSet?.superLaserSprite,
            spriteSet?.hypeSprite
        )
    }
    var frameIndex by remember { mutableStateOf(0) }
    LaunchedEffect(frames) {
        if (frames.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(300L)
            frameIndex = (frameIndex + 1) % frames.size
        }
    }
    val pop by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "unlock_window_pop"
    )
    ModalScrim {
        ArcadeModalCard(
            title = stringResource(R.string.hero_unlocked_banner),
            accentColor = HudCrimson
        ) {
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .graphicsLayer {
                        scaleX = 0.6f + 0.4f * pop
                        scaleY = 0.6f + 0.4f * pop
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(190.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFFFFD54F).copy(alpha = 0.55f), Color.Transparent)
                            )
                        )
                )
                if (frames.isNotEmpty()) {
                    Image(
                        bitmap = frames[frameIndex % frames.size],
                        contentDescription = heroName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = heroName,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            ArcadeBevelButton(
                text = stringResource(R.string.next_level),
                topColor = Color(0xFF42B2FF),
                bottomColor = HudActionBlue,
                lipColor = HudActionBlueDark,
                icon = Icons.Rounded.PlayArrow,
                height = 58.dp,
                fontSizeSp = 18f,
                onClick = onNextLevel,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("unlock_window_next_level")
            )
            Spacer(Modifier.height(10.dp))
            ArcadeBevelButton(
                text = stringResource(R.string.main_menu),
                topColor = Color(0xFF33477A),
                bottomColor = HudNavy,
                lipColor = HudNavyDark,
                icon = Icons.Rounded.Home,
                borderColor = Color.White.copy(alpha = 0.65f),
                height = 50.dp,
                fontSizeSp = 15f,
                onClick = onClose,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ScoreSummaryRow(score: Int, bestScore: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(HudNavyDark.copy(alpha = 0.85f))
            .border(1.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
            .padding(vertical = 12.dp, horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.score_label), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB6CCF5))
            Text(score.toString(), style = MaterialTheme.typography.headlineMedium, color = Color.White)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.best_label), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB6CCF5))
            Text(
                formatCompactCoins(bestScore),
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                color = Color(0xFF63C3FF)
            )
        }
    }
}

@Composable
internal fun ModalScrim(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6050D22))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
internal fun ArcadeModalCard(
    title: String,
    accentColor: Color = HudActionBlue,
    content: @Composable () -> Unit
) {
    val cardShape = RoundedCornerShape(28.dp)
    val bannerTop = when (accentColor) {
        HudCrimson -> Color(0xFFFF5A6B)
        HudActionBlue -> Color(0xFF42B2FF)
        else -> accentColor
    }
    Surface(
        modifier = Modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth()
            .shadow(20.dp, cardShape)
            .border(3.dp, accentColor, cardShape),
        shape = cardShape,
        color = Color(0xFF13234B)
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(listOf(Color(0xFF1B3166), Color(0xFF0E1A39)))
            )
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Glossy Comic Header Banner Pill matching Blue / Red / White app identity
                Box(
                    modifier = Modifier
                        .shadow(6.dp, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(bannerTop, accentColor)
                            )
                        )
                        .border(2.dp, Color.White.copy(alpha = 0.88f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 24.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.0.sp
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(14.dp))
                content()
            }
        }
    }
}
