package com.example.game.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.model.AppLanguage
import com.example.game.model.HeroSkin
import com.example.game.model.HeroUnlockRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gameDataStore: DataStore<Preferences> by preferencesDataStore(name = "helix_smash_prefs")

data class StoredProgress(
    val currentLevel: Int = 1,
    val diamonds: Int = 120,
    val coins: Int = 0,
    val bestScore: Int = 0,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.85f,
    val hapticsEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val selectedHero: HeroSkin = HeroSkin.CLASSIC_BLUE,
    val unlockedHeroes: Set<HeroSkin> = HeroUnlockRules.defaultUnlocked,
    val heroUnlockProgressPct: Int = 0,
    val heroPowerTiers: Map<HeroSkin, Int> = HeroSkin.entries.associateWith { 0 },
    val noAdsEnabled: Boolean = false,
    val seenTutorialTips: Set<String> = emptySet()
)

class GameProgressRepository(private val context: Context) {

    private object Keys {
        val CURRENT_LEVEL = intPreferencesKey("current_level")
        val DIAMONDS = intPreferencesKey("diamonds")
        val COINS = intPreferencesKey("coins")
        val BEST_SCORE = intPreferencesKey("best_score")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val SELECTED_HERO = stringPreferencesKey("selected_hero")
        val UNLOCKED_HEROES = stringSetPreferencesKey("unlocked_heroes")
        val HERO_UNLOCK_PROGRESS_PCT = intPreferencesKey("hero_unlock_progress_pct")
        val NO_ADS_ENABLED = booleanPreferencesKey("no_ads_enabled")
        val SEEN_TUTORIAL_TIPS = stringSetPreferencesKey("seen_tutorial_tips")

        fun heroPowerTierKey(hero: HeroSkin) = intPreferencesKey("hero_power_tier_${hero.id}")
    }

    val progressFlow: Flow<StoredProgress> = context.gameDataStore.data.map { prefs ->
        val tiers = HeroSkin.entries.associateWith { hero ->
            (prefs[Keys.heroPowerTierKey(hero)] ?: 0).coerceIn(0, 5)
        }
        val selectedHero = HeroSkin.fromId(prefs[Keys.SELECTED_HERO])
        val storedUnlockedIds = prefs[Keys.UNLOCKED_HEROES]
        val unlockedHeroes = if (storedUnlockedIds.isNullOrEmpty()) {
            // Preserve an existing player's currently selected hero if upgrading from an older save
            HeroUnlockRules.defaultUnlocked + selectedHero
        } else {
            val mapped = storedUnlockedIds.mapNotNull { id ->
                HeroSkin.entries.firstOrNull { it.id == id }
            }.toSet()
            if (mapped.isEmpty()) HeroUnlockRules.defaultUnlocked else mapped + HeroSkin.CLASSIC_BLUE
        }
        val unlockProgressPct = (prefs[Keys.HERO_UNLOCK_PROGRESS_PCT] ?: 0)
            .coerceIn(0, HeroUnlockRules.MAX_PROGRESS_PCT - HeroUnlockRules.PROGRESS_PER_WIN_PCT)
        StoredProgress(
            currentLevel = (prefs[Keys.CURRENT_LEVEL] ?: 1).coerceAtLeast(1),
            diamonds = (prefs[Keys.DIAMONDS] ?: 120).coerceAtLeast(0),
            coins = (prefs[Keys.COINS] ?: 0).coerceAtLeast(0),
            bestScore = (prefs[Keys.BEST_SCORE] ?: 0).coerceAtLeast(0),
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            soundVolume = (prefs[Keys.SOUND_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            language = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE]),
            selectedHero = selectedHero,
            unlockedHeroes = unlockedHeroes,
            heroUnlockProgressPct = unlockProgressPct,
            heroPowerTiers = tiers,
            noAdsEnabled = prefs[Keys.NO_ADS_ENABLED] ?: false,
            seenTutorialTips = prefs[Keys.SEEN_TUTORIAL_TIPS] ?: emptySet()
        )
    }

