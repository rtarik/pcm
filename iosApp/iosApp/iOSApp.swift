import GoogleMobileAds
import StoreKit
import SwiftUI
import ComposeApp

@main
struct iOSApp: App {

    init() {
        // Register the StoreKit delegate for in-app purchases.
        // Done first so the entitlement check can suppress ad loading.
        if #available(iOS 15.0, *) {
            let store = StoreKitManager.shared
            store.start()

            StoreKitHelper.shared.setDelegate(
                purchase: { onSuccess, onError in
                    store.purchase(
                        onSuccess: { _ = onSuccess() },
                        onError: { _ = onError() }
                    )
                },
                restore: { onSuccess, onError in
                    store.restore(
                        onSuccess: { _ = onSuccess() },
                        onError: { _ = onError() }
                    )
                }
            )
        }

        // Initialize Google Mobile Ads SDK.
        MobileAds.shared.start()

        // Register the banner-ad factory so Compose can embed ads.
        let adUnitID = AdConfig_iosKt.BannerAdUnitId
        BannerAdViewControllerProvider.shared.setFactory {
            BannerAdViewController(adUnitID: adUnitID)
        }

        // Register the rewarded-ad delegate (always register so the bridge exists).
        // Preloading is deferred to MainViewController after TubeRepository.init().
        let coordinator = RewardedAdCoordinator.shared
        RewardedAdHelper.shared.setDelegate(
            load: { coordinator.load() },
            show: { onRewarded, onError in
                coordinator.show(
                    onRewarded: { _ = onRewarded() },
                    onError: { _ = onError() }
                )
            }
        )
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
