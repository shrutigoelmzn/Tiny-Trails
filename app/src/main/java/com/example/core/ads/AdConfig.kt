package com.example.core.ads

import com.example.BuildConfig

enum class AdEnvironment {
    DEBUG_TEST,
    RELEASE_PRODUCTION
}

/**
 * Centralized Google AdMob configuration for Tiny Trails with automatic Debug vs Release switching.
 *
 * - Debug builds (`BuildConfig.AD_TEST_MODE == true`): Always use official Google Test App ID &
 *   Test Ad Unit IDs so development never triggers invalid ad traffic.
 * - Release builds (`BuildConfig.AD_TEST_MODE == false`): Use the production AdMob IDs configured
 *   in `app/build.gradle.kts` (or `ADMOB_RELEASE_*` environment variables).
 *
 * Google Play Families Policy Compliance Summary:
 * - App Open Ads: PROHIBITED in child-directed / Designed for Families apps. Not implemented.
 * - Interstitial Ads: ALLOWED only at natural lesson transitions with strict 3-min cooldown.
 * - Native Advanced Ads: ALLOWED only when clearly labeled ("Ad") and separated from child UI.
 */
object AdConfig {
    private const val GOOGLE_SAMPLE_PUBLISHER_PREFIX = "ca-app-pub-3940256099942544"

    val isTestMode: Boolean = BuildConfig.AD_TEST_MODE

    val environment: AdEnvironment = if (isTestMode) {
        AdEnvironment.DEBUG_TEST
    } else {
        AdEnvironment.RELEASE_PRODUCTION
    }

    val APP_ID: String = BuildConfig.ADMOB_APP_ID
    val INTERSTITIAL_AD_UNIT_ID: String = BuildConfig.ADMOB_INTERSTITIAL_ID
    val NATIVE_ADVANCED_AD_UNIT_ID: String = BuildConfig.ADMOB_NATIVE_ADVANCED_ID

    /**
     * True if the current build is using Google's official sample test publisher ID.
     */
    val isUsingGoogleSampleIds: Boolean =
        APP_ID.startsWith(GOOGLE_SAMPLE_PUBLISHER_PREFIX) ||
            INTERSTITIAL_AD_UNIT_ID.startsWith(GOOGLE_SAMPLE_PUBLISHER_PREFIX) ||
            NATIVE_ADVANCED_AD_UNIT_ID.startsWith(GOOGLE_SAMPLE_PUBLISHER_PREFIX)

    /**
     * Manual test buttons in Parent Area are shown ONLY in Debug builds (or while using sample test IDs)
     * so live Release builds never expose manual ad trigger buttons.
     */
    val showDeveloperTestControls: Boolean = isTestMode || isUsingGoogleSampleIds

    val modeBadgeLabel: String = when {
        isTestMode -> "DEBUG • Test Ads"
        isUsingGoogleSampleIds -> "RELEASE • Sample Test IDs"
        else -> "RELEASE • Live Production Ads"
    }

    // Google Play Designed for Families policy prohibits App Open Ads in child-directed apps.
    const val APP_OPEN_ADS_PERMITTED_FOR_KIDS: Boolean = false

    // Child-safe minimum cooldown between full-screen interstitial transitions (3 minutes)
    const val INTERSTITIAL_COOLDOWN_MS: Long = 180_000L
}
