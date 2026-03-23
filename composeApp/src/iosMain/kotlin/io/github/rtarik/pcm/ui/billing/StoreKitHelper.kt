package io.github.rtarik.pcm.ui.billing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.rtarik.pcm.data.TubeRepository
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Bridge between Kotlin and Swift for StoreKit in-app purchases.
 *
 * Swift registers the callbacks at startup via [setDelegate], following
 * the same pattern as [io.github.rtarik.pcm.ui.ads.RewardedAdHelper].
 */
object StoreKitHelper {

    /** Localized price string from App Store (e.g. "$2.99", "3,00 €"). */
    var displayPrice by mutableStateOf<String?>(null)
        private set

    /** Called from Swift once the product is fetched. */
    fun updateDisplayPrice(price: String) {
        displayPrice = price
    }

    private var purchaseFn: ((onSuccess: () -> Unit, onError: () -> Unit) -> Unit)? = null
    private var restoreFn: ((onSuccess: () -> Unit, onError: () -> Unit) -> Unit)? = null

    /** Called from Swift to register the purchase/restore functions. */
    fun setDelegate(
        purchase: (onSuccess: () -> Unit, onError: () -> Unit) -> Unit,
        restore: (onSuccess: () -> Unit, onError: () -> Unit) -> Unit,
    ) {
        purchaseFn = purchase
        restoreFn = restore
    }

    fun purchase(onSuccess: () -> Unit, onError: () -> Unit) {
        purchaseFn?.invoke(onSuccess, onError) ?: onError()
    }

    fun restore(onSuccess: () -> Unit, onError: () -> Unit) {
        restoreFn?.invoke(onSuccess, onError) ?: onError()
    }

    /**
     * Suspending check: restores the entitlement if the user owns the product
     * (e.g. after a reinstall). Call once after [TubeRepository.init].
     */
    suspend fun checkAndRestoreEntitlement() {
        if (TubeRepository.isPro) return          // already pro on disk
        if (restoreFn == null) return              // delegate not yet registered
        val restored = suspendCoroutine { cont ->
            restoreFn!!.invoke(
                { cont.resume(true) },
                { cont.resume(false) },
            )
        }
        if (restored) {
            TubeRepository.claimPro()
        }
    }
}
