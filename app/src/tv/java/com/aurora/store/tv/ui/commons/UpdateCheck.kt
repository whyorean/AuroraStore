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
import com.aurora.store.R
import com.aurora.store.compose.composable.PermissionUpdateWarningDialog
import com.aurora.store.compose.composable.TrackerUpdateWarningDialog
import com.aurora.store.compose.ui.updates.BulkTrackerDialog
import com.aurora.store.data.model.ExodusTracker
import com.aurora.store.data.room.update.Update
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

/** How many updates Update all left out, and why. */
internal data class Skipped(val newPermissions: Int = 0, val newTrackers: Int = 0) {
    fun message(resources: Resources): String? = listOfNotNull(
        newPermissions.takeIf { it > 0 }?.let {
            resources.getQuantityString(R.plurals.updates_skipped_new_permissions, it, it)
        },
        newTrackers.takeIf { it > 0 }?.let {
            resources.getQuantityString(R.plurals.updates_skipped_new_trackers, it, it)
        }
    ).takeIf { it.isNotEmpty() }?.joinToString("\n")
}

/**
 * Before an update, shows the permissions and trackers it adds, when the user asked to be told
 * in the update settings, as the phone does.
 */
@Stable
internal class UpdateCheck(
    private val warnPermissions: Boolean,
    private val warnTrackers: Boolean,
    private val newTrackers: suspend (packageName: String) -> List<ExodusTracker>,
    private val scope: CoroutineScope
) {
    var permissionWarning by mutableStateOf<NewPermissionsWarning?>(null)
    var trackerWarning by mutableStateOf<NewTrackersWarning?>(null)
    var bulkTrackersPrompt by mutableStateOf<BulkTrackersPrompt?>(null)

    private val lookingUp = mutableSetOf<String>()

    fun update(packageName: String, newPermissions: List<String>, proceed: () -> Unit) {
        if (warnPermissions && newPermissions.isNotEmpty()) {
            permissionWarning = NewPermissionsWarning(newPermissions) {
                checkTrackers(packageName, proceed)
            }
        } else {
            checkTrackers(packageName, proceed)
        }
    }

    fun updateAll(updates: List<Update>, proceed: (List<Update>, Skipped) -> Unit) {
        val (heldBack, toUpdate) = updates.partition {
            warnPermissions && it.newPermissions.isNotEmpty()
        }
        val skipped = Skipped(newPermissions = heldBack.size)
        if (!warnTrackers || toUpdate.isEmpty()) {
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
    newTrackers: suspend (packageName: String, installedVersionCode: Long) -> List<ExodusTracker>
): UpdateCheck {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lookUp by rememberUpdatedState(newTrackers)
    return remember {
        UpdateCheck(
            warnPermissions = Preferences.getBoolean(
                context,
                PREFERENCE_UPDATES_WARN_PERMISSIONS,
                false
            ),
            warnTrackers = Preferences.getBoolean(context, PREFERENCE_UPDATES_WARN_TRACKERS, false),
            newTrackers = { lookUp(it, PackageUtil.getInstalledVersionCode(context, it)) },
            scope = scope
        )
    }
}

@Composable
internal fun UpdateCheckDialogs(check: UpdateCheck) {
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
