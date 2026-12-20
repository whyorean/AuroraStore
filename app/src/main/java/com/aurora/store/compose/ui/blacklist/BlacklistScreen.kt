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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.Constants
import com.aurora.store.R
import com.aurora.store.compose.composable.BlackListItem
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.InfoButton
import com.aurora.store.compose.composable.InfoEntry
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composable.SectionHeaderTextButton
import com.aurora.store.compose.composable.TooltipIconButton
import com.aurora.store.compose.composable.bottomOnly
import com.aurora.store.compose.composable.exceptBottom
import com.aurora.store.compose.composable.searchFieldFocus
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.MessengerHost
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.blacklist.menu.BlacklistMenu
import com.aurora.store.compose.ui.blacklist.menu.MenuItem
import com.aurora.store.compose.ui.commons.SortFilterSheet
import com.aurora.store.compose.ui.commons.SortFilterState
import com.aurora.store.data.model.BlacklistAppItem
import com.aurora.store.data.model.UpdateSkipReason
import com.aurora.store.viewmodel.blacklist.BlacklistViewModel
import java.util.Calendar
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun BlacklistScreen(
    onNavigateTo: (Destination) -> Unit = {},
    viewModel: BlacklistViewModel = hiltViewModel()
) {
    val packages by viewModel.filteredPackages.collectAsStateWithLifecycle()
    val allPackages by viewModel.allPackages.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installers by viewModel.installers.collectAsStateWithLifecycle()

    ScreenContent(
        packages = packages,
        // Installed apps only: the stored list can name apps no longer on the device
        hiddenCount = allPackages?.count { it.packageName in viewModel.blacklist },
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
        onSortFilterStateChange = viewModel::updateState,
        onNavigateTo = onNavigateTo
    )
}

