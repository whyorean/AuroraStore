/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import com.aurora.services.IPrivilegedCallback
import com.aurora.services.IPrivilegedService
import com.aurora.store.AuroraApp
import com.aurora.store.BuildConfig
import com.aurora.store.R
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.installer.base.InstallerBase
import com.aurora.store.data.installer.base.SettleOnce
import com.aurora.store.data.model.Installer
import com.aurora.store.data.model.InstallerInfo
import com.aurora.store.data.room.download.Download
import com.aurora.store.util.PackageUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ServiceInstaller"

@Singleton
@Deprecated("Deprecated in favour of RootInstaller")
class ServiceInstaller @Inject constructor(
    @ApplicationContext private val context: Context
) : InstallerBase(context) {

    private val executor = ThreadPoolExecutor(0, 1, 30L, TimeUnit.SECONDS, LinkedBlockingQueue())

    companion object {
        const val ACTION_INSTALL_REPLACE_EXISTING = 2

        private const val INSTALL_TIMEOUT_MINUTES = 10L
        const val PRIVILEGED_EXTENSION_PACKAGE_NAME = "com.aurora.services"
        const val PRIVILEGED_EXTENSION_SERVICE_INTENT = "com.aurora.services.IPrivilegedService"

        val installerInfo: InstallerInfo
            get() = InstallerInfo(
                id = 3,
                installer = Installer.SERVICE,
                installerPackageNames = listOf(PRIVILEGED_EXTENSION_PACKAGE_NAME),
                title = R.string.pref_install_mode_services,
                subtitle = R.string.services_installer_subtitle,
                description = R.string.services_installer_desc
            )
    }

    override fun install(download: Download) {
        super.install(download)

        when {
            isAlreadyQueued(download.packageName) -> {
                Log.i(TAG, "${download.packageName} already queued")
            }

            PackageUtil.isInstalled(context, PRIVILEGED_EXTENSION_PACKAGE_NAME) -> {
                Log.i(TAG, "Received service install request for ${download.packageName}")
                val fileList = getFiles(download.packageName, download.versionCode)
                xInstall(
                    download.packageName,
                    fileList.map { file ->
                        getUri(file).also { uri ->
                            context.grantUriPermission(
                                PRIVILEGED_EXTENSION_PACKAGE_NAME,
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                    },
                    fileList.map { it.absolutePath }
                )
            }

            else -> {
                postError(
                    download.packageName,
                    context.getString(R.string.installer_status_failure),
                    context.getString(R.string.installer_service_unavailable)
                )
            }
        }
    }

    private fun xInstall(packageName: String, uriList: List<Uri>, fileList: List<String>) {
        executor.execute {
            val wait = SettleOnce()

            fun fail(extra: String) = wait.settle {
                removeFromInstallQueue(packageName)
                postError(packageName, context.getString(R.string.installer_status_failure), extra)
            }

            val connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                    // Claimed in one step, so two connections can't both see it free
                    if (!AuroraApp.enqueuedInstalls.add(packageName)) {
                        wait.settle()
                        return
                    }

                    try {
                        startInstall(IPrivilegedService.Stub.asInterface(binder))
                    } catch (exception: Exception) {
                        Log.e(TAG, "Aurora Services failed for $packageName", exception)
                        fail(exception.localizedMessage ?: exception.toString())
                    }
                }

                private fun startInstall(service: IPrivilegedService) {
                    if (!service.hasPrivilegedPermissions()) {
                        fail(context.getString(R.string.installer_service_misconfigured))
                        return
                    }
                    Log.i(TAG, context.getString(R.string.installer_service_available))

                    val callback = object : IPrivilegedCallback.Stub() {

                        override fun handleResult(packageName: String, returnCode: Int) {}

                        // Handled even after a timeout: a late success still counts
                        override fun handleResultX(
                            packageName: String,
                            returnCode: Int,
                            extra: String?
                        ) {
                            wait.settle()
                            removeFromInstallQueue(packageName)
                            handleCallback(packageName, returnCode, extra)
                        }
                    }

                    val hasMoreMethod = runCatching { service.isMoreMethodImplemented }
                        .getOrDefault(false)
                    if (hasMoreMethod) {
                        try {
                            service.installSplitPackageMore(
                                packageName,
                                uriList,
                                ACTION_INSTALL_REPLACE_EXISTING,
                                BuildConfig.APPLICATION_ID,
                                callback,
                                fileList
                            )
                            return
                        } catch (exception: RemoteException) {
                            throw exception
                        } catch (exception: Exception) {
                            Log.w(TAG, "installSplitPackageMore failed, trying X", exception)
                        }
                    }

                    service.installSplitPackageX(
                        packageName,
                        uriList,
                        ACTION_INSTALL_REPLACE_EXISTING,
                        BuildConfig.APPLICATION_ID,
                        callback
                    )
                }

                override fun onServiceDisconnected(name: ComponentName) {
                    Log.e(TAG, "Disconnected from Aurora Services")
                    fail(context.getString(R.string.installer_service_disconnected))
                }

                override fun onBindingDied(name: ComponentName) {
                    Log.e(TAG, "Binding to Aurora Services died")
                    fail(context.getString(R.string.installer_service_disconnected))
                }

                override fun onNullBinding(name: ComponentName) {
                    Log.e(TAG, "Aurora Services refused the binding")
                    fail(context.getString(R.string.installer_service_misconfigured))
                }
            }

            val intent = Intent(PRIVILEGED_EXTENSION_SERVICE_INTENT)
                .setPackage(PRIVILEGED_EXTENSION_PACKAGE_NAME)
            val bound = try {
                context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
            } catch (exception: SecurityException) {
                Log.e(TAG, "Not allowed to bind to Aurora Services", exception)
                false
            }

            when {
                !bound -> fail(context.getString(R.string.installer_service_unavailable))

                !wait.await(INSTALL_TIMEOUT_MINUTES, TimeUnit.MINUTES) -> {
                    Log.e(TAG, "Aurora Services did not answer for $packageName")
                    fail(context.getString(R.string.installer_service_timeout))
                }
            }

            // Also after a failed bind, which still holds the connection
            runCatching { context.unbindService(connection) }
            Log.i(TAG, "Services Callback : install wait done")
        }
    }

    private fun handleCallback(packageName: String, returnCode: Int, extra: String?) {
        Log.i(TAG, "Services Callback : $packageName $returnCode $extra")

        try {
            when (returnCode) {
                PackageInstaller.STATUS_SUCCESS -> {
                    AuroraApp.events.send(InstallerEvent.Installed(packageName = packageName))
                    // Installation is not yet finished if this is a shared library
                    onInstallationSuccess(packageName)
                }

                else -> postError(packageName, getErrorString(context, returnCode), extra)
            }
        } catch (th: Throwable) {
            th.printStackTrace()
        }
    }
}
