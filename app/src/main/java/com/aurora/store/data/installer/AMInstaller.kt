/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import com.aurora.store.R
import com.aurora.store.data.installer.base.InstallerBase
import com.aurora.store.data.model.Installer
import com.aurora.store.data.model.InstallerInfo
import com.aurora.store.data.room.download.Download
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.PackageUtil.isSharedLibraryInstalled
import com.aurora.store.util.PathUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "AMInstaller"

@Singleton
class AMInstaller @Inject constructor(
    @ApplicationContext private val context: Context
) : InstallerBase(context) {

    companion object {
        const val AM_PACKAGE_NAME = "io.github.muntashirakon.AppManager"
        const val AM_DEBUG_PACKAGE_NAME = "io.github.muntashirakon.AppManager.debug"
        private const val AM_INSTALLER_ACTIVITY =
            "io.github.muntashirakon.AppManager.apk.installer.PackageInstallerActivity"

        val installerInfo: InstallerInfo
            get() = InstallerInfo(
                id = 4,
                installer = Installer.AM,
                installerPackageNames = listOf(AM_PACKAGE_NAME, AM_DEBUG_PACKAGE_NAME),
                title = R.string.pref_install_mode_am,
                subtitle = R.string.am_installer_subtitle,
                description = R.string.am_installer_desc
            )
    }

    override fun install(download: Download) {
        // Doesn't go through InstallerBase.install, which records it for everyone else
        recordInstalling(download)
        if (isAlreadyQueued(download.packageName)) {
            Log.i(TAG, "${download.packageName} already queued")
        } else {
            Log.i(TAG, "Received AM install request for ${download.packageName}")
            val fileList = mutableListOf<File>()

            download.sharedLibs.forEach {
                // Shared library packages cannot be updated
                if (!isSharedLibraryInstalled(context, it.packageName, it.versionCode)) {
                    fileList.addAll(getFiles(download, it.packageName))
                }
            }

            val zipFile = PathUtil.getZipFile(context, download.packageName, download.versionCode)
            fileList.add(zip(getFiles(download), zipFile))

            install(download, fileList)
        }
    }

    private fun install(download: Download, files: List<File>) {
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            setPackage(appManagerPackage())
            type = "application/x-apks"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(files.map { getUri(it) }))
        }
        // App Manager's Interceptor takes this intent too, so Android would ask which to use
        installerScreen(intent)?.let { intent.component = it }
        startInstallActivity(download.packageName, download.displayName, intent)
    }

    private fun installerScreen(intent: Intent): ComponentName? = context.packageManager
        .queryIntentActivities(intent, 0)
        .map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
        .firstOrNull { it.className == AM_INSTALLER_ACTIVITY }

    private fun appManagerPackage(): String = listOf(AM_PACKAGE_NAME, AM_DEBUG_PACKAGE_NAME)
        .firstOrNull { PackageUtil.isInstalled(context, it) } ?: AM_PACKAGE_NAME

    fun zip(files: List<File>, zipFile: File): File {
        ZipOutputStream(zipFile.outputStream()).use { zipOutput ->
            files.forEach { file ->
                file.inputStream().use { input ->
                    zipOutput.putNextEntry(ZipEntry(file.name))
                    input.copyTo(zipOutput)
                }
            }
        }
        return zipFile
    }
}
