/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.dispenser

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DispenserUrlProblemTest {

    private val existing = setOf("https://auroraoss.com/api/auth")

    @Test
    fun `accepts a full https or http address`() {
        assertThat(dispenserUrlProblem("https://example.com/api/auth", existing)).isNull()
        assertThat(dispenserUrlProblem("http://192.168.1.2:8080/auth", existing)).isNull()
    }

    @Test
    fun `ignores surrounding spaces`() {
        assertThat(dispenserUrlProblem("  https://example.com/api/auth ", existing)).isNull()
    }

    @Test
    fun `rejects an address without a scheme, which sign-in cannot parse`() {
        assertThat(dispenserUrlProblem("example.com/api/auth", existing))
            .isEqualTo(DispenserUrlProblem.NOT_HTTP)
        assertThat(dispenserUrlProblem("www.example.com", existing))
            .isEqualTo(DispenserUrlProblem.NOT_HTTP)
    }

    @Test
    fun `rejects other schemes and empty input`() {
        assertThat(dispenserUrlProblem("ftp://example.com", existing))
            .isEqualTo(DispenserUrlProblem.NOT_HTTP)
        assertThat(dispenserUrlProblem("", existing)).isEqualTo(DispenserUrlProblem.NOT_HTTP)
        assertThat(dispenserUrlProblem("https://", existing))
            .isEqualTo(DispenserUrlProblem.NOT_HTTP)
    }

    @Test
    fun `rejects an address already listed`() {
        assertThat(dispenserUrlProblem(" https://auroraoss.com/api/auth", existing))
            .isEqualTo(DispenserUrlProblem.DUPLICATE)
    }
}
