/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ArrowTextTest {

    @Test
    fun eachArrowSplitsTheTextForAnIcon() {
        assertThat(arrowParts("More → Hidden apps")).containsExactly("More ", " Hidden apps")
            .inOrder()
        assertThat(arrowParts("A → B → C")).hasSize(3)
    }

    @Test
    fun textWithoutAnArrowStaysWhole() {
        assertThat(arrowParts("Hidden apps")).containsExactly("Hidden apps")
    }
}
