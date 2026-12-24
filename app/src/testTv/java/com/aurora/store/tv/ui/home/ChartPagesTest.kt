/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.home

import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.ClusterCursor
import com.aurora.gplayapi.model.StreamCluster
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ChartPagesTest {

    private fun cluster(vararg names: String, next: ClusterCursor? = null) = StreamCluster(
        id = "chart",
        apps = names.map { App(packageName = it) },
        next = next
    )

    private val second = ClusterCursor("chart", "page2")
    private val third = ClusterCursor("chart", "page3")
    private val asked = mutableListOf<String>()

    private fun pages(first: () -> StreamCluster = { cluster("a", "b", next = second) }) =
        ChartPages(
            first = {
                asked += "first"
                first()
            },
            next = { cursor ->
                asked += cursor.nextPageUrl
                when (cursor) {
                    second -> cluster("c", next = third)
                    else -> cluster("d")
                }
            },
            fallback = {
                asked += "web"
                cluster("w1", "w2")
            }
        )

    private fun List<App>.names() = map { it.packageName }

    @Test
    fun firstPageComesFromTheChart() = runTest {
        val page = pages().page(1)

        assertThat(page.items.names()).containsExactly("a", "b").inOrder()
        assertThat(page.hasMore).isTrue()
        assertThat(asked).containsExactly("first")
    }

    @Test
    fun laterPagesFollowTheCursor() = runTest {
        val pages = pages()
        pages.page(1)

        assertThat(pages.page(2).items.names()).containsExactly("c")
        assertThat(pages.page(3).items.names()).containsExactly("d")
        assertThat(asked).containsExactly("first", "page2", "page3").inOrder()
    }

    @Test
    fun stopsWhenNoCursor() = runTest {
        val pages = pages(first = { cluster("a") })

        assertThat(pages.page(1).hasMore).isFalse()
        assertThat(pages.page(2).items).isEmpty()
        assertThat(asked).containsExactly("first")
    }

    @Test
    fun fallsBackToWebWithoutAccount() = runTest {
        val pages = pages(first = { throw PlayException.RequiresAccount("charts") })

        val page = pages.page(1)

        assertThat(page.items.names()).containsExactly("w1", "w2").inOrder()
        assertThat(page.hasMore).isFalse()
    }
}
