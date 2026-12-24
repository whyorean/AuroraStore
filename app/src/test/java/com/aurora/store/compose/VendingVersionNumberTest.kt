/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose

import com.aurora.store.compose.ui.preferences.compatibility.vendingVersionNumber
import org.junit.Assert.assertEquals
import org.junit.Test

class VendingVersionNumberTest {

    @Test
    fun theVersionNumberIsTakenFromTheBuildString() {
        assertEquals("7.9.80", vendingVersionNumber("7.9.80.Q-all [0] [PR] 159305549"))
        assertEquals("22.0.17", vendingVersionNumber("22.0.17-21 [0] [PR] 332555730"))
    }

    @Test
    fun aStringWithoutANumberIsShownWhole() {
        assertEquals("Default", vendingVersionNumber("Default"))
    }
}
