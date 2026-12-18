/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store

import com.aurora.gplayapi.model.Category
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.StreamBundle

typealias MR = com.google.android.material.R.attr

typealias HomeStash = MutableMap<ContentType, StreamBundle>
typealias CategoryStash = MutableMap<ContentType, List<Category>>
