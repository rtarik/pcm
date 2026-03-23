package io.github.rtarik.pcm

import androidx.compose.ui.window.ComposeUIViewController
import io.github.rtarik.pcm.data.PaletteRepository
import io.github.rtarik.pcm.data.TubeRepository
import io.github.rtarik.pcm.platform.currentTimeMillis
import io.github.rtarik.pcm.ui.ads.RewardedAdManager
import io.github.rtarik.pcm.ui.billing.StoreKitHelper
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

fun MainViewController(): platform.UIKit.UIViewController {
    PaletteRepository.init()
    TubeRepository.init()
    TubeRepository.grantDailyTubesIfNeeded(currentTimeMillis() / 86_400_000L)

    // Check StoreKit entitlement (e.g. reinstall) then load ads only if not pro.
    MainScope().launch {
        StoreKitHelper.checkAndRestoreEntitlement()
        if (!TubeRepository.isPro) {
            RewardedAdManager.load()
        }
    }

    return ComposeUIViewController { App() }
}
