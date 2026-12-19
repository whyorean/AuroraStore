/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager

/**
 * Under touch, focus the system restores to a collapsed field would reopen the search, so
 * it is focusable only while expanded; from a keyboard or D-pad, focus is the way in.
 */
@OptIn(ExperimentalMaterial3Api::class)
fun Modifier.searchFieldFocus(state: SearchBarState, inputModeManager: InputModeManager): Modifier =
    focusProperties {
        canFocus = state.targetValue == SearchBarValue.Expanded ||
            inputModeManager.inputMode == InputMode.Keyboard
    }
