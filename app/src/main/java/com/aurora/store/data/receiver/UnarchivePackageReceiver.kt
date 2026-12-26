/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.receiver

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.EXTRA_UNARCHIVE_ID
import android.content.pm.PackageInstaller.EXTRA_UNARCHIVE_PACKAGE_NAME
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.getSystemService
import com.aurora.extensions.isVAndAbove
import com.aurora.extensions.runCatchingCancellable
import com.aurora.gplayapi.PlayClient
import com.aurora.store.AuroraApp
import com.aurora.store.data.helper.DownloadHelper
import com.aurora.store.data.providers.AuthProvider
import com.aurora.store.util.NotificationUtil
import dagger.hilt.android.AndroidEntryPoint
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "UnarchivePackageReceiver"

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
internal fun unarchivalStatusFor(error: Throwable): Int = when (error) {
    is IOException -> PackageInstaller.UNARCHIVAL_ERROR_NO_CONNECTIVITY
    else -> PackageInstaller.UNARCHIVAL_GENERIC_ERROR
}

/**
 * Triggers re-install/unarchive of a previously archived app on Android 15+ devices.
 */
@AndroidEntryPoint
class UnarchivePackageReceiver : BroadcastReceiver() {

    @Inject
    lateinit var playClient: PlayClient

    @Inject
    lateinit var downloadHelper: DownloadHelper

    @Inject
    lateinit var authProvider: AuthProvider

    override fun onReceive(context: Context?, intent: Intent?) {
        if (isVAndAbove && context != null && intent?.action == Intent.ACTION_UNARCHIVE_PACKAGE) {
            val packageName = intent.getStringExtra(EXTRA_UNARCHIVE_PACKAGE_NAME)
            if (packageName == null) {
                Log.e(TAG, "Unarchive request without a package name")
                return
            }
            Log.i(TAG, "Received request to unarchive $packageName")
            val unarchiveId = intent.getIntExtra(EXTRA_UNARCHIVE_ID, -1)

            val pendingResult = goAsync()
            AuroraApp.scope.launch(Dispatchers.IO) {
                try {
                    unarchive(context, packageName, unarchiveId)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private suspend fun unarchive(context: Context, packageName: String, unarchiveId: Int) {
        if (!authProvider.isSignedIn) {
            Log.e(TAG, "Failed to authenticate user!")
            with(context.getSystemService<NotificationManager>()!!) {
                notify(
                    packageName.hashCode(),
                    NotificationUtil.getUnarchiveAuthNotification(context, packageName)
                )
            }
            reportFailure(
                context,
                unarchiveId,
                PackageInstaller.UNARCHIVAL_ERROR_USER_ACTION_NEEDED,
                signInIntent(context)
            )
            return
        }

        runCatchingCancellable {
            val app = playClient.apps.details(packageName)
            downloadHelper.enqueueApp(app)
        }.onFailure {
            Log.e(TAG, "Failed to unarchive $packageName", it)
            reportFailure(context, unarchiveId, unarchivalStatusFor(it), null)
        }
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun reportFailure(
        context: Context,
        unarchiveId: Int,
        status: Int,
        userAction: PendingIntent?
    ) {
        if (unarchiveId == -1) return
        try {
            context.packageManager.packageInstaller
                .reportUnarchivalStatus(unarchiveId, status, 0, userAction)
        } catch (exception: Exception) {
            Log.w(TAG, "Couldn't report the unarchive status", exception)
        }
    }

    private fun signInIntent(context: Context): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: return null
        return PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE)
    }
}
