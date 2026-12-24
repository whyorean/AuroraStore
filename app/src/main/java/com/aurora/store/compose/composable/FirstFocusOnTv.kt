/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalContext
import com.aurora.store.util.PackageUtil
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

/** On a TV, takes focus when it appears, so the remote starts here rather than atop the page. */
fun Modifier.firstFocusOnTv(): Modifier = this then FirstFocusOnTvElement

private data object FirstFocusOnTvElement : ModifierNodeElement<FirstFocusOnTvNode>() {
    override fun create() = FirstFocusOnTvNode()
    override fun update(node: FirstFocusOnTvNode) = Unit
}

private class FirstFocusOnTvNode :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    FocusRequesterModifierNode {

    override fun onAttach() {
        if (!PackageUtil.isTv(currentValueOf(LocalContext))) return
        coroutineScope.launch {
            // A page shown at once isn't laid out by the first frame, which refuses the request
            repeat(MAX_FRAMES) {
                awaitFrame()
                if (requestFocus()) return@launch
            }
        }
    }
}

private const val MAX_FRAMES = 10
