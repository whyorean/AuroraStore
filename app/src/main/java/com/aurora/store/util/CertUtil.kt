/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.util.Base64
import android.util.Log
import com.aurora.Constants.PACKAGE_NAME_APP_GALLERY
import com.aurora.Constants.PACKAGE_NAME_GMS
import com.aurora.Constants.PACKAGE_NAME_PLAY_STORE
import com.aurora.extensions.generateX509Certificate
import com.aurora.extensions.getUpdateOwnerPackageNameCompat
import com.aurora.extensions.isPAndAbove
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.installer.DhizukuInstaller
import com.aurora.store.data.model.Algorithm
import com.aurora.store.util.PackageUtil.getPackageInfo
import java.security.MessageDigest
import java.security.cert.X509Certificate

private const val TAG = "CertUtil"

object CertUtil {

    const val GOOGLE_ACCOUNT_TYPE = "com.google"
    const val GOOGLE_PLAY_AUTH_TOKEN_TYPE = "oauth2:https://www.googleapis.com/auth/googleplay"
    const val GOOGLE_PLAY_CERT =
        "MIIEQzCCAyugAwIBAgIJAMLgh0ZkSjCNMA0GCSqGSIb3DQEBBAUAMHQxCzAJBgNVBAYTAlVTMRMwEQYDVQQIEwpDYWxpZm9ybmlhMRYwFAYDVQQHEw1Nb3VudGFpbiBWaWV3MRQwEgYDVQQKEwtHb29nbGUgSW5jLjEQMA4GA1UECxMHQW5kcm9pZDEQMA4GA1UEAxMHQW5kcm9pZDAeFw0wODA4MjEyMzEzMzRaFw0zNjAxMDcyMzEzMzRaMHQxCzAJBgNVBAYTAlVTMRMwEQYDVQQIEwpDYWxpZm9ybmlhMRYwFAYDVQQHEw1Nb3VudGFpbiBWaWV3MRQwEgYDVQQKEwtHb29nbGUgSW5jLjEQMA4GA1UECxMHQW5kcm9pZDEQMA4GA1UEAxMHQW5kcm9pZDCCASAwDQYJKoZIhvcNAQEBBQADggENADCCAQgCggEBAKtWLgDYO6IIrgqWbxJOKdoR8qtW0I9Y4sypEwPpt1TTcvZApxsdyxMJZ2JORland2qSGT2y5b+3JKkedxiLDmpHpDsz2WCbdxgxRczfey5YZnTJ4VZbH0xqWVW/8lGmPav5xVwnIiJS6HXk+BVKZF+JcWjAsb/GEuq/eFdpuzSqeYTcfi6idkyugwfYwXFU1+5fZKUaRKYCwkkFQVfcAs1fXA5V+++FGfvjJ/CxURaSxaBvGdGDhfXE28LWuT9ozCl5xw4Yq5OGazvV24mZVSoOO0yZ31j7kYvtwYK6NeADwbSxDdJEqO4k//0zOHKrUiGYXtqw/A0LFFtqoZKFjnkCAQOjgdkwgdYwHQYDVR0OBBYEFMd9jMIhF1Ylmn/Tgt9r45jk14alMIGmBgNVHSMEgZ4wgZuAFMd9jMIhF1Ylmn/Tgt9r45jk14aloXikdjB0MQswCQYDVQQGEwJVUzETMBEGA1UECBMKQ2FsaWZvcm5pYTEWMBQGA1UEBxMNTW91bnRhaW4gVmlldzEUMBIGA1UEChMLR29vZ2xlIEluYy4xEDAOBgNVBAsTB0FuZHJvaWQxEDAOBgNVBAMTB0FuZHJvaWSCCQDC4IdGZEowjTAMBgNVHRMEBTADAQH/MA0GCSqGSIb3DQEBBAUAA4IBAQBt0lLO74UwLDYKqs6Tm8/yzKkEu116FmH4rkaymUIE0P9KaMftGlMexFlaYjzmB2OxZyl6euNXEsQH8gjwyxCUKRJNexBiGcCEyj6z+a1fuHHvkiaai+KL8W1EyNmgjmyy8AW7P+LLlkR+ho5zEHatRbM/YAnqGcFh5iZBqpknHf1SKMXFh4dd239FJ1jWYfbMDMy3NS5CTMQ2XFI1MvcyUTdZPErjQfTbQe3aDQsQcafEQPD+nqActifKZ0Np0IS9L9kR/wbNvyz6ENwPiTrjV2KRkEjH78ZMcUQXg0L3BYHJ3lc69Vs5Ddf9uUGGMYldX3WfMBEmh/9iFBDAaTCK"

    private val fdroidPackages = listOf(
        "org.fdroid.basic",
        "org.fdroid.fdroid",
        "org.fdroid.fdroid.privileged",
        "com.looker.droidify",
        "com.machiav3lli.fdroid"
    )

    fun isFDroidApp(context: Context, packageName: String): Boolean =
        isInstalledByFDroid(context, packageName) || isSignedByFDroid(context, packageName)

    fun isAppGalleryApp(context: Context, packageName: String): Boolean =
        context.packageManager.getUpdateOwnerPackageNameCompat(packageName) ==
            PACKAGE_NAME_APP_GALLERY

