/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-FileCopyrightText: 2023 grrfe <grrfe@420blaze.it>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.installer

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.EXTRA_SESSION_ID
import android.content.pm.PackageInstaller.PACKAGE_SOURCE_STORE
import android.content.pm.PackageInstaller.SessionParams
import android.content.pm.PackageManager
import android.os.Process
import android.util.Log
import androidx.core.app.PendingIntentCompat
import com.aurora.extensions.isNAndAbove
import com.aurora.extensions.isOAndAbove
import com.aurora.extensions.isSAndAbove
import com.aurora.extensions.isTAndAbove
import com.aurora.extensions.isUAndAbove
import com.aurora.extensions.runOnUiThread
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.installer.AppInstaller.Companion.ACTION_INSTALL_STATUS
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_DISPLAY_NAME
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_MAIN_PACKAGE_NAME
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_PACKAGE_NAME
import com.aurora.store.data.installer.AppInstaller.Companion.EXTRA_VERSION_CODE
import com.aurora.store.data.installer.base.InstallerBase
import com.aurora.store.data.model.BuildType
import com.aurora.store.data.model.Installer
import com.aurora.store.data.model.InstallerInfo
import com.aurora.store.data.model.SessionInfo
import com.aurora.store.data.receiver.InstallerStatusReceiver
import com.aurora.store.data.room.download.Download
import com.aurora.store.util.PackageUtil.isSharedLibraryInstalled
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "SessionInstaller"

