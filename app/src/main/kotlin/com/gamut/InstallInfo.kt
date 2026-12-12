package com.gamut

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

internal object InstallInfo {
    const val FRESH_INSTALL_TOLERANCE_MS = 10_000L

    fun wasUpdated(context: Context): Boolean? =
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
            null
        }
}
