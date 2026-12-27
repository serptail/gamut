package com.gamut.settings

import android.app.Activity

suspend fun Activity.solveHCaptcha(): Result<String> =
    Result.failure(UnsupportedOperationException("In-app feedback is not part of this build"))
