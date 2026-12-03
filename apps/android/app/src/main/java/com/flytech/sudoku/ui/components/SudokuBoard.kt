package com.flytech.sudoku.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flytech.sudoku.R
import com.flytech.sudoku.model.HighlightMode
import com.flytech.sudoku.model.TeachingAction
import com.flytech.sudoku.ui.theme.LocalSudokuColors
import com.flytech.sudoku.viewmodel.BoardVisualEffect
import com.flytech.sudoku.viewmodel.SudokuUiState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Adaptive 4x4 to 9x9 Sudoku board with:
 * - Dynamic region border rendering (supports rectangular 4/6/8/9 and Jigsaw 5/7)
 * - Alternating region background shading so adjacent boxes are clearly distinguishable
 * - Highlight modes: Soft uniform peer highlight, 3-Color Row/Col/Box assist, or Off
 * - Pencil notes mini-grid with show/hide support
 * - Teaching step visual highlight (primary target, cause cells, eliminated candidates)
 */
@Composable
fun SudokuBoard(
    state: SudokuUiState,
    onCellClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    draggingDigit: Int? = null,
    dragHoveredIndex: Int? = null,
    activeEffect: BoardVisualEffect? = null
) {
    val colors = LocalSudokuColors.current
    val density = LocalDensity.current
    val n = state.size
    if (n == 0 || state.values.size != n * n || state.regions.size != n * n) return

    val effectProgress = remember { Animatable(1f) }
    var isEffectActive by remember { mutableStateOf(false) }

    LaunchedEffect(activeEffect?.id) {
        if (activeEffect == null) {
            isEffectActive = false
            return@LaunchedEffect
        }
        val durationMs = when (activeEffect) {
            is BoardVisualEffect.CorrectPlacement -> {
                val hasUnit = activeEffect.completedRow != null ||
                    activeEffect.completedCol != null ||
                    activeEffect.completedRegion != null
                if (hasUnit) 680 else 540
            }
            is BoardVisualEffect.WrongPlacement -> 1000
            is BoardVisualEffect.RejectedAction -> 260
            is BoardVisualEffect.PuzzleSolved -> 950
        }
        isEffectActive = true
        effectProgress.snapTo(0f)
        effectProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
        isEffectActive = false
    }

    val selectedIdx = state.selectedIndex
    val selectedRow = selectedIdx?.div(n)
    val selectedCol = selectedIdx?.rem(n)
    val selectedBox = selectedIdx?.let { state.regions[it] }

    val focusDigit = draggingDigit ?: state.focusDigit

    // Suppress peer assist fills when showing a teaching step to prevent visual clutter/color clash.
    val showAssist = state.teachingStep == null && state.highlightMode != HighlightMode.OFF
    val useGrayBlock = showAssist && (
        state.highlightMode == HighlightMode.GRAY_BLOCK ||
            state.highlightMode == HighlightMode.MIXED
        )

    // When gray-block is active (GRAY_BLOCK or MIXED) and a digit is focused (filled cell selected or pad digit locked),
    // compute all rows/cols/boxes already containing that digit so impossible cells are grayed out and non-clickable.
    val blockedRows = remember(useGrayBlock, focusDigit, state.values, n) {
        if (!useGrayBlock || focusDigit == null) emptySet()
        else state.values.indices.filter { state.values[it] == focusDigit }.map { it / n }.toSet()
    }
    val blockedCols = remember(useGrayBlock, focusDigit, state.values, n) {
        if (!useGrayBlock || focusDigit == null) emptySet()
        else state.values.indices.filter { state.values[it] == focusDigit }.map { it % n }.toSet()
    }
    val blockedBoxes = remember(useGrayBlock, focusDigit, state.values, state.regions) {
        if (!useGrayBlock || focusDigit == null) emptySet()
        else state.values.indices.filter { state.values[it] == focusDigit }.map { state.regions[it] }.toSet()
    }

    val teachPrimary = state.teachingStep?.primaryCells?.toSet().orEmpty()
    val teachCause = state.teachingStep?.causeCells?.toSet().orEmpty()
    val elimMap: Map<Int, Set<Int>> = remember(state.teachingStep) {
        val action = state.teachingStep?.action
        if (action is TeachingAction.EliminateCandidates) {
            action.eliminations.associate { it.cellIndex to it.digits.toSet() }
        } else {
            emptyMap()
        }
    }

    val errorSet = if (state.effectiveAutoCheck || state.fullBoardHasErrors) {
        state.conflictIndices + state.wrongIndices
    } else {
        state.conflictIndices
    }

    // Graph-color adjacent regions so no two orthogonally touching boxes share the same shade.
    val regionShades = remember(n, state.regions) {
        computeRegionShades(n, state.regions)
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.boardBackground)
            .border(
                width = 2.8.dp,
                color = colors.regionBorderLine,
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        val boardDp = minOf(maxWidth.value, maxHeight.value)
        val cellDp = boardDp / n
        val noteRows = if (n <= 6) 2 else 3
        val digitFontSize = (cellDp * (if (n <= 5) 0.50f else 0.48f)).coerceIn(13f, 36f).sp
        val noteFontSize = (((cellDp - 3f) / noteRows) * 0.72f).coerceIn(6.5f, 13.5f).sp

        // Layer 1: Cell fills & restrained peer assist indicators
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellSize = size.width / n

            for (idx in 0 until n * n) {
                val r = idx / n
                val c = idx % n
                val b = state.regions[idx]
                val topLeft = Offset(c * cellSize, r * cellSize)
                val rectSize = Size(cellSize, cellSize)

                val isSelected = idx == selectedIdx
                val isSameDigit = focusDigit != null && state.values[idx] == focusDigit && !isSelected
                val inBlockedZone = useGrayBlock && focusDigit != null &&
                    (r in blockedRows || c in blockedCols || b in blockedBoxes)
                val inRow = showAssist && selectedRow != null && r == selectedRow
                val inCol = showAssist && selectedCol != null && c == selectedCol
                val inBox = showAssist && selectedBox != null && b == selectedBox
                val isError = idx in errorSet

                val assistFill = when (state.highlightMode) {
                    HighlightMode.THREE_COLOR -> when {
                        !showAssist -> null
                        inBox -> colors.boxAssistFill
                        inRow -> colors.rowAssistFill
                        inCol -> colors.colAssistFill
                        else -> null
                    }
                    HighlightMode.GRAY_BLOCK -> when {
                        !showAssist -> null
                        inBlockedZone -> colors.blockedCellFill
                        inRow || inCol || inBox -> colors.softAssistFill
                        else -> null
                    }
                    HighlightMode.MIXED -> when {
                        !showAssist -> null
                        inBox -> colors.boxAssistFill
                        inRow -> colors.rowAssistFill
                        inCol -> colors.colAssistFill
                        inBlockedZone -> colors.blockedCellFill
                        else -> null
                    }
                    HighlightMode.OFF -> null
                }

                val defaultRegionFill = when (regionShades.getOrElse(b) { 0 }) {
                    1 -> colors.cellAlt
                    2 -> colors.cellAlt2
                    else -> colors.cellDefault
                }

                // Base cell fill priority
                val bgColor = when {
                    idx in teachPrimary -> colors.teachPrimaryFill
                    idx in teachCause -> colors.teachCauseFill
                    isError -> colors.conflictFill
                    isSelected -> colors.selectedCellFill
                    isSameDigit -> colors.sameDigitFill
                    assistFill != null -> assistFill
                    else -> defaultRegionFill
                }
                drawRect(color = bgColor, topLeft = topLeft, size = rectSize)
            }
        }

        // Layer 2: Interactive cell grid with numbers & pencil notes
        Column(modifier = Modifier.fillMaxSize()) {
            for (r in 0 until n) {
                Row(modifier = Modifier.weight(1f)) {
                    for (c in 0 until n) {
                        val idx = r * n + c
                        val value = state.values[idx]
                        val isGiven = state.givens[idx] != 0
                        val isError = idx in errorSet
                        val notesMask = if (state.notesVisible) state.notes.getOrElse(idx) { 0 } else 0
                        val elimDigits = elimMap[idx].orEmpty()
                        val inBlockedZone = useGrayBlock && focusDigit != null &&
                            (r in blockedRows || c in blockedCols || state.regions[idx] in blockedBoxes)
                        val isBlockedEmpty = value == 0 && inBlockedZone
                        val cellDesc = when {
                            isGiven -> stringResource(R.string.a11y_cell_given, r + 1, c + 1, value)
                            value != 0 && isError -> stringResource(R.string.a11y_cell_mistake, r + 1, c + 1, value)
                            value != 0 -> stringResource(R.string.a11y_cell_value, r + 1, c + 1, value)
                            notesMask != 0 -> {
                                val noteList = (1..n).filter { d -> (notesMask and (1 shl (d - 1))) != 0 }
                                    .joinToString(", ")
                                stringResource(R.string.a11y_cell_notes, r + 1, c + 1, noteList)
                            }
                            else -> stringResource(R.string.a11y_cell_empty, r + 1, c + 1)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .semantics { contentDescription = cellDesc }
                                .clickable(
                                    enabled = !isBlockedEmpty,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onCellClick(idx) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (value != 0) {
                                val wrongShakePx = with(density) { 7.dp.toPx() }
                                val rejectShakePx = with(density) { 3.5.dp.toPx() }
                                Text(
                                    text = value.toString(),
                                    fontSize = digitFontSize,
                                    fontWeight = if (isGiven) FontWeight.Bold else FontWeight.SemiBold,
                                    color = when {
                                        isError -> colors.conflictText
                                        isGiven -> colors.givenText
                                        else -> colors.userText
                                    },
                                    modifier = Modifier.graphicsLayer {
                                        if (!isEffectActive || activeEffect == null) return@graphicsLayer
                                        val t = effectProgress.value
                                        when (activeEffect) {
                                            is BoardVisualEffect.CorrectPlacement -> {
                                                if (idx == activeEffect.cellIndex) {
                                                    val s = when {
                                                        t < 0.28f -> 0.68f + (t / 0.28f) * (1.24f - 0.68f)
                                                        t < 0.72f -> 1.24f - ((t - 0.28f) / 0.44f) * (1.24f - 1.0f)
                                                        else -> 1f
                                                    }
                                                    scaleX = s
                                                    scaleY = s
                                                }
                                            }
                                            is BoardVisualEffect.WrongPlacement -> {
                                                if (idx == activeEffect.cellIndex) {
                                                    if (t < 0.42f) {
                                                        val localT = (t / 0.42f).coerceIn(0f, 1f)
                                                        translationX = (sin(localT * 6.0 * PI) * (1f - localT) * wrongShakePx).toFloat()
                                                        val s = 1f + (0.08f * sin(localT * PI) * (1f - localT)).toFloat()
                                                        scaleX = s
                                                        scaleY = s
                                                    } else if (t > 0.72f && !state.isGameOver && state.effectiveAutoCheck) {
                                                        val fadeT = ((t - 0.72f) / 0.28f).coerceIn(0f, 1f)
                                                        alpha = 1f - fadeT
                                                        val s = 1f - 0.18f * fadeT
                                                        scaleX = s
                                                        scaleY = s
                                                    }
                                                }
                                            }
                                            is BoardVisualEffect.RejectedAction -> {
                                                if (idx == activeEffect.cellIndex) {
                                                    translationX = (sin(t * 4.0 * PI) * (1f - t) * rejectShakePx).toFloat()
                                                }
                                            }
                                            is BoardVisualEffect.PuzzleSolved -> {
                                                val originR = activeEffect.originCellIndex / n
                                                val originC = activeEffect.originCellIndex % n
                                                val maxDist = hypot((n - 1).toFloat(), (n - 1).toFloat()).coerceAtLeast(1f)
                                                val normDist = hypot((r - originR).toFloat(), (c - originC).toFloat()) / maxDist
                                                val localT = ((t - normDist * 0.45f) / 0.55f).coerceIn(0f, 1f)
                                                if (localT > 0f && localT < 1f) {
                                                    val s = 1f + (0.16f * sin(localT * PI)).toFloat()
                                                    scaleX = s
                                                    scaleY = s
                                                }
                                            }
                                        }
                                    }
                                )
                            } else if (notesMask != 0 || elimDigits.isNotEmpty()) {
                                Box(modifier = Modifier.fillMaxSize().alpha(if (isBlockedEmpty) 0.4f else 1f)) {
                                    CellNotesGrid(
                                        size = n,
                                        notesMask = notesMask,
                                        focusDigit = focusDigit,
                                        eliminatedDigits = elimDigits,
                                        noteColor = colors.noteText,
                                        focusColor = colors.selectedCellBorder,
                                        elimColor = colors.teachElimNoteText,
                                        fontSizeSp = noteFontSize.value
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Layer 3: Crisp thin gridlines + thick dynamic region borders + selection/teaching frames
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellSize = size.width / n
            val thinStroke = 0.9.dp.toPx()
            val thickStroke = 2.8.dp.toPx()

            // Thin internal gridlines
            for (i in 1 until n) {
                val pos = i * cellSize
                drawLine(colors.gridThinLine, Offset(pos, 0f), Offset(pos, size.height), thinStroke)
                drawLine(colors.gridThinLine, Offset(0f, pos), Offset(size.width, pos), thinStroke)
            }

            // Dynamic thick borders wherever adjacent cells belong to different regions (supports 4..9 & Jigsaw!)
            for (r in 0 until n) {
                for (c in 0 until n) {
                    val reg = state.regions[r * n + c]
                    val x = c * cellSize
                    val y = r * cellSize

                    if (c + 1 < n && state.regions[r * n + (c + 1)] != reg) {
                        drawLine(
                            color = colors.regionBorderLine,
                            start = Offset(x + cellSize, y),
                            end = Offset(x + cellSize, y + cellSize),
                            strokeWidth = thickStroke,
                            cap = StrokeCap.Square
                        )
                    }
                    if (r + 1 < n && state.regions[(r + 1) * n + c] != reg) {
                        drawLine(
                            color = colors.regionBorderLine,
                            start = Offset(x, y + cellSize),
                            end = Offset(x + cellSize, y + cellSize),
                            strokeWidth = thickStroke,
                            cap = StrokeCap.Square
                        )
                    }
                }
            }

            // Teaching step highlight borders
            for (idx in teachCause) {
                val r = idx / n
                val c = idx % n
                drawRect(
                    color = colors.teachCauseBorder,
                    topLeft = Offset(c * cellSize + 2f, r * cellSize + 2f),
                    size = Size(cellSize - 4f, cellSize - 4f),
                    style = Stroke(width = 2.2.dp.toPx())
                )
            }
            for (idx in teachPrimary) {
                val r = idx / n
                val c = idx % n
                drawRect(
                    color = colors.teachPrimaryBorder,
                    topLeft = Offset(c * cellSize + 2f, r * cellSize + 2f),
                    size = Size(cellSize - 4f, cellSize - 4f),
                    style = Stroke(width = 2.8.dp.toPx())
                )
            }

            // Selected cell crisp border
            if (selectedIdx != null) {
                val r = selectedIdx / n
                val c = selectedIdx % n
                drawRect(
                    color = colors.selectedCellBorder,
                    topLeft = Offset(c * cellSize + 1.5f, r * cellSize + 1.5f),
                    size = Size(cellSize - 3f, cellSize - 3f),
                    style = Stroke(width = 2.4.dp.toPx())
                )
            }

            // Drag hover target frame
            if (draggingDigit != null && dragHoveredIndex != null && dragHoveredIndex in 0 until n * n) {
                val r = dragHoveredIndex / n
                val c = dragHoveredIndex % n
                val b = state.regions[dragHoveredIndex]
                val v = state.values[dragHoveredIndex]
                val isLockedCell = state.givens[dragHoveredIndex] != 0 || (
                    state.effectiveAutoCheck &&
                        v != 0 &&
                        state.solution.size == state.values.size &&
                        state.solution[dragHoveredIndex] != 0 &&
                        v == state.solution[dragHoveredIndex]
                    )
                val isBlocked = useGrayBlock && v == 0 && (r in blockedRows || c in blockedCols || b in blockedBoxes)
                val isInvalidNotes = state.isNotesMode && v != 0
                val isSameValue = !state.isNotesMode && v == draggingDigit
                val canDrop = !isLockedCell && !isBlocked && !isInvalidNotes && !isSameValue
                val frameColor = if (canDrop) colors.selectedCellBorder else colors.conflictText
                drawRect(
                    color = frameColor.copy(alpha = 0.14f),
                    topLeft = Offset(c * cellSize, r * cellSize),
                    size = Size(cellSize, cellSize)
                )
                drawRect(
                    color = frameColor,
                    topLeft = Offset(c * cellSize + 2f, r * cellSize + 2f),
                    size = Size(cellSize - 4f, cellSize - 4f),
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }

        // Layer 4: Placement, unit-completion, error, and victory visual feedback effects
        val currentEffect = activeEffect
        if (isEffectActive && currentEffect != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellSize = size.width / n
                val t = effectProgress.value.coerceIn(0f, 1f)
                val easeOut = 1f - (1f - t) * (1f - t)

                when (currentEffect) {
                    is BoardVisualEffect.CorrectPlacement -> {
                        val originIdx = currentEffect.cellIndex
                        if (originIdx in 0 until n * n) {
                            val r = originIdx / n
                            val c = originIdx % n
                            val cellTopLeft = Offset(c * cellSize, r * cellSize)
                            val center = Offset(c * cellSize + cellSize / 2f, r * cellSize + cellSize / 2f)

                            // Completed row / col / region wave shimmer
                            val hasUnit = currentEffect.completedRow != null ||
                                currentEffect.completedCol != null ||
                                currentEffect.completedRegion != null
                            if (hasUnit) {
                                val maxSteps = (2f * n).coerceAtLeast(1f)
                                for (i in 0 until n * n) {
                                    val ur = i / n
                                    val uc = i % n
                                    val uReg = state.regions[i]
                                    val inCompletedUnit = (currentEffect.completedRow == ur) ||
                                        (currentEffect.completedCol == uc) ||
                                        (currentEffect.completedRegion == uReg)
                                    if (inCompletedUnit) {
                                        val d = (abs(ur - r) + abs(uc - c)) / maxSteps
                                        val localT = ((t - d * 0.42f) / 0.58f).coerceIn(0f, 1f)
                                        if (localT > 0f && localT < 1f) {
                                            val pulse = sin(localT * PI).toFloat()
                                            val uTopLeft = Offset(uc * cellSize, ur * cellSize)
                                            drawRect(
                                                color = colors.unitCompleteColor.copy(alpha = 0.32f * pulse),
                                                topLeft = uTopLeft,
                                                size = Size(cellSize, cellSize)
                                            )
                                            drawRect(
                                                color = colors.unitCompleteColor.copy(alpha = 0.65f * pulse),
                                                topLeft = Offset(uTopLeft.x + 1.5f, uTopLeft.y + 1.5f),
                                                size = Size(cellSize - 3f, cellSize - 3f),
                                                style = Stroke(width = 1.8.dp.toPx())
                                            )
                                        }
                                    }
                                }
                            }

                            // Emerald cell glow wash
                            drawRect(
                                color = colors.correctEffectColor.copy(alpha = 0.34f * (1f - t)),
                                topLeft = cellTopLeft,
                                size = Size(cellSize, cellSize)
                            )

                            // Expanding crisp ring
                            val ringRadius = cellSize * (0.20f + 0.65f * easeOut)
                            val ringStroke = 2.5.dp.toPx() * (1f - 0.5f * t)
                            drawCircle(
                                color = colors.correctEffectColor.copy(alpha = 0.80f * (1f - t)),
                                radius = ringRadius,
                                center = center,
                                style = Stroke(width = ringStroke)
                            )

                            // 8 radial micro-sparkles at 45-degree intervals
                            val maxSparkDist = cellSize * 0.68f
                            val sparkRadius = (3.dp.toPx() * (1f - t) + 0.5.dp.toPx() * t)
                            val sparkAlpha = (1f - t).coerceIn(0f, 1f)
                            for (k in 0 until 8) {
                                val angle = k * (PI / 4.0)
                                val dist = cellSize * 0.16f + maxSparkDist * easeOut
                                val sx = center.x + (cos(angle) * dist).toFloat()
                                val sy = center.y + (sin(angle) * dist).toFloat()
                                drawCircle(
                                    color = colors.correctEffectColor.copy(alpha = 0.9f * sparkAlpha),
                                    radius = sparkRadius,
                                    center = Offset(sx, sy)
                                )
                            }
                        }
                    }

                    is BoardVisualEffect.WrongPlacement -> {
                        val idx = currentEffect.cellIndex
                        if (idx in 0 until n * n) {
                            val r = idx / n
                            val c = idx % n
                            val cellTopLeft = Offset(c * cellSize, r * cellSize)
                            val intensity = when {
                                t < 0.42f -> 1f
                                state.isGameOver -> 1f - ((t - 0.42f) / 0.58f) * 0.45f
                                else -> (1f - ((t - 0.42f) / 0.58f)).coerceIn(0f, 1f)
                            }
                            drawRect(
                                color = colors.conflictText.copy(alpha = 0.34f * intensity),
                                topLeft = cellTopLeft,
                                size = Size(cellSize, cellSize)
                            )
                            drawRect(
                                color = colors.conflictText.copy(alpha = 0.90f * intensity),
                                topLeft = Offset(cellTopLeft.x + 1.5f, cellTopLeft.y + 1.5f),
                                size = Size(cellSize - 3f, cellSize - 3f),
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                    }

                    is BoardVisualEffect.RejectedAction -> {
                        val idx = currentEffect.cellIndex
                        if (idx != null && idx in 0 until n * n) {
                            val r = idx / n
                            val c = idx % n
                            val cellTopLeft = Offset(c * cellSize, r * cellSize)
                            drawRect(
                                color = colors.conflictText.copy(alpha = 0.60f * (1f - t)),
                                topLeft = Offset(cellTopLeft.x + 1.5f, cellTopLeft.y + 1.5f),
                                size = Size(cellSize - 3f, cellSize - 3f),
                                style = Stroke(width = 2.4.dp.toPx())
                            )
                        }
                    }

                    is BoardVisualEffect.PuzzleSolved -> {
                        val originIdx = currentEffect.originCellIndex.coerceIn(0, n * n - 1)
                        val originR = originIdx / n
                        val originC = originIdx % n
                        val maxDist = hypot((n - 1).toFloat(), (n - 1).toFloat()).coerceAtLeast(1f)

                        for (i in 0 until n * n) {
                            val ur = i / n
                            val uc = i % n
                            val normDist = hypot((ur - originR).toFloat(), (uc - originC).toFloat()) / maxDist
                            val localT = ((t - normDist * 0.45f) / 0.55f).coerceIn(0f, 1f)
                            if (localT > 0f && localT < 1f) {
                                val wave = sin(localT * PI).toFloat()
                                val uTopLeft = Offset(uc * cellSize, ur * cellSize)
                                val cellColor = if ((ur + uc) % 2 == 0) {
                                    colors.correctEffectColor
                                } else {
                                    colors.unitCompleteColor
                                }
                                drawRect(
                                    color = cellColor.copy(alpha = 0.36f * wave),
                                    topLeft = uTopLeft,
                                    size = Size(cellSize, cellSize)
                                )
                            }
                        }

                        // 12 celebratory burst sparkles radiating from the final cell
                        val center = Offset(originC * cellSize + cellSize / 2f, originR * cellSize + cellSize / 2f)
                        val sparkRadius = (3.4.dp.toPx() * (1f - t * 0.8f)).coerceAtLeast(0.8f)
                        val sparkAlpha = (1f - t).coerceIn(0f, 1f)
                        for (k in 0 until 12) {
                            val angle = k * (2.0 * PI / 12.0)
                            val dist = cellSize * (0.20f + 1.35f * easeOut)
                            val sx = center.x + (cos(angle) * dist).toFloat()
                            val sy = center.y + (sin(angle) * dist).toFloat()
                            val sparkColor = if (k % 2 == 0) colors.correctEffectColor else colors.unitCompleteColor
                            drawCircle(
                                color = sparkColor.copy(alpha = 0.92f * sparkAlpha),
                                radius = sparkRadius,
                                center = Offset(sx, sy)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Greedily colors the region adjacency graph using shades 0, 1, 2 so orthogonally adjacent boxes
 * always get distinct background tints (yields an exact 2-color checkerboard for 4/6/8/9 grids).
 */
private fun computeRegionShades(size: Int, regions: List<Int>): IntArray {
    val adj = Array(size) { HashSet<Int>() }
    for (r in 0 until size) {
        for (c in 0 until size) {
            val reg = regions[r * size + c]
            if (reg !in 0 until size) continue
            if (c + 1 < size) {
                val right = regions[r * size + c + 1]
                if (right in 0 until size && right != reg) {
                    adj[reg].add(right)
                    adj[right].add(reg)
                }
            }
            if (r + 1 < size) {
                val down = regions[(r + 1) * size + c]
                if (down in 0 until size && down != reg) {
                    adj[reg].add(down)
                    adj[down].add(reg)
                }
            }
        }
    }

    val shades = IntArray(size) { -1 }
    for (reg in 0 until size) {
        val used = BooleanArray(4)
        for (neighbor in adj[reg]) {
            val s = shades[neighbor]
            if (s in used.indices) used[s] = true
        }
        shades[reg] = (0 until 3).firstOrNull { !used[it] } ?: (reg % 3)
    }
    return shades
}

@Composable
private fun CellNotesGrid(
    size: Int,
    notesMask: Int,
    focusDigit: Int?,
    eliminatedDigits: Set<Int>,
    noteColor: Color,
    focusColor: Color,
    elimColor: Color,
    fontSizeSp: Float
) {
    val cols = if (size <= 4) 2 else 3
    val rows = if (size <= 4) 2 else if (size <= 6) 2 else 3

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(1.5.dp)
    ) {
        for (r in 0 until rows) {
            Row(modifier = Modifier.weight(1f)) {
                for (c in 0 until cols) {
                    val d = r * cols + c + 1
                    val present = d <= size && ((notesMask and (1 shl (d - 1))) != 0 || d in eliminatedDigits)
                    val isElim = d in eliminatedDigits
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (present) {
                            Text(
                                text = d.toString(),
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp + 1f).sp,
                                fontWeight = if (d == focusDigit || isElim) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isElim -> elimColor
                                    d == focusDigit -> focusColor
                                    else -> noteColor
                                },
                                textDecoration = if (isElim) TextDecoration.LineThrough else TextDecoration.None
                            )
                        }
                    }
                }
            }
        }
    }
}
