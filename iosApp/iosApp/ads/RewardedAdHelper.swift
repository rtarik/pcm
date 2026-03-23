import ComposeApp
import GoogleMobileAds
import UIKit

/// Manages loading and presenting a Google Mobile Ads rewarded video.
///
/// Registered into the Kotlin `RewardedAdHelper` delegate at app startup
/// so that Compose code can trigger rewarded ads without depending on UIKit.
final class RewardedAdCoordinator {

    static let shared = RewardedAdCoordinator()

    private let adUnitID: String
    private var rewardedAd: RewardedAd?
    /// Retained here so the delegate isn't released before the ad is dismissed.
    private var contentDelegate: AdContentDelegate?

    init() {
        self.adUnitID = AdConfig_iosKt.RewardedAdUnitId
    }

    // MARK: – Loading

    func load() {
        RewardedAd.load(with: adUnitID, request: Request()) { [weak self] ad, error in
            if let error = error {
                print("Rewarded ad failed to load: \(error.localizedDescription)")
                self?.rewardedAd = nil
                return
            }
            self?.rewardedAd = ad
        }
    }

    // MARK: – Showing

    func show(onRewarded: @escaping () -> Void, onError: @escaping () -> Void) {
        guard let ad = rewardedAd,
              let rootVC = Self.topViewController() else {
            onError()
            load()
            return
        }

        // Handles both early dismissal and show failure — always clears the stale ad
        // reference and pre-loads the next one so re-watching works immediately.
        let delegate = AdContentDelegate(
            onDismissed: { [weak self] in
                self?.rewardedAd = nil
                self?.contentDelegate = nil
                self?.load()
            },
            onFailed: { [weak self] in
                self?.rewardedAd = nil
                self?.contentDelegate = nil
                onError()
                self?.load()
            }
        )
        contentDelegate = delegate
        ad.fullScreenContentDelegate = delegate

        ad.present(from: rootVC) {
            onRewarded()
        }
    }

    // MARK: – Helpers

    private static func topViewController() -> UIViewController? {
        guard let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
              let root = scene.windows.first(where: { $0.isKeyWindow })?.rootViewController else {
            return nil
        }
        var top = root
        while let presented = top.presentedViewController {
            top = presented
        }
        return top
    }
}

// MARK: – Full-screen content delegate

final class AdContentDelegate: NSObject, FullScreenContentDelegate {
    private let onDismissed: () -> Void
    private let onFailed: () -> Void

    init(onDismissed: @escaping () -> Void, onFailed: @escaping () -> Void) {
        self.onDismissed = onDismissed
        self.onFailed = onFailed
    }

    func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        onDismissed()
    }

    func ad(_ ad: FullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: Error) {
        onFailed()
    }
}
