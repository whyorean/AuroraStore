/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.receiver

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller.EXTRA_UNARCHIVE_PACKAGE_NAME
import android.util.Log
import androidx.core.content.getSystemService
import com.aurora.extensions.isVAndAbove
import com.aurora.extensions.runCatchingCancellable
import com.aurora.gplayapi.PlayClient
import com.aurora.store.AuroraApp
import com.aurora.store.data.helper.DownloadHelper
import com.aurora.store.data.providers.AccountProvider
import com.aurora.store.util.NotificationUtil
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "UnarchivePackageReceiver"

/**
 * Triggers re-install/unarchive of a previously archived app on Android 15+ devices.
 */
@AndroidEntryPoint
class UnarchivePackageReceiver : BroadcastReceiver() {

    @Inject
    lateinit var playClient: PlayClient

    @Inject
    lateinit var downloadHelper: DownloadHelper

    override fun onReceive(context: Context?, intent: Intent?) {
        if (isVAndAbove && context != null && intent?.action == Intent.ACTION_UNARCHIVE_PACKAGE) {
            val packageName = intent.getStringExtra(EXTRA_UNARCHIVE_PACKAGE_NAME)
            if (packageName == null) {
                Log.e(TAG, "Unarchive request without a package name")
                return
            }
            Log.i(TAG, "Received request to unarchive $packageName")

            val pendingResult = goAsync()
            AuroraApp.scope.launch(Dispatchers.IO) {
                try {
                    unarchive(context, packageName)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private suspend fun unarchive(context: Context, packageName: String) {
        if (!AccountProvider.isLoggedIn(context)) {
            Log.e(TAG, "Failed to authenticate user!")
            with(context.getSystemService<NotificationManager>()!!) {
                notify(
                    packageName.hashCode(),
                    NotificationUtil.getUnarchiveAuthNotification(context, packageName)
                )
            }
            return
        }

        runCatchingCancellable {
            val app = playClient.apps.details(packageName)
            downloadHelper.enqueueApp(app)
        }.onFailure { Log.e(TAG, "Failed to unarchive $packageName", it) }
    }
}
