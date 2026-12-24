/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.lists

import androidx.compose.ui.test.junit4.createComposeRule
import com.aurora.store.compose.composable.roomForPinnedHeaders
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class PinnedHeadersOnTvTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun listsOnATvKeepTheirHeadersInPlace() {
        var pinned: Boolean? = null
        composeTestRule.setContent { pinned = roomForPinnedHeaders() }

        composeTestRule.runOnIdle { assertThat(pinned).isFalse() }
    }
}
