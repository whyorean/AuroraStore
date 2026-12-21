/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details.composable

import com.aurora.store.R
import com.aurora.store.data.model.AppState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProgressActionLabelTest {

    private val inProgress = listOf(
        AppState.Queued,
        AppState.Purchasing,
        AppState.Downloading(progress = 42F, speed = 1_000L, timeRemaining = 5_000L),
        AppState.Verifying,
        AppState.Installing(progress = 0F)
    )

    private val idle = listOf(
        AppState.Error("failed"),
        AppState.Installed(versionName = "1.0", versionCode = 1L),
        AppState.Archived,
        AppState.Updatable,
        AppState.Unavailable,
        AppState.Loading
    )

    // One short word per step: a label that wraps makes the buttons, and the page, jump
    @Test
    fun eachStepIsNamedInsteadOfOpen() {
        assertThat(inProgress.map { progressActionLabel(it) }).containsExactly(
            R.string.status_queued,
            R.string.status_downloading,
            R.string.status_downloading,
            R.string.status_verifying,
            R.string.status_installing
        ).inOrder()
    }

    @Test
    fun noLabelWhenNothingIsInProgress() {
        idle.forEach { assertThat(progressActionLabel(it)).isNull() }
    }

    @Test
    fun coversExactlyTheStatesInProgress() {
        (inProgress + idle).forEach { state ->
            assertThat(progressActionLabel(state) != null).isEqualTo(state.inProgress())
        }
    }
}
