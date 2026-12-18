/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.blacklist

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.Constants
import com.aurora.store.R
import com.aurora.store.compose.composable.BlackListItem
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.TextDividerComposable
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.blacklist.menu.BlacklistMenu
import com.aurora.store.compose.ui.blacklist.menu.MenuItem
import com.aurora.store.compose.ui.commons.SortFilterSheet
import com.aurora.store.compose.ui.commons.SortFilterState
import com.aurora.store.data.model.BlacklistAppItem
import com.aurora.store.viewmodel.blacklist.BlacklistViewModel
import java.util.Calendar
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun BlacklistScreen(viewModel: BlacklistViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val packages by viewModel.filteredPackages.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installers by viewModel.installers.collectAsStateWithLifecycle()

    ScreenContent(
        packages = packages,
        sortFilterState = state,
        installers = installers,
        isPackageBlacklisted = { pkgName -> pkgName in viewModel.blacklist },
        onBlacklistImport = { uri -> viewModel.importBlacklist(uri) },
        onBlacklistExport = { uri -> viewModel.exportBlacklist(uri) },
        onBlacklist = { packageName -> viewModel.blacklist(packageName) },
        onBlacklistAll = { viewModel.blacklistAll() },
        onWhitelist = { packageName -> viewModel.whitelist(packageName) },
        onWhitelistAll = { viewModel.whitelistAll() },
        onSearch = { query -> viewModel.search(query) },
        onSortFilterStateChange = viewModel::updateState
    )
}

