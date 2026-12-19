/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.extensions

import com.aurora.Constants.PACKAGE_NAME_GMS
import com.aurora.gplayapi.model.App
import java.text.NumberFormat
import java.util.Locale

fun App.requiresGMS() = dependencies.dependentPackages.contains(PACKAGE_NAME_GMS)

fun App.averageRating(locale: Locale): String? {
    val average = rating.average.takeIf { it > 0f }
        ?: labeledRating.toFloatOrNull()?.takeIf { it > 0f }
        ?: return null
    return NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(average)
}
