/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.details

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
sealed interface DetailsPage : Parcelable {
    data object Reviews : DetailsPage
    data object Permissions : DetailsPage
    data class Screenshot(val index: Int) : DetailsPage
    data object WhatsNew : DetailsPage
    data object Description : DetailsPage
    data object Privacy : DetailsPage
    data object DataSafety : DetailsPage
    data object Compatibility : DetailsPage
    data object MoreInfo : DetailsPage
}
