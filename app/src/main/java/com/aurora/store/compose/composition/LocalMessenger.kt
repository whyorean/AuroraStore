/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composition

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Stable
class Messenger(val hostState: SnackbarHostState, private val scope: CoroutineScope) {

    fun show(
        message: String,
        actionLabel: String? = null,
        onDismiss: () -> Unit = {},
        onAction: () -> Unit = {}
    ) {
        scope.launch {
            hostState.currentSnackbarData?.dismiss()
            var acted = false
            try {
                acted = hostState.showSnackbar(
                    message = message,
                    actionLabel = actionLabel,
                    duration = if (actionLabel == null) {
                        SnackbarDuration.Short
                    } else {
                        SnackbarDuration.Long
                    }
                ) == SnackbarResult.ActionPerformed
            } finally {
                if (acted) onAction() else onDismiss()
            }
        }
    }
}

val LocalMessenger = staticCompositionLocalOf<Messenger> {
    error("No Messenger: provide one with rememberMessenger()")
}

@Composable
fun rememberMessenger(): Messenger {
    val scope = rememberCoroutineScope()
    return remember(scope) { Messenger(SnackbarHostState(), scope) }
}

@Composable
fun MessengerHost() {
    SnackbarHost(hostState = LocalMessenger.current.hostState)
}
