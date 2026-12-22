/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.provider.Settings
import android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.tooling.preview.datasource.LoremIpsum
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import com.aurora.extensions.isTAndAbove
import com.aurora.extensions.toast
import com.aurora.store.BuildConfig
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraAlertDialog
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.Permission
import com.aurora.store.data.model.PermissionType
import com.aurora.store.data.providers.PermissionProvider.Companion.isGranted
import com.aurora.store.util.PackageUtil
import kotlin.random.Random

private const val TAG = "PermissionsScreen"

@SuppressLint("InlinedApi")
private fun runtimePermission(type: PermissionType): String? = when (type) {
    PermissionType.POST_NOTIFICATIONS -> Manifest.permission.POST_NOTIFICATIONS
    PermissionType.EXTERNAL_STORAGE -> Manifest.permission.WRITE_EXTERNAL_STORAGE
    else -> null
}

@SuppressLint("InlinedApi")
private fun permissionSettingsIntent(type: PermissionType): Intent = when (type) {
    PermissionType.POST_NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, BuildConfig.APPLICATION_ID)

    else -> Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        "package:${BuildConfig.APPLICATION_ID}".toUri()
    )
}

/**
 * Composable to request known set of permissions
 * @param modifier Modifier to apply to the composable
 * @param permissions Set of known permissions to request from the user
 * @param onPermissionCallback Callback when a permission is granted or denied
 */
@Composable
fun PermissionList(
    modifier: Modifier = Modifier,
    permissions: List<Permission>,
    header: (@Composable (LazyItemScope.(Int) -> Unit))? = null,
    contentPadding: PaddingValues = PaddingValues(),
    onPermissionCallback: (type: PermissionType) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var permissionRequested by rememberSaveable { mutableStateOf<PermissionType?>(null) }
    var blockedPermission by rememberSaveable { mutableStateOf<PermissionType?>(null) }
    var linkOwner by rememberSaveable { mutableStateOf<String?>(null) }

    @SuppressLint("InlinedApi", "BatteryLife")
    val intentMap = buildMap {
        put(PermissionType.INSTALL_UNKNOWN_APPS, PackageUtil.getInstallUnknownAppsIntent())
        put(
            PermissionType.DOZE_WHITELIST,
            Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                "package:${BuildConfig.APPLICATION_ID}".toUri()
            )
        )
        put(
            PermissionType.APP_LINKS,
            Intent(
                ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                "package:${BuildConfig.APPLICATION_ID}".toUri()
            )
        )
    }

    fun onResult() {
        permissionRequested?.let {
            if (!isGranted(context, it)) context.toast(R.string.permissions_denied)
            onPermissionCallback(it)
        }
    }

    val intentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { onResult() }
    )
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val permission = permissionRequested?.let(::runtimePermission)
        // Once a permission is denied for good Android shows no dialog and the request fails at
        // once: the app's settings are the only place left to allow it
        if (!granted &&
            permission != null &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        ) {
            blockedPermission = permissionRequested
        } else {
            onResult()
        }
    }

    fun requestPermission(type: PermissionType) {
        try {
            permissionRequested = type
            when (type) {
                PermissionType.EXTERNAL_STORAGE -> {
                    permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }

                PermissionType.POST_NOTIFICATIONS -> {
                    if (isTAndAbove) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                PermissionType.APP_LINKS -> {
                    linkOwner = PackageUtil.getPlayLinkOwner(context)
                    if (linkOwner == null) intentLauncher.launch(intentMap.getValue(type))
                }

                else -> {
                    val intent = intentMap[type] ?: return
                    intentLauncher.launch(intent)
                }
            }
        } catch (exception: Exception) {
            Log.e(TAG, "Error requesting permission", exception)
            permissionRequested = null
        }
    }

    blockedPermission?.let { type ->
        AuroraAlertDialog(
            onDismissRequest = {
                blockedPermission = null
                onResult()
            },
            title = { Text(stringResource(R.string.permission_blocked_title)) },
            text = { Text(stringResource(R.string.permission_blocked_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        blockedPermission = null
                        try {
                            intentLauncher.launch(permissionSettingsIntent(type))
                        } catch (exception: Exception) {
                            Log.e(TAG, "Couldn't open the app's settings", exception)
                            onResult()
                        }
                    }
                ) {
                    Text(stringResource(R.string.app_links_owned_open))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        blockedPermission = null
                        onResult()
                    }
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    linkOwner?.let { owner ->
        AuroraAlertDialog(
            onDismissRequest = { linkOwner = null },
            title = {
                Text(
                    stringResource(
                        R.string.app_links_owned_title,
                        PackageUtil.getPackageLabel(context, owner) ?: owner
                    )
                )
            },
            text = {
                Text(
                    stringResource(
                        R.string.app_links_owned_desc,
                        PackageUtil.getPackageLabel(context, owner) ?: owner
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        linkOwner = null
                        context.startActivity(
                            Intent(ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, "package:$owner".toUri())
                        )
                    }
                ) {
                    Text(stringResource(R.string.app_links_owned_open))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        linkOwner = null
                        intentLauncher.launch(intentMap.getValue(PermissionType.APP_LINKS))
                    }
                ) {
                    Text(stringResource(R.string.action_continue))
                }
            }
        )
    }

    val pinned = roomForPinnedHeaders()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall))
    ) {
        if (header != null) pinnableHeader(pinned, content = header)

        permissions.sortedBy { it.optional }
            .groupBy { permission -> permission.optional }
            .forEach { (key, value) ->
                pinnableHeader(pinned) {
                    TextDividerComposable(
                        title = if (!key) {
                            stringResource(R.string.item_required)
                        } else {
                            stringResource(R.string.item_optional)
                        }
                    )
                }

                items(items = value, key = { p -> p.type.name }) { permission ->
                    PermissionListItem(
                        permission = permission,
                        onAction = { requestPermission(permission.type) }
                    )
                }
            }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun PermissionListPreview() {
    val permissions = PermissionType.entries.map { type ->
        Permission(
            type = type,
            title = LoremIpsum(3).values.first(),
            subtitle = LoremIpsum(7).values.first(),
            optional = Random.nextBoolean(),
            isGranted = Random.nextBoolean()
        )
    }
    PermissionList(permissions = permissions)
}
