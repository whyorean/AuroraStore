/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.tv.ui.commons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.node.ModifierNodeElement
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

/**
 * The tile of a list that had focus last, kept with the page's saved state: leaving the page
 * tears it down, and coming back gives focus to that tile again.
 */
@Stable
class FocusMemory internal constructor(internal var lastFocused: String?) {
    internal var returning = lastFocused != null
}

private val FocusMemorySaver = Saver<FocusMemory, String>(
    save = { it.lastFocused },
    restore = { FocusMemory(it) }
)

@Composable
fun rememberFocusMemory(): FocusMemory =
    rememberSaveable(saver = FocusMemorySaver) { FocusMemory(null) }

/** Notes in [memory] when this tile, known by [key], takes focus. */
fun Modifier.remembersFocus(memory: FocusMemory, key: String): Modifier =
    this then RemembersFocusElement(memory, key)

private data class RemembersFocusElement(val memory: FocusMemory, val key: String) :
    ModifierNodeElement<RemembersFocusNode>() {

    override fun create() = RemembersFocusNode(memory, key)

    override fun update(node: RemembersFocusNode) {
        node.memory = memory
        node.key = key
    }
}

private class RemembersFocusNode(var memory: FocusMemory, var key: String) :
    Modifier.Node(),
    FocusEventModifierNode,
    FocusRequesterModifierNode {

    override fun onAttach() {
        if (!memory.returning || memory.lastFocused != key) return
        coroutineScope.launch {
            // The page gives focus to its first item once drawn; take it after that
            awaitFrame()
            requestFocus()
        }
    }

    override fun onFocusEvent(focusState: FocusState) {
        if (!focusState.isFocused) return
        memory.lastFocused = key
        memory.returning = false
    }
}
