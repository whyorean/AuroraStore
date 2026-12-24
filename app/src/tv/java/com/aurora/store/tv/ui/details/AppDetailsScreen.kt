/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import android.content.ActivityNotFoundException
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import com.aurora.extensions.averageRating
import com.aurora.extensions.mainActivityIntent
import com.aurora.extensions.requiresGMS
import com.aurora.extensions.toast
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.navigation.NavigationToken.putScreen
import com.aurora.store.compose.navigation.Screen
import com.aurora.store.compose.ui.details.composable.Compatibility
import com.aurora.store.compose.ui.details.composable.DataSafety
import com.aurora.store.compose.ui.details.composable.gmsVerdict
import com.aurora.store.compose.ui.details.composable.privacyReportStatus
import com.aurora.store.compose.ui.details.composable.reviewsLabel
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.model.AppState
import com.aurora.store.tv.ui.browse.CenteredProgress
import com.aurora.store.tv.ui.commons.StorageWarnings
import com.aurora.store.tv.ui.commons.UpdateCheckDialogs
import com.aurora.store.tv.ui.commons.rememberUpdateCheck
import com.aurora.store.util.PackageUtil
import com.aurora.store.viewmodel.details.AppDetailsViewModel
import com.jakewharton.processphoenix.ProcessPhoenix
import kotlinx.coroutines.android.awaitFrame

