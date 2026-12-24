/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.commons

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.aurora.extensions.canWriteObbs
import com.aurora.extensions.isOnMeteredNetwork
import com.aurora.extensions.requiresObbDir
import com.aurora.store.R
import com.aurora.store.compose.composable.PermissionUpdateWarningDialog
import com.aurora.store.compose.composable.TrackerUpdateWarningDialog
import com.aurora.store.compose.ui.updates.BulkTrackerDialog
import com.aurora.store.compose.ui.updates.MeteredUpdateDialog
import com.aurora.store.data.model.ExodusTracker
import com.aurora.store.data.room.update.Update
import com.aurora.store.data.room.update.UpdateRefusal
import com.aurora.store.data.room.update.refusalIn
import com.aurora.store.data.room.update.shownSize
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_WARN_PERMISSIONS
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_WARN_TRACKERS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal class NewPermissionsWarning(val permissions: List<String>, val proceed: () -> Unit)

internal class NewTrackersWarning(val trackers: List<ExodusTracker>, val proceed: () -> Unit)

internal class BulkTrackersPrompt(
    val found: List<Pair<String, Int>>,
    val updateAll: () -> Unit,
    val skipThem: () -> Unit
)

internal class MeteredPrompt(val count: Int, val bytes: Long, val proceed: () -> Unit)

/** How many updates Update all left out, and why. */
internal data class Skipped(
    val refused: Int = 0,
    val newPermissions: Int = 0,
    val newTrackers: Int = 0
) {
    fun message(resources: Resources): String? = listOfNotNull(
        refused.takeIf { it > 0 }?.let {
            resources.getQuantityString(R.plurals.updates_skipped_refused, it, it)
        },
        newPermissions.takeIf { it > 0 }?.let {
            resources.getQuantityString(R.plurals.updates_skipped_new_permissions, it, it)
        },
        newTrackers.takeIf { it > 0 }?.let {
            resources.getQuantityString(R.plurals.updates_skipped_new_trackers, it, it)
        }
    ).takeIf { it.isNotEmpty() }?.joinToString("\n")
}

/**
 * Runs the phone's checks before an update: the permissions and trackers it adds, when the user
 * asked to be told, and for Update all the updates Play refused, OBB access and a metered network.
 */
@Stable
internal class UpdateCheck(
    private val warnPermissions: Boolean,
    private val warnTrackers: Boolean,
    private val newTrackers: suspend (packageName: String) -> List<ExodusTracker>,
    private val scope: CoroutineScope,
    private val refusals: () -> Map<String, UpdateRefusal> = { emptyMap() },
    private val canWriteObbs: () -> Boolean = { true },
    private val isMetered: () -> Boolean = { false },
    private val askForObbAccess: () -> Unit = {}
) {
    var meteredPrompt by mutableStateOf<MeteredPrompt?>(null)
    var permissionWarning by mutableStateOf<NewPermissionsWarning?>(null)
    var trackerWarning by mutableStateOf<NewTrackersWarning?>(null)
    var bulkTrackersPrompt by mutableStateOf<BulkTrackersPrompt?>(null)

    private val lookingUp = mutableSetOf<String>()

    fun update(
        packageName: String,
        newPermissions: List<String>,
        needsObbAccess: Boolean = false,
        proceed: () -> Unit
    ) {
        val start = { if (needsObbAccess && !canWriteObbs()) askForObbAccess() else proceed() }
        if (warnPermissions && newPermissions.isNotEmpty()) {
            permissionWarning = NewPermissionsWarning(newPermissions) {
                checkTrackers(packageName, start)
            }
        } else {
            checkTrackers(packageName, start)
        }
    }

    fun updateAll(updates: List<Update>, proceed: (List<Update>, Skipped) -> Unit) {
        val known = refusals()
        val (refused, selectable) = updates.partition { it.refusalIn(known) != null }
        if (selectable.any { it.fileList.requiresObbDir() } && !canWriteObbs()) {
            askForObbAccess()
            proceed(emptyList(), Skipped(refused = refused.size))
            return
        }
        val (heldBack, toUpdate) = selectable.partition {
            warnPermissions && it.newPermissions.isNotEmpty()
        }
        val skipped = Skipped(refused = refused.size, newPermissions = heldBack.size)
        if (toUpdate.isEmpty()) {
            proceed(toUpdate, skipped)
            return
        }
        if (isMetered()) {
            meteredPrompt = MeteredPrompt(toUpdate.size, toUpdate.sumOf { it.shownSize }) {
                checkTrackersThenStart(toUpdate, skipped, proceed)
            }
        } else {
            checkTrackersThenStart(toUpdate, skipped, proceed)
        }
    }

    private fun checkTrackersThenStart(
        toUpdate: List<Update>,
        skipped: Skipped,
        proceed: (List<Update>, Skipped) -> Unit
    ) {
        if (!warnTrackers) {
            proceed(toUpdate, skipped)
            return
        }
        scope.launch {
            val found = trackersIn(toUpdate)
            if (found.isEmpty()) {
                proceed(toUpdate, skipped)
                return@launch
            }
            bulkTrackersPrompt = BulkTrackersPrompt(
                found = found.map { (update, count) -> update.displayName to count },
                updateAll = { proceed(toUpdate, skipped) },
                skipThem = {
                    proceed(toUpdate - found.keys, skipped.copy(newTrackers = found.size))
                }
            )
        }
    }

    private fun checkTrackers(packageName: String, proceed: () -> Unit) {
        if (!warnTrackers) {
            proceed()
            return
        }
        if (!lookingUp.add(packageName)) return
        scope.launch {
            val trackers = try {
                newTrackers(packageName)
            } finally {
                lookingUp.remove(packageName)
            }
            if (trackers.isEmpty()) {
                proceed()
            } else {
                trackerWarning =
                    NewTrackersWarning(trackers, proceed)
            }
        }
    }

    private suspend fun trackersIn(updates: List<Update>): Map<Update, Int> = coroutineScope {
        val limit = Semaphore(LOOKUPS_AT_ONCE)
        updates.map { update ->
            async { limit.withPermit { update to newTrackers(update.packageName).size } }
        }.awaitAll().filter { (_, count) -> count > 0 }.toMap()
    }
}

