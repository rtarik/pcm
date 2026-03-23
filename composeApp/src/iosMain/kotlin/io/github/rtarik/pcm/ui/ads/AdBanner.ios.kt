package io.github.rtarik.pcm.ui.ads

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitViewController
import androidx.compose.ui.unit.dp
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIViewController

@OptIn(ExperimentalForeignApi::class)
@Suppress("DEPRECATION") // UIKitViewController still functional; update when new interop API stabilises.
@Composable
actual fun AdBanner(modifier: Modifier) {
    UIKitViewController(
        factory = {
            BannerAdViewControllerProvider.create() ?: UIViewController()
        },
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp),
    )
}
