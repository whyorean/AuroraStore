/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.spoof

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.store.R
import com.aurora.store.compose.composable.AuroraIconButton
import com.aurora.store.compose.composable.DeviceListItem
import com.aurora.store.compose.composable.TextDividerComposable
import com.aurora.store.compose.composable.WithTooltip
import com.aurora.store.compose.composable.pinnableHeader
import com.aurora.store.compose.composable.roomForPinnedHeaders
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.viewmodel.spoof.SpoofViewModel
import java.util.Properties
import kotlin.random.Random

@Composable
fun DevicePage(
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: SpoofViewModel = hiltViewModel()
) {
    val availableDevices by viewModel.availableDevices.collectAsStateWithLifecycle()
    val currentDevice by viewModel.currentDevice.collectAsStateWithLifecycle()

    PageContent(
        devices = availableDevices,
        defaultDevice = viewModel.defaultProperties,
        isDeviceSelected = { device -> device == currentDevice },
        onDeviceSelected = viewModel::onDeviceSelected,
        contentPadding = contentPadding
    )
}

@Composable
private fun PageContent(
    defaultDevice: Properties = Properties(),
    devices: List<Properties> = emptyList(),
    isDeviceSelected: (properties: Properties) -> Boolean = { false },
    onDeviceSelected: (properties: Properties) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues()
) {
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    val showDefault = defaultDevice.matches(query)
    val groups = remember(devices, query) {
        devices.filter { it.matches(query) }
            .groupBy { it.formFactor() }
            .toSortedMap()
    }

    val pinned = roomForPinnedHeaders()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall))
    ) {
        item(key = "search") {
            TextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = dimensionResource(R.dimen.margin_page),
                        vertical = dimensionResource(R.dimen.spacing_medium)
                    ),
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.action_search)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_round_search),
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        WithTooltip(label = stringResource(R.string.action_clear)) {
                            AuroraIconButton(onClick = { query = "" }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.action_clear)
                                )
                            }
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
        }

        if (showDefault) {
            pinnableHeader(pinned) {
                TextDividerComposable(title = stringResource(R.string.default_spoof))
            }
            item(key = "default") {
                DeviceListItem(
                    userReadableName = defaultDevice.getProperty("UserReadableName"),
                    manufacturer = defaultDevice.getProperty("Build.MANUFACTURER"),
                    androidVersionSdk = defaultDevice.getProperty("Build.VERSION.SDK_INT"),
                    platforms = defaultDevice.getProperty("Platforms"),
                    isChecked = isDeviceSelected(defaultDevice),
                    onClick = { onDeviceSelected(defaultDevice) }
                )
            }
        }

        groups.forEach { (formFactor, members) ->
            pinnableHeader(pinned) {
                TextDividerComposable(title = stringResource(formFactor.title))
            }
            items(
                items = members,
                key = { device -> device.getProperty("Build.PRODUCT") }
            ) { device ->
                DeviceListItem(
                    userReadableName = device.getProperty("UserReadableName"),
                    manufacturer = device.getProperty("Build.MANUFACTURER"),
                    androidVersionSdk = device.getProperty("Build.VERSION.SDK_INT"),
                    platforms = device.getProperty("Platforms"),
                    isChecked = isDeviceSelected(device),
                    onClick = { onDeviceSelected(device) }
                )
            }
        }

        if (!showDefault && groups.isEmpty()) {
            item(key = "no-results") {
                Text(
                    modifier = Modifier.padding(
                        horizontal = dimensionResource(R.dimen.margin_page),
                        vertical = dimensionResource(R.dimen.spacing_medium)
                    ),
                    text = stringResource(R.string.device_no_results),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun DevicePagePreview() {
    fun getDevice(): Properties = Properties().apply {
        setProperty("UserReadableName", "Google Pixel 9a")
        setProperty("Build.VERSION.SDK_INT", "35")
        setProperty("Build.MANUFACTURER", "Google")
        setProperty("Platforms", "arm64-v8a")
        setProperty("Build.PRODUCT", Random.nextInt().toString())
    }

    val defaultDevice = getDevice()
    PageContent(
        defaultDevice = defaultDevice,
        devices = List(10) { getDevice() },
        isDeviceSelected = { device -> defaultDevice == device }
    )
}
