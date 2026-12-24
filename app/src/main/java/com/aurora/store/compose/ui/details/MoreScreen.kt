/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details

import android.text.format.Formatter
import android.util.Base64
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.extensions.adaptiveNavigationIcon
import com.aurora.extensions.adaptiveNavigationLabel
import com.aurora.extensions.copyToClipBoard
import com.aurora.extensions.isWindowCompact
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.AppFile
import com.aurora.gplayapi.model.Country
import com.aurora.store.R
import com.aurora.store.compose.composable.CountryChips
import com.aurora.store.compose.composable.Info
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.app.AppListItem
import com.aurora.store.compose.composable.bottomOnly
import com.aurora.store.compose.composable.exceptBottom
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.viewmodel.details.AppDetailsViewModel
import com.aurora.store.viewmodel.details.MoreViewModel

@Composable
fun MoreScreen(
    packageName: String,
    onNavigateTo: (Destination) -> Unit,
    appDetailsViewModel: AppDetailsViewModel = hiltViewModel(key = packageName),
    moreViewModel: MoreViewModel = hiltViewModel(
        key = "$packageName/more",
        creationCallback = { factory: MoreViewModel.Factory ->
            factory.create(
                packageName,
                appDetailsViewModel.app.value!!.dependencies.dependentPackages
            )
        }
    )
) {
    val app by appDetailsViewModel.app.collectAsStateWithLifecycle()
    val dependencies by moreViewModel.dependentApps.collectAsStateWithLifecycle()
    val countries by moreViewModel.countries.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        moreViewModel.fetchDependencies()
        moreViewModel.fetchCountries()
    }

    ScreenContent(
        app = app!!,
        dependencies = dependencies,
        countries = countries,
        onNavigateTo = onNavigateTo
    )
}

@Composable
private fun ScreenContent(
    app: App,
    dependencies: List<App>? = null,
    countries: List<Country>? = null,
    onNavigateTo: (Destination) -> Unit = {},
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2()
) {
    val topAppBarTitle = when {
        windowAdaptiveInfo.isWindowCompact -> app.displayName
        else -> stringResource(R.string.details_more_about_app)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = topAppBarTitle,
                navigationIcon = windowAdaptiveInfo.adaptiveNavigationIcon,
                navigationLabel = windowAdaptiveInfo.adaptiveNavigationLabel
            )
        }
    ) { paddingValues ->
        val listState = rememberLazyListState()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues.exceptBottom())
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(
                    dimensionResource(R.dimen.spacing_medium)
                ),
                contentPadding = paddingValues.bottomOnly()
            ) {
                item {
                    SectionHeader(title = stringResource(R.string.details_description))
                }

                item {
                    Text(
                        modifier = Modifier.padding(
                            horizontal = dimensionResource(R.dimen.margin_page)
                        ),
                        text = AnnotatedString.fromHtml(
                            htmlString = app.description
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                item {
                    if (dependencies != null) {
                        AppDependencies(
                            dependencies = dependencies,
                            onNavigateTo = onNavigateTo
                        )
                    }
                }

                if (app.fileList.isNotEmpty()) {
                    item {
                        AppFiles(files = app.fileList)
                    }
                }

                item {
                    AppInfoMore(app = app)
                }

                if (!countries.isNullOrEmpty()) {
                    item {
                        CountryChips(countries = countries)
                    }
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

/**
 * Composable to show dependencies of an app
 */
@Composable
internal fun AppDependencies(dependencies: List<App>, onNavigateTo: (Destination) -> Unit) {
    SectionHeader(title = stringResource(R.string.details_dependencies))
    if (dependencies.isEmpty()) {
        Info(
            title = AnnotatedString(text = stringResource(R.string.details_no_dependencies))
        )
    } else {
        LazyRow(modifier = Modifier.fillMaxWidth()) {
            // Play can list a package twice, and the id is only a hash: either repeats a key,
            // which crashes the list
            items(
                items = dependencies.distinctBy { it.packageName },
                key = { item -> item.packageName }
            ) { app ->
                AppListItem(
                    app = app,
                    onClick = { onNavigateTo(Destination.AppDetails(app.packageName)) }
                )
            }
        }
    }
}

@Composable
internal fun AppFiles(files: List<AppFile>) {
    val context = LocalContext.current
    SectionHeader(title = stringResource(R.string.details_more_files))
    files.forEach { file ->
        Info(
            title = AnnotatedString(text = file.name),
            description = AnnotatedString(
                text = Formatter.formatShortFileSize(context, file.size)
            )
        )
    }
}

/**
 * Play sends the certificate hash as base64url, sometimes plain base64; null when it
 * doesn't decode, so one odd hash can't crash the page.
 */
@OptIn(ExperimentalStdlibApi::class)
private fun decodeBase64UrlToHex(base64: String): String? {
    val flags = if (base64.any { it == '+' || it == '/' }) Base64.DEFAULT else Base64.URL_SAFE
    return try {
        Base64.decode(base64, flags).toHexString()
    } catch (exception: IllegalArgumentException) {
        null
    }
}

/**
 * Composable to show more information about the app that maybe advanced
 */
@Composable
internal fun AppInfoMore(app: App) {
    SectionHeader(title = stringResource(R.string.details_more_info))
    Info(
        title = AnnotatedString(
            text = stringResource(R.string.details_more_package_name)
        ),
        description = AnnotatedString(text = app.packageName)
    )

    Info(
        title = AnnotatedString(
            text = stringResource(R.string.details_more_target_api)
        ),
        description = AnnotatedString(text = "API ${app.targetSdk}")
    )

    Info(
        title = AnnotatedString(
            text = stringResource(R.string.details_more_content_rating)
        ),
        description = AnnotatedString(text = app.contentRating.title)
    )

    if (app.inAppPurchases.isNotBlank()) {
        Info(
            title = AnnotatedString(
                text = stringResource(R.string.details_more_in_app_purchases)
            ),
            description = AnnotatedString(text = app.inAppPurchases)
        )
    }

    if (app.releasedOn.isNotBlank()) {
        Info(
            title = AnnotatedString(
                text = stringResource(R.string.details_more_released_on)
            ),
            description = AnnotatedString(text = app.releasedOn)
        )
    }

    val certHashes = remember(app.certificateSetList) {
        app.certificateSetList.mapNotNull { it.sha256.takeIf { s -> s.isNotBlank() } }
            .mapNotNull { decodeBase64UrlToHex(it) }
    }
    if (certHashes.isNotEmpty()) {
        val context = LocalContext.current
        certHashes.forEachIndexed { index, certHash ->
            val title = if (certHashes.size == 1) {
                stringResource(R.string.details_more_certificate_hash)
            } else {
                stringResource(R.string.details_more_certificate_hash_numbered, index + 1)
            }
            Info(
                title = AnnotatedString(text = title),
                description = AnnotatedString(text = certHash),
                onClickLabel = stringResource(R.string.action_copy),
                onClick = { context.copyToClipBoard(certHash) }
            )
        }
    }

    app.appInfo.appInfoMap.forEach { (title, subtitle) ->
        Info(
            title = AnnotatedString(
                text = title.replace("_", " ")
                    .lowercase(LocalLocale.current.platformLocale)
                    .replaceFirstChar {
                        if (it.isLowerCase()) {
                            it.titlecase(LocalLocale.current.platformLocale)
                        } else {
                            it.toString()
                        }
                    }
            ),
            description = AnnotatedString(text = subtitle)
        )
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun MoreScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    ScreenContent(app = app)
}
