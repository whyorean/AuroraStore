/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import android.content.ActivityNotFoundException
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.text.HtmlCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aurora.extensions.requiresGMS
import com.aurora.extensions.toast
import com.aurora.store.R
import com.aurora.store.compose.composable.ErrorPlaceholder
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composition.LocalMessenger
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.ui.details.composable.Changelog
import com.aurora.store.compose.ui.details.composable.Compatibility
import com.aurora.store.compose.ui.details.composable.DataSafety
import com.aurora.store.compose.ui.details.composable.DeveloperDetails
import com.aurora.store.compose.ui.details.composable.Privacy
import com.aurora.store.compose.ui.details.composable.RatingAndReviews
import com.aurora.store.compose.ui.details.composable.Screenshots
import com.aurora.store.compose.ui.details.navigation.ExtraScreen
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.model.AppState
import com.aurora.store.util.PackageUtil
import com.aurora.store.viewmodel.details.AppDetailsViewModel

@OptIn(ExperimentalFoundationApi::class)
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
    val messenger = LocalMessenger.current

    LaunchedEffect(packageName) { viewModel.fetchAppDetails(packageName) }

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
                CircularProgressIndicator()
                Text(stringResource(R.string.loading))
            }
        }
        return
    }

    val loadedApp = app!!
    val focusRequester = remember { FocusRequester() }

    var showFullDescription by remember { mutableStateOf(false) }
    var showTrackers by remember { mutableStateOf(false) }
    var extra by rememberSaveable { mutableStateOf<ExtraScreen?>(null) }
    var showActions by rememberSaveable { mutableStateOf(false) }
    val canUninstall = remember(packageName, state) {
        PackageUtil.canUninstall(context, packageName)
    }
    val actions = appActions(
        state = state,
        canAcquire = loadedApp.isFree || canDownload,
        accountCount = accounts.size
    )

    installError?.let { err ->
        InstallErrorDialog(
            app = loadedApp,
            error = err.error,
            extra = err.extra,
            onDismiss = viewModel::dismissInstallError
        )
    }

    // Android TV's default scrolls every focus change to a pivot a third down the screen, which
    // would push the banner up as soon as its main action takes focus
    CompositionLocalProvider(LocalBringIntoViewSpec provides KeepInView) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = dimensionResource(R.dimen.tv_content_padding)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_large))
        ) {
            item {
                DetailsHero(
                    app = loadedApp,
                    state = state,
                    favourite = favourite,
                    canUninstall = canUninstall,
                    onInstall = { viewModel.enqueueDownload(loadedApp) },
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
                            context.getString(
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
                    mainActionFocus = focusRequester,
                    // The top of the first row peeks in below, so it's clear there's more
                    modifier = Modifier.fillParentMaxHeight(0.86f)
                )
            }

            if (loadedApp.changes.isNotBlank()) {
                item { Changelog(changelog = loadedApp.changes) }
            }

            // More about app — clickable header expands the full description inline.
            item {
                Column {
                    SectionHeader(
                        title = stringResource(R.string.details_more_about_app),
                        subtitle = loadedApp.shortDescription,
                        onClick = { showFullDescription = !showFullDescription }
                    )
                    if (showFullDescription) {
                        Text(
                            text = HtmlCompat.fromHtml(
                                loadedApp.description,
                                HtmlCompat.FROM_HTML_MODE_LEGACY
                            ).toString().trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(
                                horizontal = dimensionResource(R.dimen.tv_content_padding)
                            )
                        )
                    }
                }
            }

            if (loadedApp.screenshots.isNotEmpty()) {
                item {
                    Box {
                        Screenshots(
                            screenshots = loadedApp.screenshots,
                            onNavigateToScreenshot = {
                                extra = ExtraScreen.Screenshot(it)
                            }
                        )
                    }
                }
            }

            item {
                Box {
                    RatingAndReviews(
                        rating = loadedApp.rating,
                        featuredReviews = featuredReviews,
                        onNavigateToDetailsReview = { extra = ExtraScreen.Review }
                    )
                }
            }

            item { Compatibility(needsGms = loadedApp.requiresGMS(), plexusScores = plexusScores) }

            item {
                Box {
                    SectionHeader(
                        title = stringResource(R.string.details_permission),
                        subtitle = if (loadedApp.permissions.isNotEmpty()) {
                            pluralStringResource(
                                R.plurals.permissions_requested,
                                loadedApp.permissions.size,
                                loadedApp.permissions.size
                            )
                        } else {
                            stringResource(R.string.details_no_permission)
                        },
                        onClick = if (loadedApp.permissions.isNotEmpty()) {
                            { extra = ExtraScreen.Permission }
                        } else {
                            null
                        }
                    )
                }
            }

            dataSafetyReport?.let { report ->
                item { DataSafety(report = report, privacyPolicyUrl = loadedApp.privacyPolicyUrl) }
            }

            // Privacy (Exodus) — clickable header expands the resolved tracker list inline.
            item {
                val hasTrackers = (exodusReport?.trackers?.isNotEmpty() == true)
                Column {
                    Privacy(
                        report = exodusReport,
                        onNavigateToDetailsExodus = if (hasTrackers) {
                            { showTrackers = !showTrackers }
                        } else {
                            null
                        }
                    )
                    if (showTrackers) {
                        Column(
                            modifier = Modifier.padding(
                                horizontal = dimensionResource(R.dimen.tv_content_padding)
                            )
                        ) {
                            val shown = exodusReport?.trackers.orEmpty().mapNotNull(trackers::get)
                            shown.forEach { tracker ->
                                Text(
                                    text = tracker.name,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = stringResource(R.string.details_dev_profile),
                    subtitle = loadedApp.developerName,
                    onClick = { onNavigateTo(Destination.DevProfile(loadedApp.developerName)) }
                )
            }

            item {
                DeveloperDetails(
                    address = loadedApp.developerAddress,
                    website = loadedApp.developerWebsite,
                    email = loadedApp.developerEmail
                )
            }
        }
    }

    if (showActions) {
        AppActionsPanel(
            app = loadedApp,
            state = state,
            actions = actions,
            accounts = accounts,
            onManualInstall = viewModel::enqueueDownload,
            onInstallWith = { account -> viewModel.enqueueDownloadWith(loadedApp, account.id) },
            onDismiss = { showActions = false }
        )
    }

    extra?.let { screen ->
        // A window of its own: the list keeps its focused item and gets it back on close
        Dialog(
            onDismissRequest = { extra = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                when (screen) {
                    is ExtraScreen.Review -> ReviewsScreen(packageName = packageName)
                    is ExtraScreen.Permission -> PermissionsScreen(
                        packageName = packageName,
                        permissions = loadedApp.permissions
                    )
                    is ExtraScreen.Screenshot -> ScreenshotViewer(
                        screenshots = loadedApp.screenshots,
                        initialIndex = screen.index
                    )
                    else -> Unit
                }
            }
        }
    }
}

private object KeepInView : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val end = offset + size
        return when {
            offset >= 0f && end <= containerSize -> 0f
            offset < 0f || size > containerSize -> offset
            else -> end - containerSize
        }
    }
}
