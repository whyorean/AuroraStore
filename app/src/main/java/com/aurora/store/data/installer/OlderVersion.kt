/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.UserManager
import android.util.Log
import androidx.core.content.getSystemService
import androidx.core.content.pm.PackageInfoCompat
import com.aurora.extensions.isNAndAbove
import com.aurora.extensions.isPAndAbove
import com.aurora.gplayapi.model.AppFile
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.installer.base.IInstaller
import com.aurora.store.data.installer.base.InstallerBase
import com.aurora.store.data.receiver.UninstallStatusReceiver
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.download.OlderVersionApproval
import com.aurora.store.util.NotificationUtil
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.PathUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "OlderVersion"

/** PackageManager's system-API query flag for the version in the system image, open to any app. */
private const val MATCH_FACTORY_ONLY = 0x00200000

internal enum class OlderVersionStep { INSTALL, UNINSTALL_FIRST, REFUSE }

/**
 * How to install [download] where [installedVersionCode] is installed. An approved older version
 * goes over the newer one if the installer can ([installsOver]); otherwise only an approval to
 * delete the app's data lets it uninstall the newer one first, and only if what the uninstall
 * leaves on the device ([leftByUninstall]) isn't newer still.
 */
internal fun olderVersionStep(
    download: Download,
    installedVersionCode: Long,
    installsOver: Boolean,
    leftByUninstall: () -> Long
): OlderVersionStep = when {
    download.olderVersionApproval == OlderVersionApproval.NONE ||
        installsOver ||
        installedVersionCode <= download.versionCode -> OlderVersionStep.INSTALL

    download.olderVersionApproval == OlderVersionApproval.UNINSTALL_FIRST &&
        leftByUninstall() <= download.versionCode -> OlderVersionStep.UNINSTALL_FIRST

    else -> OlderVersionStep.REFUSE
}

/**
 * The version still on the device once the app is uninstalled for this user: an updated system app
 * goes back to its factory version, and Android keeps a single version for every profile.
 */
internal fun versionLeftByUninstall(
    installedVersionCode: Long,
    isSystem: Boolean,
    factoryVersionCode: Long?,
    inOtherProfile: Boolean
): Long = when {
    inOtherProfile -> installedVersionCode
    isSystem -> factoryVersionCode ?: installedVersionCode
    else -> 0
}

/** What an APK says it is, with its signing certificates as SHA-256 digests. */
internal data class ApkIdentity(
    val packageName: String,
    val versionCode: Long,
    val signers: Set<String>,
    val minSdk: Int,
    val targetSdk: Int
)

internal enum class ApkCheck { OK, NOT_THE_DOWNLOAD, INCOMPATIBLE }

/**
 * Whether this APK is exactly [download], signed by a certificate the installed app also has, and
 * installable on Android [sdkInt], so uninstalling the app for it can't end with something else
 * installed, or nothing.
 */
internal fun ApkIdentity?.check(
    download: Download,
    installedSigners: Set<String>,
    sdkInt: Int
): ApkCheck = when {
    this == null ||
        packageName != download.packageName ||
        versionCode != download.versionCode ||
        signers.none { it in installedSigners } -> ApkCheck.NOT_THE_DOWNLOAD

    minSdk > sdkInt || targetSdk < lowestInstallableTarget(sdkInt) -> ApkCheck.INCOMPATIBLE

    else -> ApkCheck.OK
}

/** Android 14 refuses to install apps that target below Android 6, and Android 15 below 7. */
private fun lowestInstallableTarget(sdkInt: Int): Int = when {
    sdkInt >= Build.VERSION_CODES.VANILLA_ICE_CREAM -> Build.VERSION_CODES.N
    sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> Build.VERSION_CODES.M
    else -> 0
}

/** Android 9 and 10 read an APK file's certificates only when asked for the old signatures too. */
@SuppressLint("InlinedApi")
@Suppress("DEPRECATION")
internal fun signingFlags(sdkInt: Int): Int = if (sdkInt >= Build.VERSION_CODES.P) {
    PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
} else {
    PackageManager.GET_SIGNATURES
}

/**
 * Installs an approved older version where the installer can't put it over the newer one: checks
 * the download, uninstalls the newer version, then installs. Shizuku uninstalls without asking;
 * otherwise Android asks, and [UninstallStatusReceiver] goes on with the install.
 */
