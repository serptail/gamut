package com.gamut.settings

import android.content.Context
import com.gamut.InstallInfo

internal object SettingsDefaults {
    const val VERSION = 1

    private const val FILE = "gamut_defaults"
    private const val KEY_APPLIED = "applied_version"

    internal val existingUsers: List<ExistingUserValue> =
        listOf(
            ExistingUserValue(since = 1, file = "playback_settings", key = "quality", value = "AUTO"),
            ExistingUserValue(since = 1, file = "playback_settings", key = "crossfade_ms", value = 0),
            ExistingUserValue(since = 1, file = "playback_settings", key = "fade_ms", value = 0),
            ExistingUserValue(since = 1, file = "storage_settings", key = "downloadQuality", value = "BEST"),
        )

    fun applyOnStartup(context: Context) {
        runCatching {
            val onboarding = context.getSharedPreferences("gamut_onboarding", Context.MODE_PRIVATE)
            val existing =
                (InstallInfo.wasUpdated(context) ?: true) ||
                    onboarding.getBoolean("setup_done", false) ||
                    onboarding.getBoolean("local_mode", false)
            val own = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val next =
                DefaultsPlan.run(
                    existingInstall = existing,
                    appliedVersion = own.getInt(KEY_APPLIED, 0),
                    currentVersion = VERSION,
                    entries = existingUsers,
                    store = AndroidDefaultsStore(context),
                )
            own.edit().putInt(KEY_APPLIED, next).apply()
        }
    }
}

private class AndroidDefaultsStore(
    private val context: Context,
) : DefaultsStore {
    override fun contains(
        file: String,
        key: String,
    ) = context.getSharedPreferences(file, Context.MODE_PRIVATE).contains(key)

    override fun put(
        file: String,
        key: String,
        value: Any,
    ) {
        val edit = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit()
        when (value) {
            is Boolean -> edit.putBoolean(key, value)
            is Int -> edit.putInt(key, value)
            is Long -> edit.putLong(key, value)
            is Float -> edit.putFloat(key, value)
            is String -> edit.putString(key, value)
            else -> error("Unsupported default type for $file/$key: ${value::class.java.name}")
        }
        edit.apply()
    }
}
