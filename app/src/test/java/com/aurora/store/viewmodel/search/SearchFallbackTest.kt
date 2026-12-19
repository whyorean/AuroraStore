/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.search

import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Test

class SearchFallbackTest {

    private fun bundle(vararg packageNames: String) = StreamBundle(
        id = "q",
        clusters = listOf(
            StreamCluster(
                id = "c",
                apps = packageNames.map {
                    App(packageName = it)
                }
            )
        )
    )

    private val empty = StreamBundle(id = "q")

    @Test
    fun webResultsAreUsedAsTheyAre() = runBlocking {
        var askedAccount = false
        val page = firstSearchPage(
            web = { bundle("a.b") },
            account = {
                askedAccount = true
                bundle("c.d")
            }
        )
        assertThat(page.lane).isEqualTo(SearchLane.WEB)
        assertThat(page.bundle).isEqualTo(bundle("a.b"))
        assertWithMessage("the account search is only asked when the web finds nothing")
            .that(askedAccount).isFalse()
    }

    @Test
    fun emptyWebPageAsksTheAccountSearchOnce() = runBlocking {
        var calls = 0
        val page = firstSearchPage(
            web = { empty },
            account = {
                calls++
                bundle("c.d")
            }
        )
        assertThat(calls).isEqualTo(1)
        assertThat(page.lane).isEqualTo(SearchLane.ACCOUNT)
        assertThat(page.bundle).isEqualTo(bundle("c.d"))
    }

    @Test
    fun bothEmptyIsNoResults() = runBlocking {
        val page = firstSearchPage(web = { empty }, account = { empty })
        assertThat(page.lane).isEqualTo(SearchLane.WEB)
        assertThat(page.bundle.clusters.flatMap { it.apps }).isEmpty()
    }

    @Test
    fun aFailingAccountSearchKeepsTheWebAnswer() = runBlocking {
        for (failure in listOf(
            PlayException.RequiresAccount("Search"),
            PlayException.Unauthorized(401),
            PlayException.RateLimited(),
            IllegalStateException("parse")
        )) {
            val page = firstSearchPage(web = { empty }, account = { throw failure })
            assertWithMessage("$failure").that(page.lane).isEqualTo(SearchLane.WEB)
            assertWithMessage("$failure").that(page.bundle).isEqualTo(empty)
        }
    }

    @Test
    fun aWebErrorIsStillAnError() {
        assertThrows(PlayException.RateLimited::class.java) {
            runBlocking {
                firstSearchPage(web = { throw PlayException.RateLimited() }, account = { empty })
            }
        }
    }
}
