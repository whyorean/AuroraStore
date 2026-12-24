/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data

import com.aurora.store.data.providers.BlacklistProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

class BlacklistDecodeTest {

    private val json = Json

    @Test
    fun noStoredListIsAnEmptyList() {
        assertThat(BlacklistProvider.decodeBlacklist(json, null)).isEmpty()
        assertThat(BlacklistProvider.decodeBlacklist(json, "")).isEmpty()
    }

    @Test
    fun aStoredListIsRead() {
        assertThat(BlacklistProvider.decodeBlacklist(json, """["a","b"]"""))
            .containsExactly("a", "b")
    }

    @Test
    fun anUnreadableListIsNotMistakenForAnEmptyOne() {
        assertThat(BlacklistProvider.decodeBlacklist(json, "[\"a\",")).isNull()
    }
}
