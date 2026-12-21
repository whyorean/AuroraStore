/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.AdaptStrategy
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.SupportingPaneScaffoldDefaults
import androidx.compose.material3.adaptive.layout.SupportingPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation.NavigableSupportingPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberSupportingPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.aurora.extensions.appInfo
import com.aurora.extensions.openPlayStore
import com.aurora.extensions.requiresGMS
import com.aurora.extensions.requiresObbDir
import com.aurora.extensions.share
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.DataSafetyReport
import com.aurora.gplayapi.model.Review
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.gplayapi.model.TopChart
import com.aurora.store.ComposeActivity
import com.aurora.store.R
import com.aurora.store.compose.composable.AssetPackWarningDialog
import com.aurora.store.compose.composable.ClusterRow
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.InsufficientStorageDialog
import com.aurora.store.compose.composable.NoVersionNotice
import com.aurora.store.compose.composable.PermissionUpdateWarningDialog
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composable.ShimmerCarouselSection
import com.aurora.store.compose.composable.StaticChip
import com.aurora.store.compose.composable.StreamCarousel
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.TrackerUpdateWarningDialog
import com.aurora.store.compose.composable.bottomOnly
import com.aurora.store.compose.composable.collapsingBar
import com.aurora.store.compose.composable.exceptBottom
import com.aurora.store.compose.composable.offersNoVersion
import com.aurora.store.compose.composable.rememberShortWindowBarBehavior
import com.aurora.store.compose.composable.shouldWarnAboutAssetPacks
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.composition.MessengerHost
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.navigation.NavigationToken.putScreen
import com.aurora.store.compose.navigation.Screen
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.commons.ForceRestartDialog
import com.aurora.store.compose.ui.commons.PermissionRationaleScreen
import com.aurora.store.compose.ui.details.composable.Actions
import com.aurora.store.compose.ui.details.composable.ActionsSpec
import com.aurora.store.compose.ui.details.composable.Changelog
import com.aurora.store.compose.ui.details.composable.CompactPrimaryAction
import com.aurora.store.compose.ui.details.composable.Compatibility
import com.aurora.store.compose.ui.details.composable.DataSafety
import com.aurora.store.compose.ui.details.composable.Details
import com.aurora.store.compose.ui.details.composable.DeveloperDetails
import com.aurora.store.compose.ui.details.composable.NeedsGoogleAccount
import com.aurora.store.compose.ui.details.composable.NotOnPlayContent
import com.aurora.store.compose.ui.details.composable.PlayListing
import com.aurora.store.compose.ui.details.composable.Privacy
import com.aurora.store.compose.ui.details.composable.RatingAndReviews
import com.aurora.store.compose.ui.details.composable.Screenshots
import com.aurora.store.compose.ui.details.composable.Tags
import com.aurora.store.compose.ui.details.composable.Testing
import com.aurora.store.compose.ui.details.composable.UserReview
import com.aurora.store.compose.ui.details.composable.hasPlayListing
import com.aurora.store.compose.ui.details.composable.hasStars
import com.aurora.store.compose.ui.details.composable.progressActionLabel
import com.aurora.store.compose.ui.details.menu.AppDetailsMenu
import com.aurora.store.compose.ui.details.menu.MenuItem
import com.aurora.store.compose.ui.details.navigation.ExtraScreen
import com.aurora.store.compose.ui.dev.DevProfileScreen
import com.aurora.store.compose.ui.sheets.AccountPickerSheet
import com.aurora.store.compose.ui.sheets.InstallErrorSheet
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.model.AppState
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.model.ExodusTracker
import com.aurora.store.data.model.PermissionType
import com.aurora.store.data.model.PlexusState
import com.aurora.store.data.model.Report
import com.aurora.store.data.model.Scores
import com.aurora.store.data.model.StorageRequirement
import com.aurora.store.data.providers.PermissionProvider.Companion.isGranted
import com.aurora.store.data.providers.PermissionProvider.Companion.isPermittedToInstall
import com.aurora.store.data.room.account.Account
import com.aurora.store.data.room.download.OlderVersionApproval
import com.aurora.store.data.room.review.LocalReview.Companion.toReview
import com.aurora.store.util.FlavouredUtil
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_WARN_PERMISSIONS
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_WARN_TRACKERS
import com.aurora.store.util.ShortcutManagerUtil
import com.aurora.store.util.StorageUtil
import com.aurora.store.viewmodel.details.AppDetailsViewModel
import com.aurora.store.viewmodel.details.PermissionViewModel
import com.jakewharton.processphoenix.ProcessPhoenix
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun AppDetailsScreen(
    packageName: String,
    onNavigateTo: (Destination) -> Unit,
    viewModel: AppDetailsViewModel = hiltViewModel(key = packageName),
    forceSinglePane: Boolean = false
) {
    val context = LocalContext.current

    val app by viewModel.app.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notOnPlay by viewModel.notOnPlay.collectAsStateWithLifecycle()
    val featuredReviews by viewModel.featuredReviews.collectAsStateWithLifecycle()
    val userReview by viewModel.userReview.collectAsStateWithLifecycle()
    val reviewBusy by viewModel.reviewBusy.collectAsStateWithLifecycle()
    var reviewsPosted by rememberSaveable { mutableIntStateOf(0) }
    val favorite by viewModel.favourite.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val resources = LocalResources.current
    val exodusReport by viewModel.exodusReport.collectAsStateWithLifecycle()
    val exodusReportMissing by viewModel.exodusReportMissing.collectAsStateWithLifecycle()
    val dataSafetyReport by viewModel.dataSafetyReport.collectAsStateWithLifecycle()
    val categoryIconUrl by viewModel.categoryIconUrl.collectAsStateWithLifecycle()
    val plexusScores by viewModel.plexusScores.collectAsStateWithLifecycle()
    val plexusState by viewModel.plexusState.collectAsStateWithLifecycle()
    val downloadStatus by viewModel.downloadStatus.collectAsStateWithLifecycle()
    val installError by viewModel.installError.collectAsStateWithLifecycle()
    val suggestionsBundle by viewModel.suggestionsBundle.collectAsStateWithLifecycle()
    val canDownload by viewModel.canDownload.collectAsStateWithLifecycle()
    val testingProgramUpdating by viewModel.testingProgramUpdating.collectAsStateWithLifecycle()
    val testingProgramSubscribed by
        viewModel.testingProgramSubscribed.collectAsStateWithLifecycle()
    val isInstalled by viewModel.installed.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    var storageWarning by remember { mutableStateOf<StorageRequirement?>(null) }

    LaunchedEffect(key1 = packageName) { viewModel.fetchAppDetails(packageName) }

    LaunchedEffect(Unit) {
        viewModel.storageWarning.collect { storageWarning = it }
    }

    LaunchedEffect(Unit) {
        viewModel.reviewPosted.collect { success ->
            if (success) reviewsPosted++
            messenger.show(
                resources.getString(
                    if (success) R.string.toast_rated_success else R.string.toast_rated_failed
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.reviewDeleteFailed.collect {
            messenger.show(resources.getString(R.string.toast_review_delete_failed))
        }
    }

    app?.let { loadedApp ->
        installError?.let { err ->
            InstallErrorSheet(
                app = loadedApp,
                error = err.error,
                extra = err.extra,
                isAnonymous = viewModel.authProvider.isAnonymous,
                onBuy = { context.openPlayStore(loadedApp.packageName) },
                onRetry = viewModel::retryInstall,
                onChangeInstaller = {
                    viewModel.dismissInstallError()
                    onNavigateTo(Destination.InstallationPreference)
                },
                onDismiss = viewModel::dismissInstallError
            )
        }
    }

    AnimatedContent(
        targetState = state,
        contentKey = { stateKey(it, app) },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "AppDetailsState"
    ) { currentState ->
        val pageless = notOnPlay?.takeIf { it.packageName == packageName }
        when {
            currentState is AppState.Error && pageless != null ->
                NotOnPlayContent(
                    notOnPlay = pageless,
                    onRetry = { viewModel.fetchAppDetails(packageName, force = true) }
                )

            currentState is AppState.Error ->
                ScreenContentError(
                    message = currentState.message,
                    onRetry = { viewModel.fetchAppDetails(packageName, force = true) }
                )

            currentState is AppState.Loading || app == null ->
                ScreenContentLoading()

            else -> {
                val loadedApp = app!!
                // The permissions pane's own view model (same key, same owner), made as the page
                // shows: the Permissions row names the sensitive groups it works out
                val permissionViewModel: PermissionViewModel = hiltViewModel(
                    key = "$packageName/permission",
                    creationCallback = { factory: PermissionViewModel.Factory ->
                        factory.create(loadedApp.packageName, loadedApp.permissions)
                    }
                )
                val permissionGroups by permissionViewModel.groups.collectAsStateWithLifecycle()
                ScreenContentApp(
                    app = loadedApp,
                    sensitivePermissionGroups = remember(permissionGroups) {
                        permissionGroups.filter { it.sensitive }.map { it.label }.distinct()
                    },
                    featuredReviews = featuredReviews,
                    userReview = remember(userReview) { userReview?.toReview() },
                    reviewBusy = reviewBusy,
                    reviewsPosted = reviewsPosted,
                    suggestionsBundle = suggestionsBundle,
                    isFavorite = favorite,
                    isAnonymous = viewModel.authProvider.isAnonymous,
                    isInstalled = isInstalled,
                    canDownload = canDownload,
                    testingProgramUpdating = testingProgramUpdating,
                    testingProgramSubscribed = testingProgramSubscribed,
                    state = currentState,
                    plexusScores = plexusScores,
                    plexusState = plexusState,
                    downloadStatus = downloadStatus,
                    dataSafetyReport = dataSafetyReport,
                    categoryIconUrl = categoryIconUrl,
                    exodusReport = exodusReport,
                    exodusReportMissing = exodusReportMissing,
                    privacyReportsEnabled = viewModel.privacyReportsEnabled,
                    onNavigateTo = onNavigateTo,
                    onLoadMoreCluster = { cluster -> viewModel.loadMoreCluster(cluster) },
                    accounts = accounts,
                    storageWarning = storageWarning,
                    onDismissStorageWarning = { storageWarning = null },
                    onDownload = { requestedApp, olderVersionApproval ->
                        viewModel.enqueueDownload(requestedApp, olderVersionApproval)
                    },
                    onDownloadWith = { requestedApp, accountId, olderVersionApproval ->
                        viewModel.enqueueDownloadWith(requestedApp, accountId, olderVersionApproval)
                    },
                    onFavorite = {
                        val add = !favorite
                        viewModel.setFavourite(loadedApp, add)
                        messenger.show(
                            message = resources.getString(
                                if (add) R.string.favorite_added else R.string.favorite_removed,
                                loadedApp.displayName
                            ),
                            actionLabel = resources.getString(R.string.action_undo)
                        ) { viewModel.setFavourite(loadedApp, !add) }
                    },
                    onCancelDownload = { viewModel.cancelDownload(loadedApp) },
                    onUninstall = { AppInstaller.uninstall(context, packageName) },
                    onOpen = {
                        // The app may have been disabled since the page checked it could open
                        val launchIntent = PackageUtil.getLaunchIntent(context, packageName)
                        val opened = try {
                            launchIntent?.let { context.startActivity(it) } != null
                        } catch (_: ActivityNotFoundException) {
                            false
                        } catch (_: SecurityException) {
                            false
                        }
                        if (!opened) messenger.show(resources.getString(R.string.unable_to_open))
                    },
                    onTestingSubscriptionChange = { subscribe ->
                        viewModel.updateTestingProgramStatus(packageName, subscribe)
                    },
                    onSubmitReview = { rating, title, comment ->
                        viewModel.postAppReview(
                            loadedApp.packageName,
                            Review(title = title, comment = comment, rating = rating),
                            testingProgramSubscribed
                                ?: loadedApp.testingProgram?.isSubscribed
                                ?: false
                        )
                    },
                    onDeleteReview = { viewModel.deleteAppReview(loadedApp) },
                    forceSinglePane = forceSinglePane,
                    onCheckNewTrackers = { pkg, installedVc ->
                        viewModel.getNewTrackers(pkg, installedVc)
                    },
                    onFetchTopChart = viewModel::topChartCluster,
                    onForceRestart = {
                        val intent = Intent(context, ComposeActivity::class.java)
                            .putScreen(context, Screen.AppDetails(packageName))
                        ProcessPhoenix.triggerRebirth(context, intent)
                    }
                )
            }
        }
    }
}

private fun stateKey(state: AppState, app: App?): String = when {
    state is AppState.Error -> "error"
    state is AppState.Loading || app == null -> "loading"
    else -> "content"
}

/**
 * Composable to show progress while fetching app details
 */
@Composable
private fun ScreenContentLoading() {
    Scaffold(
        topBar = { TopAppBar() }
    ) { paddingValues ->
        ContainedLoadingIndicator(modifier = Modifier.padding(paddingValues))
    }
}

/**
 * Composable to display errors related to fetching app details
 */
@Composable
private fun ScreenContentError(message: String? = null, onRetry: (() -> Unit)? = null) {
    Scaffold(
        topBar = { TopAppBar() }
    ) { paddingValues ->
        Placeholder(
            modifier = Modifier.padding(paddingValues),
            painter = painterResource(R.drawable.ic_refresh),
            message = message ?: stringResource(R.string.toast_app_unavailable),
            actionLabel = onRetry?.let { stringResource(R.string.action_retry) },
            onAction = onRetry
        )
    }
}

/**
 * Composable to display app details and suggestions
 */
@Composable
private fun ScreenContentApp(
    app: App,
    sensitivePermissionGroups: List<String> = emptyList(),
    featuredReviews: List<Review> = emptyList(),
    userReview: Review? = null,
    reviewBusy: Boolean = false,
    reviewsPosted: Int = 0,
    suggestionsBundle: StreamBundle? = StreamBundle.EMPTY,
    isFavorite: Boolean = false,
    isAnonymous: Boolean = true,
    isInstalled: Boolean = app.isInstalled,
    canDownload: Boolean = false,
    testingProgramUpdating: Boolean = false,
    testingProgramSubscribed: Boolean? = null,
    state: AppState = AppState.Unavailable,
    plexusScores: Scores? = null,
    plexusState: PlexusState = PlexusState.LOADED,
    downloadStatus: DownloadStatus? = null,
    dataSafetyReport: DataSafetyReport? = null,
    categoryIconUrl: String? = null,
    exodusReport: Report? = null,
    exodusReportMissing: Boolean = false,
    privacyReportsEnabled: Boolean = true,
    onNavigateTo: (Destination) -> Unit = {},
    onLoadMoreCluster: (cluster: StreamCluster) -> Unit = {},
    accounts: List<Account> = emptyList(),
    storageWarning: StorageRequirement? = null,
    onDismissStorageWarning: () -> Unit = {},
    onDownload: (
        requestedApp: App,
        olderVersionApproval: OlderVersionApproval
    ) -> Unit = { _, _ -> },
    onDownloadWith: (
        requestedApp: App,
        accountId: String,
        olderVersionApproval: OlderVersionApproval
    ) -> Unit = { _, _, _ -> },
    onFavorite: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onUninstall: () -> Unit = {},
    onOpen: () -> Unit = {},
    onTestingSubscriptionChange: (subscribe: Boolean) -> Unit = {},
    onSubmitReview: (rating: Int, title: String, comment: String) -> Unit = { _, _, _ -> },
    onDeleteReview: () -> Unit = {},
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
    forceSinglePane: Boolean = false,
    onFetchTopChart: suspend (chart: TopChart, title: String) -> StreamCluster? = { _, _ -> null },
    onCheckNewTrackers: suspend (
        packageName: String,
        installedVersionCode: Long
    ) -> List<ExodusTracker> =
        { _, _ -> emptyList() },
    onForceRestart: () -> Unit = {}
) {
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val resources = LocalResources.current

    // Gated decision 1 (phase-6 migration plan): gate on the session's DOWNLOAD capability
    // rather than on account presence. Aurora's isAnonymous ("dispensed Play account") is a
    // different concept from a gplayapi-v4 anonymous session, and every anonymously-fetched
    // app's isFree is false (the V2 proto's Price is always empty), so gating on !isAnonymous
    // the way v3 did would make Install vanish catalogue-wide for anonymous sessions. Free
    // apps are always acquirable regardless.
    val canAcquire = app.isFree || canDownload

    var scaffoldDirective = calculatePaneScaffoldDirective(windowAdaptiveInfo)
    var isScreenshotOpen by remember { mutableStateOf(false) }

    if (forceSinglePane || isScreenshotOpen) {
        scaffoldDirective = scaffoldDirective.copy(maxHorizontalPartitions = 1)
    }

    val scaffoldNavigator = rememberSupportingPaneScaffoldNavigator<NavKey>(
        scaffoldDirective = scaffoldDirective,
        adaptStrategies = SupportingPaneScaffoldDefaults.adaptStrategies(
            supportingPaneAdaptStrategy = AdaptStrategy.Hide
        )
    )
    val showsScreenshot =
        scaffoldNavigator.currentDestination?.contentKey is ExtraScreen.Screenshot
    LaunchedEffect(showsScreenshot) { if (!showsScreenshot) isScreenshotOpen = false }
    val coroutineScope = rememberCoroutineScope()

    var isTopChartLoading by remember { mutableStateOf(false) }

    fun onTopChartClick(chart: TopChart, title: String) {
        if (isTopChartLoading) return
        isTopChartLoading = true
        coroutineScope.launch {
            val cluster = try {
                onFetchTopChart(chart, title)
            } finally {
                isTopChartLoading = false
            }
            if (cluster != null) {
                onNavigateTo(Destination.StreamBrowse(cluster))
            } else {
                messenger.show(resources.getString(R.string.no_apps_available))
            }
        }
    }
    val shouldShowMenuOnMainPane = scaffoldNavigator
        .scaffoldValue[SupportingPaneScaffoldRole.Supporting] == PaneAdaptedValue.Hidden
    var showRestartDialog by rememberSaveable { mutableStateOf(false) }
    var showAccountPicker by rememberSaveable { mutableStateOf(false) }
    val warnTrackers = remember {
        Preferences.getBoolean(context, PREFERENCE_UPDATES_WARN_TRACKERS, false)
    }
    var trackerWarning by remember { mutableStateOf<List<ExodusTracker>?>(null) }
    val warnPermissions = remember {
        Preferences.getBoolean(context, PREFERENCE_UPDATES_WARN_PERMISSIONS, false)
    }
    var permissionWarning by remember { mutableStateOf<List<String>?>(null) }
    var showAssetPackWarning by rememberSaveable { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }
    var checkJob by remember { mutableStateOf<Job?>(null) }

    // Keep the "checking" actions until the app leaves Updatable (i.e. the download it started has
    // taken over the state), so the button doesn't flash back to "Update" between the two.
    LaunchedEffect(state) {
        if (state !is AppState.Updatable) isChecking = false
    }

    // A blocked download leaves the app Updatable, so the effect above never fires.
    LaunchedEffect(storageWarning) {
        if (storageWarning != null) isChecking = false
    }

    if (showRestartDialog) {
        ForceRestartDialog(
            onConfirm = onForceRestart,
            onDismiss = { showRestartDialog = false }
        )
    }

    fun onNavigateBack() {
        coroutineScope.launch {
            scaffoldNavigator.navigateBack()
        }
    }

    fun showExtraPane(screen: NavKey) {
        coroutineScope.launch {
            if (screen is ExtraScreen.Screenshot) {
                isScreenshotOpen = true
                // The scaffold only re-lays out on navigation; let the directive land first
                withFrameNanos { }
                withFrameNanos { }
            }
            scaffoldNavigator.navigateTo(SupportingPaneScaffoldRole.Extra, screen)
        }
    }

    var installRequest by rememberSaveable { mutableStateOf(InstallRequest()) }

    fun proceedInstall(ignoreMicroG: Boolean = false, ignoreAssetPacks: Boolean = false) {
        if (isPermittedToInstall(context, app)) {
            val shouldPromptMicroGInstall = app.requiresGMS() &&
                FlavouredUtil.promptMicroGInstall(context)
            val shouldWarnAssetPacks = !ignoreAssetPacks &&
                shouldWarnAboutAssetPacks(
                    app.assetPacks,
                    isInstalled = PackageUtil.isInstalled(context, app.packageName)
                )

            if (shouldPromptMicroGInstall && !ignoreMicroG) {
                isChecking = false
                showExtraPane(ExtraScreen.MicroG)
            } else if (shouldWarnAssetPacks) {
                isChecking = false
                showAssetPackWarning = true
            } else {
                val request = installRequest
                val requestedApp = request.appFrom(app)
                if (request.accountId != null) {
                    onDownloadWith(requestedApp, request.accountId, request.olderVersionApproval)
                } else {
                    onDownload(requestedApp, request.olderVersionApproval)
                }
                onNavigateBack()
            }
        } else {
            isChecking = false
            val requiredPermissions = setOfNotNull(
                PermissionType.INSTALL_UNKNOWN_APPS,
                if (app.fileList.requiresObbDir()) PermissionType.EXTERNAL_STORAGE else null
            )
            if (requiredPermissions.all { isGranted(context, it) }) {
                showRestartDialog = true
            } else {
                showExtraPane(Screen.PermissionRationale(requiredPermissions = requiredPermissions))
            }
        }
    }

    fun onInstall(request: InstallRequest = InstallRequest()) {
        installRequest = request
        proceedInstall()
    }

    fun onCancelCheck() {
        checkJob?.cancel()
        checkJob = null
        isChecking = false
    }

    fun checkTrackersThenInstall() {
        if (!warnTrackers) {
            proceedInstall()
            return
        }
        isChecking = true
        checkJob = coroutineScope.launch {
            val installedVc =
                PackageUtil.getInstalledVersionCode(context, app.packageName)
            val trackers = onCheckNewTrackers(app.packageName, installedVc)
            if (trackers.isEmpty()) {
                proceedInstall()
            } else {
                trackerWarning = trackers
            }
        }
    }

    fun onUpdateClicked(request: InstallRequest = InstallRequest()) {
        installRequest = request
        val newPermissions = if (warnPermissions) {
            PackageUtil.getNewPermissions(context, app.packageName, app.permissions)
        } else {
            emptyList()
        }
        if (newPermissions.isEmpty()) {
            checkTrackersThenInstall()
        } else {
            permissionWarning = newPermissions
        }
    }

    permissionWarning?.let { permissions ->
        PermissionUpdateWarningDialog(
            permissions = permissions,
            onConfirm = {
                permissionWarning = null
                checkTrackersThenInstall()
            },
            onDismiss = { permissionWarning = null }
        )
    }

    if (showAssetPackWarning) {
        AssetPackWarningDialog(
            displayName = app.displayName,
            onConfirm = {
                showAssetPackWarning = false
                // Reached only once microG was not needed or already answered
                proceedInstall(ignoreMicroG = true, ignoreAssetPacks = true)
            },
            onDismiss = { showAssetPackWarning = false }
        )
    }

    trackerWarning?.let { trackers ->
        TrackerUpdateWarningDialog(
            trackers = trackers,
            onConfirm = {
                trackerWarning = null
                proceedInstall()
            },
            onDismiss = {
                trackerWarning = null
                isChecking = false
            }
        )
    }

    storageWarning?.let { requirement ->
        InsufficientStorageDialog(
            requirement = requirement,
            onFreeUpSpace = {
                onDismissStorageWarning()
                StorageUtil.openFreeUpSpace(context)
            },
            onDismiss = onDismissStorageWarning
        )
    }

    if (showAccountPicker) {
        AccountPickerSheet(
            title = stringResource(
                if (state is AppState.Updatable) {
                    R.string.action_update_other_account
                } else {
                    R.string.action_install_other_account
                }
            ),
            accounts = accounts,
            onSelect = { account ->
                showAccountPicker = false
                // An update with another account gets the same new-permission and tracker
                // warnings as the Update button
                if (state is AppState.Updatable) {
                    onUpdateClicked(InstallRequest(accountId = account.id))
                } else {
                    onInstall(InstallRequest(accountId = account.id))
                }
            },
            onDismiss = { showAccountPicker = false }
        )
    }

    @Composable
    fun SetupMenu() {
        AppDetailsMenu(
            isFavorite = isFavorite,
            state = state,
            canManualDownload = canAcquire,
            canUseOtherAccount = accounts.size > 1
        ) { menuItem ->
            when (menuItem) {
                MenuItem.FAVORITE -> onFavorite()

                MenuItem.MANUAL_DOWNLOAD -> {
                    showExtraPane(ExtraScreen.ManualDownload)
                }

                MenuItem.INSTALL_OTHER_ACCOUNT -> {
                    showAccountPicker = true
                }

                MenuItem.SHARE -> context.share(app.displayName, app.packageName)

                MenuItem.APP_INFO -> context.appInfo(app.packageName)

                MenuItem.ADD_TO_HOME -> {
                    ShortcutManagerUtil.requestPinShortcut(context, app.packageName)
                }

                MenuItem.PLAY_STORE -> context.openPlayStore(app.packageName)
            }
        }
    }

    // Keyed on state: uninstalling an update leaves the factory app, which can't be removed
    @Composable
    fun canUninstall(state: AppState): Boolean = remember(app.packageName, state) {
        PackageUtil.canUninstall(context, app.packageName)
    }

    @Composable
    fun actionsFor(currentState: AppState): ActionsSpec {
        val cancel = stringResource(R.string.action_cancel)
        if (isChecking) {
            return ActionsSpec(
                primary = stringResource(R.string.status_queued),
                secondary = cancel,
                isPrimaryEnabled = false,
                onSecondary = ::onCancelCheck
            )
        }
        progressActionLabel(currentState)?.let { label ->
            return ActionsSpec(
                primary = stringResource(label),
                secondary = cancel,
                isPrimaryEnabled = false,
                onSecondary = onCancelDownload
            )
        }
        return when (currentState) {
            is AppState.Updatable -> ActionsSpec(
                primary = stringResource(R.string.action_update),
                secondary = stringResource(R.string.action_uninstall),
                onPrimary = ::onUpdateClicked,
                onSecondary = onUninstall,
                isSecondaryEnabled = canUninstall(currentState)
            )

            is AppState.Installed -> {
                val canOpen = remember(app.packageName) {
                    PackageUtil.getLaunchIntent(context, app.packageName) != null
                }
                ActionsSpec(
                    primary = stringResource(R.string.action_open),
                    secondary = stringResource(R.string.action_uninstall),
                    onPrimary = onOpen,
                    onSecondary = onUninstall,
                    isPrimaryEnabled = canOpen,
                    isSecondaryEnabled = canUninstall(currentState)
                )
            }

            else -> ActionsSpec(
                primary = when {
                    currentState is AppState.Archived -> stringResource(R.string.action_unarchive)
                    // An anonymously fetched listing can say "not free" with no price: the
                    // button would be blank, so it says Install, and acquiring tells the truth
                    app.isFree || app.price.isBlank() -> stringResource(R.string.action_install)
                    else -> app.price
                },
                secondary = stringResource(R.string.title_manual_download),
                isPrimaryEnabled = canAcquire,
                isSecondaryEnabled = canAcquire,
                onPrimary = ::onInstall,
                onSecondary = { showExtraPane(ExtraScreen.ManualDownload) }
            )
        }
    }

    @Composable
    fun SetupActions() {
        if (isChecking) {
            Actions(actionsFor(state))
            return
        }
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "Actions"
        ) { currentState ->
            Actions(actionsFor(currentState))
        }
    }

    @Composable
    fun MainPane() {
        val listState = rememberLazyListState()
        val headerGone by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
        val barBehavior = rememberShortWindowBarBehavior()
        Scaffold(
            modifier = Modifier.collapsingBar(barBehavior),
            snackbarHost = { MessengerHost() },
            topBar = {
                TopAppBar(
                    scrollBehavior = barBehavior,
                    title = app.displayName.takeIf { headerGone },
                    actions = {
                        if (headerGone) CompactPrimaryAction(actionsFor(state))
                        if (shouldShowMenuOnMainPane) SetupMenu()
                    }
                )
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues.exceptBottom())
                    .consumeWindowInsets(paddingValues)
                    .imePadding()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(
                        dimensionResource(R.dimen.spacing_xlarge)
                    ),
                    state = listState,
                    contentPadding = paddingValues.bottomOnly()
                ) {
                    item {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(
                                dimensionResource(R.dimen.spacing_medium)
                            )
                        ) {
                            Details(
                                app = app,
                                state = state,
                                downloadStatus = downloadStatus,
                                onNavigateToDetailsDevProfile = {
                                    showExtraPane(Screen.DevProfile(it))
                                }
                            )
                            SetupActions()
                            if (offersAccountSwitch(app, state)) {
                                AccountSwitchButton(
                                    onClick = {
                                        if (accounts.size > 1) {
                                            showAccountPicker = true
                                        } else {
                                            onNavigateTo(Destination.Accounts)
                                        }
                                    }
                                )
                            }
                            if (offersNoVersion(app.versionCode)) {
                                NoVersionNotice(onOpenSpoof = { onNavigateTo(Destination.Spoof) })
                            }
                        }
                    }

                    item {
                        Tags(app = app)
                    }

                    if (app.screenshots.isNotEmpty()) {
                        item {
                            Screenshots(
                                screenshots = app.screenshots,
                                onNavigateToScreenshot = {
                                    showExtraPane(ExtraScreen.Screenshot(it))
                                }
                            )
                        }
                    }

                    item {
                        SectionHeader(
                            title = stringResource(R.string.details_more_about_app),
                            subtitle = app.shortDescription,
                            onClick = { showExtraPane(ExtraScreen.More) }
                        )
                    }

                    item {
                        Changelog(changelog = app.changes)
                    }

                    if (app.rating.hasStars()) {
                        item {
                            RatingAndReviews(
                                rating = app.rating,
                                featuredReviews = featuredReviews,
                                onNavigateToDetailsReview = { showExtraPane(ExtraScreen.Review) }
                            )
                        }
                    }

                    // Reviews can only be submitted by personal accounts for installed apps.
                    if (isInstalled) {
                        item {
                            if (isAnonymous) {
                                NeedsGoogleAccount(
                                    title = stringResource(R.string.details_your_review),
                                    reason = stringResource(R.string.toast_anonymous_restriction),
                                    onSignIn = { onNavigateTo(Destination.Accounts) }
                                )
                            } else {
                                UserReview(
                                    review = userReview,
                                    busy = reviewBusy,
                                    posted = reviewsPosted,
                                    onSubmit = onSubmitReview,
                                    onDelete = onDeleteReview
                                )
                            }
                        }
                    }

                    if (app.testingProgram?.isAvailable == true) {
                        item {
                            if (isAnonymous) {
                                NeedsGoogleAccount(
                                    title = stringResource(R.string.details_beta),
                                    reason = stringResource(R.string.toast_anonymous_restriction),
                                    onSignIn = { onNavigateTo(Destination.Accounts) }
                                )
                            } else {
                                Testing(
                                    isSubscribed = testingProgramSubscribed
                                        ?: app.testingProgram!!.isSubscribed,
                                    isUpdating = testingProgramUpdating,
                                    onTestingSubscriptionChange = onTestingSubscriptionChange
                                )
                            }
                        }
                    }

                    item {
                        Compatibility(
                            needsGms = app.requiresGMS(),
                            plexusScores = plexusScores,
                            plexusState = plexusState,
                            showScores = privacyReportsEnabled
                        )
                    }

                    item {
                        Column {
                            SectionHeader(
                                title = stringResource(R.string.details_permission),
                                subtitle = if (app.permissions.isNotEmpty()) {
                                    pluralStringResource(
                                        R.plurals.permissions_requested,
                                        app.permissions.size,
                                        app.permissions.size
                                    )
                                } else {
                                    stringResource(R.string.details_no_permission)
                                },
                                onClick = if (app.permissions.isNotEmpty()) {
                                    { showExtraPane(ExtraScreen.Permission) }
                                } else {
                                    null
                                }
                            )
                            if (sensitivePermissionGroups.isNotEmpty()) {
                                SensitivePermissionChips(groups = sensitivePermissionGroups)
                            }
                        }
                    }

                    if (dataSafetyReport != null) {
                        item {
                            DataSafety(
                                report = dataSafetyReport,
                                privacyPolicyUrl = app.privacyPolicyUrl
                            )
                        }
                    }

                    item {
                        Privacy(
                            report = exodusReport,
                            reportMissing = exodusReportMissing,
                            isEnabled = privacyReportsEnabled,
                            onNavigateToDetailsExodus = if (privacyReportsEnabled &&
                                (
                                    exodusReportMissing ||
                                        (exodusReport != null && exodusReport.id != -1)
                                    )
                            ) {
                                { showExtraPane(ExtraScreen.Exodus) }
                            } else {
                                null
                            }
                        )
                    }

                    if (hasPlayListing(app)) {
                        item {
                            PlayListing(
                                app = app,
                                categoryIconUrl = categoryIconUrl,
                                isTopChartLoading = isTopChartLoading,
                                onCategoryClick = { onNavigateTo(Destination.CategoryBrowse(it)) },
                                onTopChartClick = ::onTopChartClick,
                                onBrowse = { title, browseUrl ->
                                    onNavigateTo(Destination.ExpandedStreamBrowse(title, browseUrl))
                                }
                            )
                        }
                    }

                    item {
                        DeveloperDetails(
                            address = app.developerAddress,
                            website = app.developerWebsite,
                            email = app.developerEmail
                        )
                    }

                    if (shouldShowMenuOnMainPane) {
                        suggestionClusterItems(
                            suggestionsBundle = suggestionsBundle,
                            onAppClick = { onNavigateTo(Destination.AppDetails(it.packageName)) },
                            onClusterScrolled = onLoadMoreCluster
                        )
                    }
                }
                ScrollHint(
                    listState = listState,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    bottomPadding = paddingValues.calculateBottomPadding()
                )
            }
        }
    }

    @Composable
    fun SupportingPane() {
        Scaffold(
            topBar = {
                TopAppBar(
                    showNavigationIcon = false,
                    actions = { if (!shouldShowMenuOnMainPane) SetupMenu() }
                )
            }
        ) { paddingValues ->
            val hasContent = suggestionsBundle == null || suggestionsBundle.hasClusters()
            if (hasContent) {
                StreamCarousel(
                    contentPadding = paddingValues,
                    streamBundle = suggestionsBundle,
                    filterSingleAppClusters = false,
                    onAppClick = { onNavigateTo(Destination.AppDetails(it.packageName)) },
                    onClusterScrolled = onLoadMoreCluster
                )
            }
        }
    }

    @Composable
    fun ExtraPane(screen: NavKey) = when (screen) {
        is ExtraScreen.Review -> ReviewScreen(
            packageName = app.packageName
        )

        is ExtraScreen.Exodus -> ExodusScreen(
            packageName = app.packageName
        )

        is ExtraScreen.More -> MoreScreen(
            packageName = app.packageName,
            onNavigateTo = onNavigateTo
        )

        is ExtraScreen.Permission -> PermissionScreen(
            packageName = app.packageName
        )

        is ExtraScreen.Screenshot -> ScreenshotScreen(
            packageName = app.packageName,
            index = screen.index
        )

        is ExtraScreen.ManualDownload -> ManualDownloadScreen(
            packageName = app.packageName,
            onRequestInstall = { requestedApp, olderVersionApproval ->
                onInstall(
                    InstallRequest(
                        versionCode = requestedApp.versionCode,
                        versionName = requestedApp.versionName,
                        olderVersionApproval = olderVersionApproval
                    )
                )
            }
        )

        is ExtraScreen.MicroG -> MicroGScreen(
            packageName = app.packageName,
            onProceed = { proceedInstall(ignoreMicroG = true) }
        )

        // Play gives a developer id only to developers with a developer page; the rest are
        // reached through a pub: search on their name
        is Screen.DevProfile -> if (app.developerId.isNotBlank()) {
            DevProfileScreen(
                developerId = app.developerId,
                onNavigateTo = onNavigateTo,
                fallbackTitle = app.developerName
            )
        } else {
            DevProfileScreen(
                publisherId = app.developerName,
                onNavigateTo = onNavigateTo
            )
        }

        is Screen.PermissionRationale -> PermissionRationaleScreen(
            requiredPermissions = screen.requiredPermissions,
            onPermissionCallback = {
                if (screen.requiredPermissions.all { isGranted(context, it) }) proceedInstall()
            },
            resumesWhenGranted = true
        )

        else -> {}
    }

    NavigableSupportingPaneScaffold(
        navigator = scaffoldNavigator,
        mainPane = { AnimatedPane { MainPane() } },
        supportingPane = { AnimatedPane { SupportingPane() } },
        extraPane = {
            scaffoldNavigator.currentDestination?.contentKey?.let { screen ->
                AnimatedPane { ExtraPane(screen) }
            }
        }
    )
}

