package com.gamut.changelog

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChangelogStore
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val prefs = context.getSharedPreferences("gamut_changelog", Context.MODE_PRIVATE)

        private val _pending = MutableStateFlow<List<ChangelogRelease>>(emptyList())

        val pending: StateFlow<List<ChangelogRelease>> = _pending

        init {
            val decision =
                ChangelogPolicy.decide(
                    releases = Changelog.releases,
                    seenId = prefs.getString(KEY_SEEN, null),
                    existingInstall = isExistingInstall(),
                )
            decision.recordSilently?.let { prefs.edit().putString(KEY_SEEN, it).apply() }
            _pending.value = decision.toShow
        }

        fun markSeen() {
            Changelog.releases.firstOrNull()?.let { prefs.edit().putString(KEY_SEEN, it.id).apply() }
            _pending.value = emptyList()
        }

        private fun isExistingInstall(): Boolean =
            try {
                val info =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        context.packageManager.getPackageInfo(context.packageName, 0)
                    }
                info.lastUpdateTime - info.firstInstallTime > FRESH_INSTALL_TOLERANCE_MS
            } catch (_: Exception) {
                false
            }

        private companion object {
            const val KEY_SEEN = "seen_release_id"

            const val FRESH_INSTALL_TOLERANCE_MS = 10_000L
        }
    }
