/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RetryBudgetTest {

    @Test
    fun failuresWithoutProgressRunOutAfterTheLimit() {
        val budget = RetryBudget(maxFailures = 3)

        val answers = List(4) { budget.onFailure("app", madeProgress = false) }

        assertThat(answers).containsExactly(true, true, true, false).inOrder()
    }

    @Test
    fun progressStartsTheCountAgain() {
        val budget = RetryBudget(maxFailures = 2)

        repeat(10) { assertThat(budget.onFailure("app", madeProgress = true)).isTrue() }

        assertThat(budget.onFailure("app", madeProgress = false)).isTrue()
        assertThat(budget.onFailure("app", madeProgress = false)).isFalse()
    }

    @Test
    fun eachDownloadHasItsOwnBudget() {
        val budget = RetryBudget(maxFailures = 1)

        assertThat(budget.onFailure("a", madeProgress = false)).isTrue()
        assertThat(budget.onFailure("b", madeProgress = false)).isTrue()
        assertThat(budget.onFailure("a", madeProgress = false)).isFalse()
    }

    @Test
    fun resetGivesTheFullBudgetBack() {
        val budget = RetryBudget(maxFailures = 1)
        budget.onFailure("app", madeProgress = false)

        budget.reset("app")

        assertThat(budget.onFailure("app", madeProgress = false)).isTrue()
    }
}
