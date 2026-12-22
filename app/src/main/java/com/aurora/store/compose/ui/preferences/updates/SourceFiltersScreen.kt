/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.preferences.updates

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.composable.AuroraIconButton
import com.aurora.store.compose.composable.AuroraTextButton
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.InfoButton
import com.aurora.store.compose.composable.InfoEntry
import com.aurora.store.compose.composable.PreferenceHeader
import com.aurora.store.compose.composable.SwitchListItem
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.WithTooltip
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_FILTER_AURORA_ONLY
import com.aurora.store.util.Preferences.PREFERENCE_FILTER_FDROID
import com.aurora.store.util.Preferences.PREFERENCE_FILTER_INSTALLERS
import com.aurora.store.util.save
import com.aurora.store.viewmodel.preferences.SourceFiltersViewModel

private const val DISABLED_ALPHA = 0.38f

@Composable
fun SourceFiltersScreen(viewModel: SourceFiltersViewModel = hiltViewModel()) {
    val phoneInstallers by viewModel.installers.collectAsStateWithLifecycle()
    ScreenContent(
        phoneInstallers = phoneInstallers,
        labelOf = viewModel::labelOf,
        onCheckUpdatesNow = { viewModel.updateHelper.checkUpdatesNow() }
    )
}

@Composable
private fun ScreenContent(
    phoneInstallers: Map<String, String>? = emptyMap(),
    labelOf: (String) -> String? = { null },
    onCheckUpdatesNow: () -> Unit = {}
) {
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val checkingLabel = stringResource(R.string.checking_updates)

    var auroraOnly by remember {
        mutableStateOf(Preferences.getBoolean(context, PREFERENCE_FILTER_AURORA_ONLY))
    }
    var skipFDroid by remember {
        mutableStateOf(
            Preferences.getBoolean(
                context,
                PREFERENCE_FILTER_FDROID,
                Preferences.DEFAULT_FILTER_FDROID
            )
        )
    }
    var installers by remember {
        mutableStateOf(Preferences.getStringSet(context, PREFERENCE_FILTER_INSTALLERS))
    }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    // Trigger a fresh check on the way out so the change takes effect without waiting for the
    // next periodic run: only when something changed, and not when the screen is only being
    // recreated (rotation), which also disposes it.
    val activity = LocalActivity.current
    var changed by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose {
            if (changed && activity?.isChangingConfigurations != true) {
                onCheckUpdatesNow()
                messenger.show(checkingLabel)
            }
        }
    }

    fun addInstaller(name: String) {
        installers = installers + name
        context.save(PREFERENCE_FILTER_INSTALLERS, installers)
        changed = true
    }

    if (showPicker) {
        InstallerPickerDialog(
            installers = phoneInstallers?.filterKeys { it !in installers },
            onPick = { name ->
                addInstaller(name)
                showPicker = false
            },
            onTypeName = {
                showPicker = false
                showAddDialog = true
            },
            onDismiss = { showPicker = false }
        )
    }

    if (showAddDialog) {
        AddInstallerDialog(
            existing = installers,
            onAdd = { name ->
                addInstaller(name)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.pref_source_filters_title),
                actions = {
                    InfoButton(
                        title = stringResource(R.string.pref_source_filters_title),
                        entries = listOf(
                            InfoEntry(
                                title = stringResource(R.string.source_filters_any),
                                text = stringResource(R.string.source_filters_any_desc)
                            ),
                            InfoEntry(
                                title = stringResource(R.string.source_filters_aurora_only),
                                text = stringResource(R.string.source_filters_aurora_only_desc)
                            ),
                            InfoEntry(
                                title = stringResource(R.string.about_fdroid),
                                text = stringResource(R.string.source_filters_fdroid_desc)
                            )
                        )
                    )
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = paddingValues
        ) {
            item { PreferenceHeader(title = stringResource(R.string.source_filters_from_header)) }
            item {
                Column(modifier = Modifier.selectableGroup()) {
                    SourceChoice(
                        title = stringResource(R.string.source_filters_any),
                        selected = !auroraOnly,
                        onSelect = {
                            auroraOnly = false
                            context.save(PREFERENCE_FILTER_AURORA_ONLY, false)
                            changed = true
                        }
                    )
                    SourceChoice(
                        title = stringResource(R.string.source_filters_aurora_only),
                        selected = auroraOnly,
                        onSelect = {
                            auroraOnly = true
                            context.save(PREFERENCE_FILTER_AURORA_ONLY, true)
                            changed = true
                        }
                    )
                }
            }

            item {
                PreferenceHeader(title = stringResource(R.string.source_filters_installers_header))
            }
            if (auroraOnly) {
                item {
                    Text(
                        modifier = Modifier.padding(
                            horizontal = dimensionResource(R.dimen.margin_page)
                        ),
                        text = stringResource(R.string.source_filters_installers_overridden),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                SwitchListItem(
                    title = stringResource(R.string.about_fdroid),
                    checked = skipFDroid,
                    enabled = !auroraOnly,
                    onCheckedChange = { checked ->
                        skipFDroid = checked
                        context.save(PREFERENCE_FILTER_FDROID, checked)
                        changed = true
                    }
                )
            }
            items(items = installers.sorted(), key = { it }) { name ->
                val label = remember(name) { labelOf(name) }
                ListItem(
                    modifier = Modifier.alpha(if (auroraOnly) DISABLED_ALPHA else 1f),
                    headlineContent = { Text(text = label ?: name) },
                    supportingContent = label?.let { { Text(text = name) } },
                    trailingContent = {
                        WithTooltip(label = stringResource(R.string.source_filters_remove)) {
                            AuroraIconButton(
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
                    }
                )
            }
            item {
                ListItem(
                    modifier = Modifier
                        .clickable(enabled = !auroraOnly) { showPicker = true }
                        .alpha(if (auroraOnly) DISABLED_ALPHA else 1f),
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
private fun SourceChoice(title: String, selected: Boolean, onSelect: () -> Unit) {
    ListItem(
        modifier = Modifier.selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = onSelect
        ),
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        headlineContent = { Text(text = title) }
    )
}

@Composable
private fun InstallerPickerDialog(
    installers: Map<String, String>?,
    onPick: (String) -> Unit,
    onTypeName: () -> Unit,
    onDismiss: () -> Unit
) {
    AuroraAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.source_filters_pick_title)) },
        text = {
            LazyColumn {
                when {
                    installers == null -> item {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            ContainedLoadingIndicator()
                        }
                    }
                    installers.isEmpty() -> item {
                        Text(
                            text = stringResource(R.string.source_filters_pick_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> items(
                        items = installers.toList(),
                        key = { it.first }
                    ) { (name, label) ->
                        ListItem(
                            modifier = Modifier.clickable { onPick(name) },
                            colors = ListItemDefaults.colors(
                                containerColor = Color.Transparent
                            ),
                            headlineContent = { Text(text = label) },
                            supportingContent = if (label != name) {
                                { Text(text = name) }
                            } else {
                                null
                            }
                        )
                    }
                }
                item {
                    ListItem(
                        modifier = Modifier.clickable(onClick = onTypeName),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = {
                            Icon(
                                painter = painterResource(R.drawable.ic_edit),
                                contentDescription = null
                            )
                        },
                        headlineContent = {
                            Text(stringResource(R.string.source_filters_pick_manual))
                        }
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            AuroraTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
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

    AuroraAlertDialog(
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
            AuroraTextButton(onClick = { onAdd(trimmed) }, enabled = canAdd) {
                Text(stringResource(R.string.add))
            }
        },
        dismissButton = {
            AuroraTextButton(onClick = onDismiss) {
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
