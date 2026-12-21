/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import com.aurora.store.data.room.download.Download

sealed class ViewState {
    inline fun <reified T> ViewState.getDataAs(): T = (this as? Success<*>)?.data as T

    data object Loading : ViewState()
    data object Empty : ViewState()
    data class Error(val error: String?) : ViewState()
    data class Status(val status: String?) : ViewState()
    data class Success<T>(val data: T) : ViewState()
}

sealed class AuthState {
    data object Init : AuthState()
    data object Available : AuthState()
    data object Unavailable : AuthState()
    data object SignedIn : AuthState()
    data object SignedOut : AuthState()
    data object Valid : AuthState()
    data object Fetching : AuthState()
    data object Verifying : AuthState()
    data class PendingAccountManager(val email: String, val token: String) : AuthState()

    data class Failed(val status: String, val dispenserProblem: Boolean = false) : AuthState()
}

/**
 * Possible states of an app to show appropriate actions on UI
 */
sealed class AppState {
    data class Downloading(
        val progress: Float,
        val speed: Long,
        val timeRemaining: Long
    ) : AppState()

    data object Queued : AppState()
    data object Purchasing : AppState()
    data object Verifying : AppState()
    data class Installing(val progress: Float) : AppState()
    data class Error(val error: Throwable? = null) : AppState()
    data class Installed(val versionName: String, val versionCode: Long) : AppState()
    data object Archived : AppState()
    data object Updatable : AppState()
    data object Unavailable : AppState()
    data object Loading : AppState()

    /**
     * Whether there is some sort of ongoing process related to the app
     */
    fun inProgress(): Boolean = this is Downloading ||
        this is Installing ||
        this is Purchasing ||
        this is Queued ||
        this is Verifying

    /**
     * Determinate progress (0..100) of the process related to the app; 0 when no
     * determinate value is available (e.g. installing, where the indicator should
     * be indeterminate).
     */
    fun progress(): Float = when (this) {
        is Downloading -> progress
        else -> 0F
    }
}

/**
 * COMPLETED shows as Installing until the installer's first event. A stale COMPLETED row
 * is recognised by the installed version reaching the download's: "installed" alone
 * would match the old version mid-update.
 * @param installedVersionCode 0 when the app is not installed
 */
/** [download] is null once its row is gone, which leaves nothing in progress. */
internal fun followedState(
    current: AppState,
    download: Download?,
    installedVersionCode: Long,
    defaultState: () -> AppState
): AppState = when {
    download != null -> appStateFor(download, installedVersionCode, defaultState)
    current.inProgress() -> defaultState()
    else -> current
}

internal fun appStateFor(
    download: Download,
    installedVersionCode: Long,
    defaultState: () -> AppState
): AppState = when (download.status) {
    DownloadStatus.DOWNLOADING -> AppState.Downloading(
        download.progress.toFloat(),
        download.speed,
        download.timeRemaining
    )

    DownloadStatus.QUEUED -> AppState.Queued

    DownloadStatus.PURCHASING -> AppState.Purchasing

    DownloadStatus.VERIFYING -> AppState.Verifying

    DownloadStatus.COMPLETED,
    DownloadStatus.INSTALLING ->
        if (installedVersionCode >=
            download.versionCode
        ) {
            defaultState()
        } else {
            AppState.Installing(0F)
        }

    else -> defaultState()
}
