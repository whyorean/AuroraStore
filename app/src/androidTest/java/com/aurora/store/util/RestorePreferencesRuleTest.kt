/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.util

import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

@RunWith(AndroidJUnit4::class)
class RestorePreferencesRuleTest {

    private val prefs = Preferences.getPrefs(
        InstrumentationRegistry.getInstrumentation().targetContext
    )

    private val kept = mapOf(
        "RESTORE_RULE_TEST_STRING" to "kept",
        "RESTORE_RULE_TEST_INT" to 7,
        "RESTORE_RULE_TEST_LONG" to 7L,
        "RESTORE_RULE_TEST_FLOAT" to 0.5F,
        "RESTORE_RULE_TEST_BOOLEAN" to true,
        "RESTORE_RULE_TEST_SET" to setOf("a", "b")
    )

    private val added = "RESTORE_RULE_TEST_ADDED"

    @After
    fun tearDown() {
        prefs.edit(commit = true) { (kept.keys + added).forEach(::remove) }
    }

    @Test
    fun settingsChangedDuringATestAreRestoredAfterIt() {
        prefs.edit(commit = true) {
            putString("RESTORE_RULE_TEST_STRING", "kept")
            putInt("RESTORE_RULE_TEST_INT", 7)
            putLong("RESTORE_RULE_TEST_LONG", 7L)
            putFloat("RESTORE_RULE_TEST_FLOAT", 0.5F)
            putBoolean("RESTORE_RULE_TEST_BOOLEAN", true)
            putStringSet("RESTORE_RULE_TEST_SET", setOf("a", "b"))
        }
        val before = prefs.all.toMap()

        val changesSettings = object : Statement() {
            override fun evaluate() {
                prefs.edit(commit = true) {
                    kept.keys.forEach(::remove)
                    putString(added, "added")
                }
            }
        }
        RestorePreferencesRule().apply(changesSettings, Description.EMPTY).evaluate()

        assertThat(prefs.all).isEqualTo(before)
        assertThat(prefs.all).containsAtLeastEntriesIn(kept)
    }
}
