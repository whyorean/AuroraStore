/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.window.core.layout.WindowSizeClass
import com.aurora.store.R
import com.aurora.store.compose.composition.LocalInSidePanel
import com.aurora.store.compose.preview.ThemePreviewProvider

/**
 * A top app bar composable to be used with Scaffold in different Screen
 * @param modifier The modifier to be applied to the composable
 * @param title Title of the screen
 * @param navigationIcon Icon for the navigation button
 * @param navigationLabel What the navigation button does, for its tooltip and TalkBack
 * @param showNavigationIcon Whether to show the navigation (back) icon button
 * @param scrollBehavior How the bar reacts to scrolling, see [rememberShortWindowBarBehavior]
 * @param actions Actions to display on the top app bar (for e.g. menu)
 */
@Composable
fun TopAppBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    navigationIcon: Painter = painterResource(R.drawable.ic_arrow_back),
    navigationLabel: String = stringResource(R.string.action_back),
    showNavigationIcon: Boolean = true,
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    actions: @Composable (RowScope.() -> Unit) = {}
) {
    val activity = LocalActivity.current as? ComponentActivity
    val focusManager = LocalFocusManager.current
    val inSidePanel = LocalInSidePanel.current
    TopAppBar(
        // Pages drawing their list under the bar start it above the bar, so Down finds nothing
        // below and keyboard or remote focus would stay in the bar
        modifier = modifier.onPreviewKeyEvent { event ->
            event.type == KeyEventType.KeyDown &&
                event.key == Key.DirectionDown &&
                (
                    focusManager.moveFocus(FocusDirection.Down) ||
                        focusManager.moveFocus(FocusDirection.Next)
                    )
        },
        title = {
            if (title != null) {
                Text(
                    modifier = Modifier.semantics { heading() },
                    text = title,
                    style = if (inSidePanel) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        LocalTextStyle.current
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        navigationIcon = {
            if (showNavigationIcon && !inSidePanel) {
                TooltipIconButton(
                    painter = navigationIcon,
                    label = navigationLabel,
                    onClick = { activity?.onBackPressedDispatcher?.onBackPressed() }
                )
            }
        },
        windowInsets = windowInsets,
        scrollBehavior = scrollBehavior,
        actions = actions
    )
}

@Composable
fun rememberShortWindowBarBehavior(): TopAppBarScrollBehavior? {
    val short = !currentWindowAdaptiveInfoV2().windowSizeClass
        .isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
    return if (short) TopAppBarDefaults.enterAlwaysScrollBehavior() else null
}

fun Modifier.collapsingBar(behavior: TopAppBarScrollBehavior?): Modifier =
    if (behavior == null) this else nestedScroll(behavior.nestedScrollConnection)

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun TopAppBarPreview() {
    TopAppBar(
        title = stringResource(R.string.title_about)
    )
}
