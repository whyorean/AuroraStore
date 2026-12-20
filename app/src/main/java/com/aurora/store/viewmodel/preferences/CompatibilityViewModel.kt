/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.preferences

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.store.data.helper.UpdateHelper
import com.aurora.store.data.model.UpdateMode
import com.aurora.store.util.DefaultSettings
import com.jakewharton.processphoenix.ProcessPhoenix
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class CompatibilityViewModel @Inject constructor(
    private val updateHelper: UpdateHelper,
    @ApplicationContext private val context: Context
) : ViewModel() {

    fun resetAllSettings() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { DefaultSettings.reset(context) }
            updateHelper.resetAutomatedCheck(
                enabled = DefaultSettings.updateMode(context) != UpdateMode.DISABLED
            )
            ProcessPhoenix.triggerRebirth(context)
        }
    }
}
