/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.module

import com.aurora.gplayapi.web.PlayFormFactor
import com.aurora.store.compose.ui.spoof.DeviceFormFactor
import com.aurora.store.compose.ui.spoof.formFactor
import java.util.Properties

/** The store web calls ask for: the phone store for a spoofed phone, else [buildStore]. */
internal fun webFormFactor(buildStore: PlayFormFactor, spoofedDevice: Properties?): PlayFormFactor =
    if (spoofedDevice?.formFactor() == DeviceFormFactor.PHONE) PlayFormFactor.PHONE else buildStore
