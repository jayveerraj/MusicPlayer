/*
 * Copyright (c) 2026 Auxio Project
 * TrustedCallers.kt is part of Music Player.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
 
package com.jayveerraj.musicplayer.util

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process

/**
 * Decides which other apps may browse the music library and read album covers. Only the system
 * (System UI, Bluetooth, car head units, ...) and Android Auto are allowed, so that other installed
 * apps can't read what's in the library.
 */
object TrustedCallers {
    private const val ANDROID_AUTO = "com.google.android.projection.gearhead"
    private const val PLAY_STORE = "com.android.vending"

    /**
     * @param uid The UID of the calling process.
     * @param packageName The package the caller claims to be, or null to check all packages of
     *   [uid].
     */
    fun isTrusted(context: Context, uid: Int, packageName: String? = null): Boolean {
        if (uid == Process.myUid() || uid == Process.SYSTEM_UID) {
            return true
        }
        val pm = context.packageManager
        val packages = pm.getPackagesForUid(uid) ?: return false
        val candidates =
            if (packageName != null) {
                // The caller must actually own the package it claims to be.
                if (packageName !in packages) return false
                listOf(packageName)
            } else {
                packages.toList()
            }
        return candidates.any { isSystemApp(pm, it) || isAndroidAuto(pm, it) }
    }

    private fun isSystemApp(pm: PackageManager, packageName: String): Boolean {
        val flags =
            try {
                pm.getApplicationInfo(packageName, 0).flags
            } catch (e: PackageManager.NameNotFoundException) {
                return false
            }
        return flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) !=
            0
    }

    // Only the real Android Auto from the Play Store, not a sideloaded app using its name.
    private fun isAndroidAuto(pm: PackageManager, packageName: String): Boolean {
        if (packageName != ANDROID_AUTO) return false
        return try {
            val installer =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    pm.getInstallSourceInfo(packageName).installingPackageName
                } else {
                    @Suppress("DEPRECATION") pm.getInstallerPackageName(packageName)
                }
            installer == PLAY_STORE
        } catch (e: Exception) {
            false
        }
    }
}
