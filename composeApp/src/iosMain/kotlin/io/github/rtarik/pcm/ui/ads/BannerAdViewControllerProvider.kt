package io.github.rtarik.pcm.ui.ads

import platform.UIKit.UIViewController

/**
 * Holds a factory that creates a UIViewController containing a
 * Google Mobile Ads banner.
 *
 * The factory is set from Swift (in `iOSApp.swift`) **before**
 * the Compose UI launches, so that [AdBanner] can embed it.
 */
object BannerAdViewControllerProvider {

    private var _factory: (() -> UIViewController)? = null

    /** Called from Swift to register the banner-ad VC factory. */
    fun setFactory(factory: () -> UIViewController) {
        _factory = factory
    }

    /** Creates a new banner-ad UIViewController, or `null` if no factory was registered. */
    fun create(): UIViewController? = _factory?.invoke()
}
