/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.preferences

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.model.Installer
import com.aurora.store.data.providers.AccountProvider
import com.aurora.store.data.providers.AuthProvider
import com.aurora.store.data.providers.PermissionProvider
import com.aurora.store.data.providers.SpoofProvider
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_APP_LOCK_ENABLED
import com.aurora.store.util.Preferences.PREFERENCE_PROXY_URL
import com.aurora.store.util.Preferences.PREFERENCE_THEME_STYLE
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_AUTO
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_CHECK_INTERVAL
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SettingsState(
    val updateMode: Int = 2,
    val checkIntervalHours: Int = 3,
    val installer: Installer = Installer.SESSION,
    val installerUsable: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val languages: List<Locale> = emptyList(),
    val themeStyle: Int = 0,
    val isAnonymous: Boolean? = null,
    val appLock: Boolean = false,
    val proxy: Boolean = false,
    val spoofedDevice: String? = null,
    val requiredPermissionsMissing: Int = 0,
    val optionalPermissionsMissing: Int = 0
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authProvider: AuthProvider,
    private val spoofProvider: SpoofProvider
) : ViewModel() {

    private val _state = MutableStateFlow<SettingsState?>(null)
    val state = _state.asStateFlow()

    // Read as the screen opens, not on resume: that waits for the screen's transition
    // to end, and the rows would show without their summaries until then
    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            val permissions = PermissionProvider.getAllKnownPermissions(context)
            val installer = AppInstaller.getCurrentInstaller(context)
            _state.value = SettingsState(
                updateMode = Preferences.getInteger(context, PREFERENCE_UPDATES_AUTO, 2),
                checkIntervalHours = Preferences.getInteger(
                    context,
                    PREFERENCE_UPDATES_CHECK_INTERVAL,
                    3
                ),
                installer = installer,
                installerUsable = AppInstaller.isUsable(context, installer),
                notificationsEnabled = NotificationManagerCompat.from(context)
                    .areNotificationsEnabled(),
                languages = spoofProvider.languages,
                themeStyle = Preferences.getInteger(context, PREFERENCE_THEME_STYLE),
                isAnonymous = if (AccountProvider.isLoggedIn(context)) {
                    authProvider.isAnonymous
                } else {
                    null
                },
                appLock = Preferences.getBoolean(context, PREFERENCE_APP_LOCK_ENABLED, false),
                proxy = Preferences.getString(context, PREFERENCE_PROXY_URL).isNotBlank(),
                spoofedDevice = if (spoofProvider.isDeviceSpoofEnabled) {
                    spoofProvider.deviceProperties.getProperty("UserReadableName")
                } else {
                    null
                },
                requiredPermissionsMissing = permissions.count { !it.optional && !it.isGranted },
                optionalPermissionsMissing = permissions.count { it.optional && !it.isGranted }
            )
        }
    }
}
