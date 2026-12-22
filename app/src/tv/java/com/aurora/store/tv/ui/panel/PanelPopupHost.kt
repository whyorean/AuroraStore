/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.panel

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import com.aurora.store.R
import com.aurora.store.compose.composition.PopupHost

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
            Column(
                modifier = Modifier.fillMaxWidth().padding(padding()),
                verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
            ) {
                PanelButton(confirmButton)
                dismissButton?.let { PanelButton(it) }
            }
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

/** Material3 buttons draw their own ripple; the outline shows which one the remote is on. */
@Composable
private fun PanelButton(button: @Composable () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.hasFocus }
            .border(
                width = 2.dp,
                color = if (focused) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        button()
    }
}
