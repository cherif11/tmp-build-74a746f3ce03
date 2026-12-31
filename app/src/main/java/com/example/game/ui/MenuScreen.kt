package com.example.game.ui

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.AppLanguage
import com.example.game.model.BackdropTheme
import com.example.game.model.GameHudState
import com.example.game.model.HeroSkin
import com.example.game.model.HeroUnlockRules
import com.example.game.render.BackdropSpriteSet
import com.example.game.render.HeroSpriteSet
import com.example.ui.theme.HudActionBlue
import com.example.ui.theme.HudActionBlueDark
import com.example.ui.theme.HudCrimson
import com.example.ui.theme.HudEmerald
import com.example.ui.theme.HudGold
import com.example.ui.theme.HudGoldDeep
import com.example.ui.theme.HudNavy
import com.example.ui.theme.HudNavyDark
import kotlin.math.roundToInt

@Composable
fun MainMenuScreen(
    hud: GameHudState,
    heroRoster: Map<HeroSkin, HeroSpriteSet>,
    backdropSprites: BackdropSpriteSet,
    onPlayClick: () -> Unit,
    onSelectHero: (HeroSkin) -> Unit,
    onPurchaseHero: (HeroSkin) -> Unit = {},
    onUpgradeHeroPower: (HeroSkin) -> Unit,
    onNoAdsClick: () -> Unit,
    onDismissNoAds: () -> Unit,
    onUnlockNoAds: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onToggleSound: () -> Unit,
    onSoundVolumeChange: (Float) -> Unit,
    onToggleHaptics: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Heroes, 1 = Power Up
    var previewedHero by remember { mutableStateOf(hud.selectedHero) }
    LaunchedEffect(hud.selectedHero) {
        previewedHero = hud.selectedHero
    }
    val isPreviewLocked = previewedHero !in hud.unlockedHeroes
    val previewPrice = HeroUnlockRules.unlockPriceForHero(previewedHero)
    val canAffordPreview = isPreviewLocked && hud.coins >= previewPrice

    val infiniteTransition = rememberInfiniteTransition(label = "menu_showcase")
    val bob by infiniteTransition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "menu_hero_bob"
    )
    val streakPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "menu_streaks"
    )

    val worldBitmap = when (hud.backdropTheme) {
        BackdropTheme.SKY_CITY -> backdropSprites.skyCity
        BackdropTheme.FLOATING_ISLANDS -> backdropSprites.floatingIslands
        BackdropTheme.SUNSET_SKYLINE -> backdropSprites.sunsetSkyline
        BackdropTheme.CLOUD_TEMPLES -> backdropSprites.cloudTemples
        BackdropTheme.SNOW_PEAKS -> backdropSprites.snowPeaks
        BackdropTheme.VOLCANO_CITADEL -> backdropSprites.volcanoCitadel
    }
    val heroNameRes = when (previewedHero) {
        HeroSkin.CLASSIC_BLUE -> R.string.hero_classic
        HeroSkin.BALD_PUNCH -> R.string.hero_bald_punch
        HeroSkin.CYBER_NEON -> R.string.hero_cyber
        HeroSkin.FLAME_PHOENIX -> R.string.hero_flame
    }
    val heroPowerRes = when (previewedHero) {
        HeroSkin.CLASSIC_BLUE -> R.string.hero_power_classic
        HeroSkin.BALD_PUNCH -> R.string.hero_power_bald
        HeroSkin.CYBER_NEON -> R.string.hero_power_cyber
        HeroSkin.FLAME_PHOENIX -> R.string.hero_power_flame
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("main_menu_screen")
    ) {
        // World Backdrop Image + Atmospheric Gradient + Rising Energy Streaks
        Image(
            bitmap = worldBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xC207142E),
                            Color(0x880B1C3D),
                            Color(0xEB071024)
                        )
                    )
                )
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.37f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        previewedHero.auraPrimary.copy(alpha = 0.34f),
                        previewedHero.accentColor.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = previewedHero.auraSecondary.copy(alpha = 0.25f),
                radius = w * 0.27f,
                center = Offset(cx, cy),
                style = Stroke(width = 4f)
            )
            for (i in 0 until 10) {
                val x = w * ((i * 0.097f + 0.05f) % 1f)
                val prog = (streakPhase + i * 0.19f) % 1f
                val yStart = h * (1.05f - prog * 1.15f)
                drawLine(
                    color = previewedHero.auraPrimary.copy(alpha = 0.20f),
                    start = Offset(x, yStart),
                    end = Offset(x, yStart + 58f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // === TOP BAR: BEST SCORE (+ NO ADS BELOW) & CURRENCIES ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Best Score Badge
                    Row(
                        modifier = Modifier
                            .shadow(5.dp, RoundedCornerShape(20.dp))
                            .clip(RoundedCornerShape(20.dp))
                            .background(HudNavy.copy(alpha = 0.90f))
                            .border(1.5.dp, HudGold.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("menu_best_score"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AppIcons.EmojiEvents,
                            contentDescription = null,
                            tint = HudGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "${stringResource(R.string.best_label)} ${formatCompactCoins(hud.bestScore)}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White
                        )
                    }

                    // No Ads purchase hidden until Play payments profile is complete (post-launch).
                }

                // Right cluster: Gold Coins only + Glossy Settings Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .shadow(5.dp, RoundedCornerShape(20.dp))
                            .clip(RoundedCornerShape(20.dp))
                            .background(HudNavy.copy(alpha = 0.92f))
                            .border(2.dp, HudGold.copy(alpha = 0.78f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("menu_coins_badge"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GoldCoinIcon(modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = formatCompactCoins(hud.coins),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = HudGold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF42B2FF), HudActionBlue, HudActionBlueDark)
                                )
                            )
                            .border(2.dp, Color.White.copy(alpha = 0.88f), CircleShape)
                            .clickable(onClick = onOpenSettings)
                            .testTag("menu_settings_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_open_settings),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // === TITLE LOCKUP WITH DYNAMIC SELECTED HERO CREST ===
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                HeroCrestEmblem(
                    heroSkin = previewedHero,
                    modifier = Modifier.size(42.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        letterSpacing = 1.2.sp
                    ),
                    color = Color.White
                )
            }

            // === CENTER HERO SHOWCASE ===
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                val activeSprite = heroRoster[previewedHero]?.hoverSprite
                if (activeSprite != null) {
                    Image(
                        bitmap = activeSprite,
                        contentDescription = stringResource(heroNameRes),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(168.dp)
                            .offset { IntOffset(0, bob.roundToInt()) }
                            .testTag("menu_hero_preview")
                    )
                }

                Text(
                    text = stringResource(heroNameRes),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(previewedHero.accentColor.copy(alpha = 0.26f))
                        .border(1.dp, previewedHero.accentColor, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.Bolt,
                        contentDescription = null,
                        tint = previewedHero.superCore,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(heroPowerRes),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = Color.White
                    )
                }
            }

            // === PRIMARY PLAY CTA ABOVE + HEROES / POWER UP SELECTOR CARD BELOW ===
            Column(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Giant Tactile 3D Beveled Play CTA — shows coin price when previewing a locked hero
                if (isPreviewLocked) {
                    ArcadeBevelButton(
                        text = String.format(java.util.Locale.US, "%,d", previewPrice),
                        topColor = if (canAffordPreview) Color(0xFF2EEB8E) else Color(0xFF2D416E),
                        bottomColor = if (canAffordPreview) HudEmerald else HudNavy,
                        lipColor = if (canAffordPreview) Color(0xFF008B52) else HudNavyDark,
                        leadingContent = { GoldCoinIcon(modifier = Modifier.size(24.dp)) },
                        enabled = canAffordPreview,
                        contentColor = if (canAffordPreview) Color.White else Color(0xFFB5C7EC),
                        borderColor = if (canAffordPreview) Color.White.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.30f),
                        cornerRadius = 30.dp,
                        height = 62.dp,
                        fontSizeSp = 21f,
                        bevelDepth = 6.dp,
                        onClick = { onPurchaseHero(previewedHero) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_buy_hero_button")
                    )
                } else {
                    ArcadeBevelButton(
                        text = stringResource(R.string.menu_play_level, hud.level),
                        topColor = Color(0xFF2EEB8E),
                        bottomColor = HudEmerald,
                        lipColor = Color(0xFF008B52),
                        icon = Icons.Rounded.PlayArrow,
                        borderColor = Color.White.copy(alpha = 0.90f),
                        cornerRadius = 30.dp,
                        height = 62.dp,
                        fontSizeSp = 19f,
                        bevelDepth = 6.dp,
                        onClick = onPlayClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_play_button")
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(HudNavy.copy(alpha = 0.92f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Segmented Tabs: Heroes | Power Up
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(HudNavyDark.copy(alpha = 0.85f))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MenuSegmentTab(
                            label = stringResource(R.string.menu_tab_heroes),
                            selected = selectedTab == 0,
                            accent = previewedHero.accentColor,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_tab_heroes")
                        )
                        MenuSegmentTab(
                            label = stringResource(R.string.menu_tab_upgrades),
                            selected = selectedTab == 1,
                            accent = HudGoldDeep,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_tab_upgrades")
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "menu_tab_content"
                    ) { tab ->
                        if (tab == 0) {
                            HeroSelectorStrip(
                                selectedHero = hud.selectedHero,
                                previewedHero = previewedHero,
                                unlockedHeroes = hud.unlockedHeroes,
                                coins = hud.coins,
                                heroRoster = heroRoster,
                                onSelectHero = { hero ->
                                    previewedHero = hero
                                    onSelectHero(hero)
                                },
                                onPreviewLockedHero = { hero ->
                                    previewedHero = hero
                                },
                                compact = false
                            )
                        } else {
                            MenuPowerUpgradePanel(
                                hud = hud,
                                heroRoster = heroRoster,
                                onSelectHero = onSelectHero,
                                onUpgradeHeroPower = onUpgradeHeroPower
                            )
                        }
                    }
                }
            }
        }

        if (hud.showNoAdsDialog) {
            NoAdsDialog(
                hud = hud,
                onUnlock = onUnlockNoAds,
                onDismiss = onDismissNoAds
            )
        }

        if (hud.showSettingsDialog) {
            MenuSettingsDialog(
                hud = hud,
                onToggleSound = onToggleSound,
                onSoundVolumeChange = onSoundVolumeChange,
                onToggleHaptics = onToggleHaptics,
                onSelectLanguage = onSelectLanguage,
                onDismiss = onDismissSettings
            )
        }
    }
}

@Composable
private fun NoAdsCircleButton(
    noAdsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgBrush = if (noAdsEnabled) {
        Brush.verticalGradient(listOf(Color(0xFF42B2FF), HudActionBlue, HudActionBlueDark))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFF5A6B), HudCrimson, Color(0xFF9C0A24)))
    }
    Box(
        modifier = modifier
            .size(48.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(bgBrush)
            .border(
                width = 2.dp,
                color = Color.White.copy(alpha = 0.90f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .testTag("no_ads_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.38f
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            if (!noAdsEnabled) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.24f),
                    radius = r,
                    center = c,
                    style = Stroke(width = 3.2f)
                )
                val offset = r * 0.68f
                drawLine(
                    color = Color.White.copy(alpha = 0.55f),
                    start = Offset(c.x - offset, c.y + offset),
                    end = Offset(c.x + offset, c.y - offset),
                    strokeWidth = 3.4f,
                    cap = StrokeCap.Round
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.no_ads_short),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 10.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp
                ),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            if (noAdsEnabled) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.cd_no_ads),
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

@Composable
private fun NoAdsDialog(
    hud: GameHudState,
    onUnlock: () -> Unit,
    onDismiss: () -> Unit
) {
    val canAfford = true
    val priceLabel = "$2.99"
    ModalScrim {
        ArcadeModalCard(
            title = stringResource(R.string.no_ads_title),
            accentColor = if (hud.noAdsEnabled) HudActionBlue else HudCrimson
        ) {
            val iconAccent = if (hud.noAdsEnabled) Color(0xFF42B2FF) else HudCrimson
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(HudNavyDark.copy(alpha = 0.85f))
                    .border(2.dp, iconAccent.copy(alpha = 0.80f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hud.noAdsEnabled) Icons.Rounded.CheckCircle else AppIcons.Block,
                    contentDescription = stringResource(R.string.cd_no_ads),
                    tint = iconAccent,
                    modifier = Modifier.size(40.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.no_ads_description),
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFD9E3FF),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            if (hud.noAdsEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(HudNavyDark.copy(alpha = 0.85f))
                        .border(1.5.dp, Color(0xFF42B2FF), RoundedCornerShape(18.dp))
                        .padding(vertical = 12.dp, horizontal = 14.dp)
                        .testTag("no_ads_active_badge"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF42B2FF),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.no_ads_active_badge),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            } else {
                val shape = RoundedCornerShape(26.dp)
                val faceTop = if (canAfford) Color(0xFFFF5A6B) else Color(0xFF283862)
                val faceBottom = if (canAfford) HudCrimson else HudNavy
                val lipColor = if (canAfford) Color(0xFFAD0E23) else HudNavyDark
                val borderColor = if (canAfford) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.22f)
                val contentColor = if (canAfford) Color.White else Color(0xFFA7B8E8)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(if (canAfford) 10.dp else 4.dp, shape)
                        .clip(shape)
                        .background(lipColor)
                        .clickable(enabled = canAfford, onClick = onUnlock)
                        .testTag("no_ads_unlock_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(49.dp)
                            .clip(shape)
                            .background(Brush.verticalGradient(listOf(faceTop, faceBottom)))
                            .border(2.2.dp, borderColor, shape),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Remove Ads  •  $priceLabel",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = contentColor
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            ArcadeBevelButton(
                text = stringResource(R.string.close_label),
                topColor = Color(0xFF42B2FF),
                bottomColor = HudActionBlue,
                lipColor = HudActionBlueDark,
                icon = Icons.Rounded.Close,
                height = 50.dp,
                fontSizeSp = 16f,
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("no_ads_close_button")
            )
        }
    }
}

@Composable
private fun MenuSegmentTab(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) accent.copy(alpha = 0.90f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else Color(0xFFA7B8E8)
        )
    }
}