    suspend fun saveLevelComplete(
        nextLevel: Int,
        diamondsToAdd: Int,
        coinsToAdd: Int,
        score: Int,
        unlockedHeroes: Set<HeroSkin>,
        heroUnlockProgressPct: Int
    ) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.CURRENT_LEVEL] = nextLevel.coerceAtLeast(1)
            val prevDiamonds = prefs[Keys.DIAMONDS] ?: 120
            prefs[Keys.DIAMONDS] = prevDiamonds + diamondsToAdd.coerceAtLeast(0)
            val prevCoins = prefs[Keys.COINS] ?: 0
            prefs[Keys.COINS] = prevCoins + coinsToAdd.coerceAtLeast(0)
            val prevBest = prefs[Keys.BEST_SCORE] ?: 0
            if (score > prevBest) {
                prefs[Keys.BEST_SCORE] = score
            }
            prefs[Keys.UNLOCKED_HEROES] = (unlockedHeroes + HeroSkin.CLASSIC_BLUE).map { it.id }.toSet()
            prefs[Keys.HERO_UNLOCK_PROGRESS_PCT] = heroUnlockProgressPct.coerceIn(0, HeroUnlockRules.MAX_PROGRESS_PCT)
        }
    }

    suspend fun addRewardsAndBestScore(diamondsToAdd: Int, coinsToAdd: Int, score: Int) {
        context.gameDataStore.edit { prefs ->
            val prevDiamonds = prefs[Keys.DIAMONDS] ?: 120
            prefs[Keys.DIAMONDS] = prevDiamonds + diamondsToAdd.coerceAtLeast(0)
            val prevCoins = prefs[Keys.COINS] ?: 0
            prefs[Keys.COINS] = prevCoins + coinsToAdd.coerceAtLeast(0)
            val prevBest = prefs[Keys.BEST_SCORE] ?: 0
            if (score > prevBest) {
                prefs[Keys.BEST_SCORE] = score
            }
        }
    }

    suspend fun setCurrentLevel(level: Int) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.CURRENT_LEVEL] = level.coerceAtLeast(1)
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun setSoundVolume(volume: Float) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.SOUND_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.code
        }
    }

    suspend fun setSelectedHero(hero: HeroSkin) {
        context.gameDataStore.edit { prefs ->
            prefs[Keys.SELECTED_HERO] = hero.id
        }
    }

    suspend fun grantNoAds() {
        context.gameDataStore.edit { prefs -> prefs[Keys.NO_ADS_ENABLED] = true }
    }

    suspend fun unlockNoAds(coinCost: Int) {
        context.gameDataStore.edit { prefs ->
            val currentCoins = (prefs[Keys.COINS] ?: 0).coerceAtLeast(0)
            if (currentCoins >= coinCost) {
                prefs[Keys.COINS] = currentCoins - coinCost
                prefs[Keys.NO_ADS_ENABLED] = true
            }
        }
    }

    suspend fun unlockHeroWithCoins(
        hero: HeroSkin,
        coinCost: Int,
        resetProgressPct: Boolean
    ) {
        context.gameDataStore.edit { prefs ->
            val currentCoins = (prefs[Keys.COINS] ?: 0).coerceAtLeast(0)
            val storedIds = prefs[Keys.UNLOCKED_HEROES] ?: setOf(HeroSkin.CLASSIC_BLUE.id)
            if (hero.id in storedIds || currentCoins < coinCost) return@edit
            prefs[Keys.COINS] = currentCoins - coinCost
            prefs[Keys.UNLOCKED_HEROES] = storedIds + HeroSkin.CLASSIC_BLUE.id + hero.id
            prefs[Keys.SELECTED_HERO] = hero.id
            if (resetProgressPct) {
                prefs[Keys.HERO_UNLOCK_PROGRESS_PCT] = 0
            }
        }
    }

    suspend fun upgradeHeroPower(hero: HeroSkin, coinCost: Int, maxTier: Int = 5) {
        context.gameDataStore.edit { prefs ->
            val key = Keys.heroPowerTierKey(hero)
            val currentTier = (prefs[key] ?: 0).coerceIn(0, maxTier)
            val currentCoins = (prefs[Keys.COINS] ?: 0).coerceAtLeast(0)
            if (currentTier < maxTier && currentCoins >= coinCost) {
                prefs[Keys.COINS] = currentCoins - coinCost
                prefs[key] = currentTier + 1
            }
        }
    }

    suspend fun markTutorialTipSeen(tipId: String) {
        context.gameDataStore.edit { prefs ->
            val existing = prefs[Keys.SEEN_TUTORIAL_TIPS] ?: emptySet()
            prefs[Keys.SEEN_TUTORIAL_TIPS] = existing + tipId
        }
    }
}
