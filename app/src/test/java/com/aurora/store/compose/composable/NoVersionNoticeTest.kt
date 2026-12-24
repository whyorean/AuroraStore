/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class NoVersionNoticeTest {

    @Test
    fun `a reply without a version is explained`() {
        assertWithMessage("version 0").that(offersNoVersion(0L)).isTrue()
        assertWithMessage("negative version").that(offersNoVersion(-1L)).isTrue()
    }

    @Test
    fun `a reply with a version is not`() {
        assertWithMessage("version 1").that(offersNoVersion(1L)).isFalse()
        assertWithMessage("large version").that(offersNoVersion(13070209L)).isFalse()
    }
}
