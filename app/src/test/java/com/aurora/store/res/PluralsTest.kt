/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.res

import com.google.common.truth.Truth.assertThat
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Test
import org.w3c.dom.Element

class PluralsTest {

    /** Every locale must define `other`, Android throws NotFoundException for it otherwise. */
    @Test
    fun everyPluralDefinesOtherInEveryLocale() {
        val resDirs = File("src/main/res").listFiles().orEmpty()
            .filter { it.name.startsWith("values") }

        val missing = resDirs
            .map { File(it, "strings.xml") }
            .filter { it.exists() }
            .flatMap { missingOther(it) }

        assertThat(missing).isEmpty()
    }

    private fun missingOther(file: File): List<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val plurals = doc.getElementsByTagName("plurals")

        return (0 until plurals.length)
            .map { plurals.item(it) as Element }
            .filter { !hasOther(it) }
            .map { "${file.parentFile.name}/${it.getAttribute("name")}" }
    }

    private fun hasOther(plural: Element): Boolean {
        val items = plural.getElementsByTagName("item")
        return (0 until items.length)
            .map { items.item(it) as Element }
            .any { it.getAttribute("quantity") == "other" }
    }
}
