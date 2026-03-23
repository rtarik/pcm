package io.github.rtarik.pcm.ui.ads

/**
 * Platform-specific AdMob configuration.
 *
 * Each platform supplies its own App-ID and ad-unit IDs.
 * To switch from test IDs to production IDs, update the
 * corresponding file in androidMain / iosMain.
 */

/** AdMob Application ID (also set in manifest / Info.plist). */
expect val AdMobAppId: String

/** Adaptive-banner ad-unit ID. */
expect val BannerAdUnitId: String

/** Rewarded-video ad-unit ID. */
expect val RewardedAdUnitId: String