@Composable
private fun ScreenContent(
    packages: List<BlacklistAppItem>? = null,
    sortFilterState: SortFilterState = SortFilterState(),
    installers: Map<String, String> = emptyMap(),
    isPackageBlacklisted: (packageName: String) -> Boolean = { false },
    onBlacklistImport: (uri: Uri) -> Unit = {},
    onBlacklistExport: (uri: Uri) -> Unit = {},
    onBlacklist: (packageName: String) -> Unit = {},
    onBlacklistAll: () -> Unit = {},
    onWhitelist: (packageName: String) -> Unit = {},
    onWhitelistAll: () -> Unit = {},
    onSearch: (query: String) -> Unit = {},
    onSortFilterStateChange: (SortFilterState) -> Unit = {}
) {
    val activity = LocalActivity.current as? ComponentActivity
    val context = LocalContext.current
    val textFieldState = rememberTextFieldState()
    val searchBarState = rememberSearchBarState()
    val coroutineScope = rememberCoroutineScope()
    var sheetVisible by remember { mutableStateOf(false) }
    var pendingBulkAction by remember { mutableStateOf<MenuItem?>(null) }

    val docImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onBlacklistImport) }
    )

    val docExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(Constants.JSON_MIME_TYPE),
        onResult = { uri -> uri?.let(onBlacklistExport) }
    )

    LaunchedEffect(key1 = textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collectLatest { query -> onSearch(query) }
    }

    @Composable
    fun SetupMenu() {
        BlacklistMenu { menuItem ->
            when (menuItem) {
                MenuItem.SELECT_ALL, MenuItem.REMOVE_ALL -> pendingBulkAction = menuItem

                MenuItem.IMPORT -> {
                    docImportLauncher.launch(arrayOf(Constants.JSON_MIME_TYPE))
                }

                MenuItem.EXPORT -> {
                    docExportLauncher.launch(
                        "aurora_store_apps_${Calendar.getInstance().time.time}.json"
                    )
                }
            }
        }
    }

    fun onRequestSearch(query: String) {
        val trimmed = query.trim()
        if (textFieldState.text.toString() != trimmed) {
            textFieldState.setTextAndPlaceCursorAtEnd(trimmed)
        }
        onSearch(trimmed)
        coroutineScope.launch { searchBarState.animateToCollapsed() }
    }

    @Composable
    fun SearchBar() {
        val inputField = @Composable {
            SearchBarDefaults.InputField(
                // Only allow focus while expanded. Otherwise the collapsed field
                // grabs focus whenever it is restored (returning from details,
                // dismissing the search on Android 8, ...) and the search bar
                // reopens on its own. Tapping still expands via click detection.
                modifier = Modifier.focusProperties {
                    canFocus = searchBarState.targetValue == SearchBarValue.Expanded
                },
                searchBarState = searchBarState,
                textFieldState = textFieldState,
                onSearch = { query -> onRequestSearch(query) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_round_search),
                        contentDescription = stringResource(R.string.action_search)
                    )
                },
                trailingIcon = {
                    if (textFieldState.text.isNotBlank()) {
                        IconButton(onClick = { textFieldState.clearText() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_cancel),
                                contentDescription = stringResource(R.string.action_clear)
                            )
                        }
                    }
                }
            )
        }

        AppBarWithSearch(
            state = searchBarState,
            inputField = inputField,
            navigationIcon = {
                IconButton(onClick = { activity?.onBackPressedDispatcher?.onBackPressed() }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            actions = {
                IconButton(onClick = { sheetVisible = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_tune),
                        contentDescription = stringResource(R.string.installed_sort_filter)
                    )
                }
                SetupMenu()
            },
            colors = SearchBarDefaults.appBarWithSearchColors(
                appBarContainerColor = Color.Transparent
            )
        )
        ExpandedFullScreenSearchBar(state = searchBarState, inputField = inputField) {
            if (textFieldState.text.length >= 3) {
                packages?.take(10)?.forEach { pkg ->
                    Text(
                        text = pkg.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRequestSearch(pkg.displayName) }
                            .padding(
                                horizontal = dimensionResource(R.dimen.spacing_medium),
                                vertical = dimensionResource(R.dimen.spacing_small)
                            )
                    )
                }
            }
        }
    }

    pendingBulkAction?.let { action ->
        val shown = packages.orEmpty()
        val count = when (action) {
            MenuItem.SELECT_ALL -> shown.count { !isPackageBlacklisted(it.packageName) }
            else -> shown.count { isPackageBlacklisted(it.packageName) }
        }
        if (count == 0) {
            pendingBulkAction = null
        } else {
            BulkActionDialog(
                message = pluralStringResource(
                    if (action == MenuItem.SELECT_ALL) {
                        R.plurals.blacklist_confirm_select_all
                    } else {
                        R.plurals.blacklist_confirm_remove_all
                    },
                    count,
                    count
                ),
                onConfirm = {
                    pendingBulkAction = null
                    if (action == MenuItem.SELECT_ALL) onBlacklistAll() else onWhitelistAll()
                },
                onDismiss = { pendingBulkAction = null }
            )
        }
    }

    Scaffold(
        topBar = { SearchBar() }
    ) { paddingValues ->
        val listState = rememberLazyListState()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (packages == null) {
                ContainedLoadingIndicator()
            } else {
                val (selectedPackages, otherPackages) = packages.partition { pkg ->
                    isPackageBlacklisted(pkg.packageName) || pkg.isFiltered
                }

                @Composable
                fun BlacklistRow(pkg: BlacklistAppItem) {
                    val isBlacklisted = isPackageBlacklisted(pkg.packageName)
                    BlackListItem(
                        icon = pkg.icon,
                        displayName = pkg.displayName,
                        packageName = pkg.packageName,
                        versionName = pkg.versionName,
                        versionCode = pkg.versionCode,
                        isChecked = isBlacklisted || pkg.isFiltered,
                        isEnabled = !pkg.isFiltered,
                        onClick = {
                            if (isBlacklisted) {
                                onWhitelist(pkg.packageName)
                            } else {
                                onBlacklist(pkg.packageName)
                            }
                        }
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    state = listState
                ) {
                    if (selectedPackages.isNotEmpty()) {
                        stickyHeader(key = "header_selected") {
                            Surface(modifier = Modifier.fillMaxWidth()) {
                                TextDividerComposable(
                                    title = stringResource(
                                        R.string.header_blacklist_selected
                                    )
                                )
                            }
                        }
                        items(items = selectedPackages, key = { p ->
                            p.packageName.hashCode()
                        }) { pkg -> BlacklistRow(pkg) }
                    }

                    if (otherPackages.isNotEmpty()) {
                        stickyHeader(key = "header_others") {
                            Surface(modifier = Modifier.fillMaxWidth()) {
                                TextDividerComposable(
                                    title = stringResource(
                                        R.string.header_blacklist_others
                                    )
                                )
                            }
                        }
                        items(items = otherPackages, key = { p ->
                            p.packageName.hashCode()
                        }) { pkg -> BlacklistRow(pkg) }
                    }
                }
                ScrollHint(
                    listState = listState,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    if (sheetVisible) {
        SortFilterSheet(
            state = sortFilterState,
            installers = installers,
            onStateChange = onSortFilterStateChange,
            onDismiss = { sheetVisible = false }
        )
    }
}

@Composable
private fun BulkActionDialog(message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        text = { Text(text = message) },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BlacklistScreenPreview() {
    ScreenContent()
}
