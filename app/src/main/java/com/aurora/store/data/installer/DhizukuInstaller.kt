/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.EXTRA_SESSION_ID
import android.content.pm.PackageInstaller.PACKAGE_SOURCE_STORE
import android.content.pm.PackageInstaller.SessionParams
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.IInterface
import android.os.Looper
import android.os.Process
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.PendingIntentCompat
import com.aurora.extensions.isOAndAbove
import com.aurora.extensions.isSAndAbove
import com.aurora.extensions.isTAndAbove
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.installer.AppInstaller.Companion.ACTION_INSTALL_STATUS
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_DHIZUKU_INSTALL
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_DISPLAY_NAME
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_MAIN_PACKAGE_NAME
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_PACKAGE_NAME
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_VERSION_CODE
import com.aurora.store.data.installer.base.InstallerBase
import com.aurora.store.data.model.Installer
import com.aurora.store.data.model.InstallerInfo
import com.aurora.store.data.model.SessionInfo
import com.aurora.store.data.receiver.InstallerStatusReceiver
import com.aurora.store.data.room.download.Download
import com.aurora.store.util.PackageUtil.isSharedLibraryInstalled
import com.rosan.dhizuku.api.Dhizuku
import com.rosan.dhizuku.api.DhizukuRequestPermissionListener
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import org.lsposed.hiddenapibypass.HiddenApiBypass

private const val TAG = "DhizukuInstaller"

/**
 * Installs through [PackageInstaller] with its binder wrapped by Dhizuku, so calls run as the
 * device owner and the system records Dhizuku, not Aurora, as the installer.
 */
