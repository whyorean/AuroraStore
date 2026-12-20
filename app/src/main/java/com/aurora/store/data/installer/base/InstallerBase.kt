/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer.base

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.aurora.extensions.runOnUiThread
import com.aurora.store.AuroraApp
import com.aurora.store.BuildConfig
import com.aurora.store.R
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.download.listedApks
import com.aurora.store.util.NotificationUtil
import com.aurora.store.util.PathUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_AUTO_DELETE
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "InstallerBase"

abstract class InstallerBase(private val context: Context) : IInstaller {

    companion object {
        private val cancelledSessions: MutableSet<Int> =
            Collections.synchronizedSet(mutableSetOf())

        fun isSessionCancelled(sessionId: Int): Boolean = sessionId in cancelledSessions

        private val pendingConfirmations: MutableMap<Int, Intent> = ConcurrentHashMap()

        fun awaitConfirmation(sessionId: Int, confirmIntent: Intent) {
            pendingConfirmations[sessionId] = confirmIntent
        }

        fun confirmationFor(sessionId: Int): Intent? = pendingConfirmations[sessionId]

        fun confirmationDone(sessionId: Int) {
            pendingConfirmations.remove(sessionId)
        }

        private val installingVersions: MutableMap<String, Long> = ConcurrentHashMap()

        fun recordInstalling(download: Download) {
            installingVersions[download.packageName] = download.versionCode
        }

        fun installingVersion(packageName: String): Long? = installingVersions[packageName]

        fun notifyInstallation(context: Context, displayName: String, packageName: String) {
            NotificationUtil.notifyInstalled(context, displayName, packageName)
        }

        fun getErrorString(context: Context, status: Int): String = when (status) {
            PackageInstaller.STATUS_FAILURE_ABORTED -> context.getString(
                R.string.installer_status_aborted
            )

            PackageInstaller.STATUS_FAILURE_BLOCKED -> context.getString(
                R.string.installer_status_failure_blocked
            )

            PackageInstaller.STATUS_FAILURE_CONFLICT -> context.getString(
                R.string.installer_status_failure_conflict
            )

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> context.getString(
                R.string.installer_status_failure_incompatible
            )

            PackageInstaller.STATUS_FAILURE_INVALID -> context.getString(
                R.string.installer_status_failure_invalid
            )

            PackageInstaller.STATUS_FAILURE_STORAGE -> context.getString(
                R.string.installer_status_failure_storage
            )

            else -> context.getString(R.string.installer_status_failure)
        }
    }

    // Installs run concurrently ("update all"), so the download being installed is kept per
    // package. A single field would hand one app's success, and file deletion, to whichever
    // app called install() last.
    private val pendingDownloads = ConcurrentHashMap<String, Download>()

    override fun install(download: Download) {
        recordInstalling(download)
        pendingDownloads[download.packageName] = download
    }

    override fun isAlreadyQueued(packageName: String): Boolean =
        AuroraApp.enqueuedInstalls.contains(packageName)

    override fun removeFromInstallQueue(packageName: String) {
        AuroraApp.enqueuedInstalls.remove(packageName)
        pendingDownloads.remove(packageName)
    }

    protected fun markSessionCancelled(sessionId: Int) {
        cancelledSessions.add(sessionId)
    }

    fun onInstallationSuccess(packageName: String) {
        pendingDownloads.remove(packageName)?.let {
            notifyInstallation(context, it.displayName, it.packageName)
            if (Preferences.getBoolean(context, PREFERENCE_AUTO_DELETE, true)) {
                PathUtil.deleteAppDownload(context, it.packageName, it.versionCode)
            }
        }
    }

    open fun postError(packageName: String, error: String?, extra: String?) {
        Log.e(TAG, "Installer Error :$error")
        AuroraApp.events.send(
            InstallerEvent.Failed(
                packageName = packageName,
                error = error,
                extra = extra
            )
        )
    }

    /**
     * Opens [intent], an install screen for [packageName]. With Aurora in the background, where
     * Android blocks starting activities, posts a notification that opens it instead.
     */
    protected fun startInstallActivity(packageName: String, displayName: String, intent: Intent) {
        runOnUiThread {
            if (!AuroraApp.isForeground) {
                Log.i(TAG, "Aurora is backgrounded, notifying instead of prompting")
                NotificationUtil.notifyInstallPrompt(context, packageName, displayName, intent)
                return@runOnUiThread
            }

            try {
                context.startActivity(intent)
            } catch (exception: ActivityNotFoundException) {
                Log.e(TAG, "No install screen for $packageName", exception)
                AuroraApp.enqueuedInstalls.remove(packageName)
                postError(
                    packageName,
                    context.getString(R.string.installer_status_failure),
                    exception.message
                )
            }
        }
    }

    /** The APKs listed for [download] or its shared library; empty if one is missing. */
    fun getFiles(download: Download, sharedLibPackageName: String = ""): List<File> {
        val downloadDir = if (sharedLibPackageName.isNotBlank()) {
            PathUtil.getLibDownloadDir(
                context,
                download.packageName,
                download.versionCode,
                sharedLibPackageName
            )
        } else {
            PathUtil.getAppDownloadDir(context, download.packageName, download.versionCode)
        }
        val fileList = if (sharedLibPackageName.isNotBlank()) {
            download.sharedLibs.firstOrNull { it.packageName == sharedLibPackageName }
                ?.fileList
                .orEmpty()
        } else {
            download.fileList
        }
        return listedApks(fileList, downloadDir)
            ?: downloadDir.listFiles().orEmpty().filter { it.path.endsWith(".apk") }
    }

    fun getUri(file: File): Uri = FileProvider.getUriForFile(
        context,
        "${BuildConfig.APPLICATION_ID}.fileProvider",
        file
    )
}
