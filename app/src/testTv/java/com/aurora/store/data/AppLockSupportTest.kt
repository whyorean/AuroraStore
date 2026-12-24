/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppLockSupportTest {

    @Test
    fun appLockIsNotOfferedOnTv() {
        assertThat(AppLockManager.isSupported).isFalse()
    }
}