private const val LOOKUPS_AT_ONCE = 4

@Composable
internal fun rememberUpdateCheck(
    newTrackers: suspend (packageName: String, installedVersionCode: Long) -> List<ExodusTracker>,
    refusals: () -> Map<String, UpdateRefusal> = { emptyMap() },
    askForObbAccess: () -> Unit = {}
): UpdateCheck {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lookUp by rememberUpdatedState(newTrackers)
    val refused by rememberUpdatedState(refusals)
    val askForObbs by rememberUpdatedState(askForObbAccess)
    return remember {
        UpdateCheck(
            warnPermissions = Preferences.getBoolean(
                context,
                PREFERENCE_UPDATES_WARN_PERMISSIONS,
                false
            ),
            warnTrackers = Preferences.getBoolean(context, PREFERENCE_UPDATES_WARN_TRACKERS, false),
            newTrackers = { lookUp(it, PackageUtil.getInstalledVersionCode(context, it)) },
            scope = scope,
            refusals = { refused() },
            canWriteObbs = context::canWriteObbs,
            isMetered = context::isOnMeteredNetwork,
            askForObbAccess = { askForObbs() }
        )
    }
}

@Composable
internal fun UpdateCheckDialogs(check: UpdateCheck) {
    check.meteredPrompt?.let { prompt ->
        MeteredUpdateDialog(
            count = prompt.count,
            bytes = prompt.bytes,
            onConfirm = {
                check.meteredPrompt = null
                prompt.proceed()
            },
            onDismiss = { check.meteredPrompt = null }
        )
    }
    check.permissionWarning?.let { warning ->
        PermissionUpdateWarningDialog(
            permissions = warning.permissions,
            onConfirm = {
                check.permissionWarning = null
                warning.proceed()
            },
            onDismiss = { check.permissionWarning = null }
        )
    }
    check.trackerWarning?.let { warning ->
        TrackerUpdateWarningDialog(
            trackers = warning.trackers,
            onConfirm = {
                check.trackerWarning = null
                warning.proceed()
            },
            onDismiss = { check.trackerWarning = null }
        )
    }
    check.bulkTrackersPrompt?.let { prompt ->
        BulkTrackerDialog(
            found = prompt.found,
            onUpdateAll = {
                check.bulkTrackersPrompt = null
                prompt.updateAll()
            },
            onSkip = {
                check.bulkTrackersPrompt = null
                prompt.skipThem()
            },
            onDismiss = { check.bulkTrackersPrompt = null }
        )
    }
}
