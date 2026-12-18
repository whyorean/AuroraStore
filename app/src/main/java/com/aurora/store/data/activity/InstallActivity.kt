/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.activity

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller.SessionCallback
import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.aurora.store.AuroraApp
import com.aurora.store.data.helper.DownloadHelper
import com.aurora.store.data.installer.SessionInstaller
import com.aurora.store.data.room.download.Download
import dagger.hilt.android.AndroidEntryPoint
import java.lang.ref.WeakReference
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "InstallActivity"

@AndroidEntryPoint
class InstallActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_PACKAGE_NAME = "PACKAGE_NAME"
        private const val EXTRA_VERSION_CODE = "VERSION_CODE"

        /**
         * Carries only the package name and version: the system keeps this intent for a
         * notification action, and a whole download can approach the binder transaction limit.
         */
        fun intent(context: Context, download: Download): Intent =
            Intent(context, InstallActivity::class.java)
                .putExtra(EXTRA_PACKAGE_NAME, download.packageName)
                .putExtra(EXTRA_VERSION_CODE, download.versionCode)
    }

    @Inject
    lateinit var sessionInstaller: SessionInstaller

    @Inject
    lateinit var downloadHelper: DownloadHelper

    private var sessionCallback: SessionCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val target = intent.getStringExtra(EXTRA_PACKAGE_NAME)
        val versionCode = intent.getLongExtra(EXTRA_VERSION_CODE, -1)

        if (target != null) {
            val callback = FinishWhenInstalled(this, sessionInstaller)
            sessionCallback = callback
            packageManager.packageInstaller.registerSessionCallback(callback)
            install(target, versionCode)
        } else {
            Log.e(TAG, "InstallActivity triggered without a package name, bailing out!")
            finish()
        }
    }

    override fun onDestroy() {
        sessionCallback?.let { packageManager.packageInstaller.unregisterSessionCallback(it) }
        super.onDestroy()
    }

    private fun install(target: String, versionCode: Long) {
        // Process scope on purpose: a rotation must not cancel staging half way through the copy
        AuroraApp.scope.launch(Dispatchers.IO) {
            try {
                val download = downloadHelper.getDownload(target)
                    ?.takeIf { it.versionCode == versionCode }
                    ?: error("No finished download of $target ($versionCode) to install")
                sessionInstaller.install(download)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to install $target", exception)
                withContext(Dispatchers.Main) { finish() }
            }
        }
    }
}

/**
 * Holds the activity weakly: the system keeps a session callback's binder until its own
 * garbage collection, well after it is unregistered.
 */
private class FinishWhenInstalled(
    activity: InstallActivity,
    private val sessionInstaller: SessionInstaller
) : SessionCallback() {

    private val activity = WeakReference(activity)

    override fun onCreated(sessionId: Int) {}

    override fun onBadgingChanged(sessionId: Int) {}

    override fun onActiveChanged(sessionId: Int, active: Boolean) {}

    override fun onProgressChanged(sessionId: Int, progress: Float) {}

    override fun onFinished(sessionId: Int, success: Boolean) {
        if (sessionInstaller.currentSessionId == sessionId) {
            Log.i(TAG, "Install finished with status code: $success")
            activity.get()?.finish()
        }
    }
}
