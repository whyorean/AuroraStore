/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui

import com.aurora.gplayapi.model.Category
import com.aurora.store.tv.ui.home.tvCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvCategoriesTest {

    private fun category(title: String, browseUrl: String) =
        Category(title = title, browseUrl = browseUrl)

    @Test
    fun categoriesForCarsAndGlassesAreHidden() {
        val categories = listOf(
            category("Android Auto", "homeV2?cat=ANDROID_AUTO_PROJECTED&c=3"),
            category("Art & Design", "homeV2?cat=ART_AND_DESIGN&c=3"),
            category("Auto & Vehicles", "homeV2?cat=AUTO_AND_VEHICLES&c=3"),
            category("Glasses", "homeV2?cat=AI_GLASSES&c=3"),
            category("Tools", "homeV2?c=3&cat=TOOLS")
        )

        assertEquals(
            listOf("Art & Design", "Auto & Vehicles", "Tools"),
            tvCategories(categories)!!.map { it.title }
        )
    }

    @Test
    fun categoriesWithoutAPageAreHidden() {
        val categories =
            listOf(category("Watch faces", ""), category("Tools", "homeV2?cat=TOOLS&c=3"))

        assertEquals(listOf("Tools"), tvCategories(categories)!!.map { it.title })
    }

    @Test
    fun categoriesStillLoadingStayUnknown() {
        assertNull(tvCategories(null))
    }
}
