/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TvSupportFlavorTest {

    @Test
    fun tvBuildIsTv() {
        assertThat(TvSupport.isTv).isTrue()
    }
}
