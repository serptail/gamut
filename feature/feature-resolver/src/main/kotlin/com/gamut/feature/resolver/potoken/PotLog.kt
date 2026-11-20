package com.gamut.feature.resolver.potoken

import android.util.Log

internal object PotLog {
    @Volatile
    var debug: Boolean = false

    private const val PREFIX = "GamutVideo/"

    fun d(tag: String, message: String) {
        Log.d(PREFIX + tag, message)
    }

    fun w(tag: String, message: String) {
        Log.w(PREFIX + tag, message)
    }

    fun e(tag: String, message: String) {
        Log.e(PREFIX + tag, message)
    }
}
