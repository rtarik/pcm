package io.github.rtarik.pcm.ui.ads

import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.admanager.AdManagerAdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import io.github.rtarik.pcm.platform.AndroidContext

actual object RewardedAdManager {

    private var rewardedAd: RewardedAd? = null

    actual fun load() {
        RewardedAd.load(
            AndroidContext.appContext,
            RewardedAdUnitId,
            AdManagerAdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedAd = null
                }
            },
        )
    }

    actual fun show(onRewarded: () -> Unit, onError: () -> Unit) {
        val activity = AndroidContext.activity
        val ad = rewardedAd
        if (activity == null || ad == null) {
            onError()
            load()
            return
        }

        // Handles both clean dismissal and early exit — always clears the
        // consumed ad and pre-loads the next one so re-watching works immediately.
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                load()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewardedAd = null
                onError()
                load()
            }
        }

        ad.show(activity) {
            onRewarded()
        }
    }
}
