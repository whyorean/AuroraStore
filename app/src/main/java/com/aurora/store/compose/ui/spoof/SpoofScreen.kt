/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.spoof

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.util.fastForEachIndexed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.aurora.Constants
import com.aurora.store.R
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.ui.spoof.menu.MenuItem
import com.aurora.store.compose.ui.spoof.menu.SpoofMenu
import com.aurora.store.compose.ui.spoof.navigation.SpoofPage
import com.aurora.store.viewmodel.spoof.SpoofViewModel
import kotlinx.coroutines.launch

@Composable
fun SpoofScreen(onNavigateTo: (Destination) -> Unit, viewModel: SpoofViewModel = hiltViewModel()) {
    ScreenContent(
        hasPendingChanges = viewModel.hasPendingChanges,
        onNavigateTo = onNavigateTo,
        onDeviceSpoofImport = { uri -> viewModel.importDeviceSpoof(uri) },
        onDeviceSpoofExport = { uri -> viewModel.exportDeviceSpoof(uri) }
    )
}

@Composable
private fun ScreenContent(
    pages: List<SpoofPage> = listOf(SpoofPage.DEVICE),
    hasPendingChanges: Boolean = false,
    onNavigateTo: (Destination) -> Unit = {},
    onDeviceSpoofImport: (uri: Uri) -> Unit = {},
    onDeviceSpoofExport: (uri: Uri) -> Unit = {}
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val pagerState = rememberPagerState { pages.size }
    val coroutineScope = rememberCoroutineScope()
    val snackBarHostState = remember { SnackbarHostState() }

    val docImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onDeviceSpoofImport) }
    )
    val docExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(Constants.PROPERTIES_EXPORT_MIME_TYPE),
        onResult = { uri -> uri?.let(onDeviceSpoofExport) }
    )

    fun onRequestNavigateToSplash() {
        coroutineScope.launch {
            val result = snackBarHostState.showSnackbar(
                message = resources.getString(R.string.force_restart_snack),
                actionLabel = resources.getString(R.string.action_restart),
                duration = SnackbarDuration.Indefinite
            )
            when (result) {
                SnackbarResult.ActionPerformed -> onNavigateTo(Destination.Splash())

                else -> Unit
            }
        }
    }

    LaunchedEffect(Unit) {
        if (hasPendingChanges) onRequestNavigateToSplash()
    }

    @Composable
    fun SetupMenu() {
        SpoofMenu { menuItem ->
            when (menuItem) {
                MenuItem.IMPORT -> {
                    docImportLauncher.launch(arrayOf(Constants.PROPERTIES_IMPORT_MIME_TYPE))
                }

                MenuItem.EXPORT -> {
                    docExportLauncher.launch(
                        "aurora_store_${Build.BRAND}_${Build.DEVICE}.properties"
                    )
                }
            }
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackBarHostState)
        },
        topBar = {
            TopAppBar(
                title = stringResource(R.string.title_spoof_manager),
                actions = { SetupMenu() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (pages.size > 1) {
                SecondaryTabRow(
                    modifier = Modifier.fillMaxWidth(),
                    selectedTabIndex = pagerState.currentPage
                ) {
                    pages.fastForEachIndexed { index, _ ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            selectedContentColor = MaterialTheme.colorScheme.primary,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            },
                            text = {
                                Text(text = stringResource(id = pages[index].localized))
                            }
                        )
                    }
                }
            }
            HorizontalPager(
                modifier = Modifier.fillMaxSize(),
                state = pagerState,
                verticalAlignment = Alignment.Top
            ) { page ->
                when (pages[page]) {
                    SpoofPage.DEVICE -> DevicePage(
                        onRequestNavigateToSplash = ::onRequestNavigateToSplash
                    )
                }
            }
        }
    }
}
