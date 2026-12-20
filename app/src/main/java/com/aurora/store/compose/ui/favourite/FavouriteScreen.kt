/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.favourite

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.aurora.Constants.JSON_MIME_TYPE
import com.aurora.extensions.emptyPagingItems
import com.aurora.store.R
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.FavouriteListItem
import com.aurora.store.compose.composable.InsufficientStorageDialog
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.bottomOnly
import com.aurora.store.compose.composable.collapsingBar
import com.aurora.store.compose.composable.exceptBottom
import com.aurora.store.compose.composable.pagingFooter
import com.aurora.store.compose.composable.plus
import com.aurora.store.compose.composable.rememberShortWindowBarBehavior
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.MessengerHost
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.FavouritePreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.InstallFavouritesDialog
import com.aurora.store.compose.ui.favourite.menu.FavouriteMenu
import com.aurora.store.compose.ui.favourite.menu.MenuItem
import com.aurora.store.data.model.StorageRequirement
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.download.forPackage
import com.aurora.store.data.room.favourite.Favourite
import com.aurora.store.util.StorageUtil
import com.aurora.store.viewmodel.all.FavouriteViewModel
import java.util.Calendar
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun FavouriteScreen(
    onNavigateTo: (Destination) -> Unit,
    viewModel: FavouriteViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val messenger = LocalMessenger.current
    val favourites = viewModel.favourites.collectAsLazyPagingItems()
    val isEnqueuing by viewModel.isEnqueuing.collectAsStateWithLifecycle()
    val installPlan by viewModel.installPlan.collectAsStateWithLifecycle()
    val hasInstallableFavourites by viewModel.hasInstallableFavourites
        .collectAsStateWithLifecycle()
    val downloads by viewModel.downloadsList.collectAsStateWithLifecycle()
    val downloadMap = remember(downloads) {
        downloads.groupBy { it.packageName }
            .mapNotNull { (packageName, rows) ->
                rows.forPackage(packageName)?.let { packageName to it }
            }
            .toMap()
    }
    var storageWarning by remember { mutableStateOf<StorageRequirement?>(null) }

    LaunchedEffect(Unit) {
        viewModel.storageWarning.collect { storageWarning = it }
    }

    LaunchedEffect(Unit) {
        viewModel.enqueueResult.collect { count ->
            messenger.show(
                when {
                    count > 0 -> resources.getQuantityString(
                        R.plurals.toast_fav_install_enqueued,
                        count,
                        count
                    )

                    count == 0 -> resources.getString(R.string.toast_fav_install_none)
                    else -> resources.getString(R.string.toast_fav_install_failed)
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.importResult.collect { added ->
            messenger.show(
                when {
                    added > 0 -> resources.getQuantityString(R.plurals.fav_imported, added, added)
                    added == 0 -> resources.getString(R.string.fav_import_none)
                    else -> resources.getString(R.string.toast_fav_import_failed)
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.exportResult.collect { count ->
            messenger.show(
                if (count >= 0) {
                    resources.getQuantityString(R.plurals.fav_exported, count, count)
                } else {
                    resources.getString(R.string.toast_fav_export_failed)
                }
            )
        }
    }

    installPlan?.let { plan ->
        InstallFavouritesDialog(
            count = plan.apps.size,
            favourites = plan.favourites,
            downloadBytes = plan.downloadBytes,
            onConfirm = viewModel::confirmInstallAll,
            onDismiss = viewModel::dismissInstallPlan
        )
    }

    val documentOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(viewModel::importFavourites) }
    )

    val documentCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(JSON_MIME_TYPE),
        onResult = { uri -> uri?.let(viewModel::exportFavourites) }
    )

    ScreenContent(
        favourites = favourites,
        downloads = downloadMap,
        isEnqueuing = isEnqueuing,
        showInstallAll = hasInstallableFavourites,
        onNavigateTo = onNavigateTo,
        onInstallAll = { viewModel.planInstallAll() },
        onRemoveFavourite = { favourite ->
            viewModel.removeFavourite(favourite.packageName)
            messenger.show(
                message = resources.getString(R.string.favorite_removed, favourite.displayName),
                actionLabel = resources.getString(R.string.action_undo)
            ) { viewModel.restoreFavourite(favourite) }
        },
        onImportFavourites = {
            documentOpenLauncher.launch(arrayOf(JSON_MIME_TYPE))
        },
        onExportFavourites = {
            documentCreateLauncher.launch(
                "aurora_store_favourites_${Calendar.getInstance().time.time}.json"
            )
        }
    )

    storageWarning?.let { requirement ->
        InsufficientStorageDialog(
            requirement = requirement,
            onFreeUpSpace = {
                storageWarning = null
                StorageUtil.openFreeUpSpace(context)
            },
            onDismiss = { storageWarning = null }
        )
    }
}

@Composable
private fun ScreenContent(
    favourites: LazyPagingItems<Favourite> = emptyPagingItems(),
    downloads: Map<String, Download> = emptyMap(),
    isEnqueuing: Boolean = false,
    showInstallAll: Boolean = true,
    onNavigateTo: (Destination) -> Unit = {},
    onInstallAll: () -> Unit = {},
    onRemoveFavourite: (favourite: Favourite) -> Unit = {},
    onImportFavourites: () -> Unit = {},
    onExportFavourites: () -> Unit = {}
) {
    /*
     * For some reason paging3 frequently out-of-nowhere invalidates the list which causes
     * the loading animation to play again even if the keys are same causing a glitching effect.
     *
     * Save the initial loading state to make sure we don't replay the loading animation again.
     */
    var initialLoad by rememberSaveable { mutableStateOf(true) }

    @Composable
    fun SetupMenu() {
        FavouriteMenu(items = favourites.itemCount) { menuItem ->
            when (menuItem) {
                MenuItem.IMPORT -> onImportFavourites()
                MenuItem.EXPORT -> onExportFavourites()
            }
        }
    }

    val barBehavior = rememberShortWindowBarBehavior()
    Scaffold(
        modifier = Modifier.collapsingBar(barBehavior),
        snackbarHost = { MessengerHost() },
        topBar = {
            TopAppBar(
                scrollBehavior = barBehavior,
                title = stringResource(R.string.title_favourites_manager),
                actions = { SetupMenu() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues.exceptBottom())
                .fillMaxSize()
                .padding(top = dimensionResource(R.dimen.spacing_medium))
        ) {
            // Set from an effect: written while composing the branch below, it is read a frame late
            LaunchedEffect(favourites.loadState.refresh) {
                if (favourites.loadState.refresh !is LoadState.Loading) initialLoad = false
            }

            when {
                favourites.loadState.refresh is LoadState.Loading && initialLoad -> {
                    ContainedLoadingIndicator()
                }

                favourites.loadState.refresh is LoadState.Error -> {
                    ErrorPlaceholder(
                        modifier = Modifier.padding(paddingValues.bottomOnly()),
                        error = (favourites.loadState.refresh as? LoadState.Error)?.error,
                        onRetry = { favourites.retry() }
                    )
                }

                else -> {
                    if (favourites.itemCount == 0) {
                        Placeholder(
                            modifier = Modifier.padding(paddingValues.bottomOnly()),
                            painter = painterResource(R.drawable.ic_favorite_unchecked),
                            message = stringResource(R.string.details_no_favourites)
                        )
                    } else {
                        val listState = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                contentPadding = paddingValues.bottomOnly() +
                                    PaddingValues(
                                        bottom = dimensionResource(R.dimen.spacing_medium)
                                    )
                            ) {
                                item(key = "header") {
                                    SectionHeader(
                                        title = pluralStringResource(
                                            R.plurals.favourites_count,
                                            favourites.itemCount,
                                            favourites.itemCount
                                        ),
                                        trailing = if (showInstallAll) {
                                            {
                                                TextButton(
                                                    onClick = onInstallAll,
                                                    enabled = !isEnqueuing
                                                ) {
                                                    if (isEnqueuing) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(
                                                                ButtonDefaults.IconSize
                                                            ),
                                                            strokeWidth = 2.dp
                                                        )
                                                        Spacer(
                                                            Modifier.width(
                                                                ButtonDefaults.IconSpacing
                                                            )
                                                        )
                                                    }
                                                    Text(
                                                        stringResource(R.string.action_install_all)
                                                    )
                                                }
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                                items(
                                    count = favourites.itemCount,
                                    key = favourites.itemKey { it.packageName }
                                ) { index ->
                                    favourites[index]?.let { favourite ->
                                        FavouriteListItem(
                                            modifier = Modifier.animateItem(),
                                            favourite = favourite,
                                            download = downloads[favourite.packageName],
                                            onClick = {
                                                onNavigateTo(
                                                    Destination.AppDetails(favourite.packageName)
                                                )
                                            },
                                            onClear = { onRemoveFavourite(favourite) }
                                        )
                                    }
                                }
                                pagingFooter(favourites)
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
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun FavouriteScreenPreview(
    @PreviewParameter(FavouritePreviewProvider::class) favourite: Favourite
) {
    val favourites = List(10) {
        favourite.copy(packageName = "${favourite.packageName}.${Random.nextInt()}")
    }
    val flow = MutableStateFlow(PagingData.from(favourites)).collectAsLazyPagingItems()

    ScreenContent(favourites = flow)
}
