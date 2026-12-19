/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.preferences

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.extensions.isMIUI
import com.aurora.extensions.isMiuiOptimizationDisabled
import com.aurora.extensions.observeAsStateFlow
import com.aurora.store.R
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.installer.DhizukuInstaller
import com.aurora.store.data.model.Installer
import com.aurora.store.data.model.InstallerInfo
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_INSTALLER_ID
import com.aurora.store.util.save
import com.topjohnwu.superuser.Shell
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import rikka.sui.Sui

private const val TAG = "InstallerViewModel"

data class InstallerOption(val info: InstallerInfo, val isSetUp: Boolean?)

@HiltViewModel
class InstallerViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel(),
    Shizuku.OnBinderReceivedListener,
    Shizuku.OnBinderDeadListener,
    Shizuku.OnRequestPermissionResultListener {

    private val sharedPreferences = Preferences.getPrefs(context)
    private var isShizukuAlive = Sui.isSui()

    /** Set while a Shizuku permission request is outstanding, for [onResumed] to finish. */
    private var awaitingShizukuGrant = false

    private val _error = MutableSharedFlow<String>()
    val error = _error.asSharedFlow()

    private var installerId: Int
        get() = sharedPreferences.getInt(PREFERENCE_INSTALLER_ID, 0)
        set(value) = sharedPreferences.edit { putInt(PREFERENCE_INSTALLER_ID, value) }

    val currentInstaller = sharedPreferences.observeAsStateFlow(
        key = PREFERENCE_INSTALLER_ID,
        scope = viewModelScope,
        initial = AppInstaller.getCurrentInstaller(context).ordinal,
        valueProvider = { installerId }
    )

    private val _installers = MutableStateFlow<List<InstallerOption>>(emptyList())
    val installers = _installers.asStateFlow()

    init {
        Shizuku.addBinderReceivedListenerSticky(this)
        Shizuku.addBinderDeadListener(this)
        Shizuku.addRequestPermissionResultListener(this)
    }

    // Shizuku holds its listeners statically: without this every visit to the installer
    // settings leaked a view model
    override fun onCleared() {
        Shizuku.removeBinderReceivedListener(this)
        Shizuku.removeBinderDeadListener(this)
        Shizuku.removeRequestPermissionResultListener(this)
        super.onCleared()
    }

    private fun refreshInstallers() {
        viewModelScope.launch(Dispatchers.IO) {
            // Root is probed last: it waits on the root manager's prompt for as long as it shows
            _installers.value = installerOptions(rootAccess = Shell.isAppGrantedRoot())
            _installers.value = installerOptions(AppInstaller.hasRootAccess(recheck = true))
        }
    }

    private fun installerOptions(rootAccess: Boolean?) =
        AppInstaller.getSupportedInstallersInfo(context).map { info ->
            InstallerOption(
                info = info,
                isSetUp = if (info.installer == Installer.ROOT) {
                    rootAccess
                } else {
                    AppInstaller.isUsable(context, info.installer)
                }
            )
        }

    override fun onBinderReceived() {
        isShizukuAlive = true
    }

    override fun onBinderDead() {
        isShizukuAlive = false
    }

    override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
        awaitingShizukuGrant = false
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            save(Installer.SHIZUKU)
        } else {
            viewModelScope.launch {
                Log.e(TAG, "Permission denied for shizuku")
                _error.emit(context.getString(R.string.permissions_denied))
            }
        }
    }

    /**
     * Completes a Shizuku selection waiting on a permission granted since, on return from the
     * manager's screen. Acts only once the permission is held, so a denial does not loop.
     */
    fun onResumed() {
        refreshInstallers()
        if (!awaitingShizukuGrant) return
        if (AppInstaller.hasShizukuPerm(context)) save(Installer.SHIZUKU)
    }

    fun save(installer: Installer) {
        viewModelScope.launch {
            // Error handling for different installers
            when (installer) {
                Installer.SESSION -> {
                    if (isMIUI && !isMiuiOptimizationDisabled) {
                        Log.e(TAG, "Trying to set session installer with MIUI optimizations")
                        _error.emit(context.getString(R.string.device_miui_description))
                        return@launch
                    }
                }

                Installer.ROOT -> {
                    if (!withContext(Dispatchers.IO) { AppInstaller.hasRootAccess() }) {
                        Log.e(TAG, "Trying to set root installer without root access")
                        _error.emit(context.getString(R.string.installer_root_unavailable))
                        return@launch
                    }
                }

                Installer.SERVICE -> {
                    if (!AppInstaller.hasAuroraService(context)) {
                        Log.e(TAG, "Trying to set service installer without companion app")
                        _error.emit(context.getString(R.string.installer_service_unavailable))
                        return@launch
                    }
                }

                Installer.SHIZUKU -> {
                    if (AppInstaller.hasShizukuOrSui(context) && isShizukuAlive) {
                        if (!AppInstaller.hasShizukuPerm(context)) {
                            Log.i(TAG, "Requesting permission for shizuku")
                            awaitingShizukuGrant = true
                            Shizuku.requestPermission(9000)
                            return@launch
                        }
                    } else {
                        Log.e(TAG, "Trying to set shizuku installer without appropriate setup")
                        _error.emit(context.getString(R.string.installer_shizuku_unavailable))
                        return@launch
                    }
                }

                Installer.AM -> {
                    if (!AppInstaller.hasAppManager(context)) {
                        Log.e(TAG, "Trying to set AM installer without companion app")
                        _error.emit(context.getString(R.string.installer_am_unavailable))
                        return@launch
                    }
                }

                Installer.DHIZUKU -> {
                    if (!AppInstaller.hasDhizuku(context)) {
                        Log.e(TAG, "Trying to set dhizuku installer without appropriate setup")
                        _error.emit(context.getString(R.string.installer_dhizuku_unavailable))
                        return@launch
                    }

                    if (DhizukuInstaller.isOutdated(context)) {
                        Log.e(TAG, "Trying to set dhizuku installer with an outdated Dhizuku")
                        _error.emit(context.getString(R.string.installer_dhizuku_outdated))
                        return@launch
                    }

                    if (!DhizukuInstaller.hasPermission(context) &&
                        !DhizukuInstaller.requestPermission()
                    ) {
                        Log.e(TAG, "Dhizuku permission was not granted")
                        _error.emit(context.getString(R.string.permissions_denied))
                        return@launch
                    }
                }

                Installer.MICROG -> {
                    if (!PackageUtil.hasMicroGCompanion(context)) {
                        Log.e(TAG, "Trying to set microG installer without the companion app")
                        _error.emit(context.getString(R.string.installer_microg_unavailable))
                        return@launch
                    }
                }

                else -> Log.i(TAG, "Trying to set ${installer.name} installer without any checks")
            }

            awaitingShizukuGrant = false
            context.save(PREFERENCE_INSTALLER_ID, installer.ordinal)
            refreshInstallers()
        }
    }
}
