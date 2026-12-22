/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.panel

import android.view.Gravity
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.aurora.store.compose.composition.LocalInSidePanel
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.MessengerHost
import com.aurora.store.compose.composition.rememberMessenger
import kotlinx.coroutines.android.awaitFrame

private const val PANEL_FRACTION = 0.4f
private const val DIM = 0.4f

/**
 * A panel on the right edge over the current screen, as TV system settings draw. Being a window of
 * its own, the screen below keeps its focused item and gets it back when the panel closes.
 */
@Composable
fun SidePanel(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val indication = LocalIndication.current
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val width = max(LocalConfiguration.current.screenWidthDp.dp * PANEL_FRACTION, 360.dp)
        val widthPx = with(LocalDensity.current) { width.roundToPx() }
        SideEffect {
            window?.setGravity(Gravity.END)
            window?.setLayout(widthPx, ViewGroup.LayoutParams.MATCH_PARENT)
            window?.setDimAmount(DIM)
        }

        val colors = MaterialTheme.colorScheme
        val panelColor = colors.surfaceContainerHigh
        val messenger = rememberMessenger()
        val shown = remember { MutableTransitionState(false).apply { targetState = true } }
        MaterialTheme(colorScheme = colors.copy(background = panelColor, surface = panelColor)) {
            // Material3's theme brings its ripple back; rows in the panel keep TV's focus look
            CompositionLocalProvider(
                LocalIndication provides indication,
                LocalContentColor provides colors.onSurface,
                LocalInSidePanel provides true,
                LocalMessenger provides messenger
            ) {
                AnimatedVisibility(
                    visibleState = shown,
                    enter = slideInHorizontally { it / 4 } + fadeIn()
                ) {
                    var hasFocus by remember { mutableStateOf(false) }
                    val focusManager = LocalFocusManager.current
                    LaunchedEffect(Unit) {
                        awaitFrame()
                        // A new window starts with nothing focused, and the remote has no pointer
                        if (!hasFocus) focusManager.moveFocus(FocusDirection.Next)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(panelColor)
                            .onFocusChanged { hasFocus = it.hasFocus }
                    ) {
                        Column(modifier = Modifier.fillMaxSize(), content = content)
                        MessengerHost(modifier = Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
    }
}
