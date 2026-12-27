package com.gamut.core.sync

import android.content.Context

@Suppress("UNUSED_PARAMETER")
internal suspend fun requestGoogleIdToken(
    activityContext: Context,
    hashedNonce: String,
): String = throw UnsupportedOperationException("Google sign-in is not part of this build")
