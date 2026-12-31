package com.example.game.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * AdMob ads for Helix Smash.
 * Currently using Google's official TEST ad units so testers see the real ad
 * experience (placement, frequency, format) without invalid-traffic risk.
 * Replace the IDs below (and the APPLICATION_ID in AndroidManifest) with the
 * owner's AdMob app/ad-unit IDs to serve real ads.
 */
object AdsManager {

    /** Set true when the player unlocked No Ads; interstitials are then skipped entirely. */
    @Volatile var adsDisabled: Boolean = false
    // TODO(owner): replace with real AdMob IDs from admob.google.com
    private const val INTERSTITIAL_UNIT_ID = "ca-app-pub-5493269118342334/2689864512" // test
    private const val REWARDED_UNIT_ID = "ca-app-pub-5493269118342334/3863345388" // test

    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null
    private var levelsCompletedSinceAd = 0

    fun initialize(context: Context) {
        MobileAds.initialize(context) {
            loadInterstitial(context)
            loadRewarded(context)
        }
    }

    private fun loadInterstitial(context: Context) {
        InterstitialAd.load(
            context, INTERSTITIAL_UNIT_ID, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitialAd = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { interstitialAd = null }
            }
        )
    }

    private fun loadRewarded(context: Context) {
        RewardedAd.load(
            context, REWARDED_UNIT_ID, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { rewardedAd = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { rewardedAd = null }
            }
        )
    }

    /** Show an interstitial every 3rd level completion, then run [onDone]. */
    fun maybeShowInterstitial(activity: Activity, onDone: () -> Unit) {
        levelsCompletedSinceAd++
        val ad = interstitialAd
        if (levelsCompletedSinceAd < 3 || ad == null) {
            onDone()
            return
        }
        levelsCompletedSinceAd = 0
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadInterstitial(activity)
                onDone()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                loadInterstitial(activity)
                onDone()
            }
        }
        ad.show(activity)
    }

    /** Show the optional rewarded ad; [onReward] runs only if the reward is earned. */
    fun showRewarded(activity: Activity, onReward: () -> Unit) {
        val ad = rewardedAd
        if (ad == null) {
            loadRewarded(activity)
            return
        }
        rewardedAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { loadRewarded(activity) }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { loadRewarded(activity) }
        }
        ad.show(activity) { onReward() }
    }
}