@Composable
private fun MenuPowerUpgradePanel(
    hud: GameHudState,
    heroRoster: Map<HeroSkin, HeroSpriteSet>,
    onSelectHero: (HeroSkin) -> Unit,
    onUpgradeHeroPower: (HeroSkin) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("menu_power_upgrade_panel"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(
            text = stringResource(R.string.menu_power_upgrade_title),
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFFD9E3FF)
        )

        HeroSkin.entries.forEach { hero ->
            val isUnlocked = hero in hud.unlockedHeroes
            val tier = (hud.heroPowerTiers[hero] ?: 0).coerceIn(0, GameViewModel.MAX_POWER_TIER)
            val isMaxed = tier >= GameViewModel.MAX_POWER_TIER
            val nextCost = GameViewModel.upgradeCostForTier(tier)
            val canAfford = isUnlocked && !isMaxed && hud.coins >= nextCost
            val isSelected = isUnlocked && hud.selectedHero == hero
            val nameRes = when (hero) {
                HeroSkin.CLASSIC_BLUE -> R.string.hero_classic
                HeroSkin.BALD_PUNCH -> R.string.hero_bald_punch
                HeroSkin.CYBER_NEON -> R.string.hero_cyber
                HeroSkin.FLAME_PHOENIX -> R.string.hero_flame
            }
            val sprite = heroRoster[hero]?.hoverSprite

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        when {
                            isSelected -> hero.accentColor.copy(alpha = 0.22f)
                            !isUnlocked -> Color(0xFF0A142D)
                            else -> HudNavyDark.copy(alpha = 0.85f)
                        }
                    )
                    .border(
                        width = if (isSelected) 1.8.dp else 1.dp,
                        color = if (isSelected) hero.accentColor else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable(enabled = isUnlocked) { onSelectHero(hero) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (sprite != null) {
                        Image(
                            bitmap = sprite,
                            contentDescription = stringResource(nameRes),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(nameRes),
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = Color.White
                            )
                            Text(
                                text = stringResource(R.string.upgrade_tier_progress, tier, GameViewModel.MAX_POWER_TIER),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = HudGold
                            )
                        }
                        // 5 Upgrade tier pips
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (pip in 1..GameViewModel.MAX_POWER_TIER) {
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            if (pip <= tier) hero.accentColor
                                            else Color.White.copy(alpha = 0.18f)
                                        )
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))

                if (!isUnlocked) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(HudNavy.copy(alpha = 0.65f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Lock,
                            contentDescription = null,
                            tint = Color(0xFF94A3C8),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.hero_locked_label),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = Color(0xFF94A3C8)
                        )
                    }
                } else {
                    Button(
                        onClick = { onUpgradeHeroPower(hero) },
                        enabled = !isMaxed && canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isMaxed) HudEmerald else HudGoldDeep,
                            disabledContainerColor = if (isMaxed) HudEmerald.copy(alpha = 0.72f) else HudNavy.copy(alpha = 0.75f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("upgrade_hero_${hero.id}")
                    ) {
                        if (isMaxed) {
                            Text(
                                text = stringResource(R.string.upgrade_maxed),
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = Color.White
                            )
                        } else {
                            GoldCoinIcon(modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.upgrade_hero_power_cost, nextCost),
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = if (canAfford) Color.White else Color(0xFF94A3C8)
                            )
                        }
                    }
                }
            }
        }
    }
}
