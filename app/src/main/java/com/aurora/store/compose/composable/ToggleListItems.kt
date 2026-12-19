/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider

/*
 * The row carries the toggle or selection with its role; the Switch, Checkbox or
 * RadioButton only shows the state (null handler), so TalkBack meets a single control.
 */

private const val DISABLED_ALPHA = 0.38f

@Composable
fun SwitchListItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true
) {
    ListItem(
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange
        ),
        headlineContent = { Text(text = title) },
        supportingContent = summary?.let { { Text(text = it) } },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        },
        colors = if (enabled) {
            ListItemDefaults.colors()
        } else {
            val colors = MaterialTheme.colorScheme
            ListItemDefaults.colors(
                headlineColor = colors.onSurface.copy(alpha = DISABLED_ALPHA),
                supportingColor = colors.onSurfaceVariant.copy(alpha = DISABLED_ALPHA)
            )
        }
    )
}

@Composable
fun CheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    ControlRow(
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Checkbox,
            onValueChange = onCheckedChange
        ),
        label = label
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
fun RadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    ControlRow(
        modifier = modifier.selectable(
            selected = selected,
            enabled = enabled,
            role = Role.RadioButton,
            onClick = onClick
        ),
        label = label
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}

@Composable
private fun ControlRow(modifier: Modifier, label: String, control: @Composable () -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = dimensionResource(R.dimen.spacing_xsmall)),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        control()
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun ToggleListItemsPreview() {
    Column {
        SwitchListItem(
            title = "Dynamic colors",
            summary = "Use colors from your wallpaper",
            checked = true,
            onCheckedChange = {}
        )
        SwitchListItem(title = "Disabled", checked = false, onCheckedChange = {}, enabled = false)
        CheckboxRow(label = "Only on Wi-Fi", checked = true, onCheckedChange = {})
        RadioRow(label = "Session installer", selected = true, onClick = {})
    }
}
