package com.neel.UpQueer.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback
import com.neel.UpQueer.BuildConfig

/**
 * Manages loading and showing AdMob Rewarded Ads for unlocking the B&W premium theme.
 * Uses Google's official test unit ID in debug builds and the production unit ID in release builds.
 */
object RewardedAdHelper {

    private const val TEST_REWARDED_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    private const val PROD_REWARDED_UNIT_ID = "ca-app-pub-3724761765386923/7481371207"
    private const val TIMER_10S_PROD_REWARDED_UNIT_ID = "ca-app-pub-3724761765386923/3316569952"

    fun rewardedUnitId(): String =
        if (BuildConfig.DEBUG) TEST_REWARDED_UNIT_ID else PROD_REWARDED_UNIT_ID

    fun timer10sRewardedUnitId(): String =
        if (BuildConfig.DEBUG) TEST_REWARDED_UNIT_ID else TIMER_10S_PROD_REWARDED_UNIT_ID

    fun loadRewardedAd(
        context: Context,
        unitId: String = rewardedUnitId(),
        onLoaded: (RewardedAd) -> Unit,
        onFailed: (String) -> Unit
    ) {
        val request = AdRequest.Builder().build()
        RewardedAd.load(
            context,
            unitId,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    onLoaded(ad)
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    onFailed(loadAdError.message.ifBlank { "Ad failed to load" })
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        rewardedAd: RewardedAd,
        onRewardEarned: () -> Unit,
        onDismissedWithoutReward: () -> Unit,
        onFailedToShow: (String) -> Unit
    ) {
        var rewardGranted = false
        rewardedAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                if (!rewardGranted) {
                    onDismissedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                onFailedToShow(adError.message.ifBlank { "Unable to display ad" })
            }
        }
        rewardedAd.show(activity) {
            rewardGranted = true
            onRewardEarned()
        }
    }

    /**
     * Loads and shows a Rewarded Ad for 10s Secret Photos, automatically falling back
     * to RewardedInterstitialAd if the AdMob unit was created as Rewarded Interstitial.
     */
    fun loadAndShowTimer10sAd(
        activity: Activity,
        onAdReadyToShow: () -> Unit,
        onRewardEarned: () -> Unit,
        onDismissedWithoutReward: () -> Unit,
        onFailed: (String) -> Unit
    ) {
        val unitId = timer10sRewardedUnitId()
        val request = AdRequest.Builder().build()
        RewardedAd.load(
            activity,
            unitId,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    onAdReadyToShow()
                    showRewardedAd(
                        activity = activity,
                        rewardedAd = ad,
                        onRewardEarned = onRewardEarned,
                        onDismissedWithoutReward = onDismissedWithoutReward,
                        onFailedToShow = onFailed
                    )
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    val msg = loadAdError.message.ifBlank { "Ad failed to load" }
                    if (msg.contains("match format", ignoreCase = true)) {
                        RewardedInterstitialAd.load(
                            activity,
                            unitId,
                            request,
                            object : RewardedInterstitialAdLoadCallback() {
                                override fun onAdLoaded(interstitialAd: RewardedInterstitialAd) {
                                    onAdReadyToShow()
                                    var rewardGranted = false
                                    interstitialAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                                        override fun onAdDismissedFullScreenContent() {
                                            if (!rewardGranted) onDismissedWithoutReward()
                                        }

                                        override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                                            onFailed(adError.message.ifBlank { "Unable to display ad" })
                                        }
                                    }
                                    interstitialAd.show(activity) {
                                        rewardGranted = true
                                        onRewardEarned()
                                    }
                                }

                                override fun onAdFailedToLoad(err2: LoadAdError) {
                                    onFailed(err2.message.ifBlank { msg })
                                }
                            }
                        )
                    } else {
                        onFailed(msg)
                    }
                }
            }
        )
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
