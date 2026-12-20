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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.util.fastForEachIndexed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.Constants
import com.aurora.store.R
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.bottomOnly
import com.aurora.store.compose.composable.exceptBottom
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.ui.commons.RestartBanner
import com.aurora.store.compose.ui.spoof.menu.MenuItem
import com.aurora.store.compose.ui.spoof.menu.SpoofMenu
import com.aurora.store.compose.ui.spoof.navigation.SpoofPage
import com.aurora.store.viewmodel.spoof.SpoofViewModel
import kotlinx.coroutines.launch

@Composable
fun SpoofScreen(onNavigateTo: (Destination) -> Unit, viewModel: SpoofViewModel = hiltViewModel()) {
    val pendingChanges by viewModel.pendingChanges.collectAsStateWithLifecycle()
    ScreenContent(
        pendingChanges = pendingChanges,
        onNavigateTo = onNavigateTo,
        onDeviceSpoofImport = { uri -> viewModel.importDeviceSpoof(uri) },
        onDeviceSpoofExport = { uri -> viewModel.exportDeviceSpoof(uri) }
    )
}

@Composable
private fun ScreenContent(
    pages: List<SpoofPage> = listOf(SpoofPage.DEVICE),
    pendingChanges: Boolean = false,
    onNavigateTo: (Destination) -> Unit = {},
    onDeviceSpoofImport: (uri: Uri) -> Unit = {},
    onDeviceSpoofExport: (uri: Uri) -> Unit = {}
) {
    val pagerState = rememberPagerState { pages.size }
    val coroutineScope = rememberCoroutineScope()

    val docImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onDeviceSpoofImport) }
    )
    val docExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(Constants.PROPERTIES_EXPORT_MIME_TYPE),
        onResult = { uri -> uri?.let(onDeviceSpoofExport) }
    )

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
                .padding(paddingValues.exceptBottom())
                // So the device list's keyboard padding doesn't add the nav bar a second time
                .consumeWindowInsets(paddingValues)
        ) {
            if (pendingChanges) {
                RestartBanner(
                    text = stringResource(R.string.restart_banner_device),
                    onRestart = { onNavigateTo(Destination.Splash()) }
                )
            }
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
                    SpoofPage.DEVICE -> DevicePage(contentPadding = paddingValues.bottomOnly())
                }
            }
        }
    }
}