@Composable
private fun ScreenContent(
    packages: List<BlacklistAppItem>? = null,
    hiddenCount: Int? = null,
    sortFilterState: SortFilterState = SortFilterState(),
    installers: Map<String, String> = emptyMap(),
    isPackageBlacklisted: (packageName: String) -> Boolean = { false },
    onBlacklistImport: (uri: Uri) -> Unit = {},
    onBlacklistExport: (uri: Uri) -> Unit = {},
    onBlacklist: (packageName: String) -> Boolean = { true },
    onBlacklistAll: () -> Unit = {},
    onWhitelist: (packageName: String) -> Boolean = { true },
    onWhitelistAll: () -> Unit = {},
    onSearch: (query: String) -> Unit = {},
    onSortFilterStateChange: (SortFilterState) -> Unit = {},
    onNavigateTo: (Destination) -> Unit = {}
) {
    val activity = LocalActivity.current as? ComponentActivity
    val resources = LocalResources.current
    val messenger = LocalMessenger.current
    val undo = stringResource(R.string.action_undo)
    val textFieldState = rememberTextFieldState()
    val searchBarState = rememberSearchBarState()
    val coroutineScope = rememberCoroutineScope()
    var sheetVisible by rememberSaveable { mutableStateOf(false) }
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
                        "aurora_store_hidden_apps_${Calendar.getInstance().time.time}.json"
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
        val inputModeManager = LocalInputModeManager.current
        val inputField = @Composable {
            SearchBarDefaults.InputField(
                // Restored focus mustn't reopen it; Tab and D-pad must still get in
                modifier = Modifier.searchFieldFocus(searchBarState, inputModeManager),
                searchBarState = searchBarState,
                textFieldState = textFieldState,
                onSearch = { query -> onRequestSearch(query) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.action_search),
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
                        TooltipIconButton(
                            painter = painterResource(R.drawable.ic_close),
                            label = stringResource(R.string.action_clear),
                            onClick = { textFieldState.clearText() }
                        )
                    }
                }
            )
        }

        AppBarWithSearch(
            state = searchBarState,
            inputField = inputField,
            navigationIcon = {
                TooltipIconButton(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    label = stringResource(R.string.action_back),
                    onClick = { activity?.onBackPressedDispatcher?.onBackPressed() }
                )
            },
            actions = {
                TooltipIconButton(
                    painter = painterResource(R.drawable.ic_tune),
                    label = stringResource(R.string.installed_sort_filter),
                    onClick = { sheetVisible = true }
                )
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
                                horizontal = dimensionResource(R.dimen.margin_page),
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
            val hiding = action == MenuItem.SELECT_ALL
            BulkActionDialog(
                confirmLabel = stringResource(
                    if (hiding) R.string.action_hide else R.string.action_show_again
                ),
                message = pluralStringResource(
                    if (hiding) {
                        R.plurals.blacklist_confirm_select_all
                    } else {
                        R.plurals.blacklist_confirm_remove_all
                    },
                    count,
                    count
                ),
                onConfirm = {
                    pendingBulkAction = null
                    if (hiding) onBlacklistAll() else onWhitelistAll()
                },
                onDismiss = { pendingBulkAction = null }
            )
        }
    }

    fun toggle(pkg: BlacklistAppItem, hide: Boolean) {
        val done = if (hide) onBlacklist(pkg.packageName) else onWhitelist(pkg.packageName)
        if (!done) return
        messenger.show(
            message = resources.getString(
                if (hide) R.string.hidden_snackbar else R.string.shown_again_snackbar,
                pkg.displayName
            ),
            actionLabel = undo
        ) {
            if (hide) onWhitelist(pkg.packageName) else onBlacklist(pkg.packageName)
        }
    }

    Scaffold(
        topBar = { SearchBar() },
        snackbarHost = { MessengerHost() }
    ) { paddingValues ->
        val listState = rememberLazyListState()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues.exceptBottom())
        ) {
            if (packages == null) {
                ContainedLoadingIndicator()
            } else {
                val hidden = packages.filter { isPackageBlacklisted(it.packageName) }
                val (skipped, others) = packages
                    .filterNot { isPackageBlacklisted(it.packageName) }
                    .partition { it.skipReason != null }

                @Composable
                fun BlacklistRow(pkg: BlacklistAppItem, showReason: Boolean) {
                    val isBlacklisted = isPackageBlacklisted(pkg.packageName)
                    BlackListItem(
                        icon = pkg.icon,
                        displayName = pkg.displayName,
                        packageName = pkg.packageName,
                        versionName = pkg.versionName,
                        versionCode = pkg.versionCode,
                        isChecked = isBlacklisted,
                        note = pkg.skipReason?.takeIf { showReason }?.let { reason ->
                            skipReasonText(reason, installers[pkg.installer] ?: pkg.installer)
                        },
                        onClick = { toggle(pkg, hide = !isBlacklisted) }
                    )
                }

                fun LazyListScope.section(
                    key: String,
                    title: @Composable () -> Unit,
                    apps: List<BlacklistAppItem>,
                    showReason: Boolean = false
                ) {
                    if (apps.isEmpty()) return
                    stickyHeader(key = key) {
                        Surface(modifier = Modifier.fillMaxWidth()) { title() }
                    }
                    items(items = apps, key = { it.packageName }) { pkg ->
                        Box(modifier = Modifier.animateItem()) { BlacklistRow(pkg, showReason) }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    state = listState,
                    contentPadding = paddingValues.bottomOnly()
                ) {
                    item(key = "intro") { Intro(hiddenCount) }

                    section(
                        key = "header_selected",
                        title = {
                            SectionHeader(
                                title = stringResource(R.string.header_blacklist_selected)
                            )
                        },
                        apps = hidden
                    )
                    section(
                        key = "header_skipped",
                        title = {
                            SectionHeader(
                                title = stringResource(R.string.header_hidden_skipped),
                                trailing = {
                                    SectionHeaderTextButton(
                                        text = stringResource(R.string.action_change),
                                        onClick = { onNavigateTo(Destination.UpdatesPreference) }
                                    )
                                }
                            )
                        },
                        apps = skipped,
                        showReason = true
                    )
                    section(
                        key = "header_others",
                        title = {
                            SectionHeader(
                                title = stringResource(R.string.header_blacklist_others)
                            )
                        },
                        apps = others
                    )
                }
                ScrollHint(
                    listState = listState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(paddingValues.bottomOnly())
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
private fun Intro(hiddenCount: Int?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_small)
            ),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.title_blacklist_manager),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            InfoButton(
                title = stringResource(R.string.title_blacklist_manager),
                entries = listOf(
                    InfoEntry(stringResource(R.string.hidden_apps_desc)),
                    InfoEntry(
                        title = stringResource(R.string.header_hidden_skipped),
                        text = stringResource(R.string.header_hidden_skipped_desc)
                    )
                )
            )
        }
        if (hiddenCount != null) {
            Text(
                text = if (hiddenCount == 0) {
                    stringResource(R.string.hidden_apps_none)
                } else {
                    pluralStringResource(R.plurals.hidden_apps_count, hiddenCount, hiddenCount)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@Composable
private fun skipReasonText(reason: UpdateSkipReason, installer: String?): String = when (reason) {
    UpdateSkipReason.DISABLED -> stringResource(R.string.hidden_reason_disabled)
    UpdateSkipReason.NOT_FROM_AURORA -> stringResource(R.string.hidden_reason_not_aurora)
    UpdateSkipReason.FDROID -> stringResource(R.string.hidden_reason_fdroid)
    UpdateSkipReason.INSTALLER -> stringResource(R.string.hidden_reason_installer, installer ?: "")
}

@Composable
private fun BulkActionDialog(
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        text = { Text(text = message) },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = confirmLabel)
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
