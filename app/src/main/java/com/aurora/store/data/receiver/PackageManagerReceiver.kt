/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aurora.store.AuroraApp
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.installer.AppInstaller

open class PackageManagerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != null && intent.data != null) {
            val packageName = intent.data!!.encodedSchemeSpecificPart

            when (intent.action) {
                Intent.ACTION_PACKAGE_ADDED -> {
                    AuroraApp.events.send(InstallerEvent.Installed(packageName))
                }

                Intent.ACTION_PACKAGE_REMOVED -> {
                    // Every update sends PACKAGE_REMOVED as well, ahead of PACKAGE_ADDED
                    if (!intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
                        AuroraApp.events.send(InstallerEvent.Uninstalled(packageName))
                        AppInstaller.forgetUninstalledAttributions(context)
                    }
                }
            }

            // Frees the package for another install if its installer never reported back. Not
            // through getPreferredInstaller(): that probes root/Shizuku/Dhizuku on the main thread,
            // for every package added or removed on the device.
            AuroraApp.enqueuedInstalls.remove(packageName)
        }
    }
}
