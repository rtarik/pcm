package io.github.rtarik.pcm.ui.ads

/**
 * Loads and shows a rewarded video ad.
 *
 * Each platform provides its own implementation:
 * - Android → Google Mobile Ads `RewardedAd`
 * - iOS     → `GADRewardedAd` via a Swift helper
 *
 * Call [load] early so the ad is ready, then [show] when the user taps
 * "Watch a short video". [onRewarded] fires after the user watches the full ad.
 */
expect object RewardedAdManager {

    /** Pre-load a rewarded ad so it's ready to show instantly. */
    fun load()

    /**
     * Show the rewarded ad.
     * @param onRewarded called when the user earns the reward.
     * @param onError called if no ad is available or showing fails.
     */
    fun show(onRewarded: () -> Unit, onError: () -> Unit)
}
