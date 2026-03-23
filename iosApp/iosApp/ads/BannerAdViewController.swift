import GoogleMobileAds
import UIKit

/// A lightweight UIViewController that hosts a single adaptive-banner ad.
///
/// Create instances via the factory registered in `BannerAdViewControllerProvider`
/// (see `iOSApp.swift`). The ad loads automatically in `viewDidLoad`.
final class BannerAdViewController: UIViewController {

    private let adUnitID: String
    private var bannerView: BannerView?

    init(adUnitID: String) {
        self.adUnitID = adUnitID
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) is not supported")
    }

    // MARK: - Lifecycle

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .clear

        let banner = BannerView()
        banner.adUnitID = adUnitID
        banner.rootViewController = self
        banner.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(banner)

        NSLayoutConstraint.activate([
            banner.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            banner.bottomAnchor.constraint(equalTo: view.bottomAnchor),
        ])

        self.bannerView = banner
        loadAdaptiveBanner()
    }

    override func viewWillTransition(
        to size: CGSize,
        with coordinator: UIViewControllerTransitionCoordinator
    ) {
        super.viewWillTransition(to: size, with: coordinator)
        coordinator.animate(alongsideTransition: nil) { _ in
            self.loadAdaptiveBanner()
        }
    }

    // MARK: - Private

    private func loadAdaptiveBanner() {
        guard let banner = bannerView else { return }
        let viewWidth = view.frame.inset(by: view.safeAreaInsets).width
        guard viewWidth > 0 else { return }
        banner.adSize = currentOrientationAnchoredAdaptiveBanner(width: viewWidth)
        banner.load(Request())
    }
}
