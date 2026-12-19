/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.activity

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import com.aurora.Constants.PACKAGE_NAME_PLAY_STORE
import com.aurora.store.BuildConfig
import com.aurora.store.data.installer.MicroGInstaller.Companion.buildMicroGInstallIntent
import com.aurora.store.data.room.download.Download
import com.aurora.store.util.PackageUtil
import java.io.File

private const val TAG = "MicroGInstallerActivity"

class MicroGInstallerActivity : Activity() {

    companion object {
        private const val REQUEST_CODE = 1001
        const val EXTRA_FILES = "extra_files"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        private const val EXTRA_DISPLAY_NAME = "extra_display_name"
        private const val EXTRA_VERSION_CODE = "extra_version_code"

        fun intent(context: Context, download: Download, files: List<File>): Intent {
            val uris = files.map { file ->
                val uri = FileProvider.getUriForFile(
                    context,
                    "${BuildConfig.APPLICATION_ID}.fileProvider",
                    file
                )

                context.grantUriPermission(
                    PACKAGE_NAME_PLAY_STORE,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )

                uri
            }

            return Intent(context, MicroGInstallerActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(EXTRA_PACKAGE_NAME, download.packageName)
                putExtra(EXTRA_DISPLAY_NAME, download.displayName)
                putExtra(EXTRA_VERSION_CODE, download.versionCode)
                putExtra(EXTRA_FILES, ArrayList(uris))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val files: ArrayList<Uri>? =
            IntentCompat.getParcelableArrayListExtra(intent, EXTRA_FILES, Uri::class.java)

        if (files.isNullOrEmpty()) {
            Log.e(TAG, "No files provided, cannot proceed with MicroG installation")
            report(ExternalInstallOutcome.FAILED)
            return finish()
        }

        // Recreated (a rotation) while the install screen is up: it is still up, and still ours
        if (savedInstanceState != null) return

        try {
            startActivityForResult(buildMicroGInstallIntent(files), REQUEST_CODE)
        } catch (exception: ActivityNotFoundException) {
            Log.e(TAG, "microG companion is gone", exception)
            report(ExternalInstallOutcome.FAILED)
            finish()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CODE) return

        // microG documents no result: a cancel while it still installs is corrected by the
        // package broadcast, which marks the download installed
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: return finish()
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
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: return
        reportExternalInstall(
            context = applicationContext,
            outcome = outcome,
            packageName = packageName,
            displayName = intent.getStringExtra(EXTRA_DISPLAY_NAME) ?: packageName,
            // microG shows its own failures
            notifyFailure = false
        )
    }
}