@Singleton
class DhizukuInstaller @Inject constructor(
    @ApplicationContext private val context: Context
) : InstallerBase(context) {

    companion object {
        const val DHIZUKU_PACKAGE_NAME = "com.rosan.dhizuku"

        // Dhizuku 2.9
        private const val MIN_DHIZUKU_VERSION_CODE = 13L

        private const val INSTALL_REPLACE_EXISTING = 0x00000002

        val installerInfo: InstallerInfo
            get() = InstallerInfo(
                id = 7,
                installer = Installer.DHIZUKU,
                installerPackageNames = listOf(DHIZUKU_PACKAGE_NAME),
                title = R.string.pref_install_mode_dhizuku,
                subtitle = R.string.dhizuku_installer_subtitle,
                description = R.string.dhizuku_installer_desc
            )

        // Not cached, so a deactivated Dhizuku stops being reported as available
        private fun ensureInit(context: Context): Boolean =
            runCatching { Dhizuku.init(context) }.getOrDefault(false)

        fun isAvailable(context: Context): Boolean = isOAndAbove && ensureInit(context)

        // Dhizuku.getVersionCode() is the server API's version, not the app's
        fun isOutdated(context: Context): Boolean = runCatching {
            if (!ensureInit(context)) return@runCatching false
            val packageInfo = context.packageManager
                .getPackageInfo(Dhizuku.getOwnerPackageName(), 0)

            @Suppress("DEPRECATION")
            val versionCode = if (Build.VERSION.SDK_INT >= 28) {
                packageInfo.longVersionCode
            } else {
                packageInfo.versionCode.toLong()
            }
            versionCode in 1L until MIN_DHIZUKU_VERSION_CODE
        }.getOrDefault(false)

        fun hasPermission(context: Context): Boolean = runCatching {
            ensureInit(context) && Dhizuku.isPermissionGranted()
        }.getOrDefault(false)

        suspend fun requestPermission(): Boolean = suspendCancellableCoroutine { continuation ->
            Dhizuku.requestPermission(object : DhizukuRequestPermissionListener() {
                override fun onRequestPermission(grantResult: Int) {
                    if (continuation.isActive) {
                        continuation.resume(grantResult == PackageManager.PERMISSION_GRANTED)
                    }
                }
            })
        }

        fun ownerPackageName(): String = runCatching {
            Dhizuku.getOwnerPackageName()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: DHIZUKU_PACKAGE_NAME
    }

    private class DhizukuServices(
        val packageInstaller: PackageInstaller,
        val installerService: IInterface
    )

    private enum class Phase {
        STAGING,
        READY,
        INSTALLING,
        STOPPED
    }

    // Sessions are in commit order: shared libraries first, main package last
    private class InstallTask(val packageName: String) {
        val operationLock = Any()
        var phase = Phase.STAGING
        val sessions = mutableListOf<SessionInfo>()
        var activeSessionId: Int? = null
    }

    // Lock order: a task's operationLock may be held while taking queueLock, never the reverse
    private val queueLock = Any()
    private val tasks = linkedMapOf<String, InstallTask>()

    @Volatile
    private var services: DhizukuServices? = null

    private val callback = object : PackageInstaller.SessionCallback() {
        override fun onCreated(sessionId: Int) {}

        override fun onBadgingChanged(sessionId: Int) {}

        override fun onActiveChanged(sessionId: Int, active: Boolean) {}

        override fun onProgressChanged(sessionId: Int, progress: Float) {
            val task = findTask { task ->
                task.activeSessionId == sessionId ||
                    task.sessions.any { it.sessionId == sessionId }
            }

            if (task != null && progress > 0.0) {
                AuroraApp.events.send(
                    InstallerEvent.Installing(
                        packageName = task.packageName,
                        progress = progress
                    )
                )
            }
        }

        override fun onFinished(sessionId: Int, success: Boolean) {
            val task = findTask { it.activeSessionId == sessionId } ?: return

            var advance = false
            var complete = false
            synchronized(task.operationLock) {
                if (task.activeSessionId != sessionId) return
                task.activeSessionId = null
                task.sessions.removeAll { it.sessionId == sessionId }
                when {
                    !success -> Unit

                    task.sessions.isEmpty() -> {
                        task.phase = Phase.STOPPED
                        complete = true
                    }

                    else -> {
                        task.phase = Phase.READY
                        advance = true
                    }
                }
            }

            when {
                // InstallerStatusReceiver reports the failure
                !success -> terminate(task)
                complete -> synchronized(queueLock) {
                    if (tasks[task.packageName] === task) {
                        tasks.remove(task.packageName)
                    }
                }

                advance -> startNext(task)
            }
        }
    }

    @Synchronized
    private fun services(): DhizukuServices {
        services?.let { return it }
        val created = dhizukuPackageInstaller()
        created.packageInstaller.registerSessionCallback(callback, Handler(Looper.getMainLooper()))
        services = created
        return created
    }

    // HiddenApiBypass is annotated for API 28, but the calls here also work on API 26
    @SuppressLint("NewApi", "PrivateApi")
    private fun dhizukuPackageInstaller(): DhizukuServices {
        val packageBinder = HiddenApiBypass.invoke(
            Class.forName("android.os.ServiceManager"),
            null,
            "getService",
            "package"
        ) as IBinder

        val packageManager = HiddenApiBypass.invoke(
            Class.forName("android.content.pm.IPackageManager\$Stub"),
            null,
            "asInterface",
            Dhizuku.binderWrapper(packageBinder)
        )
        val installerProxy = HiddenApiBypass.invoke(
            Class.forName("android.content.pm.IPackageManager"),
            packageManager,
            "getPackageInstaller"
        )
        val installerBinder = (installerProxy as IInterface).asBinder()

        val packageInstallerService = HiddenApiBypass.invoke(
            Class.forName("android.content.pm.IPackageInstaller\$Stub"),
            null,
            "asInterface",
            Dhizuku.binderWrapper(installerBinder)
        )

        val userId = Process.myUid() / 100_000
        val owner = ownerPackageName()
        val installerServiceClass = Class.forName("android.content.pm.IPackageInstaller")
        val installer = if (isSAndAbove) {
            HiddenApiBypass.getDeclaredConstructor(
                PackageInstaller::class.java,
                installerServiceClass,
                String::class.java,
                String::class.java,
                Int::class.javaPrimitiveType!!
            ).newInstance(packageInstallerService, owner, null, userId)
        } else {
            HiddenApiBypass.getDeclaredConstructor(
                PackageInstaller::class.java,
                installerServiceClass,
                String::class.java,
                Int::class.javaPrimitiveType!!
            ).newInstance(packageInstallerService, owner, userId)
        } as PackageInstaller
        return DhizukuServices(installer, packageInstallerService as IInterface)
    }

    // PackageInstaller.openSession() leaves the session binder unwrapped, and the system then
    // rejects writes with "Session does not belong to uid"
    @SuppressLint("NewApi", "PrivateApi")
    private fun openDhizukuSession(
        services: DhizukuServices,
        sessionId: Int
    ): PackageInstaller.Session {
        val rawSession = HiddenApiBypass.invoke(
            Class.forName("android.content.pm.IPackageInstaller"),
            services.installerService,
            "openSession",
            sessionId
        )
        val wrappedSession = HiddenApiBypass.invoke(
            Class.forName("android.content.pm.IPackageInstallerSession\$Stub"),
            null,
            "asInterface",
            Dhizuku.binderWrapper((rawSession as IInterface).asBinder())
        )
        val session = HiddenApiBypass.getDeclaredConstructor(
            PackageInstaller.Session::class.java,
            Class.forName("android.content.pm.IPackageInstallerSession")
        ).newInstance(wrappedSession) as PackageInstaller.Session
        return session
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun install(download: Download) {
        super.install(download)

        if (isOutdated(context)) {
            fail(download.packageName, context.getString(R.string.installer_dhizuku_outdated))
            return
        }

        // Registered before staging, so a concurrent request cannot start a second install
        val task = InstallTask(download.packageName)
        synchronized(queueLock) {
            if (tasks.containsKey(download.packageName)) {
                Log.i(TAG, "${download.packageName} already queued")
                return
            }
            tasks[download.packageName] = task
        }

        Log.i(TAG, "Received session install request for ${download.packageName}")
        val services = try {
            services()
        } catch (exception: Exception) {
            terminate(task)
            fail(
                download.packageName,
                exception.localizedMessage,
                exception.stackTraceToString()
            )
            return
        }

        try {
            for (sharedLib in download.sharedLibs) {
                // Shared library packages cannot be updated
                if (isSharedLibraryInstalled(
                        context,
                        sharedLib.packageName,
                        sharedLib.versionCode
                    )
                ) {
                    continue
                }
                if (!stageSession(task, services, download, sharedLib.packageName)) return
            }
            if (!stageSession(task, services, download, "")) return
        } catch (exception: Exception) {
            val wasStopped = synchronized(task.operationLock) { task.phase == Phase.STOPPED }
            terminate(task)
            if (!wasStopped) {
                fail(
                    download.packageName,
                    exception.localizedMessage,
                    exception.stackTraceToString()
                )
            }
            return
        }

        synchronized(task.operationLock) {
            if (task.phase == Phase.STOPPED) return
            task.phase = Phase.READY
        }
        startNext(task)
    }

    override fun cancelInstall(packageName: String) {
        val task = synchronized(queueLock) { tasks[packageName] } ?: return

        Log.i(TAG, "Abandoning staged session(s) for $packageName")
        synchronized(task.operationLock) {
            task.sessions.forEach { markSessionCancelled(it.sessionId) }
        }
        terminate(task)
        removeFromInstallQueue(packageName)
    }

    /** @return false if [task] was cancelled while staging. */
    @SuppressLint("NewApi")
    private fun stageSession(
        task: InstallTask,
        services: DhizukuServices,
        download: Download,
        sharedLibPkgName: String
    ): Boolean {
        if (synchronized(task.operationLock) { task.phase == Phase.STOPPED }) return false

        val target = sharedLibPkgName.ifBlank { download.packageName }
        val targetVersionCode = if (sharedLibPkgName.isBlank()) {
            download.versionCode
        } else {
            download.sharedLibs.first { it.packageName == sharedLibPkgName }.versionCode
        }
        val displayName = if (sharedLibPkgName.isBlank()) download.displayName else ""

        val files = getFiles(download.packageName, download.versionCode, sharedLibPkgName)
        if (files.isEmpty()) {
            throw IOException(context.getString(R.string.installer_status_failure_session))
        }

        // No installer package or update ownership: the session belongs to Dhizuku
        val params = SessionParams(SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(target)
            setSize(files.sumOf { it.length() })
            setInstallLocation(PackageInfo.INSTALL_LOCATION_AUTO)
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            if (isSAndAbove) {
                setRequireUserAction(SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            if (isTAndAbove) {
                setPackageSource(PACKAGE_SOURCE_STORE)
            }
        }
        val installFlagsField = HiddenApiBypass.getInstanceFields(SessionParams::class.java)
            .firstOrNull { it.name == "installFlags" }
        if (installFlagsField != null) {
            val flags = installFlagsField.getInt(params)
            installFlagsField.setInt(params, flags or INSTALL_REPLACE_EXISTING)
        }

        val sessionId = services.packageInstaller.createSession(params)
        val sessionInfo = SessionInfo(sessionId, target, targetVersionCode, displayName)
        val registered = synchronized(task.operationLock) {
            if (task.phase == Phase.STOPPED) {
                false
            } else {
                task.sessions.add(sessionInfo)
                true
            }
        }
        if (!registered) {
            abandonQuietly(sessionId)
            return false
        }

        Log.i(TAG, "Writing splits to session $sessionId for $target")
        openDhizukuSession(services, sessionId).use { session ->
            files.forEach { file ->
                file.inputStream().use { input ->
                    session.openWrite(file.name, 0, file.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
            }
        }

        return synchronized(task.operationLock) { task.phase != Phase.STOPPED }
    }

    private fun findTask(predicate: (InstallTask) -> Boolean): InstallTask? {
        val snapshot = synchronized(queueLock) { tasks.values.toList() }
        return snapshot.firstOrNull { task ->
            synchronized(task.operationLock) { predicate(task) }
        }
    }

    private fun startNext(task: InstallTask) {
        val sessionInfo = synchronized(task.operationLock) {
            val registered = synchronized(queueLock) { tasks[task.packageName] === task }
            if (!registered || task.phase != Phase.READY || task.activeSessionId != null) return

            val next = task.sessions.firstOrNull() ?: return
            task.activeSessionId = next.sessionId
            task.phase = Phase.INSTALLING
            next
        }

        // Binder calls through Dhizuku, made without the lock: the session callback takes it on
        // the main thread, which would wait on them
        try {
            Log.i(TAG, "Starting install session for ${sessionInfo.packageName}")
            val services = services()
            if (services.packageInstaller.getSessionInfo(sessionInfo.sessionId) == null) {
                Log.e(TAG, "Session ${sessionInfo.sessionId} is no longer valid.")
                terminate(task)
                removeFromInstallQueue(task.packageName)
                return
            }
            openDhizukuSession(services, sessionInfo.sessionId).use { session ->
                session.commit(getCallbackIntent(task, sessionInfo))
            }
        } catch (exception: Exception) {
            // A cancel meanwhile abandoned the session, and it can no longer be committed
            val wasStopped = synchronized(task.operationLock) { task.phase == Phase.STOPPED }
            Log.e(TAG, "Error committing session: ${exception.message}")
            terminate(task)
            if (!wasStopped) {
                fail(
                    task.packageName,
                    exception.localizedMessage,
                    exception.stackTraceToString()
                )
            }
        }
    }

    private fun terminate(task: InstallTask) {
        val toAbandon = synchronized(task.operationLock) {
            task.phase = Phase.STOPPED
            task.activeSessionId = null
            task.sessions.toList().also { task.sessions.clear() }
        }
        synchronized(queueLock) {
            if (tasks[task.packageName] === task) {
                tasks.remove(task.packageName)
            }
        }
        toAbandon.forEach { abandonQuietly(it.sessionId) }
    }

    private fun abandonQuietly(sessionId: Int) {
        runCatching { services().packageInstaller.abandonSession(sessionId) }
    }

    private fun getCallbackIntent(task: InstallTask, sessionInfo: SessionInfo) =
        PendingIntentCompat.getBroadcast(
            context,
            sessionInfo.sessionId,
            Intent(context, InstallerStatusReceiver::class.java).apply {
                action = ACTION_INSTALL_STATUS
                setPackage(context.packageName)
                addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                putExtra(EXTRA_SESSION_ID, sessionInfo.sessionId)
                putExtra(EXTRA_PACKAGE_NAME, sessionInfo.packageName)
                putExtra(EXTRA_VERSION_CODE, sessionInfo.versionCode)
                putExtra(EXTRA_DISPLAY_NAME, sessionInfo.displayName)
                putExtra(EXTRA_MAIN_PACKAGE_NAME, task.packageName)
                putExtra(EXTRA_DHIZUKU_INSTALL, sessionInfo.packageName == task.packageName)
            },
            PendingIntent.FLAG_UPDATE_CURRENT,
            true
        )!!.intentSender

    private fun fail(packageName: String, error: String?, extra: String? = null) {
        removeFromInstallQueue(packageName)
        postError(
            packageName,
            error ?: context.getString(R.string.installer_status_failure),
            extra ?: context.getString(R.string.installer_dhizuku_unavailable)
        )
    }
}
