/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.spoof

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.extensions.readBytesCapped
import com.aurora.extensions.toast
import com.aurora.gplayapi.android.NativeDeviceProperties
import com.aurora.gplayapi.device.DeviceRegistry
import com.aurora.store.R
import com.aurora.store.data.providers.SpoofProvider
import com.aurora.store.util.PathUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Properties
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "SpoofViewModel"

@HiltViewModel
class SpoofViewModel @Inject constructor(
    private val spoofProvider: SpoofProvider,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val defaultProperties = spoofProvider.nativeDeviceProperties

    private val _pendingChanges = MutableStateFlow(spoofProvider.hasPendingChanges)

    val pendingChanges = _pendingChanges.asStateFlow()

    private val _currentDevice = MutableStateFlow(spoofProvider.deviceProperties)
    val currentDevice = _currentDevice.asStateFlow()

    private val _availableDevices = MutableStateFlow(spoofProvider.availableSpoofDeviceProperties)
    val availableDevices = _availableDevices.asStateFlow()

    fun onDeviceSelected(properties: Properties) {
        _currentDevice.value = properties

        if (properties == defaultProperties) {
            spoofProvider.removeSpoofDeviceProperties()
        } else {
            spoofProvider.setSpoofDeviceProperties(properties)
        }
        _pendingChanges.value = spoofProvider.hasPendingChanges
    }

    /**
     * Copies the picked file into the spoof directory, then validates it before accepting it -
     * v3 imported anything unconditionally, so a config missing fields gplayapi v4 now requires
     * (33 required keys, 11 numeric) would previously sit in the list unnoticed. An invalid
     * config is deleted again rather than left on disk, and the user is told why.
     */
    fun importDeviceSpoof(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = PathUtil.getNewEmptySpoofConfig(context)
            try {
                val bytes = requireNotNull(context.contentResolver.openInputStream(uri)) {
                    "No stream for $uri"
                }.use { it.readBytesCapped() }
                file.writeBytes(bytes)

                val properties = Properties().apply { file.inputStream().use { load(it) } }
                DeviceRegistry.parse(file.name, properties)

                _availableDevices.value = spoofProvider.availableSpoofDeviceProperties
                val name = properties.getProperty("UserReadableName")
                if (name.isNullOrBlank()) {
                    context.toast(R.string.toast_import_success)
                } else {
                    context.toast(context.getString(R.string.toast_spoof_imported, name))
                }
            } catch (exception: IllegalArgumentException) {
                Log.e(TAG, "Rejected invalid device config", exception)
                file.delete()
                context.toast(R.string.toast_spoof_import_invalid)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to import device config", exception)
                file.delete()
                context.toast(R.string.toast_import_failed)
            }
        }
    }

    fun exportDeviceSpoof(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                requireNotNull(context.contentResolver.openOutputStream(uri)).use {
                    NativeDeviceProperties.read(context).store(it, "DEVICE_CONFIG")
                }
                context.toast(R.string.toast_export_success)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to export device config", exception)
                context.toast(R.string.toast_export_failed)
            }
        }
    }
}
