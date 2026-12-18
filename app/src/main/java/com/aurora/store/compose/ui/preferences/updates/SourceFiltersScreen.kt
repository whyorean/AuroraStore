/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.updates

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.aurora.store.R
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_FILTER_AURORA_ONLY
import com.aurora.store.util.Preferences.PREFERENCE_FILTER_INSTALLERS
import com.aurora.store.util.save
import com.aurora.store.viewmodel.all.UpdatesViewModel

private const val DISABLED_ALPHA = 0.38f

@Composable
fun SourceFiltersScreen(viewModel: UpdatesViewModel = hiltViewModel()) {
    ScreenContent(onCheckUpdatesNow = { viewModel.updateHelper.checkUpdatesNow() })
}

@Composable
private fun ScreenContent(onCheckUpdatesNow: () -> Unit = {}) {
    val context = LocalContext.current

    var auroraOnly by remember {
        mutableStateOf(Preferences.getBoolean(context, PREFERENCE_FILTER_AURORA_ONLY))
    }
    var installers by remember {
        mutableStateOf(Preferences.getStringSet(context, PREFERENCE_FILTER_INSTALLERS))
    }
    var showAddDialog by remember { mutableStateOf(false) }

    // Trigger a fresh check on the way out so removed/added installers take effect
    // without waiting for the next periodic run: only when something changed, and not when the
    // screen is only being recreated (rotation), which also disposes it.
    val activity = LocalActivity.current
    var changed by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose {
            if (changed && activity?.isChangingConfigurations != true) onCheckUpdatesNow()
        }
    }

    if (showAddDialog) {
        AddInstallerDialog(
            existing = installers,
            onAdd = { name ->
                installers = installers + name
                context.save(PREFERENCE_FILTER_INSTALLERS, installers)
                changed = true
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    Scaffold(
        topBar = { TopAppBar(title = stringResource(R.string.pref_source_filters_title)) }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
        ) {
            item {
                ListItem(
                    modifier = Modifier.clickable {
                        auroraOnly = !auroraOnly
                        context.save(PREFERENCE_FILTER_AURORA_ONLY, auroraOnly)
                        changed = true
                    },
                    headlineContent = { Text(stringResource(R.string.source_filters_all)) },
                    supportingContent = {
                        Text(stringResource(R.string.pref_source_filters_desc_all))
                    },
                    trailingContent = {
                        Switch(
                            checked = auroraOnly,
                            onCheckedChange = { checked ->
                                auroraOnly = checked
                                context.save(PREFERENCE_FILTER_AURORA_ONLY, checked)
                                changed = true
                            }
                        )
                    }
                )
            }
            item { HorizontalDivider() }
            item {
                ListItem(
                    headlineContent = {
                        Text(stringResource(R.string.source_filters_installers_header))
                    },
                    supportingContent = if (auroraOnly) {
                        { Text(stringResource(R.string.source_filters_installers_overridden)) }
                    } else {
                        null
                    }
                )
            }
            if (installers.isEmpty()) {
                item {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = stringResource(R.string.source_filters_installers_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }
            } else {
                items(items = installers.toList(), key = { it }) { name ->
                    ListItem(
                        headlineContent = {
                            Text(
                                text = name,
                                color = if (auroraOnly) {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
                                } else {
                                    Color.Unspecified
                                }
                            )
                        },
                        trailingContent = {
                            IconButton(
                                enabled = !auroraOnly,
                                onClick = {
                                    installers = installers - name
                                    context.save(PREFERENCE_FILTER_INSTALLERS, installers)
                                    changed = true
                                }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete_forever),
                                    contentDescription = stringResource(
                                        R.string.source_filters_remove
                                    )
                                )
                            }
                        }
                    )
                }
            }
            item {
                val addAlpha = if (auroraOnly) DISABLED_ALPHA else 1f
                ListItem(
                    modifier = Modifier
                        .clickable(enabled = !auroraOnly) { showAddDialog = true }
                        .alpha(addAlpha),
                    leadingContent = {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = null
                        )
                    },
                    headlineContent = { Text(stringResource(R.string.source_filters_add)) }
                )
            }
        }
    }
}

@Composable
private fun AddInstallerDialog(
    existing: Set<String>,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf("") }
    val trimmed = value.trim()
    val error = installerEntryError(value, existing)
    val canAdd = error == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.source_filters_add)) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    label = { Text(stringResource(R.string.source_filters_add_dialog_hint)) },
                    onValueChange = { value = it },
                    singleLine = true,
                    isError = error == InstallerEntryError.INVALID ||
                        error == InstallerEntryError.DUPLICATE,
                    supportingText = {
                        when (error) {
                            InstallerEntryError.INVALID ->
                                Text(stringResource(R.string.source_filters_add_invalid))
                            InstallerEntryError.DUPLICATE ->
                                Text(stringResource(R.string.source_filters_add_duplicate))
                            else -> {}
                        }
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(trimmed) }, enabled = canAdd) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun SourceFiltersScreenPreview() {
    ScreenContent()
}
