/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.review

import com.aurora.gplayapi.model.Review
import com.aurora.store.data.room.review.LocalReview.Companion.toReview
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test

/**
 * A StateFlow drops a value equal to the current one, and [Review] equality is by
 * comment id only, so the flow carries [LocalReview], whose equality covers the content.
 */
class LocalReviewTest {

    private val posted = Review(commentId = "c1", title = "Good", comment = "Works", rating = 4)
    private val edited = posted.copy(comment = "Works well", rating = 5)

    @Test
    fun `a Review flow swallows an edit`() {
        val flow = MutableStateFlow<Review?>(posted)
        flow.value = edited

        assertThat(edited).isEqualTo(posted)
        assertThat(flow.value!!.comment).isEqualTo("Works")
    }

    @Test
    fun `a LocalReview flow carries an edit`() {
        val flow = MutableStateFlow<LocalReview?>(local(posted))
        flow.value = local(edited)

        val shown = flow.value!!.toReview()
        assertThat(shown.comment).isEqualTo("Works well")
        assertThat(shown.rating).isEqualTo(5)
    }

    @Test
    fun `toReview keeps what the summary shows`() {
        val review = local(posted.copy(userName = "Me", timeStamp = 42L)).toReview()

        assertThat(review.commentId).isEqualTo("c1")
        assertThat(review.title).isEqualTo("Good")
        assertThat(review.userName).isEqualTo("Me")
        assertThat(review.timeStamp).isEqualTo(42L)
    }

    private fun local(review: Review) =
        LocalReview.fromReview(review, "com.example.app", "user@example.com", synced = true)
}
