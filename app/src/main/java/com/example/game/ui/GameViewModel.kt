package com.example.game.ui

import android.app.Application
import android.media.MediaPlayer
import com.example.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.analytics.AnalyticsManager
import com.example.game.audio.ArcadeSoundEngine
import com.example.game.audio.FlightAudioMode
import com.example.game.data.GameProgressRepository
import com.example.game.engine.HelixSmashEngine
import com.example.game.engine.IntroAudioTrigger
import com.example.game.engine.LevelGenerator
import com.example.game.model.AppLanguage
import com.example.game.model.AppScreen
import com.example.game.model.BarrierOccupantKind
import com.example.game.model.CrashType
import com.example.game.model.GameHudState
import com.example.game.model.GamePhase
import com.example.game.model.HeroFlightState
import com.example.game.model.HeroSkin
import com.example.game.model.HeroUnlockRules
import com.example.game.model.TutorialTipKind
import com.example.game.model.TutorialTipSpec
import com.example.game.model.WorldRenderSnapshot
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface GameHapticEvent {
    data object LightSmash : GameHapticEvent
    data object LaserSmash : GameHapticEvent
    data object HeavySuperSmash : GameHapticEvent
    data object PowerActivate : GameHapticEvent
    data object Crash : GameHapticEvent
    data object Victory : GameHapticEvent
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GameProgressRepository(application)
    private val engine = HelixSmashEngine()
    private val soundEngine = ArcadeSoundEngine(application)

    private val _hudState = MutableStateFlow(GameHudState())
    val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

    private val _hapticEvents = MutableSharedFlow<GameHapticEvent>(extraBufferCapacity = 8)
    val hapticEvents = _hapticEvents.asSharedFlow()

    // High-frequency snapshot state updated per frame without triggering HUD recompositions
    var renderSnapshot by mutableStateOf(
        WorldRenderSnapshot(palette = LevelGenerator.paletteForLevel(1))
    )
        private set

    private var hasInitializedFromStorage = false
    private var isPressingScreen = false
    private var phaseBeforeNoAdsDialog: GamePhase? = null
    private var idleReadyTimerSec = 0f
    private var introShowcaseFinished = false
    private var hasPressedThisStage = false
    private var hasQueuedStageCharTips = false
    private var hasPlayedVictorySound = false
    private val pendingTutorialTips = ArrayDeque<TutorialTipSpec>()
    private var pendingDiamondsToPersist = 0
    private var pendingCoinsToPersist = 0
    private var pendingBestScoreToPersist = 0

    companion object {
        const val NO_ADS_COIN_COST = 100
        const val MAX_POWER_TIER = 5
        private const val IDLE_HAND_HINT_DELAY_SEC = 4.5f

        fun superChargesForTier(tier: Int): Int =
            HelixSmashEngine.SUPERCHARGE_BASE_CHARGES + tier.coerceIn(0, MAX_POWER_TIER)

        fun upgradeCostForTier(tier: Int): Int =
            40 + tier.coerceIn(0, MAX_POWER_TIER - 1) * 20
    }

    init {
        AnalyticsManager.init(application)
        viewModelScope.launch {
            val stored = repository.progressFlow.first()
            hasInitializedFromStorage = true
            // Self-heal a stuck muted state (volume saved at 0 kills all sound).
            val healedVolume = if (stored.soundVolume <= 0.01f) 0.85f else stored.soundVolume
            val healedEnabled = stored.soundEnabled || stored.soundVolume <= 0.01f
            soundEngine.enabled = healedEnabled
            soundEngine.volume = healedVolume
            engine.setHeroPowerTiers(stored.heroPowerTiers)
            engine.setHeroSkin(stored.selectedHero)
            engine.loadLevel(stored.currentLevel)
            val (snap, _) = engine.step(0.016f, GamePhase.READY, false)
            renderSnapshot = snap
            _hudState.update {
                it.copy(
                    level = stored.currentLevel,
                    stageTheme = LevelGenerator.themeForLevel(stored.currentLevel),
                    backdropTheme = LevelGenerator.backdropForLevel(stored.currentLevel),
                    isStorageReady = true,
                    diamonds = stored.diamonds,
                    coins = stored.coins,
                    bestScore = stored.bestScore,
                    soundEnabled = healedEnabled,
                    soundVolume = healedVolume,
                    hapticsEnabled = stored.hapticsEnabled,
                    language = stored.language,
                    selectedHero = stored.selectedHero,
                    unlockedHeroes = stored.unlockedHeroes,
                    heroUnlockProgressPct = stored.heroUnlockProgressPct,
                    heroPowerTiers = stored.heroPowerTiers,
                    noAdsEnabled = stored.noAdsEnabled,
                    seenTutorialTips = stored.seenTutorialTips,
                    superchargeTarget = snap.superchargeTarget,
                    phase = GamePhase.READY,
                    progress = 0f,
                    showIdleHandHint = false
                )
            }
            updateMusic()
        }
    }

    private fun flushPendingRewards() {
        val d = pendingDiamondsToPersist
        val c = pendingCoinsToPersist
        val b = pendingBestScoreToPersist
        if (d == 0 && c == 0 && b == 0) return
        pendingDiamondsToPersist = 0
        pendingCoinsToPersist = 0
        pendingBestScoreToPersist = 0
        viewModelScope.launch {
            repository.addRewardsAndBestScore(
                diamondsToAdd = d,
                coinsToAdd = c,
                score = b
            )
        }
    }

    fun onFrameTick(dtSeconds: Float) {
        // Music pause/resume only on phase change, not every frame.
        val phaseNow = _hudState.value.phase
        if (phaseNow != lastMusicPhase) {
            lastMusicPhase = phaseNow
            updateMusic()
        }
        if (!hasInitializedFromStorage) return
        val currentHud = _hudState.value
        if (currentHud.appScreen != AppScreen.GAME || currentHud.showNoAdsDialog || currentHud.showSettingsDialog || currentHud.activeTutorialTip != null) {
            soundEngine.setFlightMode(FlightAudioMode.NONE)
            return
        }
        val (snap, events) = engine.step(dtSeconds, currentHud.phase, isPressingScreen)
        renderSnapshot = snap

        val desiredFlightMode = if (
            currentHud.phase == GamePhase.PLAYING &&
            !events.crashed &&
            !events.levelCompleted &&
            snap.crashType == CrashType.NONE &&
            isPressingScreen
        ) {
            when (snap.heroPose.flightState) {
                HeroFlightState.SMASH_COMBO -> FlightAudioMode.SUPER_DIVE
                HeroFlightState.HIGH_SPEED_DIVING, HeroFlightState.IMPACT -> FlightAudioMode.NORMAL_DIVE
                else -> FlightAudioMode.NONE
            }
        } else {
            FlightAudioMode.NONE
        }
        soundEngine.setFlightMode(desiredFlightMode)

        if (currentHud.phase == GamePhase.READY) {
            when (events.introAudioTrigger) {
                IntroAudioTrigger.VILLAIN_LAUGH -> playVoiceClip(R.raw.villain_laugh)
                IntroAudioTrigger.CIVILIAN_CRY -> {
                    val rescueKind = snap.rings.lastOrNull()?.villains
                        ?.firstOrNull { it.kind.isRescueTarget }?.kind
                    when (rescueKind) {
                        BarrierOccupantKind.RESCUE_KITTEN -> {
                            meowToggle = !meowToggle
                            playVoiceClip(if (meowToggle) R.raw.cat_meow_1 else R.raw.cat_meow_2)
                        }
                        BarrierOccupantKind.RESCUE_PET -> playVoiceClip(R.raw.dog_whine)
                        else -> playVoiceClip(R.raw.civilian_help)
                    }
                }
                IntroAudioTrigger.NONE -> Unit
            }
            if (events.heroIntroCallout) {
                introShowcaseFinished = true
                if (!currentHud.showHeroDialogue) {
                    soundEngine.playHeroCallout()
                    _hudState.update { it.copy(showHeroDialogue = true) }
                }
                if (currentHud.level > 1 && !hasQueuedStageCharTips) {
                    hasQueuedStageCharTips = true
                    enqueueFirstTimeStageCharacterTips(snap.rings)
                }
            }
            if (currentHud.level == 1) {
                if (introShowcaseFinished && !currentHud.showIdleHandHint && !hasPressedThisStage) {
                    _hudState.update { it.copy(showIdleHandHint = true) }
                }
            } else if (introShowcaseFinished && snap.heroPose.hypeProgress <= 0f && !currentHud.showIdleHandHint && _hudState.value.activeTutorialTip == null) {
                idleReadyTimerSec += dtSeconds
                if (idleReadyTimerSec >= IDLE_HAND_HINT_DELAY_SEC) {
                    _hudState.update { it.copy(showIdleHandHint = true) }
                }
            }
        }

        if (currentHud.phase == GamePhase.PLAYING) {
            if (events.coinsCollected > 0 && !events.levelCompleted) {
                soundEngine.playCoinPickup()
            }
            if (events.laserSmashed) {
                soundEngine.playLaserBlast()
                if (currentHud.hapticsEnabled) _hapticEvents.tryEmit(GameHapticEvent.LaserSmash)
            } else if (events.smashedSuper) {
                soundEngine.playSmash(isSuper = true)
                if (currentHud.hapticsEnabled) _hapticEvents.tryEmit(GameHapticEvent.HeavySuperSmash)
            } else if (events.superAbilityTriggered) {
                soundEngine.playComboPowerUp()
                if (currentHud.hapticsEnabled) _hapticEvents.tryEmit(GameHapticEvent.PowerActivate)
            } else if (events.smashedBreakable) {
                soundEngine.playSmash(isSuper = false)
                if (currentHud.hapticsEnabled) _hapticEvents.tryEmit(GameHapticEvent.LightSmash)
            } else if (events.passedGap) {
                soundEngine.playWhoosh()
            }

            if (events.finalBlow) {
                soundEngine.playFinalBlow()
                playVoiceClip(R.raw.children_yay)
            }
            if (events.rescueHit) {
                soundEngine.playFinalBlow()
                playVoiceClip(R.raw.children_yay)
                viewModelScope.launch {
                    kotlinx.coroutines.delay(400L)
                    soundEngine.playRescue()
                }
            }

            if (events.activatedSuperCombo) {
                soundEngine.playComboPowerUp()
                if (currentHud.hapticsEnabled) _hapticEvents.tryEmit(GameHapticEvent.PowerActivate)
                maybeShowTutorialTip(
                    TutorialTipSpec(
                        id = "superpower",
                        kind = TutorialTipKind.SUPERPOWER
                    )
                )
            }

            if (events.crashStarted) {
                isPressingScreen = false
                soundEngine.setFlightMode(FlightAudioMode.NONE)
                soundEngine.playCrash()
                if (currentHud.hapticsEnabled) _hapticEvents.tryEmit(GameHapticEvent.Crash)
            }

            if (events.crashed) {
                isPressingScreen = false
                val finalScore = currentHud.score + events.scoreDelta
                val finalDiamonds = currentHud.diamonds + events.diamondsDelta
                val finalCoins = currentHud.coins + events.coinsDelta
                val newBest = maxOf(currentHud.bestScore, finalScore)
                AnalyticsManager.logLevelEnd(currentHud.level, success = false, score = finalScore)
                _hudState.update {
                    it.copy(
                        phase = GamePhase.CRASHED,
                        crashedByBoss = events.crashedByBoss,
                        score = finalScore,
                        bestScore = newBest,
                        diamonds = finalDiamonds,
                        coins = finalCoins,
                        levelDiamondsEarned = it.levelDiamondsEarned + events.diamondsDelta,
                        levelCoinsEarned = it.levelCoinsEarned + events.coinsDelta,
                        progress = events.progress,
                        combo = events.combo,
                        superchargeFraction = 0f,
                        superchargeRemaining = 0,
                        isSupercharged = false,
                        flightState = snap.heroPose.flightState
                    )
                }
                val diamondsBatch = pendingDiamondsToPersist + events.diamondsDelta
                val coinsBatch = pendingCoinsToPersist + events.coinsDelta
                val bestBatch = maxOf(pendingBestScoreToPersist, finalScore)
                pendingDiamondsToPersist = 0
                pendingCoinsToPersist = 0
                pendingBestScoreToPersist = 0
                viewModelScope.launch {
                    repository.addRewardsAndBestScore(
                        diamondsToAdd = diamondsBatch,
                        coinsToAdd = coinsBatch,
                        score = bestBatch
                    )
                }
                return
            }

            if (events.levelCompleted) {
                isPressingScreen = false
                soundEngine.setFlightMode(FlightAudioMode.NONE)
                val finalScore = currentHud.score + events.scoreDelta
                val earnedDiamonds = currentHud.levelDiamondsEarned + events.diamondsDelta
                val earnedCoins = currentHud.levelCoinsEarned + events.coinsDelta
                val totalDiamonds = currentHud.diamonds + events.diamondsDelta
                val totalCoins = currentHud.coins + events.coinsDelta
                val newBest = maxOf(currentHud.bestScore, finalScore)
                val clearedLevel = currentHud.level
                AnalyticsManager.logLevelEnd(clearedLevel, success = true, score = finalScore)
                val unlockResult = HeroUnlockRules.advanceAfterWin(
                    currentUnlocked = currentHud.unlockedHeroes,
                    currentProgressPct = currentHud.heroUnlockProgressPct
                )
                val diamondsBatch = pendingDiamondsToPersist + events.diamondsDelta
                val coinsBatch = pendingCoinsToPersist + events.coinsDelta
                val bestBatch = maxOf(pendingBestScoreToPersist, finalScore)
                pendingDiamondsToPersist = 0
                pendingCoinsToPersist = 0
                pendingBestScoreToPersist = 0
                _hudState.update {
                    it.copy(
                        phase = GamePhase.LEVEL_COMPLETE,
                        score = finalScore,
                        bestScore = newBest,
                        diamonds = totalDiamonds,
                        coins = totalCoins,
                        levelDiamondsEarned = earnedDiamonds,
                        levelCoinsEarned = earnedCoins,
                        progress = 1f,
                        combo = events.combo,
                        superchargeFraction = 0f,
                        superchargeRemaining = 0,
                        isSupercharged = false,
                        flightState = snap.heroPose.flightState,
                        unlockedHeroes = unlockResult.updatedUnlocked,
                        heroUnlockProgressPct = unlockResult.storedProgressPct,
                        lastWinUnlockTarget = unlockResult.targetHero,
                        lastWinPrevUnlockPct = unlockResult.previousPct,
                        lastWinNewUnlockPct = unlockResult.newPct,
                        lastWinUnlockedNewHero = unlockResult.unlockedNewHero
                    )
                }
                viewModelScope.launch {
                    repository.saveLevelComplete(
                        nextLevel = clearedLevel + 1,
                        diamondsToAdd = diamondsBatch,
                        coinsToAdd = coinsBatch,
                        score = bestBatch,
                        unlockedHeroes = unlockResult.updatedUnlocked,
                        heroUnlockProgressPct = unlockResult.storedProgressPct
                    )
                }
                return
            }

            // Normal per-frame HUD sync only when values meaningfully change
            val newScore = currentHud.score + events.scoreDelta
            val newDiamonds = currentHud.diamonds + events.diamondsDelta
            val newCoins = currentHud.coins + events.coinsDelta
            val newEarnedDiamonds = currentHud.levelDiamondsEarned + events.diamondsDelta
            val newEarnedCoins = currentHud.levelCoinsEarned + events.coinsDelta
            val progressChanged = kotlin.math.abs(events.progress - currentHud.progress) >= 0.008f
            val superFractionChanged = kotlin.math.abs(events.superchargeFraction - currentHud.superchargeFraction) >= 0.015f
            if (events.scoreDelta != 0 ||
                events.diamondsDelta != 0 ||
                events.coinsDelta != 0 ||
                events.combo != currentHud.combo ||
                events.superchargeTarget != currentHud.superchargeTarget ||
                events.superchargeRemaining != currentHud.superchargeRemaining ||
                events.superchargeMax != currentHud.superchargeMax ||
                events.isSupercharged != currentHud.isSupercharged ||
                superFractionChanged ||
                snap.heroPose.flightState != currentHud.flightState ||
                progressChanged
            ) {
                if (events.diamondsDelta > 0 || events.coinsDelta > 0) {
                    pendingDiamondsToPersist += events.diamondsDelta
                    pendingCoinsToPersist += events.coinsDelta
                    if (newScore > pendingBestScoreToPersist) {
                        pendingBestScoreToPersist = newScore
                    }
                }
                _hudState.update {
                    it.copy(
                        score = newScore,
                        bestScore = maxOf(it.bestScore, newScore),
                        diamonds = newDiamonds,
                        coins = newCoins,
                        levelDiamondsEarned = newEarnedDiamonds,
                        levelCoinsEarned = newEarnedCoins,
                        progress = events.progress,
                        combo = events.combo,
                        superchargeTarget = events.superchargeTarget,
                        superchargeFraction = events.superchargeFraction,
                        superchargeRemaining = events.superchargeRemaining,
                        superchargeMax = events.superchargeMax,
                        isSupercharged = events.isSupercharged,
                        flightState = snap.heroPose.flightState
                    )
                }
            }
        }
    }

    fun setPressing(pressing: Boolean) {
        if (_hudState.value.activeTutorialTip != null) {
            isPressingScreen = false
            return
        }
        val wasPressing = isPressingScreen
        isPressingScreen = pressing
        if (pressing) {
            hasPressedThisStage = true
            idleReadyTimerSec = 0f
            val currentPhase = _hudState.value.phase
            if (currentPhase == GamePhase.READY) {
                engine.skipIntroToHero()
                _hudState.update {
                    it.copy(
                        phase = GamePhase.PLAYING,
                        showDragHint = false,
                        showIdleHandHint = false,
                        showHeroDialogue = false
                    )
                }
            } else if (currentPhase == GamePhase.PLAYING && (_hudState.value.showDragHint || _hudState.value.showIdleHandHint)) {
                _hudState.update {
                    it.copy(
                        showDragHint = false,
                        showIdleHandHint = false,
                        showHeroDialogue = false
                    )
                }
            }
        } else if (wasPressing && hasPressedThisStage && _hudState.value.phase == GamePhase.PLAYING && renderSnapshot.crashType == CrashType.NONE) {
            maybeShowTutorialTip(
                TutorialTipSpec(
                    id = "flight_hover",
                    kind = TutorialTipKind.FLIGHT_HOVER
                )
            )
        }
    }

    fun onHorizontalDrag(deltaXPx: Float, viewportWidthPx: Float) {
        if (_hudState.value.activeTutorialTip != null) return
        val currentPhase = _hudState.value.phase
        if (currentPhase == GamePhase.READY) {
            hasPressedThisStage = true
            idleReadyTimerSec = 0f
            engine.skipIntroToHero()
            _hudState.update {
                it.copy(
                    phase = GamePhase.PLAYING,
                    showDragHint = false,
                    showIdleHandHint = false,
                    showHeroDialogue = false
                )
            }
        } else if (currentPhase == GamePhase.PLAYING && (_hudState.value.showDragHint || _hudState.value.showIdleHandHint)) {
            idleReadyTimerSec = 0f
            _hudState.update {
                it.copy(
                    showDragHint = false,
                    showIdleHandHint = false,
                    showHeroDialogue = false
                )
            }
        }
        if (currentPhase == GamePhase.READY || currentPhase == GamePhase.PLAYING) {
            engine.onHorizontalDrag(deltaXPx, viewportWidthPx)
        }
    }

    fun startDiveIfReady() {
        if (_hudState.value.activeTutorialTip != null) return
        if (_hudState.value.phase == GamePhase.READY) {
            hasPressedThisStage = true
            idleReadyTimerSec = 0f
            engine.skipIntroToHero()
            _hudState.update {
                it.copy(
                    phase = GamePhase.PLAYING,
                    showDragHint = false,
                    showIdleHandHint = false,
                    showHeroDialogue = false
                )
            }
        }
    }

    fun dismissHeroDialogue() {
        if (_hudState.value.showHeroDialogue) {
            _hudState.update { it.copy(showHeroDialogue = false) }
        }
    }

    fun dismissTutorialTip() {
        val active = _hudState.value.activeTutorialTip ?: return
        isPressingScreen = false
        idleReadyTimerSec = 0f
        val updatedSeen = _hudState.value.seenTutorialTips + active.id
        val nextTip = pendingTutorialTips.removeFirstOrNull()
        _hudState.update {
            it.copy(
                seenTutorialTips = updatedSeen,
                activeTutorialTip = nextTip
            )
        }
        viewModelScope.launch {
            repository.markTutorialTipSeen(active.id)
        }
    }

    private fun enqueueFirstTimeStageCharacterTips(rings: List<com.example.game.model.PlatformRing>) {
        val seen = _hudState.value.seenTutorialTips
        val finishOccupants = rings.lastOrNull()?.villains.orEmpty()
        val rescueTarget = finishOccupants.firstOrNull { it.kind.isRescueTarget }
        if (rescueTarget != null) {
            val civId = "category_rescue_target"
            if (civId !in seen && pendingTutorialTips.none { it.id == civId }) {
                pendingTutorialTips.addLast(
                    TutorialTipSpec(
                        id = civId,
                        kind = TutorialTipKind.CIVILIAN_INTRO,
                        occupantKind = rescueTarget.kind
                    )
                )
            }
        }
        val firstVillainKind: BarrierOccupantKind? = rings.dropLast(1)
            .flatMap { it.villains }
            .firstOrNull { !it.kind.isRescueTarget && !it.isBoss }
            ?.kind
        if (firstVillainKind != null) {
            val vilId = "category_villain"
            if (vilId !in seen && pendingTutorialTips.none { it.id == vilId }) {
                pendingTutorialTips.addLast(
                    TutorialTipSpec(
                        id = vilId,
                        kind = TutorialTipKind.VILLAIN_INTRO,
                        occupantKind = firstVillainKind
                    )
                )
            }
        }
        if (_hudState.value.activeTutorialTip == null && pendingTutorialTips.isNotEmpty()) {
            isPressingScreen = false
            soundEngine.setFlightMode(FlightAudioMode.NONE)
            _hudState.update { it.copy(activeTutorialTip = pendingTutorialTips.removeFirst()) }
        }
    }

    private fun maybeShowTutorialTip(tip: TutorialTipSpec) {
        val hud = _hudState.value
        if (tip.id in hud.seenTutorialTips) return
        if (hud.activeTutorialTip?.id == tip.id) return
        if (pendingTutorialTips.any { it.id == tip.id }) return
        if (hud.activeTutorialTip == null) {
            isPressingScreen = false
            soundEngine.setFlightMode(FlightAudioMode.NONE)
            _hudState.update { it.copy(activeTutorialTip = tip) }
        } else {
            pendingTutorialTips.addLast(tip)
        }
    }

    private fun resetStageHintFlags(forLevel: Int) {
        idleReadyTimerSec = 0f
        introShowcaseFinished = false
        hasPressedThisStage = false
        hasQueuedStageCharTips = false
        hasPlayedVictorySound = false
        pendingTutorialTips.clear()
    }

    fun onHeroUnlockWindowShown() {
        playVoiceClip(R.raw.intro_arrow)
    }

    fun onVictoryDialogShown() {
        val current = _hudState.value
        if (current.phase != GamePhase.LEVEL_COMPLETE || hasPlayedVictorySound) return
        hasPlayedVictorySound = true
        soundEngine.setFlightMode(FlightAudioMode.NONE)
        if (current.lastWinNewUnlockPct > current.lastWinPrevUnlockPct) {
            viewModelScope.launch {
                kotlinx.coroutines.delay(160L)
                playVoiceClip(R.raw.unlock_rise)
            }
        }
        if (current.hapticsEnabled) _hapticEvents.tryEmit(GameHapticEvent.Victory)
    }

    fun togglePause() {
        isPressingScreen = false
        soundEngine.setFlightMode(FlightAudioMode.NONE)
        flushPendingRewards()
        _hudState.update { state ->
            when (state.phase) {
                GamePhase.PLAYING -> state.copy(phase = GamePhase.PAUSED)
                GamePhase.PAUSED -> state.copy(phase = GamePhase.PLAYING)
                GamePhase.READY -> state.copy(phase = GamePhase.PAUSED)
                else -> state
            }
        }
    }

    fun retryLevel() {
        AnalyticsManager.logLevelStart(_hudState.value.level)
        isPressingScreen = false
        soundEngine.setFlightMode(FlightAudioMode.NONE)
        flushPendingRewards()
        val lvl = _hudState.value.level
        resetStageHintFlags(lvl)
        engine.loadLevel(lvl)
        val (snap, _) = engine.step(0.016f, GamePhase.READY, false)
        engine.startIntroShowcase()
        renderSnapshot = snap
        _hudState.update {
            it.copy(
                stageTheme = LevelGenerator.themeForLevel(lvl),
                score = 0,
                levelDiamondsEarned = 0,
                levelCoinsEarned = 0,
                progress = 0f,
                combo = 0,
                superchargeTarget = snap.superchargeTarget,
                superchargeFraction = 0f,
                superchargeRemaining = 0,
                isSupercharged = false,
                phase = GamePhase.READY,
                crashedByBoss = false,
                showDragHint = true,
                showIdleHandHint = false,
                activeTutorialTip = null,
                showHeroDialogue = false
            )
        }
    }

    fun grantRewardCoins(amount: Int = 100) {
        _hudState.update { it.copy(coins = it.coins + amount) }
        viewModelScope.launch { repository.addRewardsAndBestScore(0, amount, _hudState.value.score) }
    }

    fun nextLevel() {
        AnalyticsManager.logLevelStart(_hudState.value.level + 1)
        isPressingScreen = false
        soundEngine.setFlightMode(FlightAudioMode.NONE)
        val nextLvl = _hudState.value.level + 1
        resetStageHintFlags(nextLvl)
        engine.loadLevel(nextLvl)
        val (snap, _) = engine.step(0.016f, GamePhase.READY, false)
        engine.startIntroShowcase()
        renderSnapshot = snap
        _hudState.update {
            it.copy(
                level = nextLvl,
                stageTheme = LevelGenerator.themeForLevel(nextLvl),
                backdropTheme = LevelGenerator.backdropForLevel(nextLvl),
                appScreen = AppScreen.GAME,
                levelDiamondsEarned = 0,
                levelCoinsEarned = 0,
                progress = 0f,
                combo = 0,
                superchargeTarget = snap.superchargeTarget,
                superchargeFraction = 0f,
                superchargeRemaining = 0,
                isSupercharged = false,
                phase = GamePhase.READY,
                crashedByBoss = false,
                showDragHint = true,
                showIdleHandHint = false,
                activeTutorialTip = null,
                showHeroDialogue = false
            )
        }
    }

    fun selectLevel(targetLevel: Int) {
        isPressingScreen = false
        flushPendingRewards()
        val safeLevel = targetLevel.coerceAtLeast(1)
        resetStageHintFlags(safeLevel)
        engine.loadLevel(safeLevel)
        viewModelScope.launch {
            repository.setCurrentLevel(safeLevel)
        }
        val (snap, _) = engine.step(0.016f, GamePhase.READY, false)
        engine.startIntroShowcase()
        renderSnapshot = snap
        _hudState.update {
            it.copy(
                level = safeLevel,
                stageTheme = LevelGenerator.themeForLevel(safeLevel),
                backdropTheme = LevelGenerator.backdropForLevel(safeLevel),
                score = 0,
                levelDiamondsEarned = 0,
                levelCoinsEarned = 0,
                progress = 0f,
                combo = 0,
                superchargeTarget = snap.superchargeTarget,
                superchargeFraction = 0f,
                superchargeRemaining = 0,
                isSupercharged = false,
                phase = GamePhase.READY,
                crashedByBoss = false,
                showDragHint = true,
                showIdleHandHint = false,
                activeTutorialTip = null,
                showHeroDialogue = false
            )
        }
    }

    fun finishStartupLoading() {
        _hudState.update {
            if (it.appScreen == AppScreen.LOADING) {
                it.copy(appScreen = AppScreen.MENU)
            } else {
                it
            }
        }
    }

    fun launchStageFromMenu() {
        AnalyticsManager.logLevelStart(_hudState.value.level)
        viewModelScope.launch { kotlinx.coroutines.delay(60L); updateMusic() }
        isPressingScreen = false
        soundEngine.setFlightMode(FlightAudioMode.NONE)
        val lvl = _hudState.value.level
        resetStageHintFlags(lvl)
        engine.loadLevel(lvl)
        val (snap, _) = engine.step(0.016f, GamePhase.READY, false)
        renderSnapshot = snap
        _hudState.update {
            it.copy(
                appScreen = AppScreen.STAGE_LOADING,
                stageTheme = LevelGenerator.themeForLevel(lvl),
                backdropTheme = LevelGenerator.backdropForLevel(lvl),
                score = 0,
                levelDiamondsEarned = 0,
                levelCoinsEarned = 0,
                progress = 0f,
                combo = 0,
                superchargeTarget = snap.superchargeTarget,
                superchargeFraction = 0f,
                superchargeRemaining = 0,
                isSupercharged = false,
                phase = GamePhase.READY,
                crashedByBoss = false,
                showDragHint = true,
                showIdleHandHint = false,
                activeTutorialTip = null,
                showHeroDialogue = false
            )
        }
    }

    fun finishStageLoading() {
        engine.startIntroShowcase()
        _hudState.update {
            if (it.appScreen == AppScreen.STAGE_LOADING) {
                it.copy(
                    appScreen = AppScreen.GAME,
                    phase = GamePhase.READY,
                    showHeroDialogue = false,
                    showIdleHandHint = false,
                    activeTutorialTip = null
                )
            } else {
                it
            }
        }
    }

    fun returnToMainMenu() {
        isPressingScreen = false
        soundEngine.setFlightMode(FlightAudioMode.NONE)
        flushPendingRewards()
        val lvl = _hudState.value.level
        resetStageHintFlags(lvl)
        engine.loadLevel(lvl)
        val (snap, _) = engine.step(0.016f, GamePhase.READY, false)
        renderSnapshot = snap
        _hudState.update {
            it.copy(
                appScreen = AppScreen.MENU,
                stageTheme = LevelGenerator.themeForLevel(lvl),
                backdropTheme = LevelGenerator.backdropForLevel(lvl),
                score = 0,
                levelDiamondsEarned = 0,
                levelCoinsEarned = 0,
                progress = 0f,
                combo = 0,
                superchargeTarget = snap.superchargeTarget,
                superchargeFraction = 0f,
                superchargeRemaining = 0,
                isSupercharged = false,
                phase = GamePhase.READY,
                crashedByBoss = false,
                showDragHint = true,
                showIdleHandHint = false,
                activeTutorialTip = null,
                showHeroDialogue = false
            )
        }
        updateMusic()
    }

    private var musicPlayer: MediaPlayer? = null
    private var lastMusicPhase: GamePhase? = null
    private var appInBackground = false
    private var musicFadeJob: kotlinx.coroutines.Job? = null
    private var musicCurrentVolume = 0f

    // Menu music at a low level, always fading in/out gradually wherever it
    // appears or disappears. MediaPlayer.pause() keeps the position, so
    // start() resumes where it stopped.
    private fun updateMusic() {
        val hud = _hudState.value
        val shouldPlay = !appInBackground && hud.soundEnabled && (
            hud.appScreen == AppScreen.MENU ||
                hud.appScreen == AppScreen.LOADING
            )
        val targetVolume = 0.18f
        if (!shouldPlay) {
            val mp = musicPlayer ?: return
            if (!mp.isPlaying) return
            musicFadeJob?.cancel()
            musicFadeJob = viewModelScope.launch {
                val startVol = musicCurrentVolume
                val steps = 12
                for (i in 1..steps) {
                    kotlinx.coroutines.delay(50L)
                    val vol = startVol * (1f - i.toFloat() / steps)
                    musicCurrentVolume = vol
                    runCatching { mp.setVolume(vol, vol) }
                }
                runCatching { if (mp.isPlaying) mp.pause() }
                musicCurrentVolume = 0f
            }
            return
        }
        val player = musicPlayer ?: runCatching {
            MediaPlayer.create(getApplication(), R.raw.bg_music)?.apply {
                isLooping = true
                setVolume(0f, 0f)
            }
        }.getOrNull()?.also { musicPlayer = it }
        player?.let { mp ->
            musicFadeJob?.cancel()
            if (!mp.isPlaying) {
                runCatching { mp.setVolume(0f, 0f) }
                musicCurrentVolume = 0f
                runCatching { mp.start() }
            }
            musicFadeJob = viewModelScope.launch {
                val startVol = musicCurrentVolume
                val steps = 25
                for (i in 1..steps) {
                    kotlinx.coroutines.delay(80L)
                    val vol = startVol + (targetVolume - startVol) * i / steps
                    musicCurrentVolume = vol
                    runCatching { mp.setVolume(vol, vol) }
                }
                musicCurrentVolume = targetVolume
            }
        }
    }

    private fun stopMusic() {
        musicFadeJob?.cancel()
        musicPlayer?.let { player ->
            runCatching { player.stop() }
            player.release()
        }
        musicPlayer = null
        musicCurrentVolume = 0f
    }

    private val voiceClipPlayers = mutableListOf<MediaPlayer>()
    private var meowToggle = false

    private fun playVoiceClip(resId: Int) {
        if (!_hudState.value.soundEnabled) return
        runCatching {
            MediaPlayer.create(getApplication(), resId)?.apply {
                val vol = (0.9f * _hudState.value.soundVolume).coerceIn(0f, 1f)
                setVolume(vol, vol)
                setOnCompletionListener { it.release(); voiceClipPlayers.remove(it) }
                voiceClipPlayers.add(this)
                start()
            }
        }
    }

    fun onAppBackground() {
        appInBackground = true
        soundEngine.setFlightMode(FlightAudioMode.NONE)
        voiceClipPlayers.forEach { if (it.isPlaying) runCatching { it.pause() } }
        updateMusic()
    }

    fun onAppForeground() {
        appInBackground = false
        updateMusic()
    }

    fun toggleSound() {
        val newVal = !_hudState.value.soundEnabled
        soundEngine.enabled = newVal
        if (newVal) { soundEngine.ensureReady(); soundEngine.playUiClick() }
        _hudState.update { it.copy(soundEnabled = newVal) }
        updateMusic()
        viewModelScope.launch { repository.setSoundEnabled(newVal) }
    }

    fun setSoundVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        val shouldEnable = clamped > 0.01f
        soundEngine.volume = clamped
        if (shouldEnable && !_hudState.value.soundEnabled) {
            soundEngine.enabled = true
        }
        _hudState.update {
            it.copy(
                soundVolume = clamped,
                soundEnabled = shouldEnable
            )
        }
        viewModelScope.launch {
            repository.setSoundVolume(clamped)
            repository.setSoundEnabled(shouldEnable)
        }
    }

    fun toggleHaptics() {
        val newVal = !_hudState.value.hapticsEnabled
        soundEngine.playUiClick()
        _hudState.update { it.copy(hapticsEnabled = newVal) }
        viewModelScope.launch { repository.setHapticsEnabled(newVal) }
    }

    fun setLanguage(language: AppLanguage) {
        if (_hudState.value.language == language) return
        soundEngine.playUiClick()
        _hudState.update { it.copy(language = language) }
        viewModelScope.launch { repository.setLanguage(language) }
    }

    fun openSettingsDialog() {
        soundEngine.playUiClick()
        _hudState.update { it.copy(showSettingsDialog = true) }
    }

    fun dismissSettingsDialog() {
        soundEngine.playUiClick()
        _hudState.update { it.copy(showSettingsDialog = false) }
    }

    fun selectHero(hero: HeroSkin) {
        if (hero !in _hudState.value.unlockedHeroes) return
        soundEngine.playUiClick()
        engine.setHeroSkin(hero)
        _hudState.update { it.copy(selectedHero = hero) }
        viewModelScope.launch { repository.setSelectedHero(hero) }
    }

    fun purchaseHeroWithCoins(hero: HeroSkin) {
        val current = _hudState.value
        if (hero in current.unlockedHeroes) {
            selectHero(hero)
            return
        }
        val price = HeroUnlockRules.unlockPriceForHero(hero)
        if (price <= 0 || current.coins < price) return
        val wasNextTarget = HeroUnlockRules.nextLockedHero(current.unlockedHeroes) == hero
        val (updatedUnlocked, updatedProgress) = HeroUnlockRules.unlockWithCoins(
            hero = hero,
            currentUnlocked = current.unlockedHeroes,
            currentProgressPct = current.heroUnlockProgressPct
        )
        soundEngine.playComboPowerUp()
        engine.setHeroSkin(hero)
        _hudState.update { state ->
            if (hero in state.unlockedHeroes || state.coins < price) {
                state
            } else {
                state.copy(
                    coins = state.coins - price,
                    selectedHero = hero,
                    unlockedHeroes = updatedUnlocked,
                    heroUnlockProgressPct = updatedProgress
                )
            }
        }
        viewModelScope.launch {
            repository.unlockHeroWithCoins(
                hero = hero,
                coinCost = price,
                resetProgressPct = wasNextTarget
            )
        }
    }

    fun upgradeHeroPower(hero: HeroSkin) {
        val current = _hudState.value
        if (hero !in current.unlockedHeroes) return
        val currentTier = (current.heroPowerTiers[hero] ?: 0).coerceIn(0, MAX_POWER_TIER)
        if (currentTier >= MAX_POWER_TIER) return
        val cost = upgradeCostForTier(currentTier)
        if (current.coins < cost) return

        val updatedTiers = current.heroPowerTiers.toMutableMap().apply {
            this[hero] = currentTier + 1
        }
        engine.setHeroPowerTiers(updatedTiers)
        _hudState.update { state ->
            val tierNow = (state.heroPowerTiers[hero] ?: 0).coerceIn(0, MAX_POWER_TIER)
            val costNow = upgradeCostForTier(tierNow)
            if (tierNow >= MAX_POWER_TIER || state.coins < costNow) {
                state
            } else {
                val nextMap = state.heroPowerTiers.toMutableMap().apply {
                    this[hero] = tierNow + 1
                }
                state.copy(
                    coins = state.coins - costNow,
                    heroPowerTiers = nextMap
                )
            }
        }
        viewModelScope.launch {
            repository.upgradeHeroPower(hero = hero, coinCost = cost, maxTier = MAX_POWER_TIER)
        }
    }

    fun openNoAdsDialog() {
        isPressingScreen = false
        soundEngine.setFlightMode(FlightAudioMode.NONE)
        _hudState.update { state ->
            phaseBeforeNoAdsDialog = state.phase
            state.copy(
                showNoAdsDialog = true,
                phase = if (state.phase == GamePhase.PLAYING) GamePhase.PAUSED else state.phase
            )
        }
    }

    fun dismissNoAdsDialog() {
        val prevPhase = phaseBeforeNoAdsDialog
        phaseBeforeNoAdsDialog = null
        _hudState.update { state ->
            state.copy(
                showNoAdsDialog = false,
                phase = if (prevPhase == GamePhase.PLAYING && state.phase == GamePhase.PAUSED) {
                    GamePhase.PLAYING
                } else {
                    state.phase
                }
            )
        }
    }

    fun grantNoAds() {
        _hudState.update { it.copy(noAdsEnabled = true) }
        viewModelScope.launch { repository.grantNoAds() }
    }

    fun unlockNoAds() {
        val current = _hudState.value
        if (current.noAdsEnabled || current.coins < NO_ADS_COIN_COST) return
        _hudState.update { state ->
            if (state.noAdsEnabled || state.coins < NO_ADS_COIN_COST) {
                state
            } else {
                state.copy(
                    coins = state.coins - NO_ADS_COIN_COST,
                    noAdsEnabled = true
                )
            }
        }
        viewModelScope.launch {
            repository.unlockNoAds(NO_ADS_COIN_COST)
        }
    }

    override fun onCleared() {
        flushPendingRewards()
        super.onCleared()
        stopMusic()
        soundEngine.release()
    }
}
