/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.dispenser

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.extensions.copyToClipBoard
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraDropdownMenu
import com.aurora.store.compose.composable.AuroraFloatingActionButton
import com.aurora.store.compose.composable.DispenserListItem
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.TooltipIconButton
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.plus
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.viewmodel.dispenser.DispenserViewModel

@Composable
fun DispenserScreen(viewModel: DispenserViewModel = hiltViewModel()) {
    val dispensers by viewModel.dispensers.collectAsStateWithLifecycle()

    var shouldShowInputDialog by rememberSaveable { mutableStateOf(false) }
    if (shouldShowInputDialog) {
        InputDispenserDialog(
            existing = dispensers,
            onAdd = { url ->
                viewModel.addDispenser(url)
                shouldShowInputDialog = false
            },
            onDismiss = { shouldShowInputDialog = false }
        )
    }

    var shouldRemoveDispenser: String? by rememberSaveable { mutableStateOf(null) }
    shouldRemoveDispenser?.let { url ->
        RemoveDispenserDialog(
            url = url,
            isLast = dispensers.size == 1 && url in dispensers,
            onRemove = {
                viewModel.removeDispenser(url)
                shouldRemoveDispenser = null
            },
            onDismiss = { shouldRemoveDispenser = null }
        )
    }

    ScreenContent(
        dispensers = dispensers,
        builtIn = viewModel.defaults,
        onAddDispenser = { shouldShowInputDialog = true },
        onRemoveDispenser = { url -> shouldRemoveDispenser = url },
        onRestoreDefaults = if (viewModel.canRestoreDefaults) viewModel::restoreDefaults else null
    )
}

@Composable
private fun ScreenContent(
    dispensers: Set<String> = emptySet(),
    builtIn: Set<String> = emptySet(),
    onAddDispenser: () -> Unit = {},
    onRemoveDispenser: (url: String) -> Unit = {},
    onRestoreDefaults: (() -> Unit)? = null
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.pref_dispenser_title),
                actions = {
                    val missingBuiltIn = !dispensers.containsAll(builtIn)
                    if (onRestoreDefaults != null && dispensers.isNotEmpty() && missingBuiltIn) {
                        RestoreMenu(onRestoreDefaults)
                    }
                }
            )
        },
        floatingActionButton = {
            if (dispensers.isNotEmpty() || onRestoreDefaults != null) {
                AuroraFloatingActionButton(onClick = onAddDispenser) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.add_dispenser_title)
                    )
                }
            }
        }
    ) { paddingValues ->
        if (dispensers.isEmpty()) {
            Placeholder(
                modifier = Modifier.padding(paddingValues),
                painter = painterResource(R.drawable.ic_server),
                message = stringResource(R.string.no_dispensers_available),
                actionLabel = stringResource(
                    if (onRestoreDefaults != null) {
                        R.string.dispenser_restore_default
                    } else {
                        R.string.add_dispenser_title
                    }
                ),
                onAction = onRestoreDefaults ?: onAddDispenser
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize(),
                contentPadding = paddingValues +
                    PaddingValues(vertical = dimensionResource(R.dimen.spacing_medium))
            ) {
                items(items = dispensers.toList(), key = { url -> url }) { url ->
                    DispenserListItem(
                        url = url,
                        isBuiltIn = url in builtIn,
                        onCopy = { context.copyToClipBoard(url) },
                        onClear = { onRemoveDispenser(url) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RestoreMenu(onRestoreDefaults: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(
            painter = painterResource(R.drawable.ic_more_vert),
            label = stringResource(R.string.menu),
            onClick = { expanded = true }
        )
        AuroraDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.dispenser_restore_default)) },
                onClick = {
                    expanded = false
                    onRestoreDefaults()
                }
            )
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun DispenserScreenPreview() {
    val dispensers = List(10) { "https://auroraoss.com/api/auth/$it" }
    ScreenContent(dispensers = dispensers.toSet())
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun DispenserScreenEmptyPreview() {
    ScreenContent()
}
