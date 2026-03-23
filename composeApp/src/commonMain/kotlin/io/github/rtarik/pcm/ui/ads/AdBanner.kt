package io.github.rtarik.pcm.ui.ads

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Adaptive-banner ad that fills the available width.
 *
 * Each platform provides its own implementation:
 * - Android  → Google Mobile Ads `AdView` via `AndroidView`
 * - iOS      → `GADBannerView` via a Swift-provided `UIViewController`
 */
@Composable
expect fun AdBanner(modifier: Modifier = Modifier)
