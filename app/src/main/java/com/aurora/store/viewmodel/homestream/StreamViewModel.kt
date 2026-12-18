/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.homestream

import android.util.Log
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.gplayapi.web.WebPlayClient
import com.aurora.store.HomeStash
import com.aurora.store.data.model.ViewState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "StreamViewModel"

/**
 * `WebStreamApi.categoryStream` is named for what the RPC does rather than for a
 * `StreamType` (spec/task-7 finding: v3's own `WebStreamHelper.fetch(type, category)`
 * ignored `type` entirely and always answered the same home-stream content), so unlike
 * v3's `fetch(type, category)` this only ever takes [ContentType].
 */
@HiltViewModel
class StreamViewModel @Inject constructor(
    private val webPlayClient: WebPlayClient
) : ViewModel() {

    val liveData: MutableLiveData<ViewState> = MutableLiveData()

    private val stash: HomeStash = mutableMapOf()

    // Mutex to protect stash access for thread safety
    private val stashMutex = Mutex()

    fun getStreamBundle(category: ContentType) {
        // Back from an app, a rotation or a tab switch re-enters the page: show what is already
        // loaded as is. Fetching again would reset the scroll and spend a request each time.
        // Further pages are loaded by [observe] when the user scrolls to the end.
        if (hasLoaded(category)) {
            liveData.postValue(ViewState.Success(stash.toMap()))
            return
        }
        liveData.postValue(ViewState.Loading)
        observe(category)
    }

    private fun hasLoaded(category: ContentType): Boolean = stash[category]?.hasClusters() == true

    fun observe(category: ContentType) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                stashMutex.withLock {
                    val bundle = targetBundle(category)

                    // Post existing data if any clusters exist
                    if (bundle.hasClusters()) {
                        liveData.postValue(ViewState.Success(stash.toMap()))
                    }

                    if (!bundle.hasClusters() || bundle.hasNext()) {
                        // Fetch new stream bundle
                        val newBundle = if (bundle.hasClusters()) {
                            webPlayClient.streams.next(bundle.next!!)
                        } else {
                            webPlayClient.streams.categoryStream(category)
                        }

                        val mergedBundle = bundle.copy(
                            clusters = bundle.clusters + newBundle.clusters,
                            next = newBundle.next
                        )
                        stash[category] = mergedBundle

                        // Post updated to UI
                        liveData.postValue(ViewState.Success(stash.toMap()))
                    } else {
                        Log.i(TAG, "End of Bundle")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load the stream", e)
                liveData.postValue(failureState(stash, e.message))
            }
        }
    }

    fun observeCluster(category: ContentType, streamCluster: StreamCluster) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (streamCluster.hasNext()) {
                    val newCluster = webPlayClient.streams.next(streamCluster.next!!)

                    stashMutex.withLock {
                        updateCluster(category, streamCluster.id, newCluster)
                    }

                    liveData.postValue(ViewState.Success(stash.toMap()))
                } else {
                    stashMutex.withLock {
                        postClusterEnd(category, streamCluster.id)
                    }

                    liveData.postValue(ViewState.Success(stash.toMap()))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load more of a cluster", e)
                liveData.postValue(failureState(stash, e.message))
            }
        }
    }

    private fun updateCluster(category: ContentType, clusterId: String, newCluster: StreamCluster) {
        val bundle = stash[category] ?: return
        val oldCluster = bundle.clusters.firstOrNull { it.id == clusterId } ?: return

        val mergedCluster = oldCluster.copy(
            apps = (oldCluster.apps + newCluster.apps).distinctBy { it.packageName },
            next = newCluster.next
        )

        stash[category] = bundle.copy(
            clusters = bundle.clusters.map { if (it.id == clusterId) mergedCluster else it }
        )
    }

    private fun postClusterEnd(category: ContentType, clusterId: String) {
        val bundle = stash[category] ?: return
        val oldCluster = bundle.clusters.firstOrNull { it.id == clusterId } ?: return

        val updatedCluster = oldCluster.copy(next = null)
        stash[category] = bundle.copy(
            clusters = bundle.clusters.map { if (it.id == clusterId) updatedCluster else it }
        )
    }

    private fun targetBundle(category: ContentType): StreamBundle =
        stash.getOrPut(category) { StreamBundle(id = category.value) }
}

internal fun failureState(stash: HomeStash, message: String?): ViewState =
    if (stash.values.any { it.hasClusters() }) {
        ViewState.Success(stash.toMap())
    } else {
        ViewState.Error(message)
    }
