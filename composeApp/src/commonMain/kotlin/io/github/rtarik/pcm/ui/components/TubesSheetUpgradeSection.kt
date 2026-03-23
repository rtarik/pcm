package io.github.rtarik.pcm.ui.components

import androidx.compose.runtime.Composable

/**
 * Platform-specific content shown below the "Watch a short video" option in [TubesSheet].
 *
 * - Android: refill progress bar + Claim button.
 * - iOS: $3 upgrade card + Restore Purchases link.
 *
 * @param onUpgraded called after a successful upgrade/claim to dismiss the sheet.
 */
@Composable
expect fun TubesSheetUpgradeSection(onUpgraded: () -> Unit)
