package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import java.util.concurrent.atomic.AtomicBoolean

object RewardedAdManager {
    private const val TAG = "RewardedAdManager"
    private val isMobileAdsInitialized = AtomicBoolean(false)

    fun initialize(context: Context) {
        if (isMobileAdsInitialized.compareAndSet(false, true)) {
            try {
                MobileAds.initialize(context) { status ->
                    Log.d(TAG, "AdMob MobileAds initialized: $status")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize AdMob MobileAds", e)
            }
        }
    }

    /**
     * Memuat dan menampilkan Rewarded Ad AdMob.
     * Hadiah +15 energi hanya diberikan jika user menonton iklan hingga selesai (onUserEarnedReward).
     */
    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: (rewardAmount: Int) -> Unit,
        onAdFailedOrDismissed: (reason: String?) -> Unit
    ) {
        initialize(activity.applicationContext)

        val adUnitId = AdMobConfig.rewardedAdUnitId
        val adRequest = AdRequest.Builder().build()

        RewardedAd.load(
            activity,
            adUnitId,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    val msg = loadAdError.message.ifBlank { "Gagal memuat iklan rewarded (${loadAdError.code})" }
                    Log.w(TAG, "RewardedAd failed to load: $msg")
                    onAdFailedOrDismissed("Iklan belum tersedia saat ini: $msg")
                }

                override fun onAdLoaded(rewardedAd: RewardedAd) {
                    var hasEarnedReward = false

                    rewardedAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            if (!hasEarnedReward) {
                                onAdFailedOrDismissed("Iklan ditutup sebelum selesai ditonton. Tonton penuh untuk mendapatkan +15 energi.")
                            }
                        }

                        override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                            Log.e(TAG, "Failed to show rewarded ad: ${adError.message}")
                            onAdFailedOrDismissed("Gagal menampilkan iklan: ${adError.message}")
                        }

                        override fun onAdShowedFullScreenContent() {
                            Log.d(TAG, "Rewarded ad opened fullscreen")
                        }
                    }

                    rewardedAd.show(activity) { rewardItem ->
                        hasEarnedReward = true
                        val amount = if (rewardItem.amount > 0) rewardItem.amount else AdMobConfig.REWARDED_ENERGY_REWARD
                        Log.d(TAG, "User earned reward: $amount")
                        onRewardEarned(amount)
                    }
                }
            }
        )
    }
}
