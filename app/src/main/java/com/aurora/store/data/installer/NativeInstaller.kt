/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.aurora.store.R
import com.aurora.store.data.activity.ExternalInstallActivity
import com.aurora.store.data.installer.base.InstallerBase
import com.aurora.store.data.model.BuildType
import com.aurora.store.data.model.Installer
import com.aurora.store.data.model.InstallerInfo
import com.aurora.store.data.room.download.Download
import com.aurora.store.util.PackageUtil.isSharedLibraryInstalled
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "NativeInstaller"

@Singleton
@Deprecated("Deprecated in favour of SessionInstaller")
class NativeInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionInstaller: SessionInstaller
) : InstallerBase(context) {

    companion object {

        val installerInfo: InstallerInfo
            get() = InstallerInfo(
                id = 1,
                installer = Installer.NATIVE,
                installerPackageNames = BuildType.PACKAGE_NAMES,
                title = R.string.pref_install_mode_native,
                subtitle = R.string.native_installer_subtitle,
                description = R.string.native_installer_desc
            )
    }

    override fun install(download: Download) {
        // Doesn't go through InstallerBase.install, which records it for everyone else
        recordInstalling(download)
        if (isAlreadyQueued(download.packageName)) {
            Log.i(TAG, "${download.packageName} already queued")
            return
        }

        val files = getFiles(download)
        val needsLibraries = download.sharedLibs.any {
            !isSharedLibraryInstalled(context, it.packageName, it.versionCode)
        }

        when {
            files.isEmpty() -> postError(
                download.packageName,
                context.getString(R.string.installer_status_failure),
                null
            )

            // The install screen takes one APK: split APKs, or an app with the libraries it
            // needs, would stack one screen each and none would install
            files.size > 1 || needsLibraries -> {
                Log.i(TAG, "${download.packageName} needs a session, handing it over")
                sessionInstaller.install(download)
            }

            else -> {
                Log.i(TAG, "Received native install request for ${download.packageName}")
                xInstall(download, files.single())
            }
        }
    }

    private fun xInstall(download: Download, file: File) {
        val intent: Intent

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            @Suppress("DEPRECATION")
            intent = Intent(Intent.ACTION_INSTALL_PACKAGE)
            intent.data = getUri(file)
            intent.flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        } else {
            intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(Uri.fromFile(file), "application/vnd.android.package-archive")
        }

        intent.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
        intent.putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, context.packageName)
        intent.putExtra(Intent.EXTRA_RETURN_RESULT, true)

        startInstallActivity(
            download.packageName,
            download.displayName,
            ExternalInstallActivity.intent(context, intent, download)
        )
    }
}
