package com.focusgate.core.model

/**
 * Every third-party application FocusGate knows about.
 *
 * [verification] is the single source of truth for the "verification status" that the
 * app surfaces in the UI and in the documentation. A detector is only reported as
 * [VerificationStatus.FULLY_VERIFIED] when it has been tested against a real device
 * running the target application.
 */
enum class SupportedApp(
    val packageName: String,
    val displayName: String,
    val verification: VerificationStatus,
    val primaryDistraction: String,
) {
    INSTAGRAM(
        packageName = "com.instagram.android",
        displayName = "Instagram",
        verification = VerificationStatus.IMPLEMENTED_UNVERIFIED,
        primaryDistraction = "Reels & main feed",
    ),
    YOUTUBE(
        packageName = "com.google.android.youtube",
        displayName = "YouTube",
        verification = VerificationStatus.IMPLEMENTED_UNVERIFIED,
        primaryDistraction = "Shorts",
    ),
    FACEBOOK(
        packageName = "com.facebook.katana",
        displayName = "Facebook",
        verification = VerificationStatus.IMPLEMENTED_UNVERIFIED,
        primaryDistraction = "Reels & main feed",
    ),
    REDDIT(
        packageName = "com.reddit.frontpage",
        displayName = "Reddit",
        verification = VerificationStatus.IMPLEMENTED_UNVERIFIED,
        primaryDistraction = "Infinite feed",
    ),
    LINKEDIN(
        packageName = "com.linkedin.android",
        displayName = "LinkedIn",
        verification = VerificationStatus.REQUIRES_APP_SPECIFIC_WORK,
        primaryDistraction = "Feed scrolling",
    ),
    TIKTOK(
        packageName = "com.zhiliaoapp.musically",
        displayName = "TikTok",
        verification = VerificationStatus.REQUIRES_APP_SPECIFIC_WORK,
        primaryDistraction = "For You feed",
    ),
    SNAPCHAT(
        packageName = "com.snapchat.android",
        displayName = "Snapchat",
        verification = VerificationStatus.REQUIRES_APP_SPECIFIC_WORK,
        primaryDistraction = "Stories",
    ),
    INSTAGRAM_LITE(
        packageName = "com.instagram.lite",
        displayName = "Instagram Lite",
        verification = VerificationStatus.REQUIRES_APP_SPECIFIC_WORK,
        primaryDistraction = "Reels",
    ),
    FACEBOOK_LITE(
        packageName = "com.facebook.lite",
        displayName = "Facebook Lite",
        verification = VerificationStatus.REQUIRES_APP_SPECIFIC_WORK,
        primaryDistraction = "Reels",
    ),
    ;

    companion object {
        fun fromPackageName(packageName: String?): SupportedApp? =
            entries.firstOrNull { it.packageName == packageName }
    }
}

/**
 * Feature verification status, surfaced verbatim in the UI and in the README.
 *
 * The rule enforced by this project: a feature is never presented as working before it
 * has actually been exercised against the real application.
 */
enum class VerificationStatus(val label: String, val description: String) {
    FULLY_VERIFIED(
        label = "Fully verified",
        description = "Implemented, tested and confirmed to work as intended on a real device.",
    ),
    IMPLEMENTED_UNVERIFIED(
        label = "Implemented, unverified",
        description = "Implemented, but still needs testing against the live application version.",
    ),
    ANDROID_LIMITED(
        label = "Android-limited",
        description = "Implemented as far as Android allows; the operating system imposes documented limits.",
    ),
    REQUIRES_APP_SPECIFIC_WORK(
        label = "Needs app-specific work",
        description = "Detection and blocking rules for this application are not finished yet.",
    ),
    NOT_IMPLEMENTED(
        label = "Not implemented",
        description = "No detector exists for this application yet.",
    ),
}
