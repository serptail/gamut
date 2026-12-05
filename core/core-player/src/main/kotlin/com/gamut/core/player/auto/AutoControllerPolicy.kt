package com.gamut.core.player.auto

object AutoControllerPolicy {
    private val TRUSTED_PACKAGES =
        setOf(
            "android",
            "com.android.systemui",
            "com.android.bluetooth",
            "com.google.android.gms",
            "com.google.android.googlequicksearchbox",
            "com.google.android.projection.gearhead",
            "com.google.android.wearable.app",
            "com.google.android.apps.wear.companion",
        )

    fun hasLibraryAccess(
        packageName: String,
        ownPackage: String,
        trusted: Boolean,
        automotive: Boolean,
        autoCompanion: Boolean,
    ): Boolean = packageName == ownPackage || trusted || automotive || autoCompanion || packageName in TRUSTED_PACKAGES
}
