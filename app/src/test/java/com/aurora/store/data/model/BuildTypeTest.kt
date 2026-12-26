/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.model

import com.aurora.Constants
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BuildTypeTest {

    @Test
    fun packageNamesIncludeTvBuilds() {
        assertThat(BuildType.PACKAGE_NAMES)
            .containsAtLeast("com.aurora.store.tv", "com.aurora.store.tv.debug")
    }

    @Test
    fun tvReleaseReadsTvFeed() {
        assertThat(BuildType.RELEASE.selfUpdateFeedUrl("tv")).isEqualTo(Constants.UPDATE_URL_TV)
    }

    @Test
    fun phoneBuildsKeepTheirFeeds() {
        assertThat(BuildType.RELEASE.selfUpdateFeedUrl("vanilla"))
            .isEqualTo(Constants.UPDATE_URL_VANILLA)
        assertThat(BuildType.NIGHTLY.selfUpdateFeedUrl("vanilla"))
            .isEqualTo(Constants.UPDATE_URL_NIGHTLY)
    }

    @Test
    fun preloadReleaseReadsPreloadFeed() {
        assertThat(BuildType.RELEASE.selfUpdateFeedUrl("preload"))
            .isEqualTo(Constants.UPDATE_URL_PRELOAD)
    }

    @Test
    fun huaweiReleaseHasNoFeed() {
        assertThat(BuildType.RELEASE.selfUpdateFeedUrl("huawei")).isNull()
    }

    @Test
    fun debugBuildsHaveNoFeed() {
        assertThat(BuildType.DEBUG.selfUpdateFeedUrl("tv")).isNull()
        assertThat(BuildType.DEBUG.selfUpdateFeedUrl("vanilla")).isNull()
    }
}
