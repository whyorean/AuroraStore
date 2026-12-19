/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.activity

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.core.content.IntentCompat
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.room.download.Download
import com.aurora.store.util.NotificationUtil
import com.aurora.store.util.PackageUtil

private const val TAG = "ExternalInstallActivity"

internal enum class ExternalInstallOutcome { INSTALLED, CANCELLED, FAILED }

/**
 * The installed version decides first. RESULT_OK is trusted without it, as the package
 * broadcast can land after the result.
 */
internal fun externalInstallOutcome(
    resultCode: Int,
    installedVersion: Long?,
    targetVersion: Long
): ExternalInstallOutcome = when {
    (installedVersion ?: 0) >= targetVersion -> ExternalInstallOutcome.INSTALLED
    resultCode == Activity.RESULT_OK -> ExternalInstallOutcome.INSTALLED
    resultCode == Activity.RESULT_CANCELED -> ExternalInstallOutcome.CANCELLED
    else -> ExternalInstallOutcome.FAILED
}

/** A success is left to the package broadcast. */
internal fun reportExternalInstall(
    context: Context,
    outcome: ExternalInstallOutcome,
    packageName: String,
    displayName: String,
    notifyFailure: Boolean
) {
    Log.i(TAG, "$packageName: $outcome")
    if (outcome == ExternalInstallOutcome.INSTALLED) return

    val cancelled = outcome == ExternalInstallOutcome.CANCELLED
    val error = context.getString(
        if (cancelled) R.string.installer_status_aborted else R.string.installer_status_failure
    )

    AuroraApp.enqueuedInstalls.remove(packageName)
    if (!cancelled && notifyFailure) {
        NotificationUtil.notifyInstallFailed(context, packageName, displayName, error)
    }
    AuroraApp.events.send(
        InstallerEvent.Failed(packageName = packageName, error = error, cancelled = cancelled)
    )
}

/**
 * Starts the native install screen for a result: a plain startActivity gets none, and a
 * declined or failed install would sit at INSTALLING.
 */
class ExternalInstallActivity : Activity() {

    companion object {
        private const val REQUEST_CODE = 1002
        private const val EXTRA_PACKAGE_NAME = "extra_package_name"
        private const val EXTRA_DISPLAY_NAME = "extra_display_name"
        private const val EXTRA_VERSION_CODE = "extra_version_code"

        /**
         * Starts [installIntent], which must not be [Intent.FLAG_ACTIVITY_NEW_TASK]: a screen in
         * another task answers at once, with no result.
         */
        fun intent(context: Context, installIntent: Intent, download: Download): Intent =
            Intent(context, ExternalInstallActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(Intent.EXTRA_INTENT, installIntent)
                .putExtra(EXTRA_PACKAGE_NAME, download.packageName)
                .putExtra(EXTRA_DISPLAY_NAME, download.displayName)
                .putExtra(EXTRA_VERSION_CODE, download.versionCode)
    }

    private val packageNameExtra: String?
        get() = intent.getStringExtra(EXTRA_PACKAGE_NAME)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Recreated (a rotation) while the install screen is up: it is still up, and still ours
        if (savedInstanceState != null) return

        val installIntent =
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
        val packageName = packageNameExtra
        if (installIntent == null || packageName == null) {
            Log.e(TAG, "Started without an install intent or a package name")
            return finish()
        }

        try {
            startActivityForResult(installIntent, REQUEST_CODE)
        } catch (exception: ActivityNotFoundException) {
            Log.e(TAG, "No install screen for $packageName", exception)
            report(ExternalInstallOutcome.FAILED)
            finish()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CODE) return

        val packageName = packageNameExtra ?: return finish()
        val installedVersion = PackageUtil.getInstalledVersionCode(this, packageName)
            .takeIf { it > 0 }
        report(
            externalInstallOutcome(
                resultCode,
                installedVersion,
                intent.getLongExtra(EXTRA_VERSION_CODE, Long.MAX_VALUE)
            )
        )
        finish()
    }

    private fun report(outcome: ExternalInstallOutcome) {
        val packageName = packageNameExtra ?: return
        reportExternalInstall(
            context = applicationContext,
            outcome = outcome,
            packageName = packageName,
            displayName = intent.getStringExtra(EXTRA_DISPLAY_NAME) ?: packageName,
            // With EXTRA_RETURN_RESULT the system screen shows no failure of its own
            notifyFailure = true
        )
    }
}
