/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.main

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.extensions.canWriteObbs
import com.aurora.extensions.requiresObbDir
import com.aurora.store.R
import com.aurora.store.compose.composable.InsufficientStorageDialog
import com.aurora.store.compose.composable.LocalScrollToTop
import com.aurora.store.compose.composable.PermissionUpdateWarningDialog
import com.aurora.store.compose.composable.TooltipIconButton
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.TrackerUpdateWarningDialog
import com.aurora.store.compose.composable.badgeText
import com.aurora.store.compose.composable.collapsingBar
import com.aurora.store.compose.composable.rememberShortWindowBarBehavior
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.LocalNetworkStatus
import com.aurora.store.compose.composition.MessengerHost
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.ui.apps.AppsGamesScreen
import com.aurora.store.compose.ui.commons.AccountAvatar
import com.aurora.store.compose.ui.commons.MoreSheet
import com.aurora.store.compose.ui.commons.OfflineBanner
import com.aurora.store.compose.ui.sheets.AppUpdateSheet
import com.aurora.store.compose.ui.updates.UpdatesScreen
import com.aurora.store.data.model.ExodusTracker
import com.aurora.store.data.model.NetworkStatus
import com.aurora.store.data.model.PermissionType
import com.aurora.store.data.model.StorageRequirement
import com.aurora.store.data.room.update.Update
import com.aurora.store.data.room.update.refusalIn
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_WARN_PERMISSIONS
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_WARN_TRACKERS
import com.aurora.store.util.StorageUtil
import com.aurora.store.viewmodel.all.UpdatesViewModel
import com.aurora.store.viewmodel.commons.MoreViewModel
import com.aurora.store.viewmodel.notifications.NotificationsViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

// The permission screen leaves out those the running Android version doesn't have
private val obbPermissions = setOf(
    PermissionType.INSTALL_UNKNOWN_APPS,
    PermissionType.EXTERNAL_STORAGE
)

private enum class MainTab(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int
) {
    APPS(R.string.title_apps, R.drawable.ic_apps),
    GAMES(R.string.title_games, R.drawable.ic_games),
    UPDATES(R.string.title_updates, R.drawable.ic_updates)
}

