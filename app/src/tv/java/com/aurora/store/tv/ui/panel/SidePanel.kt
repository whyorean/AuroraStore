/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.panel

import android.view.Gravity
import android.view.View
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.aurora.store.compose.composition.LocalInSidePanel
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.MessengerHost
import com.aurora.store.compose.composition.rememberMessenger
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.withTimeoutOrNull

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
                    val keyboard = LocalSoftwareKeyboardController.current
                    val view = LocalView.current
                    var focusMoves by remember { mutableIntStateOf(0) }
                    var askedToType by remember { mutableStateOf(false) }
                    LaunchedEffect(focusMoves) {
                        if (focusMoves == 0) {
                            awaitFrame()
                            // A new window may start with nothing focused, and the remote has
                            // no pointer
                            if (!hasFocus) focusManager.moveFocus(FocusDirection.Next)
                        }
                        // A text box raises the keyboard as soon as focus lands on it, and a
                        // TV keyboard then takes the remote's arrows, so focus can't move on.
                        // Its input session starts a few frames later, and hiding before then
                        // does nothing.
                        withTimeoutOrNull(KEYBOARD_WAIT_MS) {
                            while (!view.imeVisible()) awaitFrame()
                            if (!askedToType) keyboard?.hide()
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(panelColor)
                            .onFocusChanged { hasFocus = it.hasFocus }
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown &&
                                    event.key in DirectionKeys
                                ) {
                                    askedToType = false
                                    focusMoves++
                                }
                                // Compose text boxes raise the keyboard only on focus or touch;
                                // once dismissed, OK on the remote is the only way back to it.
                                // Without a focused text box there is no input session to show.
                                if (event.type == KeyEventType.KeyUp && event.key in TypingKeys) {
                                    askedToType = true
                                    keyboard?.show()
                                }
                                false
                            }
                    ) {
                        Column(modifier = Modifier.fillMaxSize(), content = content)
                        MessengerHost(modifier = Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
    }
}

private val TypingKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)
private val DirectionKeys =
    setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)
private const val KEYBOARD_WAIT_MS = 1_000L

private fun View.imeVisible(): Boolean =
    ViewCompat.getRootWindowInsets(this)?.isVisible(WindowInsetsCompat.Type.ime()) == true
