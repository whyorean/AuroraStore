/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2021 Rahul Kumar Patel <whyorean@gmail.com>
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.search

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import com.aurora.gplayapi.PlayClient
import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.api.SearchSuggestion
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.BundleCursor
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.web.WebPlayClient
import com.aurora.store.AuroraApp
import com.aurora.store.data.PageResult
import com.aurora.store.data.event.AuthEvent
import com.aurora.store.data.model.SearchFilter
import com.aurora.store.data.paging.GenericPagingSource.Companion.manualPager
import com.aurora.store.data.providers.RecentSearchesProvider
import com.aurora.store.viewmodel.LatestRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

private const val TAG = "SearchViewModel"
private const val KEY_QUERY = "query"
private const val KEY_FILTER = "filter"

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val webPlayClient: WebPlayClient,
    private val playClient: PlayClient,
    private val recentSearchesProvider: RecentSearchesProvider,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _suggestions = MutableStateFlow<List<SearchSuggestion>>(emptyList())
    val suggestions = _suggestions.asStateFlow()
    private val suggestionRequest = LatestRequest(viewModelScope)

    val recentSearches = recentSearchesProvider.queries

    val query: StateFlow<String?> = savedStateHandle.getStateFlow(KEY_QUERY, null)
    val filter: StateFlow<SearchFilter> = savedStateHandle.getStateFlow(KEY_FILTER, SearchFilter())

    // One pager, for the latest query: a new query replaces the previous pager instead of adding
    // another that stays cached (with every page it loaded) for the life of the view model.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val results = query.filterNotNull()
        .flatMapLatest { resultsFor(it) }
        .cachedIn(viewModelScope)

    val unfilteredApps: Flow<PagingData<App>> = results

    val apps = combine(filter, results) { filter, pagingData ->
        pagingData.filter { app ->
            when {
                filter.noAds && app.containsAds -> false
                filter.isFree && !app.isFree -> false
                app.rating.average < filter.minRating -> false
                app.installs < filter.minInstalls -> false
                else -> true
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), PagingData.empty())

    fun filterResults(filter: SearchFilter) {
        savedStateHandle[KEY_FILTER] = filter
    }

    fun search(query: String, isUserSearch: Boolean = true) {
        if (query.isBlank()) return
        if (isUserSearch) recentSearchesProvider.add(query)
        savedStateHandle[KEY_QUERY] = query
    }

    fun removeRecentSearch(query: String) = recentSearchesProvider.remove(query)

    fun clearRecentSearches() = recentSearchesProvider.clear()

    private fun resultsFor(query: String): Flow<PagingData<App>> {
        var cursor: BundleCursor? = null
        var lane = SearchLane.WEB

        fun StreamBundle.flatApps(): List<App> =
            clusters.flatMap { it.apps }.distinctBy { app -> app.packageName }

        return manualPager { page ->
            val items = try {
                val bundle = when (page) {
                    1 -> firstSearchPage(
                        web = { webPlayClient.search.results(query) },
                        account = { playClient.search.results(query) }
                    ).also { lane = it.lane }.bundle

                    else -> cursor?.let {
                        when (lane) {
                            SearchLane.WEB -> webPlayClient.search.next(query, it)
                            SearchLane.ACCOUNT -> playClient.search.next(query, it)
                        }
                    }
                }
                cursor = bundle?.next
                val apps = bundle?.flatApps() ?: emptyList()
                val exactMatch = if (page == 1) appForPackageName(query.trim()) else null
                if (exactMatch != null) {
                    listOf(exactMatch) + apps.filterNot { it.packageName == exactMatch.packageName }
                } else {
                    apps
                }
            } catch (exception: PlayException.Unauthorized) {
                Log.w(TAG, "Search returned ${exception.code}, redirecting to Splash")
                AuroraApp.events.send(AuthEvent.SessionExpired())
                emptyList()
            }
            PageResult(items)
        }.flow
    }

    private suspend fun appForPackageName(query: String): App? {
        if (!PACKAGE_NAME.matches(query)) return null
        return try {
            playClient.apps.details(query)
        } catch (exception: PlayException.Unauthorized) {
            throw exception
        } catch (exception: Exception) {
            Log.i(TAG, "No app for package name $query", exception)
            null
        }
    }

    fun fetchSuggestions(query: String) {
        if (query.isBlank()) {
            suggestionRequest.cancel()
            _suggestions.value = emptyList()
            return
        }
        suggestionRequest.launch(
            fetch = { withContext(Dispatchers.IO) { webPlayClient.search.suggestions(query) } }
        ) { result ->
            result
                .onSuccess { _suggestions.value = it.filter { s -> s.title.isNotBlank() }.take(5) }
                .onFailure { Log.w(TAG, "Failed to fetch search suggestions", it) }
        }
    }

    companion object {
        private val PACKAGE_NAME = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
    }
}

internal enum class SearchLane { WEB, ACCOUNT }

internal data class FirstSearchPage(val bundle: StreamBundle, val lane: SearchLane)

/**
 * The web search answers first. When it finds nothing the account search is asked once:
 * a web reply that no longer parses also comes back empty. If the account search fails,
 * the web's empty page stands, as a fallback must not sign anyone out.
 */
internal suspend fun firstSearchPage(
    web: suspend () -> StreamBundle,
    account: suspend () -> StreamBundle
): FirstSearchPage {
    val fromWeb = web()
    if (fromWeb.clusters.any {
            it.apps.isNotEmpty()
        }
    ) {
        return FirstSearchPage(fromWeb, SearchLane.WEB)
    }

    val fromAccount = try {
        account()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Log.i(TAG, "Web search found nothing; the account search failed too", exception)
        return FirstSearchPage(fromWeb, SearchLane.WEB)
    }

    val found = fromAccount.clusters.sumOf { it.apps.size }
    return if (found > 0) {
        Log.w(TAG, "Web search found nothing; the account search found $found apps")
        FirstSearchPage(fromAccount, SearchLane.ACCOUNT)
    } else {
        Log.i(TAG, "No results from either search")
        FirstSearchPage(fromWeb, SearchLane.WEB)
    }
}
