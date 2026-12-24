package com.example.ui.util

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Attaches a BringIntoViewRequester that automatically scrolls the focused field
 * (plus a small bottom margin) into view above the soft keyboard when focused.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberImeBringIntoViewModifier(
    extraBottomMargin: Dp = 72.dp
): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var measuredSize by remember { mutableStateOf(IntSize.Zero) }
    var wasFocused by remember { mutableStateOf(false) }

    return Modifier
        .bringIntoViewRequester(requester)
        .onSizeChanged { measuredSize = it }
        .onFocusChanged { focusState ->
            if (focusState.isFocused && !wasFocused) {
                wasFocused = true
                scope.launch {
                    val extraPx = with(density) { extraBottomMargin.toPx() }
                    val targetRect = if (measuredSize.width > 0 && measuredSize.height > 0) {
                        Rect(
                            left = 0f,
                            top = 0f,
                            right = measuredSize.width.toFloat(),
                            bottom = measuredSize.height.toFloat() + extraPx
                        )
                    } else {
                        null
                    }
                    // Scroll once immediately and again after the IME animation settles
                    requester.bringIntoView(targetRect)
                    delay(260L)
                    requester.bringIntoView(targetRect)
                }
            } else if (!focusState.isFocused) {
                wasFocused = false
            }
        }
}
