package com.flytech.sudoku.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flytech.sudoku.R
import com.flytech.sudoku.model.InputMode

/**
 * Adaptive number pad (1..size) supporting both tap input and drag-and-drop onto board cells.
 */
@Composable
fun NumberPad(
    size: Int,
    remainingCounts: List<Int>,
    lockedDigit: Int?,
    inputMode: InputMode,
    isNotesMode: Boolean,
    onDigitClick: (Int) -> Unit,
    dragEnabled: Boolean = true,
    buttonHeight: Dp = 56.dp,
    rowSpacing: Dp = 8.dp,
    completedPulseDigit: Int? = null,
    completedPulseKey: Long = 0L,
    onDragStart: (digit: Int, positionInWindow: Offset) -> Unit = { _, _ -> },
    onDragMove: (positionInWindow: Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val digits = (1..size).toList()
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragMove by rememberUpdatedState(onDragMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    val compactPad = buttonHeight < 48.dp
    val digitFontSize = if (compactPad) 18.sp else 21.sp
    val remainingFontSize = if (compactPad) 10.sp else 11.sp

    val maxPerRow = if (size <= 5) size else (size + 1) / 2
    val rows = if (size <= 5) {
        listOf(digits)
    } else {
        listOf(digits.subList(0, maxPerRow), digits.subList(maxPerRow, size))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(rowSpacing)
    ) {
        rows.forEach { rowDigits ->
            val missing = maxPerRow - rowDigits.size
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(rowSpacing)
            ) {
                if (missing > 0) {
                    Spacer(modifier = Modifier.weight(missing / 2f))
                }
                rowDigits.forEach { digit ->
                    key(digit) {
                        val remaining = remainingCounts.getOrElse(digit - 1) { 0 }
                        val isCompleted = remaining == 0
                        val isLocked = lockedDigit == digit
                        val padDesc = if (isCompleted) {
                            stringResource(R.string.a11y_pad_digit_done, digit)
                        } else {
                            stringResource(R.string.a11y_pad_digit, digit, remaining)
                        }
                        var buttonCoords by remember(digit) { mutableStateOf<LayoutCoordinates?>(null) }
                        val pulseScale = remember(digit) { Animatable(1f) }
                        LaunchedEffect(completedPulseKey, completedPulseDigit) {
                            if (completedPulseKey > 0L && completedPulseDigit == digit) {
                                pulseScale.snapTo(1f)
                                pulseScale.animateTo(1.12f, animationSpec = tween(durationMillis = 130))
                                pulseScale.animateTo(1f, animationSpec = tween(durationMillis = 190))
                            }
                        }

                        OutlinedButton(
                            onClick = { onDigitClick(digit) },
                            modifier = Modifier
                                .weight(1f)
                                .height(buttonHeight)
                                .semantics { contentDescription = padDesc }
                                .graphicsLayer {
                                    scaleX = pulseScale.value
                                    scaleY = pulseScale.value
                                }
                                .alpha(if (isCompleted && !isNotesMode) 0.42f else 1f)
                                .onGloballyPositioned { coords ->
                                    buttonCoords = coords
                                }
                                .pointerInput(digit, dragEnabled) {
                                    if (!dragEnabled) return@pointerInput
                                    detectDragGestures(
                                        onDragStart = { localOffset ->
                                            val pos = buttonCoords
                                                ?.takeIf { it.isAttached }
                                                ?.localToWindow(localOffset)
                                                ?: return@detectDragGestures
                                            latestOnDragStart(digit, pos)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val pos = buttonCoords
                                                ?.takeIf { it.isAttached }
                                                ?.localToWindow(change.position)
                                                ?: return@detectDragGestures
                                            latestOnDragMove(pos)
                                        },
                                        onDragEnd = {
                                            latestOnDragEnd()
                                        },
                                        onDragCancel = {
                                            latestOnDragCancel()
                                        }
                                    )
                                },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 2.dp, horizontal = 2.dp),
                            border = BorderStroke(
                                width = if (isLocked) 2.dp else 1.dp,
                                color = if (isLocked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = when {
                                    isLocked -> MaterialTheme.colorScheme.primaryContainer
                                    isNotesMode -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                    else -> MaterialTheme.colorScheme.surface
                                }
                            )
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = digit.toString(),
                                    fontSize = digitFontSize,
                                    lineHeight = digitFontSize,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isLocked) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = remaining.toString(),
                                    fontSize = remainingFontSize,
                                    lineHeight = remainingFontSize,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = if (isLocked) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isCompleted) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
                if (missing > 0) {
                    Spacer(modifier = Modifier.weight(missing / 2f))
                }
            }
        }
        if (inputMode == InputMode.DIGIT_FIRST) {
            Text(
                text = if (lockedDigit != null) {
                    stringResource(R.string.digit_locked_hint, lockedDigit)
                } else {
                    stringResource(R.string.digit_first_hint)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}