@Composable
fun AppDetailsScreen(
    packageName: String,
    onNavigateTo: (Destination) -> Unit,
    viewModel: AppDetailsViewModel = hiltViewModel(key = packageName)
) {
    val context = LocalContext.current
    val app by viewModel.app.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val featuredReviews by viewModel.featuredReviews.collectAsStateWithLifecycle()
    val dataSafetyReport by viewModel.dataSafetyReport.collectAsStateWithLifecycle()
    val exodusReport by viewModel.exodusReport.collectAsStateWithLifecycle()
    val plexusScores by viewModel.plexusScores.collectAsStateWithLifecycle()
    val trackers by viewModel.exodusTrackers.collectAsStateWithLifecycle()
    val installError by viewModel.installError.collectAsStateWithLifecycle()
    val favourite by viewModel.favourite.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val canDownload by viewModel.canDownload.collectAsStateWithLifecycle()
    val exodusReportMissing by viewModel.exodusReportMissing.collectAsStateWithLifecycle()
    val plexusState by viewModel.plexusState.collectAsStateWithLifecycle()
    val notOnPlay by viewModel.notOnPlay.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val resources = LocalResources.current

    LaunchedEffect(packageName) { viewModel.fetchAppDetails(packageName) }

    val pageless = notOnPlay?.takeIf { it.packageName == packageName }
    if (app == null && state is AppState.Error && pageless != null) {
        NotOnPlayPage(
            notOnPlay = pageless,
            onRetry = { viewModel.fetchAppDetails(packageName, force = true) }
        )
        return
    }

    if (app == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(
                dimensionResource(R.dimen.tv_content_padding)
            ),
            verticalArrangement = Arrangement.spacedBy(
                dimensionResource(R.dimen.spacing_large),
                Alignment.CenterVertically
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val currentState = state
            if (currentState is AppState.Error) {
                ErrorPlaceholder(error = currentState.error) {
                    viewModel.fetchAppDetails(packageName)
                }
            } else {
                CenteredProgress()
            }
        }
        return
    }

    val loadedApp = app!!
    val focusRequester = remember { FocusRequester() }
    StorageWarnings(viewModel.storageWarning)
    val installCheck = rememberInstallCheck(onNavigateTo)
    InstallCheckDialogs(
        check = installCheck,
        onRestart = {
            val intent = context.mainActivityIntent()
                .putScreen(context, Screen.AppDetails(packageName))
            ProcessPhoenix.triggerRebirth(context, intent)
        }
    )
    val updateCheck = rememberUpdateCheck(viewModel::getNewTrackers)
    UpdateCheckDialogs(updateCheck)
    fun installOrUpdate(proceed: () -> Unit) {
        if (state is AppState.Updatable) {
            val newPermissions =
                PackageUtil.getNewPermissions(context, packageName, loadedApp.permissions)
            updateCheck.update(packageName, newPermissions) {
                installCheck.install(loadedApp, proceed)
            }
        } else {
            installCheck.install(loadedApp, proceed)
        }
    }

    var page by rememberSaveable { mutableStateOf<DetailsPage?>(null) }
    var showActions by rememberSaveable { mutableStateOf(false) }
    val developerFocus = remember { FocusRequester() }
    var returningFromDeveloper by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!returningFromDeveloper) return@LaunchedEffect
        returningFromDeveloper = false
        awaitFrame()
        runCatching { developerFocus.requestFocus() }
    }
    val canUninstall = remember(packageName, state) {
        PackageUtil.canUninstall(context, packageName)
    }
    val actions = appActions(
        state = state,
        canAcquire = loadedApp.isFree || canDownload,
        accountCount = accounts.size
    )
    val locale = LocalLocale.current.platformLocale
    val score = remember(loadedApp, locale) { loadedApp.averageRating(locale) }
    val reviewCount = reviewsLabel(loadedApp.rating)

    installError?.let { err ->
        InstallErrorDialog(
            app = loadedApp,
            error = err.error,
            extra = err.extra,
            onDismiss = viewModel::dismissInstallError
        )
    }

    DetailsLayout(
        hero = { collapsed ->
            DetailsHero(
                app = loadedApp,
                state = state,
                favourite = favourite,
                canUninstall = canUninstall,
                onInstall = { installOrUpdate { viewModel.enqueueDownload(loadedApp) } },
                onCancel = { viewModel.cancelDownload(loadedApp) },
                onOpen = {
                    val launchIntent = PackageUtil.getLaunchIntent(context, packageName)
                    if (launchIntent != null) {
                        try {
                            context.startActivity(launchIntent)
                        } catch (_: ActivityNotFoundException) {
                            context.toast(R.string.unable_to_open)
                        }
                    } else {
                        context.toast(R.string.unable_to_open)
                    }
                },
                onUninstall = { AppInstaller.uninstall(context, packageName) },
                onFavourite = {
                    val add = !favourite
                    viewModel.setFavourite(loadedApp, add)
                    messenger.show(
                        resources.getString(
                            if (add) R.string.favorite_added else R.string.favorite_removed,
                            loadedApp.displayName
                        )
                    )
                },
                onMore = if (actions.isNotEmpty()) {
                    { showActions = true }
                } else {
                    null
                },
                onOpenSpoof = { onNavigateTo(Destination.Spoof) },
                mainActionFocus = focusRequester,
                collapsed = collapsed
            )
        },
        mainActionFocus = focusRequester
    ) {
        screenshotsRow(loadedApp.screenshots) { index -> page = DetailsPage.Screenshot(index) }
        reviewsRow(
            score = score,
            average = loadedApp.rating.average,
            reviewCount = reviewCount,
            reviews = featuredReviews
        ) { page = DetailsPage.Reviews }
        aboutRow(
            cards = aboutCards(loadedApp, hasDataSafety = dataSafetyReport != null),
            title = { card -> aboutCardTitle(card) },
            status = { card ->
                when (card) {
                    AboutCard.WHATS_NEW -> loadedApp.updatedOn
                    AboutCard.DESCRIPTION -> loadedApp.shortDescription
                    AboutCard.PERMISSIONS -> if (loadedApp.permissions.isNotEmpty()) {
                        pluralStringResource(
                            R.plurals.permissions_requested,
                            loadedApp.permissions.size,
                            loadedApp.permissions.size
                        )
                    } else {
                        stringResource(R.string.details_no_permission)
                    }
                    AboutCard.PRIVACY -> if (viewModel.privacyReportsEnabled) {
                        privacyReportStatus(exodusReport, exodusReportMissing)
                    } else {
                        stringResource(R.string.privacy_reports_off)
                    }
                    AboutCard.DATA_SAFETY -> stringResource(R.string.details_data_safety_subtitle)
                    AboutCard.COMPATIBILITY -> stringResource(
                        if (loadedApp.requiresGMS()) {
                            gmsVerdict(
                                plexusScores,
                                plexusState,
                                viewModel.privacyReportsEnabled
                            ).first
                        } else {
                            R.string.details_compatibility_gms_not_required_title
                        }
                    )
                    AboutCard.DEVELOPER -> loadedApp.developerName
                    AboutCard.MORE_INFO -> loadedApp.packageName
                }
            },
            style = { card ->
                aboutCardStyle(
                    card = card,
                    app = loadedApp,
                    privacyReport = exodusReport,
                    privacyEnabled = viewModel.privacyReportsEnabled,
                    gmsVerdict = gmsVerdict(
                        plexusScores,
                        plexusState,
                        viewModel.privacyReportsEnabled
                    ).first
                )
            },
            cardModifier = { card ->
                if (card == AboutCard.DEVELOPER) {
                    Modifier.focusRequester(developerFocus)
                } else {
                    Modifier
                }
            }
        ) { card ->
            page = when (card) {
                AboutCard.WHATS_NEW -> DetailsPage.WhatsNew
                AboutCard.DESCRIPTION -> DetailsPage.Description
                AboutCard.PERMISSIONS -> DetailsPage.Permissions
                AboutCard.PRIVACY -> DetailsPage.Privacy
                AboutCard.DATA_SAFETY -> DetailsPage.DataSafety
                AboutCard.COMPATIBILITY -> DetailsPage.Compatibility
                AboutCard.MORE_INFO -> DetailsPage.MoreInfo
                AboutCard.DEVELOPER -> {
                    returningFromDeveloper = true
                    onNavigateTo(Destination.DevProfile(loadedApp.developerName))
                    null
                }
            }
        }
    }

    if (showActions) {
        AppActionsPanel(
            app = loadedApp,
            state = state,
            actions = actions,
            accounts = accounts,
            onManualInstall = { requested, approval ->
                installCheck.install(requested) { viewModel.enqueueDownload(requested, approval) }
            },
            onInstallWith = { account ->
                installOrUpdate { viewModel.enqueueDownloadWith(loadedApp, account.id) }
            },
            onDismiss = { showActions = false }
        )
    }

    page?.let { shown ->
        // A window of its own: the rows keep their focused card and get it back on close
        Dialog(
            onDismissRequest = { page = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                DetailsPageContent(
                    page = shown,
                    app = loadedApp,
                    content = {
                        when (shown) {
                            DetailsPage.Privacy -> PrivacyPage(
                                title = loadedApp.displayName,
                                report = exodusReport,
                                reportMissing = exodusReportMissing,
                                enabled = viewModel.privacyReportsEnabled,
                                trackers = trackers
                            )
                            DetailsPage.DataSafety -> dataSafetyReport?.let { report ->
                                PageFrame(title = loadedApp.displayName) {
                                    DataSafety(
                                        report = report,
                                        privacyPolicyUrl = loadedApp.privacyPolicyUrl
                                    )
                                }
                            }
                            DetailsPage.Compatibility -> PageFrame(title = loadedApp.displayName) {
                                Compatibility(
                                    needsGms = loadedApp.requiresGMS(),
                                    plexusScores = plexusScores,
                                    plexusState = plexusState,
                                    showScores = viewModel.privacyReportsEnabled
                                )
                            }
                            else -> Unit
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DetailsPageContent(page: DetailsPage, app: App, content: @Composable () -> Unit) {
    when (page) {
        DetailsPage.Reviews -> ReviewsScreen(packageName = app.packageName)
        DetailsPage.Permissions -> PermissionsScreen(
            packageName = app.packageName,
            permissions = app.permissions
        )
        is DetailsPage.Screenshot -> ScreenshotViewer(
            screenshots = app.screenshots,
            initialIndex = page.index
        )
        DetailsPage.WhatsNew -> TextPage(
            title = app.displayName,
            heading = stringResource(R.string.details_changelog),
            text = app.changes,
            html = true
        )
        DetailsPage.Description -> TextPage(
            title = app.displayName,
            heading = stringResource(R.string.details_description),
            text = app.description,
            html = true
        )
        DetailsPage.MoreInfo -> MoreInfoPage(app = app)
        else -> content()
    }
}

@Composable
private fun aboutCardTitle(card: AboutCard): String = stringResource(
    when (card) {
        AboutCard.WHATS_NEW -> R.string.details_changelog
        AboutCard.DESCRIPTION -> R.string.details_description
        AboutCard.PERMISSIONS -> R.string.details_permission
        AboutCard.PRIVACY -> R.string.details_privacy
        AboutCard.DATA_SAFETY -> R.string.details_data_safety_title
        AboutCard.COMPATIBILITY -> R.string.details_compatibility_title
        AboutCard.DEVELOPER -> R.string.details_dev_profile
        AboutCard.MORE_INFO -> R.string.details_more_info
    }
)
