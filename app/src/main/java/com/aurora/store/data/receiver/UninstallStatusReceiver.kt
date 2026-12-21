/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.receiver

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.app.PendingIntentCompat
import androidx.core.content.IntentCompat
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_DISPLAY_NAME
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_PACKAGE_NAME
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_VERSION_CODE
import com.aurora.store.data.installer.OlderVersionInstall
import com.aurora.store.data.installer.base.InstallerBase
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.download.DownloadDao
import com.aurora.store.util.NotificationUtil
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "UninstallStatusReceiver"

private const val ACTION_UNINSTALL_STATUS =
    "com.aurora.store.data.receiver.UninstallStatusReceiver.UNINSTALL_STATUS"

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface UninstallStatusEntryPoint {
    fun downloadDao(): DownloadDao
    fun appInstaller(): AppInstaller
    fun olderVersionInstall(): OlderVersionInstall
}

/**
 * Android's answers while it uninstalls an app to make way for an older version of it: shows the
 * confirmation Android asks for, then installs the older version once the app is gone.
 */
class UninstallStatusReceiver : BroadcastReceiver() {

    companion object {
        fun statusSender(context: Context, download: Download): IntentSender {
            val intent = Intent(context, UninstallStatusReceiver::class.java).apply {
                action = ACTION_UNINSTALL_STATUS
                setPackage(context.packageName)
                putExtra(EXTRA_PACKAGE_NAME, download.packageName)
                putExtra(EXTRA_VERSION_CODE, download.versionCode)
                putExtra(EXTRA_DISPLAY_NAME, download.displayName)
                addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            }
            // Mutable: Android adds the status to it
            return PendingIntentCompat.getBroadcast(
                context,
                download.packageName.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT,
                true
            )!!.intentSender
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_UNINSTALL_STATUS) return
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: return
        val versionCode = intent.getLongExtra(EXTRA_VERSION_CODE, -1)
        val displayName = intent.getStringExtra(EXTRA_DISPLAY_NAME) ?: packageName
        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE
        )
        val entryPoint = EntryPointAccessors.fromApplication(
            context,
            UninstallStatusEntryPoint::class.java
        )
        Log.i(TAG, "$packageName ($versionCode) uninstall status=$status")

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return

                // Install shows again on the app's page, should the confirmation be left
                AuroraApp.scope.launch {
                    runCatching {
                        entryPoint.downloadDao().updateStatus(
                            packageName,
                            versionCode,
                            DownloadStatus.AWAITING_INSTALL
                        )
                    }
                }
                AuroraApp.events.send(InstallerEvent.PendingUserAction(packageName))

                if (AuroraApp.isForeground) {
                    runCatching { context.startActivity(confirm) }
                        .onFailure { Log.e(TAG, "No uninstall screen for $packageName", it) }
                } else {
                    NotificationUtil.notifyInstallPrompt(
                        context = context,
                        packageName = packageName,
                        displayName = displayName,
                        confirmIntent = confirm,
                        actionLabel = R.string.action_uninstall
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> AuroraApp.scope.launch(Dispatchers.IO) {
                runCatching {
                    val download = entryPoint.downloadDao().getDownload(packageName, versionCode)
                        ?: return@runCatching
                    entryPoint.olderVersionInstall().installAfterUninstall(
                        download,
                        entryPoint.appInstaller().getPreferredInstaller(notifyOnFallback = true)
                    )
                }.onFailure { Log.e(TAG, "Failed to install $packageName", it) }
            }

            else -> {
                val cancelled = status == PackageInstaller.STATUS_FAILURE_ABORTED
                val error = InstallerBase.getErrorString(context, status)
                if (!cancelled) {
                    NotificationUtil.notifyInstallFailed(context, packageName, displayName, error)
                }
                AuroraApp.events.send(
                    InstallerEvent.Failed(
                        packageName = packageName,
                        error = error,
                        extra = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),
                        cancelled = cancelled
                    )
                )
            }
        }
    }
}
