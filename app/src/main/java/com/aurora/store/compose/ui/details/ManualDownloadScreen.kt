/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.details

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import androidx.core.text.isDigitsOnly
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.extensions.adaptiveNavigationIcon
import com.aurora.extensions.adaptiveNavigationLabel
import com.aurora.extensions.isWindowCompact
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.ConfirmDialog
import com.aurora.store.compose.composable.Info
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.sheets.VersionPickerSheet
import com.aurora.store.compose.ui.sheets.title
import com.aurora.store.data.model.AppState
import com.aurora.store.data.model.VersionEntry
import com.aurora.store.util.MAX_VERSION_CODE_DIGITS
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.toVersionCodeOrNull
import com.aurora.store.viewmodel.details.AppDetailsViewModel

@Composable
fun ManualDownloadScreen(
    packageName: String,
    onRequestInstall: (requestedApp: App) -> Unit,
    viewModel: AppDetailsViewModel = hiltViewModel(key = packageName),
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2()
) {
    val app by viewModel.app.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val versions by viewModel.exodusVersions.collectAsStateWithLifecycle()
    val lookupInProgress by viewModel.versionLookupInProgress.collectAsStateWithLifecycle()
    val lookupFailed by viewModel.versionLookupFailed.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Read again once a download settles, so an install made from here is marked
    val installedVersionCode = remember(packageName, state.inProgress()) {
        PackageUtil.getInstalledVersionCode(context, packageName)
    }
    val topAppBarTitle = when {
        windowAdaptiveInfo.isWindowCompact -> app!!.displayName
        else -> stringResource(R.string.title_manual_download)
    }

    ScreenContent(
        state = state,
        topAppBarTitle = topAppBarTitle,
        currentVersionCode = app!!.versionCode,
        versions = versions,
        installedVersionCode = installedVersionCode,
        lookupInProgress = lookupInProgress,
        lookupFailed = lookupFailed,
        onLookup = viewModel::lookupVersions,
        onRequestInstall = { versionCode -> onRequestInstall(app!!.atVersion(versionCode)) }
    )
}

@Composable
private fun ScreenContent(
    state: AppState = AppState.Unavailable,
    topAppBarTitle: String? = null,
    currentVersionCode: Long = 0L,
    versions: List<VersionEntry> = emptyList(),
    installedVersionCode: Long = 0L,
    lookupInProgress: Boolean = false,
    lookupFailed: Boolean = false,
    onLookup: () -> Unit = {},
    onRequestInstall: (versionCode: Long) -> Unit = {},
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2()
) {
    val activity = LocalActivity.current as? ComponentActivity
    var rejectedInput by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    var versionCode by remember {
        val initText = currentVersionCode.toString()
        mutableStateOf(TextFieldValue(text = initText, selection = TextRange(initText.length)))
    }

    var showVersionPicker by rememberSaveable { mutableStateOf(false) }
    var pickedVersion by remember { mutableStateOf<VersionEntry?>(null) }

    if (showVersionPicker) {
        VersionPickerSheet(
            versions = versions,
            loading = lookupInProgress,
            failed = lookupFailed,
            onRetry = onLookup,
            installedVersionCode = installedVersionCode,
            latestVersionCode = currentVersionCode,
            onSelect = { entry ->
                val code = entry.versionCode.toString()
                versionCode = TextFieldValue(text = code, selection = TextRange(code.length))
                showVersionPicker = false
                pickedVersion = entry
            },
            onDismiss = { showVersionPicker = false }
        )
    }

    pickedVersion?.let { entry ->
        val downgrade = installedVersionCode > 0 && entry.versionCode < installedVersionCode
        ConfirmDialog(
            title = stringResource(R.string.manual_download_confirm_title),
            text = if (downgrade) {
                stringResource(
                    R.string.manual_download_confirm_downgrade,
                    entry.title(),
                    installedVersionCode.toString()
                )
            } else {
                stringResource(R.string.manual_download_confirm_text, entry.title())
            },
            confirmLabel = stringResource(R.string.action_install),
            onConfirm = {
                pickedVersion = null
                onRequestInstall(entry.versionCode)
            },
            onDismiss = { pickedVersion = null }
        )
    }

    val typedCode = versionCode.text.toVersionCodeOrNull()
    val typedOlder = typedCode != null && typedCode < installedVersionCode

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = topAppBarTitle,
                navigationIcon = windowAdaptiveInfo.adaptiveNavigationIcon,
                navigationLabel = windowAdaptiveInfo.adaptiveNavigationLabel
            )
        }
    ) { paddingValues ->
        BoxWithConstraints(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .fillMaxWidth()
                    .padding(dimensionResource(R.dimen.spacing_medium)),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(
                        dimensionResource(R.dimen.spacing_medium)
                    )
                ) {
                    Info(
                        painter = painterResource(R.drawable.ic_download_manager),
                        title = AnnotatedString(
                            text = stringResource(R.string.manual_download_hint)
                        ),
                        titleMaxLines = Int.MAX_VALUE
                    )
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.inProgress(),
                        value = versionCode,
                        onValueChange = {
                            val code = it.text.filterNot(Char::isWhitespace)
                            if (code.isDigitsOnly() && code.length <= MAX_VERSION_CODE_DIGITS) {
                                rejectedInput = false
                                versionCode = if (code == it.text) {
                                    it
                                } else {
                                    TextFieldValue(text = code, selection = TextRange(code.length))
                                }
                            } else {
                                rejectedInput = true
                            }
                        },
                        label = { Text(stringResource(R.string.manual_download_version_label)) },
                        isError = rejectedInput,
                        supportingText = when {
                            rejectedInput -> {
                                { Text(stringResource(R.string.manual_download_version_error)) }
                            }

                            typedOlder -> {
                                {
                                    Text(
                                        stringResource(
                                            R.string.manual_download_older,
                                            installedVersionCode.toString()
                                        )
                                    )
                                }
                            }

                            else -> null
                        },
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        trailingIcon = {
                            if (state.inProgress()) {
                                ContainedLoadingIndicator(
                                    modifier = Modifier
                                        .requiredSize(dimensionResource(R.dimen.icon_size_default))
                                )
                            }
                        }
                    )

                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.inProgress(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        onClick = {
                            // Dismiss the keyboard so the sheet opens over a settled layout, then
                            // load versions (a no-op fetch when they are already cached).
                            focusManager.clearFocus()
                            showVersionPicker = true
                            onLookup()
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.manual_download_lookup),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(
                        dimensionResource(R.dimen.spacing_medium)
                    )
                ) {
                    FilledTonalButton(
                        modifier = Modifier.weight(1F),
                        onClick = { activity?.onBackPressedDispatcher?.onBackPressed() }
                    ) {
                        Text(
                            text = stringResource(R.string.action_close),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        modifier = Modifier.weight(1F),
                        enabled = !state.inProgress() &&
                            versionCode.text.toVersionCodeOrNull() != null,
                        onClick = {
                            versionCode.text.toVersionCodeOrNull()?.let(onRequestInstall)
                            focusManager.clearFocus()
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.action_install),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun ManualDownloadScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    ScreenContent(
        topAppBarTitle = app.displayName,
        currentVersionCode = app.versionCode,
        versions = listOf(
            VersionEntry(version = "8.5.1", versionCode = 85100),
            VersionEntry(version = "8.4.0", versionCode = 84000),
            VersionEntry(version = "8.3.2", versionCode = 83200)
        )
    )
}
