/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.DragScope
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * Pages move through this, not the pager's own scrolling, which also takes what a
 * carousel can't use: a swipe at a row's end would move the page.
 */
fun Modifier.pagerSwipes(swipes: PagerSwipes): Modifier = draggable(
    state = swipes.dragState,
    orientation = Orientation.Horizontal,
    startDragImmediately = swipes.pager.isScrollInProgress,
    reverseDirection = swipes.reverseDirection,
    onDragStopped = { velocity ->
        swipes.pager.scroll { with(swipes.flingBehavior) { performFling(velocity) } }
    }
)

@Composable
fun rememberPagerSwipes(pager: PagerState): PagerSwipes {
    val flingBehavior = PagerDefaults.flingBehavior(pager)
    // A finger moves the content, so a swipe to the left goes forward: the other way round in RTL
    val reverseDirection = LocalLayoutDirection.current == LayoutDirection.Ltr
    return remember(pager, flingBehavior, reverseDirection) {
        PagerSwipes(pager, flingBehavior, reverseDirection)
    }
}

class PagerSwipes internal constructor(
    internal val pager: PagerState,
    internal val flingBehavior: TargetedFlingBehavior,
    internal val reverseDirection: Boolean
) {
    internal val dragState: DraggableState = PagerDragState(pager)
}

private class PagerDragState(private val pager: PagerState) : DraggableState {

    private var scrollScope: ScrollScope? = null

    private val dragScope = object : DragScope {
        override fun dragBy(pixels: Float) {
            scrollScope?.scrollBy(pixels)
        }
    }

    override suspend fun drag(dragPriority: MutatePriority, block: suspend DragScope.() -> Unit) {
        pager.scroll(dragPriority) {
            scrollScope = this
            try {
                dragScope.block()
            } finally {
                scrollScope = null
            }
        }
    }

    override fun dispatchRawDelta(delta: Float) {
        pager.dispatchRawDelta(delta)
    }
}
