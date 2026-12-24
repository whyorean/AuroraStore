/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.commons

import android.Manifest
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.aurora.gplayapi.model.AppFile
import com.aurora.store.R
import com.aurora.store.data.model.ExodusTracker
import com.aurora.store.data.room.update.Update
import com.aurora.store.data.room.update.UpdateRefusal
import com.aurora.store.tv.theme.Theme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class UpdateCheckTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun string(id: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private val camera = listOf(Manifest.permission.CAMERA)
    private val analytics = listOf(ExodusTracker(name = "Example Analytics"))
    private val updated = mutableListOf<String>()
    private val started = mutableListOf<List<String>>()
    private val skipped = mutableListOf<Skipped>()
    private val obb = listOf(AppFile(type = AppFile.Type.OBB))
    private var askedForObb = 0

    private fun refused(packageName: String) =
        UpdateRefusal(packageName, versionCode = 2, reason = UpdateRefusal.Reason.REMOVED)

    private fun update(
        packageName: String,
        newPermissions: List<String> = emptyList(),
        fileList: List<AppFile> = emptyList()
    ) = Update(
        packageName = packageName,
        versionCode = 2,
        versionName = "2",
        displayName = packageName,
        iconURL = "",
        changelog = "",
        id = 0,
        developerName = "",
        size = 0,
        updatedOn = "",
        hasValidCert = true,
        offerType = 0,
        fileList = fileList,
        sharedLibs = emptyList(),
        newPermissions = newPermissions
    )

    private fun show(
        warnPermissions: Boolean = true,
        warnTrackers: Boolean = true,
        trackers: Map<String, List<ExodusTracker>> = emptyMap(),
        refusals: Map<String, UpdateRefusal> = emptyMap(),
        canWriteObbs: Boolean = true,
        metered: Boolean = false
    ): UpdateCheck {
        lateinit var check: UpdateCheck
        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            check = remember {
                UpdateCheck(
                    warnPermissions = warnPermissions,
                    warnTrackers = warnTrackers,
                    newTrackers = { trackers[it].orEmpty() },
                    scope = scope,
                    refusals = { refusals },
                    canWriteObbs = { canWriteObbs },
                    isMetered = { metered },
                    askForObbAccess = { askedForObb++ }
                )
            }
            Theme { UpdateCheckDialogs(check) }
        }
        composeTestRule.waitForIdle()
        return check
    }

    private fun updateAll(check: UpdateCheck, updates: List<Update>) = composeTestRule.runOnIdle {
        check.updateAll(updates) { selected, skip ->
            started += selected.map { it.packageName }
            skipped += skip
        }
    }

    @Test
    fun anUpdateAddingNothingStartsStraightAway() {
        val check = show()
        composeTestRule.runOnIdle { check.update("a", emptyList()) { updated += "a" } }

        composeTestRule.runOnIdle { assertThat(updated).containsExactly("a") }
    }

    @Test
    fun newPermissionsAreShownBeforeTheUpdateStarts() {
        val check = show()
        composeTestRule.runOnIdle { check.update("a", camera) { updated += "a" } }

        composeTestRule.onNodeWithText(
            string(R.string.permission_warning_title)
        ).assertIsDisplayed()
        assertThat(updated).isEmpty()
        composeTestRule.onNodeWithText(string(R.string.action_update_anyway)).performClick()

        composeTestRule.runOnIdle { assertThat(updated).containsExactly("a") }
    }

    @Test
    fun newTrackersAreShownBeforeTheUpdateStarts() {
        val check = show(trackers = mapOf("a" to analytics))
        composeTestRule.runOnIdle { check.update("a", emptyList()) { updated += "a" } }

        composeTestRule.onNodeWithText(string(R.string.tracker_warning_title)).assertIsDisplayed()
        assertThat(updated).isEmpty()
        composeTestRule.onNodeWithText(string(R.string.action_update_anyway)).performClick()

        composeTestRule.runOnIdle { assertThat(updated).containsExactly("a") }
    }

    @Test
    fun cancellingAWarningLeavesTheAppAsItIs() {
        val check = show()
        composeTestRule.runOnIdle { check.update("a", camera) { updated += "a" } }

        composeTestRule.onNodeWithText(string(R.string.action_cancel)).performClick()

        composeTestRule.runOnIdle { assertThat(updated).isEmpty() }
    }

    @Test
    fun warningsTurnedOffInSettingsStayQuiet() {
        val check = show(
            warnPermissions = false,
            warnTrackers = false,
            trackers = mapOf("a" to analytics)
        )
        composeTestRule.runOnIdle { check.update("a", camera) { updated += "a" } }

        composeTestRule.runOnIdle { assertThat(updated).containsExactly("a") }
    }

    @Test
    fun updateAllHoldsBackUpdatesWithNewPermissions() {
        val check = show(warnTrackers = false)
        updateAll(check, listOf(update("a"), update("b", camera)))

        composeTestRule.runOnIdle {
            assertThat(started).containsExactly(listOf("a"))
            assertThat(skipped).containsExactly(Skipped(newPermissions = 1))
        }
    }

    @Test
    fun updateAllCanSkipTheUpdatesThatAddTrackers() {
        val check = show(trackers = mapOf("b" to analytics))
        updateAll(check, listOf(update("a"), update("b")))

        composeTestRule.onNodeWithText(string(R.string.action_skip_these)).performClick()

        composeTestRule.runOnIdle {
            assertThat(started).containsExactly(listOf("a"))
            assertThat(skipped).containsExactly(Skipped(newTrackers = 1))
        }
    }

    @Test
    fun refusedUpdatesAreSkippedAndCounted() {
        val check = show(refusals = mapOf("b" to refused("b")))
        updateAll(check, listOf(update("a"), update("b")))

        composeTestRule.runOnIdle {
            assertThat(started).containsExactly(listOf("a"))
            assertThat(skipped).containsExactly(Skipped(refused = 1))
        }
    }

    @Test
    fun obbWithoutAccessAsksAndStartsNothing() {
        val check = show(canWriteObbs = false, refusals = mapOf("b" to refused("b")))
        updateAll(check, listOf(update("a", fileList = obb), update("b")))

        composeTestRule.runOnIdle {
            assertThat(askedForObb).isEqualTo(1)
            assertThat(started.flatten()).isEmpty()
            assertThat(skipped).containsExactly(Skipped(refused = 1))
        }
    }

    @Test
    fun meteredAsksFirstThenStarts() {
        val check = show(metered = true)
        updateAll(check, listOf(update("a")))

        composeTestRule.onNodeWithText(string(R.string.updates_metered_title)).assertIsDisplayed()
        assertThat(started).isEmpty()
        composeTestRule.onNodeWithText(string(R.string.action_update)).performClick()

        composeTestRule.runOnIdle { assertThat(started).containsExactly(listOf("a")) }
    }

    @Test
    fun meteredCancelStartsNothing() {
        val check = show(metered = true)
        updateAll(check, listOf(update("a")))

        composeTestRule.onNodeWithText(string(R.string.action_cancel)).performClick()

        composeTestRule.runOnIdle {
            assertThat(started).isEmpty()
            assertThat(skipped).isEmpty()
        }
    }

    @Test
    fun singleUpdateNeedingObbAsks() {
        val check = show(canWriteObbs = false)
        composeTestRule.runOnIdle {
            check.update("a", emptyList(), needsObbAccess = true) { updated += "a" }
        }

        composeTestRule.runOnIdle {
            assertThat(askedForObb).isEqualTo(1)
            assertThat(updated).isEmpty()
        }
    }

    @Test
    fun whatUpdateAllLeftOutIsToldInOneMessage() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources

        assertThat(Skipped().message(resources)).isNull()
        assertThat(Skipped(newPermissions = 1, newTrackers = 2).message(resources)).isEqualTo(
            "Skipped 1 update that requests new permissions\n" +
                "Skipped 2 updates that add trackers"
        )
        assertThat(Skipped(refused = 1, newPermissions = 1).message(resources)).isEqualTo(
            "Skipped 1 update that Google Play already refused\n" +
                "Skipped 1 update that requests new permissions"
        )
    }
}
