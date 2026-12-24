/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-FileCopyrightText: 2023 grrfe <grrfe@420blaze.it>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import com.aurora.extensions.getUpdateOwnerPackageNameCompat
import com.aurora.extensions.isOAndAbove
import com.aurora.extensions.isPAndAbove
import com.aurora.extensions.isSAndAbove
import com.aurora.store.BuildConfig
import com.aurora.store.data.installer.base.IInstaller
import com.aurora.store.data.model.Installer
import com.aurora.store.data.model.InstallerInfo
import com.aurora.store.data.room.download.Download
import com.aurora.store.util.NotificationUtil
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.PackageUtil.hasMicroGCompanion
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_DHIZUKU_ATTRIBUTED_INSTALLS
import com.aurora.store.util.Preferences.PREFERENCE_INSTALLER_ID
import com.aurora.store.util.Preferences.PREFERENCE_PLAY_ATTRIBUTED_INSTALLS
import com.topjohnwu.superuser.Shell
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider
import rikka.sui.Sui

private const val TAG = "AppInstaller"

@Singleton
class AppInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionInstaller: SessionInstaller,
    @Suppress("DEPRECATION") private val nativeInstaller: NativeInstaller,
    private val rootInstaller: RootInstaller,
    @Suppress("DEPRECATION") private val serviceInstaller: ServiceInstaller,
    private val amInstaller: AMInstaller,
    private val shizukuInstaller: ShizukuInstaller,
    private val microGInstaller: MicroGInstaller,
    private val dhizukuInstaller: DhizukuInstaller,
    private val olderVersionInstall: OlderVersionInstall
) {

    companion object {
        const val ACTION_INSTALL_STATUS =
            "com.aurora.store.data.installer.AppInstaller.INSTALL_STATUS"

        const val EXTRA_PACKAGE_NAME =
            "com.aurora.store.data.installer.AppInstaller.EXTRA_PACKAGE_NAME"
        const val EXTRA_VERSION_CODE =
            "com.aurora.store.data.installer.AppInstaller.EXTRA_VERSION_CODE"
        const val EXTRA_DISPLAY_NAME =
            "com.aurora.store.data.installer.AppInstaller.EXTRA_DISPLAY_NAME"
        const val EXTRA_DHIZUKU_INSTALL =
            "com.aurora.store.data.installer.AppInstaller.EXTRA_DHIZUKU_INSTALL"
        const val EXTRA_MAIN_PACKAGE_NAME =
            "com.aurora.store.data.installer.AppInstaller.EXTRA_MAIN_PACKAGE_NAME"

        fun getCurrentInstaller(context: Context): Installer =
            Installer.fromId(Preferences.getInteger(context, PREFERENCE_INSTALLER_ID))

        @Suppress("DEPRECATION")
        fun getInstallerInfo(installer: Installer): InstallerInfo = when (installer) {
            Installer.SESSION -> SessionInstaller.installerInfo
            Installer.NATIVE -> NativeInstaller.installerInfo
            Installer.ROOT -> RootInstaller.installerInfo
            Installer.SERVICE -> ServiceInstaller.installerInfo
            Installer.AM -> AMInstaller.installerInfo
            Installer.SHIZUKU -> ShizukuInstaller.installerInfo
            Installer.MICROG -> MicroGInstaller.installerInfo
            Installer.DHIZUKU -> DhizukuInstaller.installerInfo
        }

        /**
         * @param rootAccess Defaults to [hasRootAccess], which blocks until the root manager
         * answers its prompt; never evaluate it on the main thread.
         */
        @Suppress("DEPRECATION")
        fun getAvailableInstallersInfo(
            context: Context,
            rootAccess: Boolean = hasRootAccess()
        ): List<InstallerInfo> = listOfNotNull(
            SessionInstaller.installerInfo,
            NativeInstaller.installerInfo,
            if (rootAccess) RootInstaller.installerInfo else null,
            if (hasAuroraService(context)) ServiceInstaller.installerInfo else null,
            if (hasAppManager(context)) AMInstaller.installerInfo else null,
            if (hasShizukuOrSui(context)) {
                // Name whichever fork is serving it, rather than crediting them all to Shizuku
                ShizukuInstaller.installerInfo.copy(
                    provider = ShizukuInstaller.getProviderPackage(context)
                        ?.let { PackageUtil.getPackageLabel(context, it) }
                )
            } else {
                null
            },
            if (hasMicroGCompanion(context)) MicroGInstaller.installerInfo else null,
            getDhizukuInstallerInfo(context)
        )

        @Suppress("DEPRECATION")
        fun getSupportedInstallersInfo(context: Context): List<InstallerInfo> = listOfNotNull(
            SessionInstaller.installerInfo,
            RootInstaller.installerInfo,
            if (isOAndAbove) {
                ShizukuInstaller.installerInfo.copy(
                    provider = ShizukuInstaller.getProviderPackage(context)
                        ?.let { PackageUtil.getPackageLabel(context, it) }
                )
            } else {
                null
            },
            if (isOAndAbove) {
                getDhizukuInstallerInfo(context) ?: DhizukuInstaller.installerInfo
            } else {
                null
            },
            AMInstaller.installerInfo,
            MicroGInstaller.installerInfo,
            NativeInstaller.installerInfo,
            ServiceInstaller.installerInfo
        )

        /**
         * Whether [installer] can install now. For [Installer.ROOT] this waits on the root
         * manager's prompt: never call it on the main thread.
         */
        fun isUsable(context: Context, installer: Installer): Boolean = when (installer) {
            Installer.SESSION, Installer.NATIVE -> true
            Installer.ROOT -> hasRootAccess()
            Installer.SERVICE -> hasAuroraService(context)
            Installer.AM -> hasAppManager(context)
            Installer.SHIZUKU -> hasShizukuOrSui(context) && hasShizukuPerm(context)
            Installer.MICROG -> hasMicroGCompanion(context)
            Installer.DHIZUKU -> hasDhizuku(context) &&
                !DhizukuInstaller.isOutdated(context) &&
                DhizukuInstaller.hasPermission(context)
        }

        /**
         * Whether the next install needs Aurora's own "Install unknown apps" access: the other
         * installers install as root, the shell, a device owner or another app.
         */
        fun installsAsAurora(context: Context): Boolean =
            installsAsAurora(getCurrentInstaller(context)) { installer ->
                // Called on the main thread, where waiting on the root manager's prompt would hang
                if (installer == Installer.ROOT) {
                    Shell.getCachedShell()?.isRoot == true
                } else {
                    isUsable(context, installer)
                }
            }

        internal fun installsAsAurora(
            selected: Installer,
            isUsable: (Installer) -> Boolean
        ): Boolean = selected == Installer.SESSION ||
            selected == Installer.NATIVE ||
            !isUsable(selected)

        // Listed even when inactive or outdated; selecting it then explains what is missing
        private fun getDhizukuInstallerInfo(context: Context): InstallerInfo? {
            if (!isOAndAbove) return null

            val providerPackage = when {
                hasDhizuku(context) -> DhizukuInstaller.ownerPackageName()

                PackageUtil.isInstalled(context, DhizukuInstaller.DHIZUKU_PACKAGE_NAME) ->
                    DhizukuInstaller.DHIZUKU_PACKAGE_NAME

                else -> return null
            }

            return DhizukuInstaller.installerInfo.copy(
                provider = runCatching {
                    PackageUtil.getPackageLabel(context, providerPackage)
                }.getOrNull()
            )
        }

        /**
         * Checks if the given package can be silently installed
         * @param context [Context]
         * @param packageName Package to silently install
         */
        fun canInstallSilently(context: Context, packageName: String, targetSdk: Int): Boolean {
            return when (getCurrentInstaller(context)) {
                Installer.SESSION -> {
                    // Silent install cannot be done on initial install and below A12
                    if (!PackageUtil.isInstalled(context, packageName) || !isSAndAbove) return false

                    // We cannot do silent updates if we are not the update owner
                    if (context.packageManager.getUpdateOwnerPackageNameCompat(packageName) !=
                        BuildConfig.APPLICATION_ID
                    ) {
                        return false
                    }

                    // Ensure app being installed satisfies Android's requirement for targetSdk level
                    when (Build.VERSION.SDK_INT) {
                        Build.VERSION_CODES.BAKLAVA -> {
                            targetSdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                        }

                        Build.VERSION_CODES.VANILLA_ICE_CREAM -> {
                            targetSdk >= Build.VERSION_CODES.TIRAMISU
                        }

                        Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> targetSdk >= Build.VERSION_CODES.S

                        Build.VERSION_CODES.TIRAMISU -> targetSdk >= Build.VERSION_CODES.R

                        Build.VERSION_CODES.S -> targetSdk >= Build.VERSION_CODES.Q

                        // Assumes releases after 16 keep allowing a targetSdk two behind
                        else -> targetSdk >= Build.VERSION.SDK_INT - 2
                    }
                }

                // Native installer requires user interaction
                Installer.NATIVE -> false

                Installer.ROOT -> hasRootAccess()

                Installer.SERVICE -> hasAuroraService(context)

                // We cannot check if AppManager has ability to auto-update
                Installer.AM -> false

                Installer.SHIZUKU ->
                    isOAndAbove && hasShizukuOrSui(context) && hasShizukuPerm(context)

                Installer.MICROG -> false

                Installer.DHIZUKU -> {
                    val available = hasDhizuku(context)
                    val outdated = DhizukuInstaller.isOutdated(context)
                    val permission = DhizukuInstaller.hasPermission(context)
                    isOAndAbove && available && !outdated && permission
                }
            }
        }

        /**
         * @param recheck Re-probe `su` if the cached shell isn't root, e.g. after root was
         * granted in the root manager; libsu otherwise keeps the first shell for the process.
         */
        fun hasRootAccess(recheck: Boolean = false): Boolean {
            if (recheck) Shell.getCachedShell()?.takeUnless { it.isRoot }?.close()
            return Shell.getShell().isRoot
        }

        /**
         * Records a Root/Shizuku install, which the system attributes to Play, as Aurora's.
         * Keyed by first install time so a later reinstall by anything else no longer matches.
         */
        @Synchronized
        fun recordPlayAttributedInstall(context: Context, packageName: String) {
            val key = playAttributedKey(context, packageName) ?: return
            val others = Preferences.getStringSet(context, PREFERENCE_PLAY_ATTRIBUTED_INSTALLS)
                .filterNot { it.substringBeforeLast('/') == packageName }
            Preferences.putStringSet(
                context,
                PREFERENCE_PLAY_ATTRIBUTED_INSTALLS,
                (others + key).toSet()
            )
        }

        fun isPlayAttributedInstall(context: Context, packageName: String): Boolean {
            val key = playAttributedKey(context, packageName) ?: return false
            return key in Preferences.getStringSet(context, PREFERENCE_PLAY_ATTRIBUTED_INSTALLS)
        }

        /**
         * Records a Dhizuku install, which the system attributes to the app serving Dhizuku, as
         * Aurora's. Keyed by that app too, so a later update by anything else no longer matches.
         */
        @Synchronized
        fun recordDhizukuAttributedInstall(context: Context, packageName: String) {
            val key = dhizukuAttributedKey(context, packageName) ?: return
            val others = Preferences.getStringSet(context, PREFERENCE_DHIZUKU_ATTRIBUTED_INSTALLS)
                .filterNot { it.substringBefore('/') == packageName }
            Preferences.putStringSet(
                context,
                PREFERENCE_DHIZUKU_ATTRIBUTED_INSTALLS,
                (others + key).toSet()
            )
        }

        fun isDhizukuAttributedInstall(context: Context, packageName: String): Boolean {
            val key = dhizukuAttributedKey(context, packageName) ?: return false
            return key in Preferences.getStringSet(context, PREFERENCE_DHIZUKU_ATTRIBUTED_INSTALLS)
        }

        private fun dhizukuAttributedKey(context: Context, packageName: String): String? {
            val installKey = playAttributedKey(context, packageName) ?: return null
            val owner = context.packageManager.getUpdateOwnerPackageNameCompat(packageName)
            return owner?.let { "$installKey/$it" }
        }

        @Synchronized
        fun forgetUninstalledAttributions(context: Context) {
            listOf(PREFERENCE_PLAY_ATTRIBUTED_INSTALLS, PREFERENCE_DHIZUKU_ATTRIBUTED_INSTALLS)
                .forEach { key ->
                    val stored = Preferences.getStringSet(context, key)
                    val kept = keepInstalled(stored) { PackageUtil.isInstalled(context, it) }
                    if (kept.size != stored.size) Preferences.putStringSet(context, key, kept)
                }
        }

        internal fun keepInstalled(keys: Set<String>, isInstalled: (String) -> Boolean) =
            keys.filterTo(mutableSetOf()) { isInstalled(it.substringBefore('/')) }

        private fun playAttributedKey(context: Context, packageName: String): String? = try {
            "$packageName/${PackageUtil.getPackageInfo(context, packageName).firstInstallTime}"
        } catch (_: Exception) {
            null
        }

        @Suppress("DEPRECATION")
        fun hasAuroraService(context: Context): Boolean = try {
            val packageInfo = PackageUtil.getPackageInfo(
                context,
                ServiceInstaller.PRIVILEGED_EXTENSION_PACKAGE_NAME
            )
            val version = PackageInfoCompat.getLongVersionCode(packageInfo)

            packageInfo.applicationInfo!!.enabled && version >= 9
        } catch (_: Exception) {
            false
        }

        fun hasAppManager(context: Context): Boolean =
            PackageUtil.isInstalled(context, AMInstaller.AM_PACKAGE_NAME) or
                PackageUtil.isInstalled(context, AMInstaller.AM_DEBUG_PACKAGE_NAME)

        /**
         * Whether anything here can serve the Shizuku installer — the official app, any fork of
         * it, or Sui. Answers "installed", not "running", so a server that is present but not
         * started keeps the installer visible instead of the option quietly disappearing.
         *
         * A live binder counts on its own: forks with a stealth mode reinstall themselves under a
         * random package name and leave a permission-less stub behind, so there may be no package
         * left to find while the server keeps serving.
         */
        fun hasShizukuOrSui(context: Context): Boolean = isOAndAbove &&
            (
                Shizuku.pingBinder() ||
                    ShizukuInstaller.getProviderPackage(context) != null ||
                    Sui.isSui()
                )

        // Shizuku.checkSelfPermission() throws when the binder is not alive (Shizuku
        // disabled/not running), so guard on pingBinder() and swallow any failure to let
        // callers fall back gracefully instead of crashing.
        /**
         * Whether we hold the Shizuku permission, asking the platform as well as Shizuku itself:
         * Shizuku's own answer is per-client state settled at attach time, and a server that
         * grants without pushing the result back leaves it stale for the rest of the process.
         *
         * checkSelfPermission() throws when the binder is not alive, hence the pingBinder guard.
         */
        fun hasShizukuPerm(context: Context): Boolean = try {
            Shizuku.pingBinder() &&
                (
                    Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ||
                        ContextCompat.checkSelfPermission(context, ShizukuProvider.PERMISSION) ==
                        PackageManager.PERMISSION_GRANTED
                    )
        } catch (_: Exception) {
            false
        }

        fun hasDhizuku(context: Context): Boolean = DhizukuInstaller.isAvailable(context)

        fun uninstall(context: Context, packageName: String) {
            val intent = Intent().apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (isPAndAbove) {
                    action = Intent.ACTION_DELETE
                } else {
                    @Suppress("DEPRECATION")
                    action = Intent.ACTION_UNINSTALL_PACKAGE
                    putExtra(Intent.EXTRA_RETURN_RESULT, true)
                }
            }
            context.startActivity(intent)
        }
    }

    private val defaultInstaller: IInstaller
        get() = sessionInstaller

    /**
     * Whether the installer in use puts an older version over a newer one, keeping its data,
     * rather than needing it uninstalled first: only a root caller may. Blocks on the root probe.
     */
    fun installsOverNewerVersions(): Boolean = getPreferredInstaller().installsOverNewerVersions()

    fun versionLeftByUninstall(packageName: String): Long =
        olderVersionInstall.versionLeftByUninstall(packageName)

    private fun IInstaller.installsOverNewerVersions(): Boolean = when (this) {
        rootInstaller -> true
        shizukuInstaller -> runCatching { Shizuku.getUid() == 0 }.getOrDefault(false)
        else -> false
    }

    /**
     * Installs [download] with the installer in use. An approved older version goes over the
     * newer one where the installer can, and otherwise in its place once it is uninstalled.
     */
    fun install(download: Download) {
        val installer = getPreferredInstaller(notifyOnFallback = true)
        val installedVersionCode = PackageUtil.getInstalledVersionCode(
            context,
            download.packageName
        )
        when (
            olderVersionStep(
                download,
                installedVersionCode,
                installer.installsOverNewerVersions()
            ) { olderVersionInstall.versionLeftByUninstall(download.packageName) }
        ) {
            OlderVersionStep.INSTALL -> installer.install(download)
            OlderVersionStep.UNINSTALL_FIRST ->
                olderVersionInstall.uninstallThenInstall(download, installer)
            OlderVersionStep.REFUSE -> olderVersionInstall.refuse(download)
        }
    }

    /**
     * Returns the installer for the user's chosen mode, transparently falling back to the
     * default (session) installer when that mode is currently unavailable, e.g. the chosen
     * Shizuku installer when Shizuku is disabled.
     * @param notifyOnFallback Whether to tell the user, with a way to change the installer,
     * when a fallback happens
     */
    fun getPreferredInstaller(notifyOnFallback: Boolean = false): IInstaller {
        val selected = getCurrentInstaller(context)
        if (!isUsable(context, selected)) {
            Log.i(TAG, "$selected installer unavailable, falling back to session installer")
            if (notifyOnFallback) NotificationUtil.notifyInstallerFallback(context)
            return defaultInstaller
        }

        return when (selected) {
            Installer.SESSION -> sessionInstaller
            Installer.NATIVE -> nativeInstaller
            Installer.ROOT -> rootInstaller
            Installer.SERVICE -> serviceInstaller
            Installer.AM -> amInstaller
            Installer.SHIZUKU -> shizukuInstaller
            Installer.MICROG -> microGInstaller
            Installer.DHIZUKU -> dhizukuInstaller
        }
    }
}
