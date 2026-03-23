package io.github.rtarik.pcm.ui.ads

/**
 * iOS rewarded-ad implementation.
 *
 * Delegates to [RewardedAdHelper] which is set from Swift at startup,
 * wrapping the GADRewardedAd API.
 */
actual object RewardedAdManager {

    actual fun load() {
        RewardedAdHelper.load()
    }

    actual fun show(onRewarded: () -> Unit, onError: () -> Unit) {
        RewardedAdHelper.show(onRewarded, onError)
    }
}

/**
 * Bridge between Kotlin and Swift for rewarded ads.
 *
 * Swift registers the callbacks at startup via [setDelegate].
 */
object RewardedAdHelper {

    private var loadFn: (() -> Unit)? = null
    private var showFn: ((onRewarded: () -> Unit, onError: () -> Unit) -> Unit)? = null

    /** Called from Swift to register the load/show functions. */
    fun setDelegate(
        load: () -> Unit,
        show: (onRewarded: () -> Unit, onError: () -> Unit) -> Unit,
    ) {
        loadFn = load
        showFn = show
    }

    fun load() {
        loadFn?.invoke()
    }

    fun show(onRewarded: () -> Unit, onError: () -> Unit) {
        showFn?.invoke(onRewarded, onError) ?: onError()
    }
}