    fun auroraStoreAppFilter(context: Context): (String) -> Boolean {
        val auroraInstallers = AppInstaller.getAvailableInstallersInfo(context, rootAccess = false)
            .flatMap { it.installerPackageNames }
            .toSet()
        val googlePlayPresent = hasGooglePlayStore(context)
        return { packageName ->
            try {
                isAuroraOwned(
                    owner = context.packageManager.getUpdateOwnerPackageNameCompat(packageName),
                    isSystemApp = context.packageManager.getApplicationInfo(packageName, 0)
                        .flags and ApplicationInfo.FLAG_SYSTEM != 0,
                    auroraInstallers = auroraInstallers,
                    googlePlayPresent = googlePlayPresent,
                    playAttributed = AppInstaller.isPlayAttributedInstall(context, packageName),
                    dhizukuAttributed = AppInstaller.isDhizukuAttributedInstall(
                        context,
                        packageName
                    )
                )
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }

    /**
     * Whether the Play package here is Google's Play Store and can install. microG's companion
     * takes the same package name (and may fake Google's signature), so it is told apart by its
     * install activity and its request to fake a signature.
     */
    private fun hasGooglePlayStore(context: Context): Boolean = try {
        val packageInfo = getPackageInfo(
            context,
            PACKAGE_NAME_PLAY_STORE,
            PackageManager.GET_PERMISSIONS
        )
        val fakesSignature = packageInfo.requestedPermissions
            ?.contains("android.permission.FAKE_PACKAGE_SIGNATURE") == true
        packageInfo.applicationInfo?.enabled == true &&
            !fakesSignature &&
            !PackageUtil.hasMicroGCompanion(context)
    } catch (_: Exception) {
        false
    }

    internal fun isAuroraOwned(
        owner: String?,
        isSystemApp: Boolean,
        auroraInstallers: Set<String>,
        googlePlayPresent: Boolean,
        playAttributed: Boolean,
        dhizukuAttributed: Boolean
    ): Boolean = when {
        // No installer: an adb install, or its installer was uninstalled, as with every app
        // Aurora installed once Aurora is reinstalled. Not filtered, unless it came with the OS.
        owner == null -> !isSystemApp
        // Root and Shizuku installs claim Play as installer, so Play alone proves nothing while
        // Google Play is here. Without it, Play as owner is Aurora's microG installer (microG's
        // companion takes Play's name), or a Root/Shizuku install from before Aurora kept a
        // record.
        owner == PACKAGE_NAME_PLAY_STORE -> playAttributed || !googlePlayPresent
        // Dhizuku is the installer for all of its clients, so only Aurora's own record counts
        dhizukuAttributed -> true
        owner == DhizukuInstaller.DHIZUKU_PACKAGE_NAME -> false
        else -> owner in auroraInstallers
    }

    fun getEncodedCertificateHashes(context: Context, packageName: String): List<String> = try {
        val certificates = getX509Certificates(context, packageName)
        certificates.map {
            val messageDigest = MessageDigest.getInstance(Algorithm.SHA.value)
            messageDigest.update(it.encoded)
            Base64.encodeToString(
                messageDigest.digest(),
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
            )
        }
    } catch (exception: Exception) {
        Log.e(TAG, "Failed to get SHA256 certificate hash", exception)
        emptyList()
    }

    private fun isSignedByFDroid(context: Context, packageName: String): Boolean = try {
        getX509Certificates(context, packageName).any { cert ->
            cert.subjectDN.name
                .split(",")
                .mapNotNull {
                    val parts = it.split("=", limit = 2)
                    if (parts.size == 2) parts[0] to parts[1] else null
                }
                .toMap()["O"] == "fdroid.org"
        }
    } catch (exception: Exception) {
        Log.e(TAG, "Failed to check signing cert for $packageName", exception)
        false
    }

    fun isMicroGGms(context: Context): Boolean {
        return try {
            val packageInfo =
                getPackageInfo(context, PACKAGE_NAME_GMS, PackageManager.GET_PERMISSIONS)
            val hasFakePackageSignature = packageInfo.requestedPermissions?.any { permission ->
                permission == "android.permission.FAKE_PACKAGE_SIGNATURE"
            } == true

            return hasFakePackageSignature
        } catch (_: Exception) {
            Log.e(TAG, "Failed to check origin for $PACKAGE_NAME_GMS")
            false
        }
    }

    private fun isInstalledByFDroid(context: Context, packageName: String): Boolean =
        fdroidPackages.contains(
            context.packageManager.getUpdateOwnerPackageNameCompat(packageName)
        )

    private fun getX509Certificates(context: Context, packageName: String): List<X509Certificate> =
        try {
            val packageInfo = getPackageInfoWithSignature(context, packageName)
            if (isPAndAbove) {
                if (packageInfo.signingInfo!!.hasMultipleSigners()) {
                    packageInfo.signingInfo!!.apkContentsSigners.map {
                        it.generateX509Certificate()
                    }
                } else {
                    packageInfo.signingInfo!!.signingCertificateHistory.map {
                        it.generateX509Certificate()
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                packageInfo.signatures!!.map { it.generateX509Certificate() }
            }
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to get X509 certificates", exception)
            emptyList()
        }

    private fun getPackageInfoWithSignature(context: Context, packageName: String): PackageInfo =
        if (isPAndAbove) {
            getPackageInfo(context, packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            getPackageInfo(context, packageName, PackageManager.GET_SIGNATURES)
        }
}