@Composable
fun MainScreen(
    initialTab: Int = 0,
    updatesViewModel: UpdatesViewModel = hiltViewModel(),
    notificationsViewModel: NotificationsViewModel = hiltViewModel(),
    moreViewModel: MoreViewModel = hiltViewModel(),
    onNavigateTo: (Destination) -> Unit = {}
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val messenger = LocalMessenger.current
    val networkStatus = LocalNetworkStatus.current
    val updateGroups by updatesViewModel.groups.collectAsStateWithLifecycle()
    val updateCount = updateGroups?.installableCount ?: 0
    val notificationCount by notificationsViewModel.unreadCount.collectAsStateWithLifecycle()
    val downloads by updatesViewModel.downloadsList.collectAsStateWithLifecycle()
    val activeDownloads = downloads.count { !it.isFinished }

    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = initialTab.coerceIn(
            0,
            MainTab.entries.size - 1
        )
    ) {
        MainTab.entries.size
    }
    val scrollToTop = remember {
        MainTab.entries.associateWith { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    }

    var showMoreSheet by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = pagerState.currentPage != 0) {
        coroutineScope.launch { pagerState.animateScrollToPage(0) }
    }

    var offlineBannerDismissed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(networkStatus) {
        if (networkStatus == NetworkStatus.AVAILABLE) offlineBannerDismissed = false
    }
    val warnPermissions = remember {
        Preferences.getBoolean(context, PREFERENCE_UPDATES_WARN_PERMISSIONS, false)
    }
    var appUpdateTarget by remember { mutableStateOf<Update?>(null) }
    var trackerWarning by remember {
        mutableStateOf<Pair<UpdateRequest, List<ExodusTracker>>?>(null)
    }
    var permissionWarning by remember { mutableStateOf<UpdateRequest?>(null) }
    var storageWarning by remember { mutableStateOf<StorageRequirement?>(null) }
    val checkingJobs = remember { mutableStateMapOf<String, Job>() }

    // A blocked update never produces a download, so the effect below can't clear its marker.
    LaunchedEffect(Unit) {
        updatesViewModel.storageWarning.collect {
            storageWarning = it
            checkingJobs.clear()
        }
    }

    // Once the download a check kicked off actually appears, drop the "checking" marker so the
    // item's in-progress state is driven purely by the download (no flash back to "Update").
    LaunchedEffect(downloads) {
        checkingJobs.keys.toList().forEach { pkg ->
            if (downloads.any { it.packageName == pkg && !it.isFinished }) {
                checkingJobs.remove(pkg)
            }
        }
    }

    fun handleNavigation(destination: Destination) {
        when (destination) {
            is Destination.AppUpdate -> appUpdateTarget = destination.update
            else -> onNavigateTo(destination)
        }
    }

    fun performUpdate(request: UpdateRequest) {
        val update = request.update
        if (update.fileList.requiresObbDir() && !context.canWriteObbs()) {
            checkingJobs.remove(update.packageName)
            onNavigateTo(
                Destination.PermissionRationale(obbPermissions)
            )
        } else {
            updatesViewModel.download(update, request.accountId)
        }
    }

    fun checkTrackersThenUpdate(request: UpdateRequest) {
        if (!Preferences.getBoolean(context, PREFERENCE_UPDATES_WARN_TRACKERS, false)) {
            performUpdate(request)
            return
        }
        val update = request.update
        checkingJobs[update.packageName] = coroutineScope.launch {
            val installedVc = PackageUtil.getInstalledVersionCode(context, update.packageName)
            val trackers = updatesViewModel.getNewTrackers(update.packageName, installedVc)
            if (trackers.isEmpty()) {
                performUpdate(request)
            } else {
                trackerWarning = request to trackers
            }
        }
    }

    fun cancelUpdate(packageName: String) {
        if (downloads.any { it.packageName == packageName && !it.isFinished }) {
            checkingJobs.remove(packageName)
            updatesViewModel.cancelDownload(packageName)
        } else {
            checkingJobs.remove(packageName)?.cancel()
        }
    }

    fun requestUpdate(request: UpdateRequest) {
        if (warnPermissions && request.update.newPermissions.isNotEmpty()) {
            permissionWarning = request
        } else {
            checkTrackersThenUpdate(request)
        }
    }

    if (showMoreSheet) {
        MoreSheet(
            viewModel = moreViewModel,
            onDismiss = { showMoreSheet = false },
            onNavigateTo = { destination ->
                showMoreSheet = false
                onNavigateTo(destination)
            }
        )
    }

    appUpdateTarget?.let { app ->
        AppUpdateSheet(
            update = app,
            onDismiss = { appUpdateTarget = null },
            onUpdateWith = { accountId -> requestUpdate(UpdateRequest(app, accountId)) },
            onUpdate = { requestUpdate(UpdateRequest(app)) },
            onCancel = { cancelUpdate(app.packageName) },
            inProgress = app.packageName in checkingJobs ||
                downloads.any { it.packageName == app.packageName && !it.isFinished },
            onNavigateTo = { destination ->
                appUpdateTarget = null
                onNavigateTo(destination)
            }
        )
    }

    val barBehavior = rememberShortWindowBarBehavior()
    Scaffold(
        modifier = Modifier.collapsingBar(barBehavior),
        topBar = {
            TopAppBar(
                scrollBehavior = barBehavior,
                title = stringResource(R.string.app_name),
                showNavigationIcon = false,
                actions = {
                    TooltipIconButton(
                        label = stringResource(R.string.title_notifications),
                        onClick = { onNavigateTo(Destination.Notifications) }
                    ) {
                        BadgedBox(
                            badge = {
                                if (notificationCount > 0) {
                                    Badge(modifier = Modifier.clearAndSetSemantics {}) {
                                        Text(badgeText(notificationCount))
                                    }
                                }
                            }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_notifications),
                                contentDescription = if (notificationCount > 0) {
                                    pluralStringResource(
                                        R.plurals.notifications_unread,
                                        notificationCount,
                                        notificationCount
                                    )
                                } else {
                                    stringResource(R.string.title_notifications)
                                }
                            )
                        }
                    }
                    TooltipIconButton(
                        label = stringResource(R.string.title_download_manager),
                        onClick = { onNavigateTo(Destination.Downloads) }
                    ) {
                        BadgedBox(
                            badge = {
                                if (activeDownloads > 0) {
                                    Badge(modifier = Modifier.clearAndSetSemantics {}) {
                                        Text(badgeText(activeDownloads))
                                    }
                                }
                            }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_download_manager),
                                contentDescription = if (activeDownloads > 0) {
                                    pluralStringResource(
                                        R.plurals.downloads_in_progress,
                                        activeDownloads,
                                        activeDownloads
                                    )
                                } else {
                                    stringResource(R.string.title_download_manager)
                                }
                            )
                        }
                    }
                    TooltipIconButton(
                        label = stringResource(R.string.title_account_and_more),
                        onClick = { showMoreSheet = true }
                    ) {
                        AccountAvatar(
                            authProvider = moreViewModel.authProvider,
                            contentDescription = stringResource(R.string.title_account_and_more)
                        )
                    }
                }
            )
        },
        snackbarHost = { MessengerHost() },
        floatingActionButton = {
            FloatingActionButton(onClick = { onNavigateTo(Destination.Search) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_round_search),
                    contentDescription = stringResource(R.string.action_search)
                )
            }
        },
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = pagerState.currentPage == index,
                        onClick = {
                            if (pagerState.currentPage == index) {
                                scrollToTop.getValue(tab).tryEmit(Unit)
                            } else {
                                coroutineScope.launch { pagerState.animateScrollToPage(index) }
                            }
                        },
                        icon = {
                            if (tab == MainTab.UPDATES && updateCount > 0) {
                                val badgeLabel = pluralStringResource(
                                    R.plurals.notification_updates_available,
                                    updateCount,
                                    updateCount
                                )
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            modifier = Modifier.clearAndSetSemantics {
                                                contentDescription = badgeLabel
                                            }
                                        ) {
                                            Text(badgeText(updateCount))
                                        }
                                    }
                                ) {
                                    Icon(
                                        painter = painterResource(tab.iconRes),
                                        contentDescription = null
                                    )
                                }
                            } else {
                                Icon(
                                    painter = painterResource(tab.iconRes),
                                    contentDescription = null
                                )
                            }
                        },
                        label = { Text(stringResource(tab.labelRes)) }
                    )
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
                .fillMaxSize()
        ) {
            AnimatedVisibility(
                visible = networkStatus == NetworkStatus.UNAVAILABLE && !offlineBannerDismissed
            ) {
                OfflineBanner(onDismiss = { offlineBannerDismissed = true })
            }
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = false,
                beyondViewportPageCount = MainTab.entries.size - 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                // The other tabs stay composed so each keeps its place, but out of reach: Tab, arrow
                // keys and TalkBack would otherwise go into tabs that aren't showing
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (page == pagerState.currentPage) Modifier else Modifier.hiddenTab()
                        )
                ) {
                    CompositionLocalProvider(
                        LocalScrollToTop provides scrollToTop.getValue(MainTab.entries[page])
                    ) {
                        when (MainTab.entries[page]) {
                            MainTab.APPS -> AppsGamesScreen(
                                pageType = 0,
                                onNavigateTo = onNavigateTo
                            )
                            MainTab.GAMES -> AppsGamesScreen(
                                pageType = 1,
                                onNavigateTo = ::handleNavigation
                            )
                            MainTab.UPDATES -> {
                                UpdatesScreen(
                                    viewModel = updatesViewModel,
                                    onNavigateTo = ::handleNavigation,
                                    onRequestUpdate = { update ->
                                        requestUpdate(UpdateRequest(update))
                                    },
                                    onRequestUpdateAll = { requested ->
                                        val refusals = updatesViewModel.refusals.value
                                        val (refused, selectedUpdates) = requested.partition {
                                            it.refusalIn(refusals) != null
                                        }
                                        val skipped = mutableListOf<String>()
                                        if (refused.isNotEmpty()) {
                                            skipped += resources.getQuantityString(
                                                R.plurals.updates_skipped_refused,
                                                refused.size,
                                                refused.size
                                            )
                                        }
                                        val needsObb = selectedUpdates.any {
                                            it.fileList.requiresObbDir()
                                        }
                                        if (needsObb && !context.canWriteObbs()) {
                                            onNavigateTo(
                                                Destination.PermissionRationale(obbPermissions)
                                            )
                                        } else {
                                            val (heldBack, toUpdate) = selectedUpdates.partition {
                                                warnPermissions && it.newPermissions.isNotEmpty()
                                            }
                                            if (heldBack.isNotEmpty()) {
                                                skipped += resources.getQuantityString(
                                                    R.plurals.updates_skipped_new_permissions,
                                                    heldBack.size,
                                                    heldBack.size
                                                )
                                            }
                                            updatesViewModel.downloadAll(toUpdate)
                                        }
                                        if (skipped.isNotEmpty()) {
                                            messenger.show(skipped.joinToString("\n"))
                                        }
                                    },
                                    onCancelUpdate = ::cancelUpdate,
                                    onCancelAll = { packageNames ->
                                        packageNames.forEach { checkingJobs.remove(it)?.cancel() }
                                        updatesViewModel.cancelDownloads(packageNames)
                                    },
                                    checkingPackages = checkingJobs.keys
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    permissionWarning?.let { request ->
        PermissionUpdateWarningDialog(
            permissions = request.update.newPermissions,
            onConfirm = {
                permissionWarning = null
                checkTrackersThenUpdate(request)
            },
            onDismiss = { permissionWarning = null }
        )
    }

    trackerWarning?.let { (request, trackers) ->
        TrackerUpdateWarningDialog(
            trackers = trackers,
            onConfirm = {
                trackerWarning = null
                performUpdate(request)
            },
            onDismiss = {
                trackerWarning = null
                checkingJobs.remove(request.update.packageName)
            }
        )
    }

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

private data class UpdateRequest(val update: Update, val accountId: String? = null)

private fun Modifier.hiddenTab(): Modifier = this
    .clearAndSetSemantics {}
    .focusProperties { onEnter = { cancelFocusChange() } }
    .focusGroup()
