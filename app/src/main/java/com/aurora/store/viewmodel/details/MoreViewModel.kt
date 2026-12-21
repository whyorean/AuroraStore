/*
 * SPDX-FileCopyrightText: 2023-2025 The Calyx Institute
 * SPDX-FileCopyrightText: 2024 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.details

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.gplayapi.PlayClient
import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Country
import com.aurora.store.AuroraApp
import com.aurora.store.data.availability.CountryAvailability
import com.aurora.store.data.availability.CountryLookup
import com.aurora.store.data.event.AuthEvent
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "MoreViewModel"

@HiltViewModel(assistedFactory = MoreViewModel.Factory::class)
class MoreViewModel @AssistedInject constructor(
    @Assisted private val packageName: String,
    @Assisted private val dependencies: List<String>,
    private val playClient: PlayClient,
    private val countryLookup: CountryLookup
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(packageName: String, dependencies: List<String>): MoreViewModel
    }

    // Null while loading or after a failure, not empty: empty means "No dependencies"
    private val _dependentApps =
        MutableStateFlow(if (dependencies.isEmpty()) emptyList<App>() else null)
    val dependentApps = _dependentApps.asStateFlow()

    private var fetchJob: Job? = null

    private val _countries = MutableStateFlow<List<Country>?>(null)
    val countries = _countries.asStateFlow()

    private var countriesJob: Job? = null

    init {
        fetchDependencies()
        fetchCountries()
    }

    fun fetchCountries() {
        if (_countries.value != null || countriesJob?.isActive == true) return
        countriesJob = viewModelScope.launch(Dispatchers.IO) {
            val availability = countryLookup.lookup(packageName, withApp = false)
            if (availability is CountryAvailability.Found) _countries.value = availability.countries
        }
    }

    /**
     * Called again when the screen opens: this model outlives it, and a failure would
     * otherwise hide the section until the details page is reopened.
     */
    fun fetchDependencies() {
        if (_dependentApps.value != null || fetchJob?.isActive == true) return
        fetchJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                _dependentApps.value = playClient.apps.details(dependencies)
            } catch (exception: PlayException.Unauthorized) {
                Log.w(TAG, "Dependencies fetch returned ${exception.code}, redirecting to Splash")
                AuroraApp.events.send(AuthEvent.SessionExpired())
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch dependencies", exception)
                _dependentApps.value = null
            }
        }
    }
}
