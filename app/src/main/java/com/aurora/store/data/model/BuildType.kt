/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import com.aurora.Constants
import com.aurora.store.BuildConfig

/**
 * Class representing build types for Aurora Store
 */
enum class BuildType(val packageName: String) {
    RELEASE("com.aurora.store"),
    NIGHTLY("com.aurora.store.nightly"),
    DEBUG("com.aurora.store.debug");

    companion object {

        /**
         * Returns current build type
         */
        @Suppress("KotlinConstantConditions")
        val CURRENT: BuildType
            get() = when (BuildConfig.BUILD_TYPE) {
                "release" -> RELEASE
                "nightly" -> NIGHTLY
                else -> DEBUG
            }

        /**
         * Returns package names for all possible build types
         */
        val PACKAGE_NAMES: List<String>
            get() = BuildType.entries.map { it.packageName } + TV_PACKAGE_NAMES

        private val TV_PACKAGE_NAMES = listOf("com.aurora.store.tv", "com.aurora.store.tv.debug")
    }

    /** The feed this build type's self-updates come from in [flavor], or null when it has none. */
    fun selfUpdateFeedUrl(flavor: String): String? = when (this) {
        RELEASE -> when (flavor) {
            Constants.FLAVOUR_VANILLA -> Constants.UPDATE_URL_VANILLA
            Constants.FLAVOUR_PRELOAD -> Constants.UPDATE_URL_PRELOAD
            Constants.FLAVOUR_TV -> Constants.UPDATE_URL_TV
            else -> null
        }
        NIGHTLY -> if (flavor == Constants.FLAVOUR_TV) null else Constants.UPDATE_URL_NIGHTLY
        DEBUG -> null
    }
}
