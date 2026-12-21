/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details

import android.os.Parcelable
import com.aurora.gplayapi.model.App
import com.aurora.store.data.room.download.OlderVersionApproval
import kotlinx.parcelize.Parcelize

/**
 * Kept while the install waits on the permission or microG pane, so going on installs
 * what was asked for. Only the version code, not the [App], to stay small in saved state.
 */
@Parcelize
data class InstallRequest(
    val versionCode: Long? = null,
    val versionName: String = "",
    val accountId: String? = null,
    val olderVersionApproval: OlderVersionApproval = OlderVersionApproval.NONE
) : Parcelable {

    fun appFrom(app: App): App = versionCode?.let { app.atVersion(it, versionName) } ?: app
}

/** Blank [versionName] when it isn't known: the latest version's name would be wrong. */
fun App.atVersion(versionCode: Long, versionName: String): App = copy(
    versionCode = versionCode,
    versionName = versionName,
    dependencies = dependencies.copy(
        dependentLibraries = dependencies.dependentLibraries.map { lib ->
            lib.copy(versionCode = versionCode)
        }
    )
)
