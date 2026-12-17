package com.halstar.practice.ui

import android.os.SystemClock
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs

/**
 * Haptic tick when a scrollable list hits its top or bottom boundary, whether by drag
 * overscroll or by a fling. Unscrollable content never triggers it, and the same boundary
 * only ticks once until the list scrolls away.
 */
private fun Modifier.scrollEdgeHaptic(canScroll: () -> Boolean): Modifier = composed {
    val hapticFeedback = LocalHapticFeedback.current
    val canScrollState = rememberUpdatedState(canScroll)
    val connection = remember(hapticFeedback) {
        object : NestedScrollConnection {
            private var lastEdge = 0
            private var lastHitAt = 0L

            private fun hit(edge: Int) {
                if (!canScrollState.value()) return
                val now = SystemClock.uptimeMillis()
                if (lastEdge == edge && now - lastHitAt < 400L) return
                lastEdge = edge
                lastHitAt = now
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (abs(consumed.y) > 0.5f) lastEdge = 0
                if (available.y > 1f) hit(1) else if (available.y < -1f) hit(-1)
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y > 1f) hit(1) else if (available.y < -1f) hit(-1)
                return Velocity.Zero
            }
        }
    }
    nestedScroll(connection)
}

fun Modifier.scrollEdgeHaptic(listState: LazyListState): Modifier =
    scrollEdgeHaptic { listState.canScrollForward || listState.canScrollBackward }

fun Modifier.scrollEdgeHaptic(scrollState: ScrollState): Modifier =
    scrollEdgeHaptic { scrollState.maxValue > 0 }
