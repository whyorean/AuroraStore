/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.module

import javax.inject.Qualifier

/** Marks a [com.aurora.gplayapi.web.WebPlayClient] that asks for the phone store on every build. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PhoneStore
