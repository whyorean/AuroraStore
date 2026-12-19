/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class StoredEnumTest {

    @Test
    fun `a stored installer id maps to its installer`() {
        Installer.entries.forEach {
            assertWithMessage(it.name).that(Installer.fromId(it.ordinal)).isEqualTo(it)
        }
    }

    @Test
    fun `an unknown installer id falls back to the session installer`() {
        listOf(-1, Installer.entries.size, 99).forEach {
            assertWithMessage("id $it").that(Installer.fromId(it)).isEqualTo(Installer.SESSION)
        }
    }

    @Test
    fun `a stored update mode maps to its mode`() {
        UpdateMode.entries.forEach {
            assertWithMessage(it.name).that(UpdateMode.fromOrdinal(it.ordinal)).isEqualTo(it)
        }
    }

    @Test
    fun `an unknown update mode turns automatic updates off`() {
        listOf(-1, UpdateMode.entries.size, 99).forEach {
            assertWithMessage("ordinal $it").that(UpdateMode.fromOrdinal(it))
                .isEqualTo(UpdateMode.DISABLED)
        }
    }
}
