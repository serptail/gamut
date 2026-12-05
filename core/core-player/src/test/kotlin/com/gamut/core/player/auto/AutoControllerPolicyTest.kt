package com.gamut.core.player.auto

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoControllerPolicyTest {
    private fun access(
        pkg: String,
        trusted: Boolean = false,
        automotive: Boolean = false,
        companion: Boolean = false,
    ) = AutoControllerPolicy.hasLibraryAccess(pkg, "com.gamut", trusted, automotive, companion)

    @Test
    fun ownAppAndSystemSurfacesGetLibraryAccess() {
        assertTrue(access("com.gamut"))
        assertTrue(access("com.google.android.projection.gearhead"))
        assertTrue(access("com.android.systemui"))
        assertTrue(access("com.google.android.googlequicksearchbox"))
    }

    @Test
    fun trustFlagsAreEnough() {
        assertTrue(access("com.vendor.carui", trusted = true))
        assertTrue(access("com.vendor.carui", automotive = true))
        assertTrue(access("com.vendor.carui", companion = true))
    }

    @Test
    fun anArbitraryAppDoesNotBrowseTheLibrary() {
        assertFalse(access("com.random.app"))
        assertFalse(access("com.gamut.evil"))
    }
}
