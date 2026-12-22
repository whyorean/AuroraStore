/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.panel

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.aurora.store.R
import com.aurora.store.compose.composition.PopupHost
import com.aurora.store.tv.theme.LocalTextButtonMargin

/** Opens Aurora's dialogs, sheets and menus as the side panel's next level. */
object PanelPopupHost : PopupHost {

    @Composable
    override fun Dialog(
        onDismissRequest: () -> Unit,
        confirmButton: @Composable () -> Unit,
        dismissButton: (@Composable () -> Unit)?,
        icon: (@Composable () -> Unit)?,
        title: (@Composable () -> Unit)?,
        text: (@Composable () -> Unit)?
    ) {
        SidePanel(onDismissRequest = onDismissRequest) {
            icon?.let {
                Box(modifier = Modifier.padding(start = padding(), top = padding())) { it() }
            }
            title?.let { PanelTitle(it) }
            text?.let {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = padding())
                ) {
                    ProvideTextStyle(MaterialTheme.typography.bodyLarge) { it() }
                }
            }
            DialogButtons(confirmButton, dismissButton)
        }
    }

    @Composable
    override fun Sheet(
        onDismissRequest: () -> Unit,
        title: String?,
        scrollable: Boolean,
        footer: (@Composable ColumnScope.() -> Unit)?,
        content: @Composable ColumnScope.() -> Unit
    ) {
        SidePanel(onDismissRequest = onDismissRequest) {
            title?.let { PanelTitle { Text(it) } }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .then(
                        if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier
                    ),
                content = content
            )
            footer?.invoke(this)
        }
    }

    @Composable
    override fun Menu(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
        SidePanel(onDismissRequest = onDismissRequest) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = padding())
                    .verticalScroll(rememberScrollState()),
                content = content
            )
        }
    }
}

@Composable
private fun padding() = dimensionResource(R.dimen.spacing_xlarge)

@Composable
private fun PanelTitle(title: @Composable () -> Unit) {
    Box(modifier = Modifier.padding(padding())) {
        ProvideTextStyle(MaterialTheme.typography.headlineSmall) { title() }
    }
}

/** Lays a dialog's buttons side by side across the panel, the main one at the end. */
@Composable
private fun DialogButtons(confirm: @Composable () -> Unit, dismiss: (@Composable () -> Unit)?) {
    val gap = dimensionResource(R.dimen.spacing_small)
    val confirmFocus = remember { FocusRequester() }
    val focusableConfirm: @Composable () -> Unit = {
        Box(modifier = Modifier.focusRequester(confirmFocus), propagateMinConstraints = true) {
            confirm()
        }
    }
    CompositionLocalProvider(LocalTextButtonMargin provides 0.dp) {
        Layout(
            contents = listOfNotNull(focusableConfirm, dismiss),
            // A window takes its first focus top-left first, which is the other button
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding())
                .focusProperties { onEnter = { confirmFocus.requestFocus() } }
                .focusGroup()
        ) { slots, constraints ->
            // Some dialogs pass an empty slot rather than none, such as a choice list's
            val buttons = slots.filter { slot -> slot.any { it.maxIntrinsicWidth(0) > 0 } }
            if (buttons.isEmpty()) return@Layout layout(constraints.maxWidth, 0) {}
            val width = (constraints.maxWidth - gap.roundToPx() * (buttons.size - 1)) /
                buttons.size
            val placeables = buttons.map { button ->
                button.map { it.measure(Constraints.fixedWidth(width)) }
            }
            val height = placeables.flatten().maxOf { it.height }
            layout(constraints.maxWidth, height) {
                // placeRelative puts the main button on the left in right-to-left layouts
                placeables.first().forEach { it.placeRelative(constraints.maxWidth - width, 0) }
                placeables.drop(1).flatten().forEach { it.placeRelative(0, 0) }
            }
        }
    }
}
