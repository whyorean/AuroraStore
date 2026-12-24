/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details

import com.aurora.gplayapi.model.App
import com.aurora.store.data.model.AppState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AccountSwitchOfferTest {

    private val paid = App(packageName = "com.example", isFree = false, price = "$2.99")

    @Test
    fun aPaidAppNotYetInstalledOffersAnotherAccount() {
        assertThat(offersAccountSwitch(paid, AppState.Unavailable)).isTrue()
    }

    @Test
    fun aFreeAppOrOneWithoutAPriceOffersNothing() {
        assertThat(offersAccountSwitch(paid.copy(isFree = true), AppState.Unavailable)).isFalse()
        assertThat(offersAccountSwitch(paid.copy(price = ""), AppState.Unavailable)).isFalse()
    }

    @Test
    fun anInstalledOrDownloadingAppOffersNothing() {
        listOf(
            AppState.Installed("1.0", 1),
            AppState.Updatable,
            AppState.Queued,
            AppState.Downloading(10f, 0, 0)
        ).forEach { assertThat(offersAccountSwitch(paid, it)).isFalse() }
    }
}
