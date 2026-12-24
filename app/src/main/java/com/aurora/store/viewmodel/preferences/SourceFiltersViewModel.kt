/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.preferences

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.store.data.helper.UpdateHelper
import com.aurora.store.util.PackageUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SourceFiltersViewModel @Inject constructor(
    val updateHelper: UpdateHelper,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _installers = MutableStateFlow<Map<String, String>?>(null)

    val installers = _installers.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _installers.value = PackageUtil.getAllValidPackages(context)
                .mapNotNull { PackageUtil.getInstallerPackageName(context, it.packageName) }
                .toSet()
                .filterNot { it == context.packageName }
                .associateWith { labelOf(it) ?: it }
                .entries
                .sortedBy { it.value.lowercase() }
                .associate { it.key to it.value }
        }
    }

    fun labelOf(packageName: String): String? = runCatching {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        info.loadLabel(context.packageManager).toString()
    }.getOrNull()
}
