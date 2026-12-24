/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.work

import kotlin.coroutines.cancellation.CancellationException

/**
 * Whether a failure while verifying a download means its files are bad and should be deleted.
 * A cancellation (the system stopping the work, the user cancelling) says nothing about them:
 * deleting on it throws away gigabytes that finished downloading.
 */
internal fun isCorruption(exception: Exception): Boolean = exception !is CancellationException
