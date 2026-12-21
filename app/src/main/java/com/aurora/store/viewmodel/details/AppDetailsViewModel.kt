/*
 * SPDX-FileCopyrightText: 2023-2025 The Calyx Institute
 * SPDX-FileCopyrightText: 2023-2024 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.details

import android.content.Context
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.Constants
import com.aurora.extensions.requiresGMS
import com.aurora.extensions.runCatchingCancellable
import com.aurora.extensions.toast
import com.aurora.gplayapi.PlayClient
import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.api.TopChartType
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Category
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.DataSafetyReport
import com.aurora.gplayapi.model.Review
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.gplayapi.model.TopChart
import com.aurora.gplayapi.session.Capability
import com.aurora.gplayapi.web.WebPlayClient
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.data.AccountRepository
import com.aurora.store.data.ExodusRepository
import com.aurora.store.data.availability.CountryAvailability
import com.aurora.store.data.availability.CountryLookup
import com.aurora.store.data.event.AuthEvent
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.helper.DownloadHelper
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.model.AppState
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.model.ExodusTracker
import com.aurora.store.data.model.PlexusReport
import com.aurora.store.data.model.PlexusState
import com.aurora.store.data.model.Report
import com.aurora.store.data.model.ReportsResult
import com.aurora.store.data.model.Scores
import com.aurora.store.data.model.StorageRequirement
import com.aurora.store.data.model.VersionEntry
import com.aurora.store.data.model.appStateFor
import com.aurora.store.data.model.followedState
import com.aurora.store.data.model.hasNoReport
import com.aurora.store.data.providers.AuthProvider
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.download.OlderVersionApproval
import com.aurora.store.data.room.download.forPackage
import com.aurora.store.data.room.favourite.Favourite
import com.aurora.store.data.room.favourite.FavouriteDao
import com.aurora.store.data.room.review.LocalReview
import com.aurora.store.data.room.review.ReviewDao
import com.aurora.store.util.CertUtil
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_EXTENDED
import com.aurora.store.util.StorageUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

private const val TAG = "AppDetailsViewModel"

data class NotOnPlay(val packageName: String, val availability: CountryAvailability)

internal fun notOnPlayShown(notOnPlay: NotOnPlay?, state: AppState, packageName: String) =
    state is AppState.Error && notOnPlay?.packageName == packageName

@HiltViewModel
class AppDetailsViewModel @Inject constructor(
    val authProvider: AuthProvider,
    @ApplicationContext private val context: Context,
    private val playClient: PlayClient,
    private val webPlayClient: WebPlayClient,
    private val downloadHelper: DownloadHelper,
    private val favouriteDao: FavouriteDao,
    private val reviewDao: ReviewDao,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val accountRepository: AccountRepository,
    private val exodusRepository: ExodusRepository,
    private val countryLookup: CountryLookup,
    private val appInstaller: AppInstaller
) : ViewModel() {

    private val _app = MutableStateFlow<App?>(null)
    val app = _app.asStateFlow()

    private val _state = MutableStateFlow<AppState>(AppState.Loading)
    val state = _state.asStateFlow()

    private val _notOnPlay = MutableStateFlow<NotOnPlay?>(null)
    val notOnPlay = _notOnPlay.asStateFlow()

    private val _storageWarning = MutableSharedFlow<StorageRequirement>()
    val storageWarning = _storageWarning.asSharedFlow()

    private val _suggestionsBundle = MutableStateFlow<StreamBundle?>(null)
    val suggestionsBundle: StateFlow<StreamBundle?> = _suggestionsBundle.asStateFlow()

    private var suggestionsState: StreamBundle = StreamBundle.EMPTY

    private val _featuredReviews = MutableStateFlow<List<Review>>(emptyList())
    val featuredReviews = _featuredReviews.asStateFlow()

    // The user's own review for the loaded app, backed by Room so it is shown instantly (even
    // offline) and survives restarts while Google takes time to publish it. Scoped by account.
    // A LocalReview, not a Review: Review.equals compares only commentId, so the StateFlow
    // would swallow an edit (same id, new text) as "no change".
    @OptIn(ExperimentalCoroutinesApi::class)
    val userReview: StateFlow<LocalReview?> = app
        .filterNotNull()
        .flatMapLatest { loadedApp -> reviewDao.review(loadedApp.packageName, accountEmail) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _reviewBusy = MutableStateFlow(false)
    val reviewBusy = _reviewBusy.asStateFlow()

    // One-shot signal carrying whether the latest review submission succeeded
    private val _reviewPosted = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    val reviewPosted = _reviewPosted.asSharedFlow()

    private val _reviewDeleteFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val reviewDeleteFailed = _reviewDeleteFailed.asSharedFlow()

    private val _categoryIconUrl = MutableStateFlow<String?>(null)
    val categoryIconUrl = _categoryIconUrl.asStateFlow()

    private val _dataSafetyReport = MutableStateFlow<DataSafetyReport?>(null)
    val dataSafetyReport = _dataSafetyReport.asStateFlow()

    private val _exodusReport = MutableStateFlow<Report?>(Report())
    val exodusReport = _exodusReport.asStateFlow()

    private val _exodusReportMissing = MutableStateFlow(false)
    val exodusReportMissing = _exodusReportMissing.asStateFlow()

    private val _exodusReports = MutableStateFlow<List<Report>>(emptyList())
    val exodusReports = _exodusReports.asStateFlow()

    private val _exodusTrackers = MutableStateFlow<Map<Int, ExodusTracker>>(emptyMap())
    val exodusTrackers = _exodusTrackers.asStateFlow()

    private val _exodusVersions = MutableStateFlow<List<VersionEntry>>(emptyList())
    val exodusVersions = _exodusVersions.asStateFlow()

    private val _versionLookupInProgress = MutableStateFlow(false)
    val versionLookupInProgress = _versionLookupInProgress.asStateFlow()

    private val _versionLookupFailed = MutableStateFlow(false)
    val versionLookupFailed = _versionLookupFailed.asStateFlow()

    private val _plexusScores = MutableStateFlow<Scores?>(null)
    private val _plexusState = MutableStateFlow(PlexusState.LOADING)
    val plexusState = _plexusState.asStateFlow()

    val privacyReportsEnabled: Boolean =
        Preferences.getBoolean(context, Preferences.PREFERENCE_PRIVACY_REPORTS, true)
    val plexusScores = _plexusScores.asStateFlow()

    private val _testingProgramUpdating = MutableStateFlow(false)
    val testingProgramUpdating = _testingProgramUpdating.asStateFlow()

    // Kept apart from app: App.equals compares only the package name
    private val _installed = MutableStateFlow(false)
    val installed = _installed.asStateFlow()

    private val _testingProgramSubscribed = MutableStateFlow<Boolean?>(null)
    val testingProgramSubscribed = _testingProgramSubscribed.asStateFlow()

    private val _favourite = MutableStateFlow(false)
    val favourite = _favourite.asStateFlow()
    private var favouriteJob: Job? = null
    private val favouriteToggle = Mutex()

    private val _installError = MutableStateFlow<InstallError?>(null)
    val installError = _installError.asStateFlow()

    data class InstallError(val error: String?, val extra: String?)

    // Gated decision 1 (phase-6 migration plan): whether the current session can acquire an
    // app at all, independent of whether that app itself is free. Aurora's own `isAnonymous`
    // means "dispensed Play account", a different concept from a gplayapi-v4 anonymous
    // session, so Install is gated on capability rather than on account presence - otherwise
    // every anonymously-fetched app (whose V2 proto `Price` is always empty, so `isFree` is
    // always false) would lose Install catalogue-wide.
    private val _canDownload = MutableStateFlow(false)
    val canDownload = _canDownload.asStateFlow()

    private var followedVersion: Long? = null

    private val download = combine(app, downloadHelper.downloadsList) { a, list ->
        if (a?.packageName.isNullOrBlank()) return@combine null
        list.forPackage(a.packageName, a.versionCode, followedVersion)
            ?.also { followedVersion = it.versionCode }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val downloadStatus = download.map { it?.status }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // E-mail of the signed-in account; blank for anonymous sessions. Used to scope cached reviews.
    private val accountEmail: String
        get() = authProvider.authData?.email.orEmpty()

    private val isInstalled: Boolean
        get() = PackageUtil.isInstalled(context, app.value!!.packageName)

    private val isUpdatable: Boolean
        get() = PackageUtil.isUpdatable(context, app.value!!.packageName, app.value!!.versionCode)

    private val isArchived: Boolean
        get() = PackageUtil.isArchived(context, app.value!!.packageName)

    private val isExtendedUpdateEnabled: Boolean
        get() = Preferences.getBoolean(context, PREFERENCE_UPDATES_EXTENDED)

    private val hasValidCerts: Boolean
        get() = app.value!!.certificateSetList.any {
            it.certificateHash in CertUtil.getEncodedCertificateHashes(
                context,
                app.value!!.packageName
            )
        }

    private val hasValidUpdate: Boolean
        get() = (isUpdatable && hasValidCerts) || (isUpdatable && isExtendedUpdateEnabled)

    private val defaultAppState: AppState
        get() = when {
            isInstalled -> {
                if (hasValidUpdate) {
                    AppState.Updatable
                } else {
                    val info = PackageUtil.getPackageInfo(context, app.value!!.packageName)
                    AppState.Installed(
                        versionName = info.versionName ?: String(),
                        versionCode = PackageInfoCompat.getLongVersionCode(info)
                    )
                }
            }

            else -> if (isArchived) AppState.Archived else AppState.Unavailable
        }

    init {
        observeAppState()
        viewModelScope.launch {
            // Resolving the session can hit the network: an offline failure must not crash
            runCatchingCancellable { playClient.supports(Capability.DOWNLOAD) }
                .onSuccess { _canDownload.value = it }
                .onFailure { Log.w(TAG, "Failed to check download capability", it) }
        }
    }

    /**
     * Loads the details of [packageName]. An app already loaded is kept, as after a rotation,
     * rather than fetched again, which would reset the scroll. [force] is for a retry.
     */
    fun fetchAppDetails(packageName: String, force: Boolean = false) {
        val alreadyLoaded = app.value?.packageName == packageName
        if (alreadyLoaded && !force) return
        // A rotation or theme change recreates the screen, which asks again: Play's answer that
        // it has no page stands until Retry, rather than costing every request again
        if (notOnPlayShown(_notOnPlay.value, _state.value, packageName) && !force) return

        if (!alreadyLoaded) _state.value = AppState.Loading

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val fetched = playClient.apps.details(packageName).copy(
                    isInstalled = PackageUtil.isInstalled(context, packageName)
                )
                _app.value = fetched
                _notOnPlay.value = null
                _installed.value = fetched.isInstalled
                if (fetched.versionCode <= 0L) {
                    Log.w(TAG, "Google Play offered no version of $packageName to this device")
                }
                _testingProgramSubscribed.value = fetched.testingProgram?.isSubscribed
                val existingDownload = downloadHelper.getDownloads(packageName)
                    .forPackage(packageName, fetched.versionCode)

                // A COMPLETED record for an app that is no longer installed means the app was
                // installed then removed while Aurora held a stale record.
                // Remove it so the live download observer doesn't lock the UI in Installing state
                // indefinitely.
                if (existingDownload?.status == DownloadStatus.COMPLETED && !isInstalled) {
                    downloadHelper.removeDownload(packageName, existingDownload.versionCode)
                    _state.value = defaultAppState
                } else {
                    // Seed state from any in-flight download for this package so reopening
                    // the screen doesn't briefly flash the default install action while the
                    // download flow catches up.
                    _state.value =
                        existingDownload?.let { stateFromDownload(it) } ?: defaultAppState
                }
            } catch (exception: PlayException.Unauthorized) {
                // The saved Play token has been rejected mid-session. Hand off to
                // Splash to re-validate and rebuild auth, and ask it to bring the
                // user back to this app's details once auth is good again.
                Log.w(TAG, "App details fetch returned ${exception.code}, redirecting to Splash")
                AuroraApp.events.send(AuthEvent.SessionExpired(packageName))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: PlayException.NotFound) {
                Log.w(TAG, "Google Play has no details for $packageName")
                if (!alreadyLoaded) {
                    _app.value = null
                    // Asked before the Error state, so the page stays Loading meanwhile
                    _notOnPlay.value = NotOnPlay(
                        packageName,
                        countryLookup.lookup(packageName, withApp = true)
                    )
                    _state.value = AppState.Error(context.getString(R.string.details_not_on_play))
                }
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch app details", exception)
                if (!alreadyLoaded) {
                    _app.value = null
                    _notOnPlay.value = null
                    _state.value = AppState.Error(exception.message)
                }
            }
        }.invokeOnCompletion { throwable ->
            // Only proceed if there was no error while fetching the app details. Read the app
            // once: another fetch may change it while this runs.
            val loaded = app.value
            if (throwable != null || loaded == null) return@invokeOnCompletion

            fetchFavourite(packageName)
            fetchFeaturedReviews(packageName)
            // Reviews can only be submitted for installed apps with a personal account, so the
            // user's existing review is only relevant (and fetchable) in that case.
            if (!authProvider.isAnonymous && _installed.value) {
                fetchUserAppReview(loaded)
            }
            fetchDataSafetyReport(packageName)
            fetchCategoryIcon(loaded.categoryStreamUrl.orEmpty())
            fetchSuggestions()
            // Each sends the package name to a server other than Google's, so the user can opt out
            if (privacyReportsEnabled) {
                fetchExodusPrivacyReport(packageName)
                if (loaded.requiresGMS()) fetchPlexusReport(packageName)
            }
        }
    }

    suspend fun topChartCluster(chart: TopChart, title: String): StreamCluster? {
        val type = TopChartType.entries.firstOrNull { it.value == chart.chartId } ?: return null
        return withContext(Dispatchers.IO) {
            runCatching { webPlayClient.charts.cluster(chart.category, type) }
                .onFailure { Log.e(TAG, "Failed to fetch top chart", it) }
                .getOrNull()
                ?.takeIf { it.apps.isNotEmpty() }
                ?.copy(title = title)
        }
    }

    private fun fetchCategoryIcon(browseUrl: String) {
        if (browseUrl.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            _categoryIconUrl.value = ContentType.entries.firstNotNullOfOrNull { type ->
                // Only a real list is cached: the empty result of a failed fetch (offline) would
                // hide every category icon until the process ends
                val categories = categoryCache[type] ?: try {
                    playClient.categories.all(type).also {
                        if (it.isNotEmpty()) categoryCache[type] = it
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    Log.w(TAG, "Could not fetch $type categories", exception)
                    emptyList()
                }
                categories.firstOrNull { it.browseUrl == browseUrl }?.imageUrl
            }
        }
    }

    fun updateTestingProgramStatus(packageName: String, subscribe: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            _testingProgramUpdating.value = true
            val enrolled = try {
                val status = playClient.apps.testingProgram(packageName, subscribe)
                if (subscribe) status.subscribed else !status.unsubscribed
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to update testing program status", exception)
                !subscribe
            }
            _testingProgramSubscribed.value = enrolled
            context.toast(
                when {
                    enrolled != subscribe -> R.string.toast_beta_failed
                    subscribe -> R.string.details_beta_delay
                    else -> R.string.toast_beta_left
                }
            )
            _testingProgramUpdating.value = false
        }
    }

    /**
     * Reconciles the locally cached review with the authoritative Play API:
     * - If Play returns a review, it is mirrored locally and marked synced (this also picks up
     *   edits made directly on the Play Store).
     * - If Play returns nothing but we had previously confirmed a review, it was deleted on the
     *   Play Store, so the local copy is dropped.
     * - If Play returns nothing for a review that was never confirmed, it is still being published,
     *   so the local (pending) copy is kept so the user keeps seeing what they submitted.
     */
    fun fetchUserAppReview(app: App) {
        viewModelScope.launch(Dispatchers.IO) {
            val email = accountEmail
            if (email.isBlank()) return@launch
            try {
                val isTesting = app.testingProgram?.isSubscribed ?: false
                val apiReview = playClient.reviews.userReview(app.packageName, isTesting)
                if (apiReview != null) {
                    reviewDao.upsert(
                        LocalReview.fromReview(apiReview, app.packageName, email, synced = true)
                    )
                } else {
                    val cached = reviewDao.get(app.packageName, email)
                    if (cached != null && cached.synced) {
                        reviewDao.delete(app.packageName, email)
                    }
                }
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch user review", exception)
            }
        }
    }

    fun postAppReview(packageName: String, review: Review, isBeta: Boolean) {
        if (!_reviewBusy.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch(Dispatchers.IO) {
            val email = accountEmail
            try {
                // v4's add() throws rather than returning null on a rejected review (unlike v3's
                // addOrEditReview); the catch below is what used to be the "posted == null" branch.
                val posted = playClient.reviews.add(
                    packageName,
                    review.title,
                    review.comment,
                    review.rating,
                    isBeta
                )
                // Cache as pending (not yet synced): Play accepted it but getUserReview may
                // not return it until publishing finishes. Marking it synced prematurely would
                // let the next reconcile mistake the publishing delay for a deletion.
                reviewDao.upsert(
                    LocalReview.fromReview(posted, packageName, email, synced = false)
                )
                _reviewPosted.tryEmit(true)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to post review", exception)
                _reviewPosted.tryEmit(false)
            } finally {
                _reviewBusy.value = false
            }
        }
    }

    fun deleteAppReview(app: App) {
        if (!_reviewBusy.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch(Dispatchers.IO) {
            val email = accountEmail
            try {
                val isTesting = app.testingProgram?.isSubscribed ?: false
                playClient.reviews.delete(app.packageName, isTesting)
                // Only drop the local copy once Play has accepted the deletion, so a failed
                // network call leaves the review visible rather than silently disappearing.
                if (email.isNotBlank()) reviewDao.delete(app.packageName, email)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to delete review", exception)
                _reviewDeleteFailed.tryEmit(Unit)
            } finally {
                _reviewBusy.value = false
            }
        }
    }

    val accounts = accountRepository.accounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun enqueueDownload(
        app: App,
        olderVersionApproval: OlderVersionApproval = OlderVersionApproval.NONE
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            if (hasSpaceFor(app)) downloadHelper.enqueueApp(app, olderVersionApproval)
        }
    }

    fun enqueueDownloadWith(
        app: App,
        accountId: String,
        olderVersionApproval: OlderVersionApproval = OlderVersionApproval.NONE
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            if (hasSpaceFor(app)) {
                downloadHelper.enqueueApp(app, accountId, olderVersionApproval)
            }
        }
    }

    /** See [AppInstaller.installsOverNewerVersions]; blocks on the root probe. */
    fun installsOverNewerVersions(): Boolean = appInstaller.installsOverNewerVersions()

    fun versionLeftByUninstall(packageName: String): Long =
        appInstaller.versionLeftByUninstall(packageName)

    private suspend fun hasSpaceFor(app: App): Boolean {
        if (!downloadHelper.needsDownload(app.packageName, app.versionCode)) return true

        val requirement = StorageUtil.check(context, listOf(app.size), app.displayName)
        if (!requirement.isSufficient) _storageWarning.emit(requirement)
        return requirement.isSufficient
    }

    fun cancelDownload(app: App) {
        viewModelScope.launch { downloadHelper.cancelDownload(app.packageName) }
    }

    /** A set rather than a toggle, so Undo puts back exactly what was there. */
    fun setFavourite(app: App, favourite: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            favouriteToggle.withLock { setFavouriteNow(app, favourite) }
        }
    }

    private suspend fun setFavouriteNow(app: App, favourite: Boolean) {
        if (favouriteDao.isFavourite(app.packageName) == favourite) return
        if (!favourite) {
            favouriteDao.delete(app.packageName)
        } else {
            favouriteDao.insert(
                Favourite(
                    packageName = app.packageName,
                    displayName = app.displayName,
                    iconURL = app.iconArtwork.url,
                    mode = Favourite.Mode.MANUAL,
                    added = System.currentTimeMillis()
                )
            )
        }
    }

    fun dismissInstallError() {
        _installError.value = null
    }

    fun retryInstall() {
        val packageName = app.value?.packageName ?: return
        val versionCode = download.value?.versionCode
        _installError.value = null
        viewModelScope.launch(Dispatchers.IO) {
            if (versionCode != null) {
                downloadHelper.retryDownload(packageName, versionCode)
            } else {
                downloadHelper.retryDownload(packageName)
            }
        }
    }

    private fun observeAppState() {
        AuroraApp.events.installerEvent
            .filter { it.packageName == app.value?.packageName }
            .onEach { event ->
                if (event is InstallerEvent.Failed && !event.cancelled) {
                    _installError.value = InstallError(event.error, event.extra)
                }
                _state.value = when {
                    event is InstallerEvent.Installing -> AppState.Installing(event.progress)
                    else -> defaultAppState
                }
            }.launchIn(viewModelScope)

        download.onEach {
            _state.value = followedState(
                current = _state.value,
                download = it,
                installedVersionCode = it?.let { row ->
                    PackageUtil.getInstalledVersionCode(context, row.packageName)
                } ?: 0L,
                defaultState = { defaultAppState }
            )
        }.launchIn(viewModelScope)
    }

    private fun stateFromDownload(download: Download): AppState = appStateFor(
        download = download,
        installedVersionCode = PackageUtil.getInstalledVersionCode(context, download.packageName),
        defaultState = { defaultAppState }
    )

    private fun fetchFeaturedReviews(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _featuredReviews.value = playClient.reviews.summary(packageName).reviews
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch featured app reviews", exception)
                _featuredReviews.value = emptyList()
            }
        }
    }

    private fun fetchFavourite(packageName: String) {
        favouriteJob?.cancel()
        favouriteJob = viewModelScope.launch(Dispatchers.IO) {
            favouriteDao.observeFavourite(packageName).collect { _favourite.value = it }
        }
    }

    private fun fetchDataSafetyReport(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _dataSafetyReport.value = webPlayClient.dataSafety.fetch(packageName)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch data safety report", exception)
                _dataSafetyReport.value = null
            }
        }
    }

    private fun fetchSuggestions() {
        val streamUrl = app.value!!.detailsStreamUrl

        // Bail out if we got no suggestions to offer
        if (streamUrl.isNullOrBlank()) {
            _suggestionsBundle.value = StreamBundle.EMPTY
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val pageBundle = playClient.apps.detailsStream(streamUrl)
                val pageClusters = pageBundle.clusters.filter {
                    it.title.isNotBlank() && it.apps.isNotEmpty()
                }
                suggestionsState = pageBundle.copy(clusters = pageClusters)
                _suggestionsBundle.value = suggestionsState
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch suggestions stream", exception)
                _suggestionsBundle.value = StreamBundle.EMPTY
            }
        }
    }

    fun loadMoreCluster(cluster: StreamCluster) {
        val cursor = cluster.next ?: return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val nextPage = playClient.streams.next(cursor)
                val mergedCluster = cluster.copy(
                    apps = cluster.apps + nextPage.apps,
                    next = nextPage.next
                )
                suggestionsState = suggestionsState.copy(
                    clusters = suggestionsState.clusters.map {
                        if (it.id == cluster.id) mergedCluster else it
                    }
                )
                _suggestionsBundle.value = suggestionsState
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch next cluster page", exception)
            }
        }
    }

    private fun fetchExodusPrivacyReport(packageName: String) {
        viewModelScope.launch {
            // NotFound and Failed both leave a null report; only Failed is an error to show
            val result = exodusRepository.fetchReports(packageName)
            val reports = result as? ReportsResult.Reports
            _exodusReportMissing.value = result.hasNoReport
            _exodusReport.value = reports?.reports?.firstOrNull()
            _exodusReports.value = reports?.reports.orEmpty()
            _exodusTrackers.value = reports?.trackers.orEmpty()
        }
    }

    fun retryExodusReport() {
        val packageName = app.value?.packageName ?: return
        _exodusReport.value = Report()
        _exodusReportMissing.value = false
        fetchExodusPrivacyReport(packageName)
    }

    fun lookupVersions() {
        val packageName = app.value?.packageName ?: return
        if (_exodusVersions.value.isNotEmpty() || _versionLookupInProgress.value) return

        viewModelScope.launch {
            _versionLookupInProgress.value = true
            _versionLookupFailed.value = false
            try {
                val versions = exodusRepository.fetchVersions(packageName)
                _versionLookupFailed.value = versions == null
                _exodusVersions.value = versions.orEmpty()
            } finally {
                _versionLookupInProgress.value = false
            }
        }
    }

    suspend fun getNewTrackers(packageName: String, installedVersionCode: Long) =
        exodusRepository.newTrackers(packageName, installedVersionCode)

    private fun fetchPlexusReport(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _plexusState.value = PlexusState.LOADING
            try {
                _plexusScores.value = getPlexusReport(packageName)?.report?.scores
                _plexusState.value = PlexusState.LOADED
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch compatibility report", exception)
                _plexusScores.value = null
                _plexusState.value = PlexusState.FAILED
            }
        }
    }

    private fun getPlexusReport(packageName: String): PlexusReport? {
        val url = "${Constants.PLEXUS_API_URL}/$packageName/?scores=true".toHttpUrl()
        val body = okHttpClient.newCall(Request(url = url)).execute().use { response ->
            if (response.code == HTTP_NOT_FOUND) return null
            response.body.string()
        }
        return json.decodeFromString<PlexusReport>(body)
    }

    private companion object {
        const val HTTP_NOT_FOUND = 404
        val categoryCache = ConcurrentHashMap<ContentType, List<Category>>()
    }
}
