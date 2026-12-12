package com.gamut.core.network

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MotionCoverPreferences
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs = context.getSharedPreferences("gamut_motion_cover", Context.MODE_PRIVATE)
        private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, DEFAULT_ENABLED))
        private val _wifiOnly = MutableStateFlow(prefs.getBoolean(KEY_WIFI_ONLY, DEFAULT_WIFI_ONLY))

        val enabled: StateFlow<Boolean> = _enabled

        val wifiOnly: StateFlow<Boolean> = _wifiOnly

        fun setEnabled(value: Boolean) {
            _enabled.value = value
            prefs.edit().putBoolean(KEY_ENABLED, value).apply()
        }

        fun setWifiOnly(value: Boolean) {
            _wifiOnly.value = value
            prefs.edit().putBoolean(KEY_WIFI_ONLY, value).apply()
        }

        companion object {
            private const val KEY_ENABLED = "enabled"
            private const val KEY_WIFI_ONLY = "wifi_only"
            const val DEFAULT_ENABLED = true
            const val DEFAULT_WIFI_ONLY = false
        }
    }
