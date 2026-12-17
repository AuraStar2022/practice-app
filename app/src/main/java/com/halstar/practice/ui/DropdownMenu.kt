package com.halstar.practice.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CallOutMenu
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

data class DropdownRequest(
    val id: Long,
    val options: List<String>,
    val selectedIndex: Int,
    val anchorBounds: Rect,
    val onSelect: (Int) -> Unit,
)

class DropdownController {
    var active by mutableStateOf<DropdownRequest?>(null)
        private set
    private var nextId = 0L

    fun open(
        options: List<String>,
        selectedIndex: Int,
        anchorBounds: Rect,
        onSelect: (Int) -> Unit,
    ) {
        active = DropdownRequest(++nextId, options, selectedIndex, anchorBounds, onSelect)
    }

    fun dismiss() {
        active = null
    }

    fun choose(index: Int) {
        val request = active ?: return
        active = null
        request.onSelect(index)
    }
}

val LocalDropdownController = compositionLocalOf<DropdownController?> { null }

@Composable
fun DropdownValueButton(
    text: String,
    onClick: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hapticFeedback = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 650f),
        label = "dropdownTriggerScale",
    )
    Row(
        modifier = modifier
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(10.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClick(bounds)
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = text, style = MiuixTheme.textStyles.footnote1)
        Icon(
            imageVector = MiuixIcons.Symbol.CallOutMenu.toImageVector(),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
fun DropdownMenuHost(controller: DropdownController) {
    val active = controller.active
    var retained by remember { mutableStateOf<DropdownRequest?>(null) }
    val visibleState = remember { MutableTransitionState(false) }

    LaunchedEffect(active?.id) {
        if (active != null) {
            retained = active
            visibleState.targetState = true
        } else {
            visibleState.targetState = false
        }
    }
    LaunchedEffect(visibleState.isIdle, visibleState.currentState) {
        if (visibleState.isIdle && !visibleState.currentState) retained = null
    }

    // Animate from 0 on first open as well (animateFloatAsState would snap to the target).
    val dim = remember { Animatable(0f) }
    val dimTarget = if (active != null) 1f else 0f
    LaunchedEffect(active != null) {
        dim.animateTo(dimTarget, tween(if (dimTarget > 0f) 220 else 180))
    }

    val request = active ?: retained
    if (request != null) {
        // Drawn in the main window so it also covers the status bar and navigation bar.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.32f * dim.value)),
        )
    }
    if (request == null) return

    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset.Zero,
        onDismissRequest = { controller.dismiss() },
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val panelWidth = with(density) { 210.dp.toPx() }
            val itemHeight = with(density) { 58.dp.toPx() }
            val panelPadding = with(density) { 8.dp.toPx() }
            val gap = with(density) { 2.dp.toPx() }
            val margin = with(density) { 12.dp.toPx() }
            val panelHeight = itemHeight * request.options.size + panelPadding * 2
            val screenWidth = constraints.maxWidth.toFloat()
            val screenHeight = constraints.maxHeight.toFloat()
            val left = (request.anchorBounds.right - panelWidth)
                .coerceIn(margin, (screenWidth - panelWidth - margin).coerceAtLeast(margin))
            val below = request.anchorBounds.bottom + gap
            val top = if (below + panelHeight <= screenHeight - margin) {
                below
            } else {
                (request.anchorBounds.top - gap - panelHeight).coerceAtLeast(margin)
            }
            val fromBottom = top < request.anchorBounds.top
            val origin = TransformOrigin(1f, if (fromBottom) 1f else 0f)

            // Full-screen touch layer: taps outside the list dismiss it.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { controller.dismiss() },
            )
            AnimatedVisibility(
                visibleState = visibleState,
                enter = fadeIn(tween(160)) + scaleIn(
                    initialScale = 0.82f,
                    transformOrigin = origin,
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
                ),
                exit = fadeOut(tween(120)) + scaleOut(
                    targetScale = 0.9f,
                    transformOrigin = origin,
                    animationSpec = tween(140),
                ),
                modifier = Modifier.offset { IntOffset(left.roundToInt(), top.roundToInt()) },
            ) {
                Card(
                    insideMargin = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    modifier = Modifier.width(210.dp),
                    colors = CardDefaults.defaultColors(
                        color = MiuixTheme.colorScheme.surfaceContainer,
                        contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
                    ),
                ) {
                    Column {
                        request.options.forEachIndexed { index, option ->
                            DropdownOptionRow(
                                text = option,
                                selected = index == request.selectedIndex,
                                onClick = { controller.choose(index) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DropdownOptionRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val hapticFeedback = LocalHapticFeedback.current
    val highlight by animateFloatAsState(
        targetValue = if (pressed || focused) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "dropdownOptionHighlight",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 650f),
        label = "dropdownOptionScale",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f * highlight))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.headline2,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                contentDescription = "已选中",
                modifier = Modifier.size(22.dp),
                tint = MiuixTheme.colorScheme.primary,
            )
        }
    }
}
