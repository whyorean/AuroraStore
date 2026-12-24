/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import com.aurora.store.data.helper.UpdateHelper
import com.aurora.store.viewmodel.onboarding.completeFirstRun
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val updateHelper: UpdateHelper,
    @ApplicationContext private val context: Context
) : ViewModel() {

    /** Like the phone onboarding minus its restart: nothing has read the settings yet. */
    fun finishOnboarding() = completeFirstRun(context, updateHelper)
}
