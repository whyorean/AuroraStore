/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import android.content.Context
import android.os.Process
import android.util.Log
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.installer.base.InstallerBase
import com.aurora.store.data.installer.base.runClaimed
import com.aurora.store.data.model.Installer
import com.aurora.store.data.model.InstallerInfo
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.download.OlderVersionApproval
import com.aurora.store.util.PackageUtil.isSharedLibraryInstalled
import com.topjohnwu.superuser.Shell
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "RootInstaller"

@Singleton
class RootInstaller @Inject constructor(
    @ApplicationContext private val context: Context
) : InstallerBase(context) {

    companion object {
        const val PLAY_PACKAGE_NAME = "com.android.vending"

        val installerInfo: InstallerInfo
            get() = InstallerInfo(
                id = 2,
                installer = Installer.ROOT,
                installerPackageNames = listOf(PLAY_PACKAGE_NAME),
                title = R.string.pref_install_mode_root,
                subtitle = R.string.root_installer_subtitle,
                description = R.string.root_installer_desc
            )
    }

    private val cancels = InstallCancels()

    override fun install(download: Download) {
        val ran = AuroraApp.enqueuedInstalls.runClaimed(download.packageName) {
            cancels.begin(download.packageName)
            try {
                installClaimed(download)
            } finally {
                cancels.finish(download.packageName)
            }
        }
        if (!ran) Log.i(TAG, "${download.packageName} already queued")
    }

    override fun cancelInstall(packageName: String) {
        Log.i(TAG, "Cancelling the install of $packageName")
        cancels.cancel(packageName)
    }

    private fun installClaimed(download: Download) {
        super.install(download)
        if (Shell.getShell().isRoot) {
            download.sharedLibs.forEach {
                // Shared library packages cannot be updated
                if (!isSharedLibraryInstalled(context, it.packageName, it.versionCode)) {
                    xInstall(download, it.packageName)
                }
            }
            xInstall(download)
        } else {
            postError(
                download.packageName,
                context.getString(R.string.installer_status_failure),
                context.getString(R.string.installer_root_unavailable)
            )
            Log.e(
                TAG,
                " >>>>>>>>>>>>>>>>>>>>>>>>>> NO ROOT ACCESS <<<<<<<<<<<<<<<<<<<<<<<<<<<<<"
            )
        }
    }

    private fun xInstall(download: Download, sharedLibPkgName: String = "") {
        val packageName = download.packageName
        if (cancels.isCancelled(packageName)) {
            removeFromInstallQueue(packageName)
            return
        }
        val files = getFiles(download, sharedLibPkgName)
        if (files.isEmpty()) {
            // A missing file: an incomplete set must not be installed
            removeFromInstallQueue(packageName)
            postError(
                packageName,
                context.getString(R.string.installer_status_failure),
                context.getString(R.string.installer_status_failure_session)
            )
            return
        }

        var totalSize = 0L
        for (file in files) {
            totalSize += file.length()
        }

        val userId = Process.myUid() / 100_000
        val result: Shell.Result =
            Shell.cmd(
                installCreateArgs(
                    userId = userId,
                    totalSize = totalSize,
                    olderVersion = download.olderVersionApproval != OlderVersionApproval.NONE &&
                        sharedLibPkgName.isBlank()
                ).joinToString(" ")
            ).exec()

        val sessionId = parseSessionId(result.out)

        if (sessionId != null) {
            fun abandonIfCancelled(): Boolean {
                if (!cancels.isCancelled(packageName)) return false
                Log.i(TAG, "Install of $packageName cancelled, abandoning session $sessionId")
                Shell.cmd("pm install-abandon $sessionId").exec()
                removeFromInstallQueue(packageName)
                return true
            }

            if (Shell.getShell().isRoot) {
                for (file in files) {
                    if (abandonIfCancelled()) return
                    Shell.cmd(
                        "cat ${shellQuote(file.absolutePath)} | " +
                            "pm install-write -S ${file.length()} $sessionId ${shellQuote(
                                file.name
                            )}"
                    )
                        .exec()
                }

                if (abandonIfCancelled()) return
                val shellResult = Shell.cmd("pm install-commit $sessionId").exec()

                if (shellResult.isSuccess) {
                    // Installation is not yet finished if this is a shared library. Not decided by
                    // packageName: that is always the app's, also for a library's commit.
                    if (sharedLibPkgName.isBlank()) {
                        AppInstaller.recordPlayAttributedInstall(context, packageName)
                        onInstallationSuccess(packageName)
                    }
                } else if (cancels.isCancelled(packageName)) {
                    // Cancelled while the commit ran: not an error to report
                    removeFromInstallQueue(packageName)
                } else {
                    removeFromInstallQueue(packageName)
                    AuroraApp.events.send(
                        InstallerEvent.Failed(
                            packageName = packageName,
                            error = parseError(shellResult)
                        )
                    )
                }
            } else {
                removeFromInstallQueue(packageName)
                postError(
                    packageName,
                    context.getString(R.string.installer_status_failure),
                    context.getString(R.string.installer_root_unavailable)
                )
            }
        } else {
            removeFromInstallQueue(packageName)
            postError(
                packageName,
                context.getString(R.string.installer_status_failure),
                context.getString(R.string.installer_status_failure_session)
            )
        }
    }

    private fun parseError(result: Shell.Result): String = failureText(result.err, result.out)
}