@Singleton
class OlderVersionInstall @Inject constructor(
    @ApplicationContext private val context: Context,
    private val shizukuInstaller: ShizukuInstaller
) {

    fun uninstallThenInstall(download: Download, installer: IInstaller) {
        val packageName = download.packageName
        InstallerBase.recordInstalling(download)

        val apk = baseApk(download)?.let(::apkIdentity)
        when (apk.check(download, installedSigners(packageName), Build.VERSION.SDK_INT)) {
            ApkCheck.OK -> {}

            ApkCheck.NOT_THE_DOWNLOAD -> {
                Log.e(TAG, "Downloaded $packageName isn't the chosen version by its developer")
                fail(download, context.getString(R.string.verification_failed))
                return
            }

            ApkCheck.INCOMPATIBLE -> {
                Log.e(TAG, "Downloaded $packageName can't be installed on this Android version")
                fail(download, context.getString(R.string.installer_status_failure_incompatible))
                return
            }
        }

        Log.i(TAG, "Uninstalling $packageName to install the older ${download.versionCode}")
        if (installer === shizukuInstaller && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            shizukuInstaller.uninstall(packageName)
                .onSuccess { installAfterUninstall(download, installer) }
                .onFailure { error ->
                    fail(
                        download,
                        error.localizedMessage
                            ?: context.getString(R.string.installer_status_failure)
                    )
                }
        } else {
            context.packageManager.packageInstaller.uninstall(
                packageName,
                UninstallStatusReceiver.statusSender(context, download)
            )
        }
    }

    /** Installs [download] now that the newer version is gone, unless Android kept one anyway. */
    fun installAfterUninstall(download: Download, installer: IInstaller) {
        val onDevice = versionOnDevice(download.packageName)
        when (olderVersionStep(download, onDevice, installsOver = false) { onDevice }) {
            OlderVersionStep.INSTALL -> installer.install(download)
            else -> refuse(download)
        }
    }

    fun versionLeftByUninstall(packageName: String): Long {
        val info = runCatching {
            context.packageManager.getApplicationInfo(packageName, 0)
        }.getOrNull()
        return versionLeftByUninstall(
            installedVersionCode = PackageUtil.getInstalledVersionCode(context, packageName),
            isSystem = info != null && info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            factoryVersionCode = factoryVersionCode(packageName),
            inOtherProfile = isInOtherProfile(packageName)
        )
    }

    private fun factoryVersionCode(packageName: String): Long? = if (isNAndAbove) {
        runCatching {
            PackageInfoCompat.getLongVersionCode(
                context.packageManager.getPackageInfo(
                    packageName,
                    MATCH_FACTORY_ONLY
                )
            )
        }.getOrNull()
    } else {
        null
    }

    private fun isInOtherProfile(packageName: String): Boolean = runCatching {
        val launcherApps = context.getSystemService<LauncherApps>()!!
        context.getSystemService<UserManager>()!!.userProfiles.any {
            it != Process.myUserHandle() && launcherApps.isPackageEnabled(packageName, it)
        }
    }.getOrDefault(false)

    /** Also counts a version installed only for another user. */
    @Suppress("DEPRECATION")
    private fun versionOnDevice(packageName: String): Long = runCatching {
        val flags = if (isNAndAbove) {
            PackageManager.MATCH_UNINSTALLED_PACKAGES
        } else {
            PackageManager.GET_UNINSTALLED_PACKAGES
        }
        PackageInfoCompat.getLongVersionCode(
            context.packageManager.getPackageInfo(packageName, flags)
        )
    }.getOrDefault(0)

    /** For an approval to keep the data that the installer in use can no longer honour. */
    fun refuse(download: Download) {
        InstallerBase.recordInstalling(download)
        fail(download, context.getString(R.string.installer_status_failure_older))
    }

    private fun fail(download: Download, error: String) {
        NotificationUtil.notifyInstallFailed(
            context,
            download.packageName,
            download.displayName,
            error
        )
        AuroraApp.events.send(InstallerEvent.Failed(download.packageName, error))
    }

    private fun baseApk(download: Download): File? = download.fileList
        .firstOrNull { it.type == AppFile.Type.BASE }
        ?.let { PathUtil.getLocalFile(context, it, download) }
        ?.takeIf { it.exists() }

    private fun apkIdentity(file: File): ApkIdentity? = runCatching {
        context.packageManager.getPackageArchiveInfo(file.absolutePath, signingFlags)?.let {
            ApkIdentity(
                packageName = it.packageName,
                versionCode = PackageInfoCompat.getLongVersionCode(it),
                signers = it.signers(),
                minSdk = if (isNAndAbove) it.applicationInfo?.minSdkVersion ?: 0 else 0,
                targetSdk = it.applicationInfo?.targetSdkVersion ?: 0
            )
        }
    }.getOrNull()

    private fun installedSigners(packageName: String): Set<String> = runCatching {
        PackageUtil.getPackageInfo(context, packageName, signingFlags).signers()
    }.getOrDefault(emptySet())

    private val signingFlags = signingFlags(Build.VERSION.SDK_INT)

    private fun PackageInfo.signers(): Set<String> {
        val current = if (isPAndAbove) {
            signingInfo?.let {
                if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory
            }
        } else {
            null
        }

        @Suppress("DEPRECATION")
        return (current ?: signatures).orEmpty().map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}
