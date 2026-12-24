/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import com.aurora.store.data.model.AppState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppActionsTest {

    @Test
    fun notInstalledWithTwoAccounts() {
        assertThat(appActions(AppState.Unavailable, canAcquire = true, accountCount = 2))
            .containsExactly(AppAction.MANUAL_DOWNLOAD, AppAction.OTHER_ACCOUNT).inOrder()
    }

    @Test
    fun installedOffersAppInfoButNoOtherAccount() {
        assertThat(
            appActions(AppState.Installed("1.0", 1), canAcquire = true, accountCount = 2)
        ).containsExactly(AppAction.MANUAL_DOWNLOAD, AppAction.APP_INFO).inOrder()
    }

    @Test
    fun updatableOffersAll() {
        assertThat(appActions(AppState.Updatable, canAcquire = true, accountCount = 3))
            .containsExactly(
                AppAction.MANUAL_DOWNLOAD,
                AppAction.OTHER_ACCOUNT,
                AppAction.APP_INFO
            ).inOrder()
    }

    @Test
    fun singleAccountHasNoOtherAccount() {
        assertThat(appActions(AppState.Unavailable, canAcquire = true, accountCount = 1))
            .containsExactly(AppAction.MANUAL_DOWNLOAD)
    }

    @Test
    fun paidAppTheAccountCannotGetHasNoManualDownload() {
        assertThat(appActions(AppState.Unavailable, canAcquire = false, accountCount = 1))
            .isEmpty()
    }

    @Test
    fun downloadInProgressOffersNothing() {
        assertThat(appActions(AppState.Queued, canAcquire = true, accountCount = 2)).isEmpty()
    }
}