@Singleton
class SessionInstaller @Inject constructor(
    @ApplicationContext private val context: Context
) : InstallerBase(context) {

    val currentSessionId: Int?
        get() = synchronized(queueLock) { enqueuedSessions.firstOrNull()?.lastOrNull()?.sessionId }

    private val packageInstaller = context.packageManager.packageInstaller

    // The queue is touched from install() on worker/IO threads, from the PackageInstaller
    // callback on the main thread and from cancelInstall(): every access goes through this lock.
    // Never hold it while staging, which copies the APKs.
    private val queueLock = Any()
    private val enqueuedSessions = mutableListOf<MutableSet<SessionInfo>>()
    private val committedSessions: MutableSet<Int> =
        Collections.newSetFromMap(ConcurrentHashMap())

    val callback = object : PackageInstaller.SessionCallback() {
        override fun onCreated(sessionId: Int) {}

        override fun onBadgingChanged(sessionId: Int) {}

        override fun onActiveChanged(sessionId: Int, active: Boolean) {}

        override fun onProgressChanged(sessionId: Int, progress: Float) {
            val packageName = synchronized(queueLock) {
                enqueuedSessions
                    .find { set -> set.any { it.sessionId == sessionId } }
                    ?.first()
                    ?.packageName
            }

            if (packageName != null && progress > 0.0) {
                AuroraApp.events.send(
                    InstallerEvent.Installing(
                        packageName = packageName,
                        progress = progress
                    )
                )
            }
        }

        override fun onFinished(sessionId: Int, success: Boolean) {
            committedSessions.remove(sessionId)
            InstallerBase.confirmationDone(sessionId)

            val abandoned = synchronized(queueLock) {
                val sessionSet =
                    enqueuedSessions.find { it.any { session -> session.sessionId == sessionId } }
                        ?: return
                val settled = sessionSet.settle(sessionId, success) ?: return

                settled.next?.let {
                    commitInstall(it)
                    return
                }

                enqueuedSessions.removeAll { it.isEmpty() }
                commitNextPending()
                settled.abandoned
            }

            // A shared library failed or was declined: the app it is for goes with it, rather
            // than its own prompt coming up next, for an install that can't work
            abandoned.forEach {
                Log.i(
                    TAG,
                    "Abandoning ${it.packageName}, a shared library it needs wasn't installed"
                )
                markSessionCancelled(it.sessionId)
                runCatching { packageInstaller.abandonSession(it.sessionId) }
                removeFromInstallQueue(it.packageName)
            }
        }
    }

    companion object {

        val installerInfo: InstallerInfo
            get() = InstallerInfo(
                id = 0,
                installer = Installer.SESSION,
                installerPackageNames = BuildType.PACKAGE_NAMES,
                title = R.string.pref_install_mode_session,
                subtitle = R.string.session_installer_subtitle,
                description = R.string.session_installer_desc
            )
    }

    init {
        runOnUiThread { packageInstaller.registerSessionCallback(callback) }
    }

    override fun install(download: Download) {
        super.install(download)

        val repeat = synchronized(queueLock) {
            findQueued(download.packageName)?.first()?.let { head ->
                val action = repeatInstallAction(
                    headCommitted = head.sessionId in committedSessions,
                    awaitsConfirmation = InstallerBase.confirmationFor(head.sessionId) != null
                )
                if (action == RepeatInstallAction.COMMIT) commitInstall(head)
                head to action
            }
        }
        if (repeat != null) {
            val (head, action) = repeat
            Log.i(TAG, "${download.packageName} already queued ($action)")
            if (action != RepeatInstallAction.COMMIT) removeFromInstallQueue(head.packageName)
            if (action == RepeatInstallAction.SHOW_CONFIRMATION) {
                InstallerBase.confirmationFor(head.sessionId)?.let { confirm ->
                    startInstallActivity(head.packageName, download.displayName, confirm)
                }
            }
            return
        }

        Log.i(TAG, "Received session install request for ${download.packageName}")
        val sessionInfoSet = linkedSetOf<SessionInfo>()

        // All or nothing: the app can't be installed without the libraries it needs. A failed
        // staging has already reported the error and left the queue (see stageInstall).
        fun abandonStaged() = sessionInfoSet.forEach {
            runCatching { packageInstaller.abandonSession(it.sessionId) }
        }

        // Staging copies every APK: do it without holding the queue lock
        for (lib in download.sharedLibs) {
            // Shared library packages cannot be updated
            if (isSharedLibraryInstalled(context, lib.packageName, lib.versionCode)) continue

            val sessionId =
                stageInstall(download, lib.packageName)
            if (sessionId == null) return abandonStaged()

            sessionInfoSet.add(
                SessionInfo(
                    sessionId,
                    lib.packageName,
                    lib.versionCode,
                    mainPackageName = download.packageName
                )
            )
        }

        val sessionId = stageInstall(download)
            ?: return abandonStaged()
        sessionInfoSet.add(
            SessionInfo(sessionId, download.packageName, download.versionCode, download.displayName)
        )

        synchronized(queueLock) {
            // Another call may have queued this app while this one was staging
            val queuedMeanwhile = findQueued(download.packageName)
            if (queuedMeanwhile != null) {
                Log.i(TAG, "${download.packageName} was queued meanwhile, dropping this staging")
                sessionInfoSet.forEach {
                    runCatching { packageInstaller.abandonSession(it.sessionId) }
                }
                commitInstall(queuedMeanwhile.first())
                return
            }

            // Enqueue and trigger installation
            enqueuedSessions.add(sessionInfoSet)
            commitInstall(sessionInfoSet.first())
        }
    }

    /** The queued set holding [packageName]; call with [queueLock] held. */
    private fun findQueued(packageName: String): MutableSet<SessionInfo>? =
        enqueuedSessions.find { set -> set.any { it.packageName == packageName } }

    override fun cancelInstall(packageName: String) {
        synchronized(queueLock) {
            val sessionSet = findQueued(packageName) ?: return

            Log.i(TAG, "Abandoning staged session(s) for $packageName")
            sessionSet.forEach {
                markSessionCancelled(it.sessionId)
                runCatching { packageInstaller.abandonSession(it.sessionId) }
                committedSessions.remove(it.sessionId)
                InstallerBase.confirmationDone(it.sessionId)
            }
            enqueuedSessions.remove(sessionSet)
        }
        removeFromInstallQueue(packageName)
    }

    /**
     * Commits the head of the first queued set that isn't already in flight.
     *
     * Re-committing a session that is still waiting on the system's install confirmation makes
     * PackageInstallerSession swap in the new status receiver and re-dispatch, which fires a
     * second STATUS_PENDING_USER_ACTION and puts a duplicate confirmation dialog on screen. One
     * of the two installs the app, the other is left resolving a session that no longer exists
     * and lands the user on the system's "Can't install app" screen.
     */
    private fun commitNextPending() {
        synchronized(queueLock) {
            enqueuedSessions
                .mapNotNull { it.firstOrNull() }
                .firstOrNull { it.sessionId !in committedSessions }
                ?.let(::commitInstall)
        }
    }

    private fun stageInstall(download: Download, sharedLibPkgName: String = ""): Int? {
        val packageName = download.packageName
        val resolvedPackageName = sharedLibPkgName.ifBlank { packageName }
        val files = getFiles(download, sharedLibPkgName)

        // Size hint lets the system reserve space (and evict its cache) for the staged copy.
        val totalSize = runCatching { files.sumOf { it.length() } }.getOrDefault(0L)

        // Anything thrown here, not only an IOException (a full disk, a session the system
        // refuses), abandons the session: a staged copy left behind holds its space until the
        // next cold start
        var sessionId: Int? = null
        return try {
            // A missing file: an incomplete set must not be installed
            if (files.isEmpty()) {
                throw IOException(context.getString(R.string.installer_status_failure_session))
            }
            val id = packageInstaller.createSession(
                buildSessionParams(resolvedPackageName, totalSize)
            )
            sessionId = id
            packageInstaller.openSession(id).use { session ->
                Log.i(TAG, "Writing splits to session for $packageName")
                files.forEach { file ->
                    file.inputStream().use { input ->
                        session.openWrite(
                            "${resolvedPackageName}_${file.name}",
                            0,
                            file.length()
                        ).use { output ->
                            input.copyTo(output)
                            session.fsync(output)
                        }
                    }
                }
            }
            id
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to stage $resolvedPackageName", exception)
            sessionId?.let { runCatching { packageInstaller.abandonSession(it) } }
            removeFromInstallQueue(packageName)
            postError(packageName, exception.localizedMessage, exception.stackTraceToString())
            null
        }
    }

    private fun buildSessionParams(packageName: String, totalSize: Long = 0L): SessionParams =
        SessionParams(SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            if (totalSize > 0) setSize(totalSize)
            setInstallLocation(PackageInfo.INSTALL_LOCATION_AUTO)
            if (isNAndAbove) {
                setOriginatingUid(Process.myUid())
            }
            if (isOAndAbove) {
                setInstallReason(PackageManager.INSTALL_REASON_USER)
            }
            if (isSAndAbove) {
                setRequireUserAction(SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            if (isTAndAbove) {
                setPackageSource(PACKAGE_SOURCE_STORE)
            }
            if (isUAndAbove) {
                setInstallerPackageName(context.packageName)
                setRequestUpdateOwnership(true)
                setApplicationEnabledSettingPersistent()
            }
        }

    private fun commitInstall(sessionInfo: SessionInfo) {
        try {
            Log.i(TAG, "Starting install session for ${sessionInfo.packageName}")

            val existingSessionInfo = packageInstaller.getSessionInfo(sessionInfo.sessionId)
            if (existingSessionInfo == null) {
                Log.e(TAG, "Session ${sessionInfo.sessionId} is no longer valid.")
                removeFromInstallQueue(sessionInfo.packageName)
                return postError(
                    sessionInfo.packageName,
                    context.getString(R.string.installer_status_failure),
                    "Session ${sessionInfo.sessionId} is no longer valid"
                )
            }

            commitSession(sessionInfo)
        } catch (e: Exception) {
            Log.e(TAG, "Error committing session: ${e.message}")
            removeFromInstallQueue(sessionInfo.packageName)
            postError(sessionInfo.packageName, e.localizedMessage, e.stackTraceToString())
        }
    }

    private fun commitSession(sessionInfo: SessionInfo) {
        try {
            committedSessions.add(sessionInfo.sessionId)
            val session = packageInstaller.openSession(sessionInfo.sessionId)
            session.commit(getCallBackIntent(sessionInfo)!!.intentSender)
            session.close()
        } catch (e: Exception) {
            committedSessions.remove(sessionInfo.sessionId)
            Log.e(TAG, "Error committing session: ${e.message}")
            postError(sessionInfo.packageName, e.localizedMessage, e.stackTraceToString())
        } finally {
            removeFromInstallQueue(sessionInfo.packageName)
        }
    }

    private fun getCallBackIntent(sessionInfo: SessionInfo): PendingIntent? {
        val callBackIntent = Intent(context, InstallerStatusReceiver::class.java).apply {
            action = ACTION_INSTALL_STATUS
            setPackage(context.packageName)
            putExtra(EXTRA_SESSION_ID, sessionInfo.sessionId)
            putExtra(EXTRA_PACKAGE_NAME, sessionInfo.packageName)
            putExtra(EXTRA_VERSION_CODE, sessionInfo.versionCode)
            putExtra(EXTRA_DISPLAY_NAME, sessionInfo.displayName)
            sessionInfo.mainPackageName?.let { putExtra(EXTRA_MAIN_PACKAGE_NAME, it) }
            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        }

        return PendingIntentCompat.getBroadcast(
            context,
            sessionInfo.sessionId,
            callBackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT,
            true
        )
    }

    enum class ServiceResultCode(val code: Int, val reason: String) {
        SUCCESS(0, "Request successful"),
        SERVICE_VERSION_UPDATE_REQUIRED(2, "Interface depends on a higher version"),
        SERVICE_INVALID(4, "Service is invalid"),
        METHOD_UNSUPPORTED(5, "Interface is not supported"),
        RESOLUTION_REQUIRED(6, "Needs to be resolved by opening PendingIntent"),
        NETWORK_ERROR(7, "Network exception, unable to complete interface request"),
        INTERNAL_ERROR(8, "Internal code error, incorrect parameter transmission in scenario"),
        TIMEOUT(10, "Interface access timeout return"),
        DEAD_CLIENT(12, "Current client is unavailable"),
        RESPONSE_ERROR(13, "Server returns abnormal response"),
        PROTOCOL_ERROR(15, "Not signed Huawei App Market agreement");

        companion object {
            fun fromCode(code: Int): ServiceResultCode? = entries.find { it.code == code }
        }
    }
}

internal enum class RepeatInstallAction { COMMIT, SHOW_CONFIRMATION, NOTHING }

/**
 * Committing a queued session again makes the system dispatch it twice (a second
 * confirmation, or "Can't install app" for the loser): reshow or leave it instead.
 */
internal fun repeatInstallAction(
    headCommitted: Boolean,
    awaitsConfirmation: Boolean
): RepeatInstallAction = when {
    !headCommitted -> RepeatInstallAction.COMMIT
    awaitsConfirmation -> RepeatInstallAction.SHOW_CONFIRMATION
    else -> RepeatInstallAction.NOTHING
}
