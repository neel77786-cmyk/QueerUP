package com.neel.UpQueer.ads

import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.neel.UpQueer.BuildConfig

/**
 * Frequency-capped Interstitial Ad helper for chat messaging.
 * - Triggers after every 4 messages sent in chat.
 * - Max 2 interstitials per 1 hour.
 * - Max 2 interstitials per user in 24 hours.
 * - Uses Google's official test unit ID in debug builds and production ID in release builds.
 */
object InterstitialAdHelper {

    private const val TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    private const val PROD_INTERSTITIAL_UNIT_ID = "ca-app-pub-3724761765386923/6185204040"

    private const val PREF_PREFIX = "queerup_interstitial_caps_"
    private const val KEY_SENT_COUNT = "sent_msg_count"
    private const val KEY_TIMESTAMPS = "shown_timestamps_csv"

    private const val MESSAGES_BEFORE_AD = 4
    private const val MAX_ADS_PER_HOUR = 2
    private const val MAX_ADS_PER_24H = 2
    private const val ONE_HOUR_MS = 60L * 60L * 1000L
    private const val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L

    private var loadedInterstitial: InterstitialAd? = null
    private var isLoading = false

    fun interstitialUnitId(): String =
        if (BuildConfig.DEBUG) TEST_INTERSTITIAL_UNIT_ID else PROD_INTERSTITIAL_UNIT_ID

    private fun prefs(context: Context, userId: String) =
        context.applicationContext.getSharedPreferences("$PREF_PREFIX$userId", Context.MODE_PRIVATE)

    private fun readRecentTimestamps(context: Context, userId: String, nowMs: Long): List<Long> {
        val raw = prefs(context, userId).getString(KEY_TIMESTAMPS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
            .mapNotNull { it.toLongOrNull() }
            .filter { nowMs - it in 0 until TWENTY_FOUR_HOURS_MS }
    }

    private fun saveTimestamps(context: Context, userId: String, timestamps: List<Long>) {
        prefs(context, userId).edit()
            .putString(KEY_TIMESTAMPS, timestamps.joinToString(","))
            .apply()
    }

    fun canShowInterstitial(context: Context, userId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val recent24h = readRecentTimestamps(context, userId, nowMs)
        if (recent24h.size >= MAX_ADS_PER_24H) return false
        val recent1h = recent24h.count { nowMs - it < ONE_HOUR_MS }
        return recent1h < MAX_ADS_PER_HOUR
    }

    fun preloadIfEligible(context: Context, userId: String) {
        if (userId.isBlank()) return
        if (loadedInterstitial != null || isLoading) return
        if (!canShowInterstitial(context, userId)) return

        isLoading = true
        val appContext = context.applicationContext
        InterstitialAd.load(
            appContext,
            interstitialUnitId(),
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    isLoading = false
                    loadedInterstitial = ad
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    isLoading = false
                    loadedInterstitial = null
                }
            }
        )
    }

    fun onUserSentChatMessage(context: Context, userId: String) {
        if (userId.isBlank()) return
        val nowMs = System.currentTimeMillis()
        if (!canShowInterstitial(context, userId, nowMs)) {
            return
        }

        val p = prefs(context, userId)
        val nextCount = p.getInt(KEY_SENT_COUNT, 0) + 1
        if (nextCount < MESSAGES_BEFORE_AD) {
            p.edit().putInt(KEY_SENT_COUNT, nextCount).apply()
            if (nextCount >= 2) {
                preloadIfEligible(context, userId)
            }
            return
        }

        val ad = loadedInterstitial
        val activity = context.findActivity()
        if (ad == null || activity == null) {
            p.edit().putInt(KEY_SENT_COUNT, nextCount).apply()
            preloadIfEligible(context, userId)
            return
        }

        // Reset counter and record timestamp before showing to enforce strict capping
        loadedInterstitial = null
        p.edit().putInt(KEY_SENT_COUNT, 0).apply()
        val updated = readRecentTimestamps(context, userId, nowMs) + nowMs
        saveTimestamps(context, userId, updated)

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadIfEligible(context, userId)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                preloadIfEligible(context, userId)
            }
        }
        ad.show(activity)
    }
}
