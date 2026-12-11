package com.gamut.onboarding

import android.content.Context
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OnboardingStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs = context.getSharedPreferences("gamut_onboarding", Context.MODE_PRIVATE)

        init {
            grandfatherExistingUsers(context)
        }

        private val _localMode = MutableStateFlow(prefs.getBoolean(KEY_LOCAL, false))
        val localMode: StateFlow<Boolean> = _localMode

        private val _setupDone = MutableStateFlow(prefs.getBoolean(KEY_SETUP, false))

        val setupDone: StateFlow<Boolean> = _setupDone

        private val _setupStarted = MutableStateFlow(prefs.getBoolean(KEY_SETUP_STARTED, false))

        val setupStarted: StateFlow<Boolean> = _setupStarted

        fun markSetupStarted() {
            if (_setupStarted.value) return
            prefs.edit().putBoolean(KEY_SETUP_STARTED, true).apply()
            _setupStarted.value = true
        }

        fun completeSetup() {
            prefs.edit().putBoolean(KEY_SETUP, true).apply()
            _setupDone.value = true
        }

        fun chooseLocal() {
            prefs.edit().putBoolean(KEY_LOCAL, true).apply()
            _localMode.value = true
        }

        private fun grandfatherExistingUsers(context: Context) {
            if (prefs.getBoolean(KEY_MIGRATED, false)) return
            val isUpdate =
                runCatching {
                    val info = context.packageManager.getPackageInfo(context.packageName, 0)
                    info.lastUpdateTime > info.firstInstallTime
                }.getOrElse { it !is PackageManager.NameNotFoundException }
            val hadPriorState = prefs.getBoolean(KEY_LOCAL, false)
            val inProgress = prefs.getBoolean(KEY_SETUP_STARTED, false) && !prefs.getBoolean(KEY_SETUP, false)
            val edit = prefs.edit().putBoolean(KEY_MIGRATED, true)
            if ((isUpdate || hadPriorState) && !inProgress) edit.putBoolean(KEY_SETUP, true)
            edit.apply()
        }

        private companion object {
            const val KEY_MIGRATED = "setup_migrated_v1"
            const val KEY_LOCAL = "local_mode"
            const val KEY_SETUP = "setup_done"
            const val KEY_SETUP_STARTED = "setup_started"
        }
    }
