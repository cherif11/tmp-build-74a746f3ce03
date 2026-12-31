package com.example.game.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.game.model.AppScreen
import com.example.game.model.GamePhase
import com.example.game.model.HeroSkin
import com.example.game.render.BackdropSpriteSet
import com.example.game.render.HeroCanvasRenderer
import com.example.game.render.HeroSpriteSet
import com.example.game.render.SkyCityBackdropRenderer
import com.example.game.render.TowerCanvasRenderer
import com.example.game.render.VillainSpriteSet
import java.util.Locale
import kotlin.math.sin

@Composable
fun HelixSmashGameScreen(
    viewModel: GameViewModel = viewModel()
) {
    val hudState by viewModel.hudState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackground()
                Lifecycle.Event.ON_START -> viewModel.onAppForeground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Billing init disabled until Play payments profile is complete (post-launch).
    val view = LocalView.current
    val baseContext = LocalContext.current
    val hapticsController = remember(baseContext) { GameHapticsController(baseContext) }
    val localizedContext = remember(baseContext, hudState.language) {
        val locale = Locale.forLanguageTag(hudState.language.code)
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        baseContext.createConfigurationContext(config)
    }
    val layoutDirection = if (hudState.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    val hoverSprite = ImageBitmap.imageResource(id = R.drawable.img_hero_hover)
    val turn1Sprite = ImageBitmap.imageResource(id = R.drawable.img_hero_turn_1)
    val turn2Sprite = ImageBitmap.imageResource(id = R.drawable.img_hero_turn_2)
    val diveSprite = ImageBitmap.imageResource(id = R.drawable.img_hero_dive)
    val strikeSprite = ImageBitmap.imageResource(id = R.drawable.img_hero_strike)
    val classicCrashWall = ImageBitmap.imageResource(id = R.drawable.img_hero_crash_wall)
    val classicCrashBoss = ImageBitmap.imageResource(id = R.drawable.img_hero_crash_boss)
    val classicSuperLaser = ImageBitmap.imageResource(id = R.drawable.img_hero_super_laser)
    val classicHype = ImageBitmap.imageResource(id = R.drawable.img_hero_hype)
    val classicReadyMid = ImageBitmap.imageResource(id = R.drawable.img_hero_ready_mid)
    val classicReadyMid2 = ImageBitmap.imageResource(id = R.drawable.img_hero_ready_mid_2)
    val classicBattle = ImageBitmap.imageResource(id = R.drawable.img_hero_battle)

    val valkyrieHover = ImageBitmap.imageResource(id = R.drawable.img_hero_valkyrie_hover)
    val valkyrieTurn1 = ImageBitmap.imageResource(id = R.drawable.img_hero_valkyrie_turn_1)
    val valkyrieTurn2 = ImageBitmap.imageResource(id = R.drawable.img_hero_valkyrie_turn_2)
    val valkyrieDive = ImageBitmap.imageResource(id = R.drawable.img_hero_valkyrie_dive)
    val valkyrieStrike = ImageBitmap.imageResource(id = R.drawable.img_hero_valkyrie_strike)
    val valkyrieCrash = ImageBitmap.imageResource(id = R.drawable.img_hero_valkyrie_crash)
    val valkyrieHype = ImageBitmap.imageResource(id = R.drawable.img_hero_valkyrie_hype)
    val valkyrieReadyMid = ImageBitmap.imageResource(id = R.drawable.img_hero_valkyrie_ready_mid)
    val valkyrieReadyMid2 = ImageBitmap.imageResource(id = R.drawable.img_hero_valkyrie_ready_mid_2)
    val valkyrieBattle = ImageBitmap.imageResource(id = R.drawable.img_hero_valkyrie_battle)

    val cyberHover = ImageBitmap.imageResource(id = R.drawable.img_hero_cyber_hover)
    val cyberTurn1 = ImageBitmap.imageResource(id = R.drawable.img_hero_cyber_turn_1)
    val cyberTurn2 = ImageBitmap.imageResource(id = R.drawable.img_hero_cyber_turn_2)
    val cyberDive = ImageBitmap.imageResource(id = R.drawable.img_hero_cyber_dive)
    val cyberStrike = ImageBitmap.imageResource(id = R.drawable.img_hero_cyber_strike)
    val cyberCrash = ImageBitmap.imageResource(id = R.drawable.img_hero_cyber_crash)
    val cyberHype = ImageBitmap.imageResource(id = R.drawable.img_hero_cyber_hype)
    val cyberReadyMid = ImageBitmap.imageResource(id = R.drawable.img_hero_cyber_ready_mid)
    val cyberReadyMid2 = ImageBitmap.imageResource(id = R.drawable.img_hero_cyber_ready_mid_2)
    val cyberBattle = ImageBitmap.imageResource(id = R.drawable.img_hero_cyber_battle)

    val flameHover = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_hover)
    val flameTurn1 = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_turn_1)
    val flameTurn2 = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_turn_2)
    val flameDive = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_dive)
    val flameStrike = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_strike)
    val flameCrash = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_crash)
    val flameHype = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_hype)
    val flameReadyMid = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_ready_mid)
    val flameReadyMid2 = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_ready_mid_2)
    val flameBattle = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_battle)
    val flameSuperBlast = ImageBitmap.imageResource(id = R.drawable.img_hero_flame_super_blast)
    val flameBattleAura = ImageBitmap.imageResource(id = R.drawable.img_aura_flame_powerup)

    val heroRoster = remember(
        hoverSprite, turn1Sprite, turn2Sprite, diveSprite, strikeSprite,
        classicCrashWall, classicCrashBoss, classicSuperLaser, classicHype, classicReadyMid, classicReadyMid2, classicBattle,
        valkyrieHover, valkyrieTurn1, valkyrieTurn2, valkyrieDive, valkyrieStrike, valkyrieCrash, valkyrieHype, valkyrieReadyMid, valkyrieReadyMid2, valkyrieBattle,
        cyberHover, cyberTurn1, cyberTurn2, cyberDive, cyberStrike, cyberCrash, cyberHype, cyberReadyMid, cyberReadyMid2, cyberBattle,
        flameHover, flameTurn1, flameTurn2, flameDive, flameStrike, flameCrash, flameHype, flameReadyMid, flameReadyMid2, flameBattle, flameSuperBlast, flameBattleAura
    ) {
        mapOf(
            HeroSkin.CLASSIC_BLUE to HeroSpriteSet(
                hoverSprite = hoverSprite,
                turn1Sprite = turn1Sprite,
                turn2Sprite = turn2Sprite,
                diveSprite = diveSprite,
                strikeSprite = strikeSprite,
                crashWallSprite = classicCrashWall,
                crashBossSprite = classicCrashBoss,
                superLaserSprite = classicSuperLaser,
                hypeSprite = classicHype,
                readyMidSprite = classicReadyMid,
                readyMid2Sprite = classicReadyMid2,
                battleSprite = classicBattle
            ),
            HeroSkin.BALD_PUNCH to HeroSpriteSet(
                hoverSprite = valkyrieHover,
                turn1Sprite = valkyrieTurn1,
                turn2Sprite = valkyrieTurn2,
                diveSprite = valkyrieDive,
                strikeSprite = valkyrieStrike,
                crashWallSprite = valkyrieCrash,
                crashBossSprite = valkyrieCrash,
                hypeSprite = valkyrieHype,
                readyMidSprite = valkyrieReadyMid,
                readyMid2Sprite = valkyrieReadyMid2,
                battleSprite = valkyrieBattle
            ),
            HeroSkin.CYBER_NEON to HeroSpriteSet(
                hoverSprite = cyberHover,
                turn1Sprite = cyberTurn1,
                turn2Sprite = cyberTurn2,
                diveSprite = cyberDive,
                strikeSprite = cyberStrike,
                crashWallSprite = cyberCrash,
                crashBossSprite = cyberCrash,
                hypeSprite = cyberHype,
                readyMidSprite = cyberReadyMid,
                readyMid2Sprite = cyberReadyMid2,
                battleSprite = cyberBattle
            ),
            HeroSkin.FLAME_PHOENIX to HeroSpriteSet(
                hoverSprite = flameHover,
                turn1Sprite = flameTurn1,
                turn2Sprite = flameTurn2,
                diveSprite = flameDive,
                strikeSprite = flameStrike,
                crashWallSprite = flameCrash,
                crashBossSprite = flameCrash,
                superLaserSprite = flameSuperBlast,
                hypeSprite = flameHype,
                readyMidSprite = flameReadyMid,
                readyMid2Sprite = flameReadyMid2,
                battleSprite = flameBattle,
                battleAuraSprite = flameBattleAura
            )
        )
    }
    val activeHeroSprites = heroRoster.getValue(hudState.selectedHero)

    val villainStandSprite = ImageBitmap.imageResource(id = R.drawable.img_villain_stand)
    val villainFallSprite = ImageBitmap.imageResource(id = R.drawable.img_villain_fall)
    val bossStandSprite = ImageBitmap.imageResource(id = R.drawable.img_villain_boss_stand)
    val bossFallSprite = ImageBitmap.imageResource(id = R.drawable.img_villain_boss_fall)
    val robberStandSprite = ImageBitmap.imageResource(id = R.drawable.img_robber_stand)
    val robberFallSprite = ImageBitmap.imageResource(id = R.drawable.img_robber_fall)
    val girlRescueSprite = ImageBitmap.imageResource(id = R.drawable.img_girl_rescue)
    val girlSavedSprite = ImageBitmap.imageResource(id = R.drawable.img_girl_saved)
    val mechStandSprite = ImageBitmap.imageResource(id = R.drawable.img_villain_mech_stand)
    val ninjaStandSprite = ImageBitmap.imageResource(id = R.drawable.img_villain_ninja_stand)
    val monsterBossStandSprite = ImageBitmap.imageResource(id = R.drawable.img_boss_monster_stand)
    val skyGolemStandSprite = ImageBitmap.imageResource(id = R.drawable.img_villain_sky_golem)
    val cyberBossStandSprite = ImageBitmap.imageResource(id = R.drawable.img_boss_cyber_mech)
    val templeBossStandSprite = ImageBitmap.imageResource(id = R.drawable.img_boss_temple_oni)
    val petPuppySprite = ImageBitmap.imageResource(id = R.drawable.img_pet_puppy)
    val girlBlondeSprite = ImageBitmap.imageResource(id = R.drawable.img_girl_blonde)
    val girlAltSprite = ImageBitmap.imageResource(id = R.drawable.img_girl_alt)
    val robberArmedStandSprite = ImageBitmap.imageResource(id = R.drawable.img_robber_armed)
    val robberBossStandSprite = ImageBitmap.imageResource(id = R.drawable.img_boss_robber_suit)
    val whiteSuitBossStandSprite = ImageBitmap.imageResource(id = R.drawable.img_boss_white_suit)
    val bankEmployeeSprite = ImageBitmap.imageResource(id = R.drawable.img_bank_employee)
    val iceKnightStandSprite = ImageBitmap.imageResource(id = R.drawable.img_villain_ice_knight)
    val magmaBruteStandSprite = ImageBitmap.imageResource(id = R.drawable.img_villain_magma_imp)
    val petKittenSprite = ImageBitmap.imageResource(id = R.drawable.img_pet_kitten)
    val civilianBoySprite = ImageBitmap.imageResource(id = R.drawable.img_civilian_boy)
    val villainSprites = remember(
        villainStandSprite,
        villainFallSprite,
        bossStandSprite,
        bossFallSprite,
        robberStandSprite,
        robberFallSprite,
        girlRescueSprite,
        girlSavedSprite,
        mechStandSprite,
        ninjaStandSprite,
        monsterBossStandSprite,
        skyGolemStandSprite,
        cyberBossStandSprite,
        templeBossStandSprite,
        petPuppySprite,
        girlBlondeSprite,
        girlAltSprite,
        robberArmedStandSprite,
        robberBossStandSprite,
        whiteSuitBossStandSprite,
        bankEmployeeSprite,
        iceKnightStandSprite,
        magmaBruteStandSprite,
        petKittenSprite,
        civilianBoySprite
    ) {
        VillainSpriteSet(
            standSprite = villainStandSprite,
            fallSprite = villainFallSprite,
            bossStandSprite = bossStandSprite,
            bossFallSprite = bossFallSprite,
            robberStandSprite = robberStandSprite,
            robberFallSprite = robberFallSprite,
            girlRescueSprite = girlRescueSprite,
            girlSavedSprite = girlSavedSprite,
            mechStandSprite = mechStandSprite,
            ninjaStandSprite = ninjaStandSprite,
            monsterBossStandSprite = monsterBossStandSprite,
            skyGolemStandSprite = skyGolemStandSprite,
            cyberBossStandSprite = cyberBossStandSprite,
            templeBossStandSprite = templeBossStandSprite,
            petPuppySprite = petPuppySprite,
            girlBlondeSprite = girlBlondeSprite,
            girlAltSprite = girlAltSprite,
            robberArmedStandSprite = robberArmedStandSprite,
            robberBossStandSprite = robberBossStandSprite,
            whiteSuitBossStandSprite = whiteSuitBossStandSprite,
            bankEmployeeSprite = bankEmployeeSprite,
            iceKnightStandSprite = iceKnightStandSprite,
            magmaBruteStandSprite = magmaBruteStandSprite,
            petKittenSprite = petKittenSprite,
            civilianBoySprite = civilianBoySprite
        )
    }

    val bgSkyCity = ImageBitmap.imageResource(id = R.drawable.img_bg_sky_city)
    val bgFloatingIslands = ImageBitmap.imageResource(id = R.drawable.img_bg_floating_islands)
    val bgSunsetSkyline = ImageBitmap.imageResource(id = R.drawable.img_bg_sunset_skyline)
    val bgCloudTemples = ImageBitmap.imageResource(id = R.drawable.img_bg_cloud_temples)
    val bgSnowPeaks = ImageBitmap.imageResource(id = R.drawable.img_bg_snow_peaks)
    val bgVolcanoCitadel = ImageBitmap.imageResource(id = R.drawable.img_bg_volcano_citadel)
    val backdropSprites = remember(
        bgSkyCity,
        bgFloatingIslands,
        bgSunsetSkyline,
        bgCloudTemples,
        bgSnowPeaks,
        bgVolcanoCitadel
    ) {
        BackdropSpriteSet(
            skyCity = bgSkyCity,
            floatingIslands = bgFloatingIslands,
            sunsetSkyline = bgSunsetSkyline,
            cloudTemples = bgCloudTemples,
            snowPeaks = bgSnowPeaks,
            volcanoCitadel = bgVolcanoCitadel
        )
    }

    BackHandler(enabled = hudState.appScreen == AppScreen.MENU && hudState.showSettingsDialog) {
        viewModel.dismissSettingsDialog()
    }

    BackHandler(enabled = hudState.appScreen == AppScreen.MENU && hudState.showNoAdsDialog) {
        viewModel.dismissNoAdsDialog()
    }

    BackHandler(enabled = hudState.appScreen == AppScreen.GAME) {
        if (hudState.phase == GamePhase.PLAYING) {
            viewModel.togglePause()
        } else {
            viewModel.returnToMainMenu()
        }
    }

    LaunchedEffect(hudState.appScreen) {
        if (hudState.appScreen != AppScreen.GAME) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val dt = (frameNs - lastFrameNs) / 1_000_000_000f
                    viewModel.onFrameTick(dt)
                }
                lastFrameNs = frameNs
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.hapticEvents.collect { event ->
            hapticsController.perform(event, view)
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection
    ) {
        Crossfade(
            targetState = hudState.appScreen,
            animationSpec = tween(durationMillis = 260),
            label = "app_screen_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { screen ->
            when (screen) {
                AppScreen.LOADING -> {
                    StartupLoadingScreen(
                        isStorageReady = hudState.isStorageReady,
                        selectedHero = hudState.selectedHero,
                        heroRoster = heroRoster,
                        onLoadingFinished = viewModel::finishStartupLoading
                    )
                }

                AppScreen.STAGE_LOADING -> {
                    StageLoadingScreen(
                        level = hudState.level,
                        stageTheme = hudState.stageTheme,
                        backdropTheme = hudState.backdropTheme,
                        selectedHero = hudState.selectedHero,
                        backdropSprites = backdropSprites,
                        heroRoster = heroRoster,
                        onStageReady = viewModel::finishStageLoading
                    )
                }

                AppScreen.MENU -> {
                    MainMenuScreen(
                        hud = hudState,
                        heroRoster = heroRoster,
                        backdropSprites = backdropSprites,
                        onPlayClick = viewModel::launchStageFromMenu,
                        onSelectHero = viewModel::selectHero,
                        onPurchaseHero = viewModel::purchaseHeroWithCoins,
                        onUpgradeHeroPower = viewModel::upgradeHeroPower,
                        onNoAdsClick = viewModel::openNoAdsDialog,
                        onDismissNoAds = viewModel::dismissNoAdsDialog,
                        onUnlockNoAds = { /* No Ads purchase removed until payments profile complete */ },
                        onOpenSettings = viewModel::openSettingsDialog,
                        onDismissSettings = viewModel::dismissSettingsDialog,
                        onToggleSound = viewModel::toggleSound,
                        onSoundVolumeChange = viewModel::setSoundVolume,
                        onToggleHaptics = viewModel::toggleHaptics,
                        onSelectLanguage = viewModel::setLanguage
                    )
                }

            AppScreen.GAME -> {
                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        viewModel.setPressing(true)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.none { it.pressed }) break
                            }
                        } finally {
                            viewModel.setPressing(false)
                        }
                    }
                }
                .testTag("game_playfield")
        ) {
            val snapshot = viewModel.renderSnapshot
            val geom = TowerCanvasRenderer.computeGeometry(size)
            val shakeMag = snapshot.screenShake * 9.5f
            val shakeX = sin(snapshot.frameTick * 1.55f) * shakeMag
            val shakeY = sin(snapshot.frameTick * 2.2f) * shakeMag * 0.65f

            SkyCityBackdropRenderer.drawBackdrop(
                scope = this,
                backdropTheme = snapshot.backdropTheme,
                sprites = backdropSprites,
                scrollDistance = snapshot.scrollBgDistance,
                animTime = snapshot.heroPose.animTime
            )

            translate(left = shakeX, top = shakeY) {
                HeroCanvasRenderer.drawSpeedLines(
                    scope = this,
                    lines = snapshot.speedLines,
                    pose = snapshot.heroPose,
                    cx = geom.cx,
                    heroSkin = snapshot.activeHeroSkin
                )

                TowerCanvasRenderer.drawBackTowerSegments(
                    scope = this,
                    snapshot = snapshot,
                    geom = geom,
                    villainSprites = villainSprites
                )

                TowerCanvasRenderer.drawCentralPillar(
                    scope = this,
                    palette = snapshot.palette,
                    geom = geom
                )

                TowerCanvasRenderer.drawFrontTowerSegments(
                    scope = this,
                    snapshot = snapshot,
                    geom = geom,
                    villainSprites = villainSprites
                )

                val heroCenter = TowerCanvasRenderer.heroScreenCenter(snapshot, geom)
                val activeSkin = snapshot.activeHeroSkin
                if (snapshot.heroSuperAbilityActive &&
                    activeSkin != HeroSkin.CLASSIC_BLUE &&
                    activeSkin != HeroSkin.FLAME_PHOENIX
                ) {
                    val targetScreenY = TowerCanvasRenderer.worldYToFrontScreenY(
                        worldY = snapshot.abilityTargetWorldY,
                        cameraWorldY = snapshot.cameraWorldY,
                        geom = geom
                    )
                    HeroCanvasRenderer.drawHeroSuperAbilityEffect(
                        scope = this,
                        heroSkin = activeSkin,
                        heroCenter = heroCenter,
                        targetScreenY = targetScreenY,
                        unitRadius = geom.outerRx * 0.34f,
                        pose = snapshot.heroPose,
                        hitPulse = snapshot.abilityPulse,
                        laserActive = false
                    )
                }
                HeroCanvasRenderer.drawSuperheroFromBehind(
                    scope = this,
                    heroCenter = heroCenter,
                    unitRadius = geom.outerRx * 0.34f,
                    pose = snapshot.heroPose,
                    sprites = activeHeroSprites,
                    heroSkin = activeSkin
                )
                if (activeSkin == HeroSkin.FLAME_PHOENIX && snapshot.heroSuperAbilityActive) {
                    val targetScreenY = TowerCanvasRenderer.worldYToFrontScreenY(
                        worldY = snapshot.abilityTargetWorldY,
                        cameraWorldY = snapshot.cameraWorldY,
                        geom = geom
                    )
                    HeroCanvasRenderer.drawHeroSuperAbilityEffect(
                        scope = this,
                        heroSkin = HeroSkin.FLAME_PHOENIX,
                        heroCenter = heroCenter,
                        targetScreenY = targetScreenY,
                        unitRadius = geom.outerRx * 0.34f,
                        pose = snapshot.heroPose,
                        hitPulse = snapshot.abilityPulse,
                        laserActive = false
                    )
                }
                if (activeSkin == HeroSkin.CLASSIC_BLUE && snapshot.laserActive) {
                    val targetScreenY = TowerCanvasRenderer.worldYToFrontScreenY(
                        worldY = snapshot.laserTargetWorldY,
                        cameraWorldY = snapshot.cameraWorldY,
                        geom = geom
                    )
                    HeroCanvasRenderer.drawHeroSuperAbilityEffect(
                        scope = this,
                        heroSkin = HeroSkin.CLASSIC_BLUE,
                        heroCenter = heroCenter,
                        targetScreenY = targetScreenY,
                        unitRadius = geom.outerRx * 0.34f,
                        pose = snapshot.heroPose,
                        hitPulse = snapshot.laserHitPulse,
                        laserActive = true
                    )
                }

                TowerCanvasRenderer.drawShockwaves(
                    scope = this,
                    shockwaves = snapshot.shockwaves,
                    cameraWorldY = snapshot.cameraWorldY,
                    geom = geom
                )
                TowerCanvasRenderer.drawFallingVillains(
                    scope = this,
                    fallingVillains = snapshot.fallingVillains,
                    cameraWorldY = snapshot.cameraWorldY,
                    geom = geom,
                    villainSprites = villainSprites
                )
                TowerCanvasRenderer.drawFlyingCoins(
                    scope = this,
                    flyingCoins = snapshot.flyingCoins,
                    cameraWorldY = snapshot.cameraWorldY,
                    geom = geom
                )
                TowerCanvasRenderer.drawDebrisParticles(
                    scope = this,
                    debris = snapshot.debris,
                    cameraWorldY = snapshot.cameraWorldY,
                    geom = geom
                )
                TowerCanvasRenderer.drawFloatingPopups(
                    scope = this,
                    popups = snapshot.popups,
                    cameraWorldY = snapshot.cameraWorldY,
                    geom = geom
                )
            }
        }

        GameHudOverlay(
            hud = hudState,
            heroRoster = heroRoster,
            villainSprites = villainSprites,
            onPauseClick = viewModel::togglePause,
            onStartTap = viewModel::startDiveIfReady,
            onRetryClick = viewModel::retryLevel,
            onNextLevelClick = {
                com.example.game.ads.AdsManager.adsDisabled = hudState.noAdsEnabled
                val activity = baseContext as? android.app.Activity
                if (activity != null) {
                    com.example.game.ads.AdsManager.maybeShowInterstitial(activity) { viewModel.nextLevel() }
                } else viewModel.nextLevel()
            },
            onRewardedAdClick = {
                val activity = baseContext as? android.app.Activity
                if (activity != null) {
                    com.example.game.ads.AdsManager.showRewarded(activity) { viewModel.grantRewardCoins(100) }
                }
            },
            onToggleSound = viewModel::toggleSound,
            onSoundVolumeChange = viewModel::setSoundVolume,
            onToggleHaptics = viewModel::toggleHaptics,
            onSelectLanguage = viewModel::setLanguage,
            onSelectLevel = viewModel::selectLevel,
            onMainMenuClick = viewModel::returnToMainMenu,
            onDismissHeroDialogue = viewModel::dismissHeroDialogue,
            onDismissTutorialTip = viewModel::dismissTutorialTip,
            onVictoryDialogShown = viewModel::onVictoryDialogShown,
            onHeroUnlockWindowShown = viewModel::onHeroUnlockWindowShown
        )
                }
            }
        }
    }
}
}