@Composable
private fun SensitivePermissionChips(groups: List<String>) {
    val description = stringResource(R.string.permission_sensitive_title, groups.joinToString(", "))
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(R.dimen.margin_page))
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall)),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall))
    ) {
        groups.forEach { group -> StaticChip(label = group) }
    }
}

/**
 * Renders the suggestion stream as cluster rows inside the parent [LazyColumn].
 * Shows a shimmer placeholder while the bundle is still loading (`null`).
 */
private fun LazyListScope.suggestionClusterItems(
    suggestionsBundle: StreamBundle?,
    onAppClick: (App) -> Unit,
    onClusterScrolled: (StreamCluster) -> Unit
) {
    if (suggestionsBundle == null) {
        item(key = "suggestions-shimmer") { ShimmerCarouselSection() }
        return
    }

    val clusters = suggestionsBundle.clusters.distinctBy { it.id }.filter {
        it.title.isNotBlank() && it.apps.isNotEmpty()
    }

    clusters.forEach { cluster ->
        item(key = "cluster-${cluster.id}") {
            Column(
                verticalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_xsmall)
                )
            ) {
                SectionHeader(title = cluster.title)
                ClusterRow(
                    cluster = cluster,
                    onAppClick = onAppClick,
                    onClusterScrolled = onClusterScrolled
                )
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@PreviewScreenSizes
@Composable
private fun AppDetailsScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    ScreenContentApp(
        app = app,
        isAnonymous = false,
        canDownload = true,
        suggestionsBundle = StreamBundle(
            id = "suggestions",
            clusters = listOf(
                StreamCluster(
                    id = "1",
                    title = "Similar apps",
                    apps = List(8) { app.copy(id = it) }
                ),
                StreamCluster(
                    id = "2",
                    title = "More by ${app.developerName}",
                    apps = List(5) { app.copy(id = 100 + it) }
                )
            )
        )
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AppDetailsScreenPreviewLoading() {
    ScreenContentLoading()
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AppDetailsScreenPreviewError() {
    ScreenContentError()
}
