package com.flytech.sudoku.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flytech.sudoku.R
import com.flytech.sudoku.model.GameMode
import com.flytech.sudoku.model.HighlightMode
import com.flytech.sudoku.model.InputMode
import com.flytech.sudoku.ui.components.GameOverDialog
import com.flytech.sudoku.ui.components.NumberPad
import com.flytech.sudoku.ui.components.PlayHubDialog
import com.flytech.sudoku.ui.components.PlayHubTab
import com.flytech.sudoku.ui.components.ScreenErrorOverlay
import com.flytech.sudoku.ui.components.SettingsDialog
import com.flytech.sudoku.ui.components.StatsDialog
import com.flytech.sudoku.ui.components.SudokuBoard
import com.flytech.sudoku.ui.components.TeachingOverlayCard
import com.flytech.sudoku.ui.components.VictoryCelebrationOverlay
import com.flytech.sudoku.ui.components.VictoryDialog
import com.flytech.sudoku.ui.components.formatDuration
import com.flytech.sudoku.ui.theme.LocalSudokuColors
import com.flytech.sudoku.ui.theme.SudokuBoardColors
import com.flytech.sudoku.viewmodel.BoardVisualEffect
import com.flytech.sudoku.viewmodel.FeedbackEvent
import com.flytech.sudoku.viewmodel.SudokuUiState
import com.flytech.sudoku.viewmodel.SudokuViewModel
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SudokuScreen(viewModel: SudokuViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val boardColors = LocalSudokuColors.current
    val localizedContext = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val feedback = rememberFeedbackController(
        soundEnabled = state.soundEnabled,
        hapticEnabled = state.hapticEnabled
    )
    var activeVisualEffect by remember { mutableStateOf<BoardVisualEffect?>(null) }
    var completedPulseDigit by remember { mutableStateOf<Int?>(null) }
    var completedPulseKey by remember { mutableLongStateOf(0L) }
    var errorFeedbackKey by remember { mutableLongStateOf(0L) }
    var errorIsGameOver by remember { mutableStateOf(false) }
    var screenShakeOffsetPx by remember { mutableFloatStateOf(0f) }
    var victoryCelebrationKey by remember { mutableLongStateOf(0L) }
    var victoryPraiseRes by remember { mutableStateOf<Int?>(null) }
    var gameOverEncourageRes by remember { mutableStateOf<Int?>(null) }
    val victoryPraiseText = victoryPraiseRes?.let { stringResource(it) }.orEmpty()
    val gameOverEncourageText = gameOverEncourageRes?.let { stringResource(it) }.orEmpty()
    val voicePicker = viewModel.voicePicker
    val latestContext by rememberUpdatedState(localizedContext)
    val latestState by rememberUpdatedState(state)
    val density = LocalDensity.current

    LaunchedEffect(viewModel, feedback) {
        viewModel.feedbackEvents.collect { event ->
            feedback.onFeedbackEvent(event)
            val current = latestState
            val ctx = latestContext
            val locale = ctx.resources.configuration.locales[0]
            when (event) {
                FeedbackEvent.WRONG -> {
                    errorIsGameOver = false
                    errorFeedbackKey++
                    val line = voicePicker.next("wrong", VoiceFeedbackCatalog.wrongPool())
                    val encourage = ctx.getString(line.textRes)
                    feedback.speakWrongEncouragement(
                        persona = current.voicePersona,
                        clipId = line.clipId,
                        text = encourage,
                        locale = locale
                    )
                }
                FeedbackEvent.GAME_OVER -> {
                    errorIsGameOver = true
                    errorFeedbackKey++
                    val line = voicePicker.next("gameover", VoiceFeedbackCatalog.gameOverPool())
                    val encourage = ctx.getString(line.textRes)
                    gameOverEncourageRes = line.textRes
                    feedback.speakFeedbackVoice(
                        persona = current.voicePersona,
                        clipId = line.clipId,
                        text = encourage,
                        locale = locale,
                        delayMs = 300L
                    )
                }
                FeedbackEvent.VICTORY -> {
                    val isPerfect = current.mistakes == 0
                    val poolKey = "victory_${current.difficulty.name}_$isPerfect"
                    val line = voicePicker.next(
                        poolKey = poolKey,
                        pool = VoiceFeedbackCatalog.victoryPool(current.difficulty, isPerfect)
                    )
                    val praise = ctx.getString(line.textRes)
                    victoryPraiseRes = line.textRes
                    victoryCelebrationKey++
                    feedback.speakFeedbackVoice(
                        persona = current.voicePersona,
                        clipId = line.clipId,
                        text = praise,
                        locale = locale,
                        delayMs = 320L
                    )
                }
                else -> Unit
            }
        }
    }
    LaunchedEffect(errorFeedbackKey) {
        if (errorFeedbackKey <= 0L) return@LaunchedEffect
        val maxAmpPx = with(density) { (if (errorIsGameOver) 10.dp else 6.dp).toPx() }
        val durationMs = if (errorIsGameOver) 520 else 360
        val cycles = if (errorIsGameOver) 5.0 else 3.5
        try {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            ) { t, _ ->
                screenShakeOffsetPx = (sin(t * 2.0 * PI * cycles) * (1f - t) * maxAmpPx).toFloat()
            }
        } finally {
            screenShakeOffsetPx = 0f
        }
    }
    LaunchedEffect(state.seed) {
        victoryCelebrationKey = 0L
        victoryPraiseRes = null
        gameOverEncourageRes = null
        feedback.stopVoice()
    }
    var prevSolved by remember { mutableStateOf(state.isSolved) }
    var prevGameOver by remember { mutableStateOf(state.isGameOver) }
    LaunchedEffect(state.isSolved, state.isGameOver) {
        if (!state.isSolved) {
            victoryCelebrationKey = 0L
            victoryPraiseRes = null
            if (prevSolved) feedback.stopVoice()
        }
        if (!state.isGameOver) {
            gameOverEncourageRes = null
            if (prevGameOver) feedback.stopVoice()
        }
        prevSolved = state.isSolved
        prevGameOver = state.isGameOver
    }
    LaunchedEffect(viewModel, localizedContext) {
        viewModel.uiMessages.collect { resId ->
            snackbarHostState.showSnackbar(localizedContext.getString(resId))
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.visualEffects.collect { effect ->
            activeVisualEffect = effect
            if (effect is BoardVisualEffect.CorrectPlacement && effect.completedDigit != null) {
                completedPulseDigit = effect.completedDigit
                completedPulseKey = effect.id
            }
        }
    }
    val dragTargetOffsetPx = with(density) { 36.dp.toPx() }
    val ghostRadiusPx = with(density) { 26.dp.toPx() }

    var activePlayHubTab by rememberSaveable { mutableStateOf<PlayHubTab?>(null) }
    var showSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showStatsDialog by rememberSaveable { mutableStateOf(false) }
    var dismissVictory by rememberSaveable(state.seed, state.isSolved) { mutableStateOf(false) }
    var victoryDialogReady by rememberSaveable(state.seed) { mutableStateOf(state.isSolved) }
    var dismissGameOver by rememberSaveable(state.seed, state.isGameOver) { mutableStateOf(false) }
    var gameOverDialogReady by rememberSaveable(state.seed, state.isGameOver) { mutableStateOf(false) }

    LaunchedEffect(state.seed, state.isSolved) {
        if (!state.isSolved) {
            victoryDialogReady = false
        } else if (!victoryDialogReady) {
            delay(1150L)
            victoryDialogReady = true
        }
    }

    LaunchedEffect(state.seed, state.isGameOver) {
        if (!state.isGameOver) {
            gameOverDialogReady = false
        } else if (!gameOverDialogReady) {
            delay(620L)
            gameOverDialogReady = true
        }
    }

    var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    var boardBoundsInWindow by remember { mutableStateOf<Rect?>(null) }
    var draggingDigit by remember { mutableStateOf<Int?>(null) }
    var dragPointerInWindow by remember { mutableStateOf(Offset.Zero) }
    var dragHoveredIndex by remember { mutableStateOf<Int?>(null) }

    fun resolveBoardCell(pointerInWindow: Offset): Int? {
        val bounds = boardBoundsInWindow ?: return null
        val n = state.size
        if (n <= 0 || bounds.width <= 0f || bounds.height <= 0f) return null
        val targetX = pointerInWindow.x
        val targetY = pointerInWindow.y - dragTargetOffsetPx
        if (targetX < bounds.left || targetX >= bounds.right || targetY < bounds.top || targetY >= bounds.bottom) {
            return null
        }
        val col = (((targetX - bounds.left) / bounds.width) * n).toInt().coerceIn(0, n - 1)
        val row = (((targetY - bounds.top) / bounds.height) * n).toInt().coerceIn(0, n - 1)
        return row * n + col
    }

    val onPadDragStart: (Int, Offset) -> Unit = { digit, pos ->
        if (!state.isSolved && !state.isGameOver && !state.isLoading && !state.isAutoFinishing) {
            viewModel.resumeIfPaused()
            draggingDigit = digit
            dragPointerInWindow = pos
            dragHoveredIndex = resolveBoardCell(pos)
            feedback.onDragStart()
        }
    }
    val onPadDragMove: (Offset) -> Unit = { pos ->
        if (draggingDigit != null) {
            dragPointerInWindow = pos
            val nextIdx = resolveBoardCell(pos)
            if (nextIdx != dragHoveredIndex) {
                dragHoveredIndex = nextIdx
                if (nextIdx != null) {
                    feedback.onDragHoverCell()
                }
            }
        }
    }
    val onPadDragEnd: () -> Unit = {
        val digit = draggingDigit
        val idx = dragHoveredIndex
        if (digit != null && idx != null) {
            viewModel.onDigitDroppedOnCell(idx, digit)
        }
        draggingDigit = null
        dragHoveredIndex = null
    }
    val onPadDragCancel: () -> Unit = {
        draggingDigit = null
        dragHoveredIndex = null
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOriginInWindow = coords.positionInWindow()
            }
    ) {
        val isLandscape = maxWidth > maxHeight * 1.12f
        val compactPortraitBar = !isLandscape && maxHeight < 700.dp

        LaunchedEffect(isLandscape) {
            draggingDigit = null
            dragHoveredIndex = null
        }

        Scaffold(
            modifier = Modifier.graphicsLayer {
                translationX = screenShakeOffsetPx
            },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (!isLandscape) {
                    TopAppBar(
                        expandedHeight = if (compactPortraitBar) {
                            52.dp
                        } else {
                            TopAppBarDefaults.TopAppBarExpandedHeight
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        title = {
                            HeaderTitleBlock(
                                state = state,
                                onResume = viewModel::resumeIfPaused,
                                compact = compactPortraitBar
                            )
                        },
                        actions = {
                            TopActionButtons(
                                isPaused = state.isPaused,
                                compact = true,
                                onTogglePause = viewModel::togglePause,
                                onOpenDaily = { activePlayHubTab = PlayHubTab.DAILY },
                                onOpenStats = { showStatsDialog = true },
                                onOpenSettings = { showSettingsDialog = true },
                                onOpenNewGame = { activePlayHubTab = PlayHubTab.FREE_PLAY }
                            )
                        }
                    )
                }
            }
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isLandscape) {
                    val hPad = if (maxWidth < 720.dp) 12.dp else 18.dp
                    val vPad = if (maxHeight < 420.dp) 6.dp else 10.dp
                    val paneGap = if (maxWidth < 720.dp) 12.dp else 20.dp
                    val innerW = (maxWidth - hPad * 2).coerceAtLeast(320.dp)
                    val innerH = (maxHeight - vPad * 2).coerceAtLeast(240.dp)
                    val compactLandscape = innerH < 430.dp
                    val maxBoardRatio = if (innerW < 680.dp) 0.50f else 0.54f
                    val boardSide = minOf(innerH, (innerW - paneGap) * maxBoardRatio).coerceAtLeast(200.dp)
                    val rightPaneWidth = (innerW - boardSide - paneGap).coerceAtLeast(240.dp)
                    val stackLandscapeHeader = rightPaneWidth < 330.dp
                    val headerH = if (stackLandscapeHeader) 78.dp else 46.dp

                    val gap = if (compactLandscape) 6.dp else 10.dp
                    val chipHeight = if (compactLandscape) 32.dp else 36.dp
                    val padRows = if (state.size <= 5) 1 else 2
                    val padRowSpacing = if (compactLandscape) 6.dp else 8.dp
                    val padButtonHeight = when {
                        innerH < 360.dp -> 40.dp
                        innerH < 430.dp -> 44.dp
                        else -> 52.dp
                    }
                    val padHintH = if (state.inputMode == InputMode.DIGIT_FIRST) 20.dp else 0.dp
                    val showOneTapBanner = state.oneTapFinishEnabled &&
                        state.autoFinishSteps.isNotEmpty() &&
                        !state.isSolved &&
                        !state.isGameOver &&
                        !state.isAutoFinishing
                    val showErrorBanner = state.errorMessage != null || state.fullBoardHasErrors
                    val extraCardsH = (if (showErrorBanner) 54.dp + gap else 0.dp) +
                        (if (showOneTapBanner) 68.dp + gap else 0.dp) +
                        (if (state.isGameOver && dismissGameOver) 72.dp + gap else 0.dp) +
                        (if (state.isSolved && dismissVictory) 68.dp + gap else 0.dp) +
                        (if (state.teachingStep != null) 230.dp + gap else 0.dp)
                    val rightEstimatedH = headerH + chipHeight + 50.dp +
                        padButtonHeight * padRows + padRowSpacing * (padRows - 1) +
                        padHintH + gap * 3 + extraCardsH
                    val rightNeedsScroll = rightEstimatedH > innerH - 8.dp || state.teachingStep != null

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = hPad, vertical = vPad),
                        horizontalArrangement = Arrangement.spacedBy(paneGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            BoardArea(
                                state = state,
                                boardSide = boardSide,
                                draggingDigit = draggingDigit,
                                dragHoveredIndex = dragHoveredIndex,
                                activeEffect = activeVisualEffect,
                                onCellClick = viewModel::onCellClicked,
                                onBoardBoundsChanged = { boardBoundsInWindow = it }
                            )
                        }

                        val rightModifier = if (rightNeedsScroll) {
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        }

                        Column(
                            modifier = rightModifier,
                            verticalArrangement = Arrangement.spacedBy(gap)
                        ) {
                            if (stackLandscapeHeader) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    HeaderTitleBlock(
                                        state = state,
                                        onResume = viewModel::resumeIfPaused,
                                        compact = true
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TopActionButtons(
                                            isPaused = state.isPaused,
                                            compact = true,
                                            onTogglePause = viewModel::togglePause,
                                            onOpenDaily = { activePlayHubTab = PlayHubTab.DAILY },
                                            onOpenStats = { showStatsDialog = true },
                                            onOpenSettings = { showSettingsDialog = true },
                                            onOpenNewGame = { activePlayHubTab = PlayHubTab.FREE_PLAY }
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                        HeaderTitleBlock(
                                            state = state,
                                            onResume = viewModel::resumeIfPaused,
                                            compact = true
                                        )
                                    }
                                    TopActionButtons(
                                        isPaused = state.isPaused,
                                        compact = rightPaneWidth < 360.dp || compactLandscape,
                                        onTogglePause = viewModel::togglePause,
                                        onOpenDaily = { activePlayHubTab = PlayHubTab.DAILY },
                                        onOpenStats = { showStatsDialog = true },
                                        onOpenSettings = { showSettingsDialog = true },
                                        onOpenNewGame = { activePlayHubTab = PlayHubTab.FREE_PLAY }
                                    )
                                }
                            }

                            QuickControlStrip(
                                state = state,
                                boardColors = boardColors,
                                chipHeight = chipHeight,
                                compact = rightPaneWidth < 320.dp,
                                onCycleHighlight = viewModel::cycleHighlightMode,
                                onToggleInputMode = viewModel::toggleInputMode
                            )

                            if (state.errorMessage != null) {
                                ErrorBanner(state.errorMessage!!)
                            } else if (state.fullBoardHasErrors) {
                                ErrorBanner(stringResource(R.string.full_board_error_banner))
                            }

                            AnimatedVisibility(visible = showOneTapBanner) {
                                OneTapFinishBanner(
                                    remainingCells = state.autoFinishSteps.size,
                                    onFinish = viewModel::triggerOneTapFinish
                                )
                            }

                            AnimatedVisibility(visible = state.isGameOver && dismissGameOver) {
                                GameOverBanner(
                                    onRestart = {
                                        feedback.stopVoice()
                                        viewModel.restartCurrentPuzzle()
                                    },
                                    onContinuePractice = viewModel::continueInPracticeMode
                                )
                            }

                            AnimatedVisibility(visible = state.isSolved && dismissVictory) {
                                SolvedBanner(
                                    state = state,
                                    onNextPuzzle = viewModel::startNextPuzzle
                                )
                            }

                            AnimatedVisibility(visible = state.teachingStep != null) {
                                state.teachingStep?.let { step ->
                                    TeachingOverlayCard(
                                        step = step,
                                        gridSize = state.size,
                                        regions = state.regions,
                                        enabled = state.canUseTeaching,
                                        onReveal = viewModel::revealOneCell,
                                        onApply = viewModel::applyTeachingStep,
                                        onDismiss = viewModel::dismissTeachingStep
                                    )
                                }
                            }

                            if (!rightNeedsScroll) {
                                Spacer(modifier = Modifier.weight(1f))
                            }

                            ActionToolbar(
                                state = state,
                                compact = compactLandscape || rightPaneWidth < 310.dp,
                                onUndo = viewModel::onUndoClicked,
                                onRedo = viewModel::onRedoClicked,
                                onErase = viewModel::onEraseClicked,
                                onToggleNotes = viewModel::toggleNotesMode,
                                onToggleAutoNotes = viewModel::toggleAutoNotes,
                                onRecomputeAutoNotes = viewModel::recomputeAutoNotes,
                                onTeach = viewModel::requestOptimalTeachingStep
                            )

                            NumberPad(
                                size = state.size,
                                remainingCounts = state.remainingCounts,
                                lockedDigit = state.lockedDigit,
                                inputMode = state.inputMode,
                                isNotesMode = state.isNotesMode,
                                onDigitClick = viewModel::onDigitClicked,
                                dragEnabled = !state.isSolved && !state.isGameOver && !state.isLoading && !state.isAutoFinishing,
                                buttonHeight = padButtonHeight,
                                rowSpacing = padRowSpacing,
                                completedPulseDigit = completedPulseDigit,
                                completedPulseKey = completedPulseKey,
                                onDragStart = onPadDragStart,
                                onDragMove = onPadDragMove,
                                onDragEnd = onPadDragEnd,
                                onDragCancel = onPadDragCancel
                            )
                        }
                    }
                } else {
                    val hPad = if (maxWidth < 360.dp) 12.dp else 16.dp
                    val availW = (maxWidth - hPad * 2).coerceAtLeast(200.dp)
                    val availH = maxHeight
                    val compactPortrait = availH < 640.dp
                    val vPad = if (compactPortrait) 4.dp else 8.dp
                    val gap = if (compactPortrait) 6.dp else 10.dp
                    val chipHeight = if (compactPortrait) 34.dp else 38.dp
                    val padRows = if (state.size <= 5) 1 else 2
                    val padRowSpacing = if (compactPortrait) 6.dp else 8.dp
                    val padButtonHeight = when {
                        availH < 600.dp -> 44.dp
                        availH < 700.dp -> 50.dp
                        else -> 56.dp
                    }
                    val padHintH = if (state.inputMode == InputMode.DIGIT_FIRST) 22.dp else 0.dp
                    val padTotalH = padButtonHeight * padRows +
                        padRowSpacing * (padRows - 1) + padHintH
                    val toolbarH = if (compactPortrait) 48.dp else 54.dp
                    val showOneTapBanner = state.oneTapFinishEnabled &&
                        state.autoFinishSteps.isNotEmpty() &&
                        !state.isSolved &&
                        !state.isGameOver &&
                        !state.isAutoFinishing
                    val showErrorBanner = state.errorMessage != null || state.fullBoardHasErrors
                    val extraH = (if (showErrorBanner) 56.dp + gap else 0.dp) +
                        (if (showOneTapBanner) 72.dp + gap else 0.dp) +
                        (if (state.isGameOver && dismissGameOver) 72.dp + gap else 0.dp) +
                        (if (state.isSolved && dismissVictory) 72.dp + gap else 0.dp) +
                        (if (state.teachingStep != null) 230.dp + gap else 0.dp)
                    val reservedH = vPad * 2 + chipHeight + toolbarH + padTotalH + gap * 3 + extraH
                    val minBoardSide = minOf(availW, 220.dp)
                    val maxBoardByHeight = (availH - reservedH).coerceAtLeast(minBoardSide)
                    val boardSide = minOf(availW, 480.dp, maxBoardByHeight)
                    val needsScroll = (availH - reservedH) < minBoardSide

                    val portraitModifier = if (needsScroll) {
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = hPad, vertical = vPad)
                    } else {
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = hPad, vertical = vPad)
                    }

                    Column(
                        modifier = portraitModifier,
                        verticalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        QuickControlStrip(
                            state = state,
                            boardColors = boardColors,
                            chipHeight = chipHeight,
                            onCycleHighlight = viewModel::cycleHighlightMode,
                            onToggleInputMode = viewModel::toggleInputMode
                        )

                        if (state.errorMessage != null) {
                            ErrorBanner(state.errorMessage!!)
                        } else if (state.fullBoardHasErrors) {
                            ErrorBanner(stringResource(R.string.full_board_error_banner))
                        }

                        if (!needsScroll) {
                            Spacer(modifier = Modifier.weight(0.35f))
                        }

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            BoardArea(
                                state = state,
                                boardSide = boardSide,
                                draggingDigit = draggingDigit,
                                dragHoveredIndex = dragHoveredIndex,
                                activeEffect = activeVisualEffect,
                                onCellClick = viewModel::onCellClicked,
                                onBoardBoundsChanged = { boardBoundsInWindow = it }
                            )
                        }

                        AnimatedVisibility(visible = showOneTapBanner) {
                            OneTapFinishBanner(
                                remainingCells = state.autoFinishSteps.size,
                                onFinish = viewModel::triggerOneTapFinish
                            )
                        }

                        AnimatedVisibility(visible = state.isGameOver && dismissGameOver) {
                            GameOverBanner(
                                onRestart = {
                                    feedback.stopVoice()
                                    viewModel.restartCurrentPuzzle()
                                },
                                onContinuePractice = viewModel::continueInPracticeMode
                            )
                        }

                        AnimatedVisibility(visible = state.isSolved && dismissVictory) {
                            SolvedBanner(
                                state = state,
                                onNextPuzzle = viewModel::startNextPuzzle
                            )
                        }

                        AnimatedVisibility(visible = state.teachingStep != null) {
                            state.teachingStep?.let { step ->
                                TeachingOverlayCard(
                                    step = step,
                                    gridSize = state.size,
                                    regions = state.regions,
                                    enabled = state.canUseTeaching,
                                    onReveal = viewModel::revealOneCell,
                                    onApply = viewModel::applyTeachingStep,
                                    onDismiss = viewModel::dismissTeachingStep
                                )
                            }
                        }

                        if (!needsScroll) {
                            Spacer(modifier = Modifier.weight(0.65f))
                        }

                        ActionToolbar(
                            state = state,
                            compact = compactPortrait,
                            onUndo = viewModel::onUndoClicked,
                            onRedo = viewModel::onRedoClicked,
                            onErase = viewModel::onEraseClicked,
                            onToggleNotes = viewModel::toggleNotesMode,
                            onToggleAutoNotes = viewModel::toggleAutoNotes,
                            onRecomputeAutoNotes = viewModel::recomputeAutoNotes,
                            onTeach = viewModel::requestOptimalTeachingStep
                        )

                        NumberPad(
                            size = state.size,
                            remainingCounts = state.remainingCounts,
                            lockedDigit = state.lockedDigit,
                            inputMode = state.inputMode,
                            isNotesMode = state.isNotesMode,
                            onDigitClick = viewModel::onDigitClicked,
                            dragEnabled = !state.isSolved && !state.isGameOver && !state.isLoading && !state.isAutoFinishing,
                            buttonHeight = padButtonHeight,
                            rowSpacing = padRowSpacing,
                            completedPulseDigit = completedPulseDigit,
                            completedPulseKey = completedPulseKey,
                            onDragStart = onPadDragStart,
                            onDragMove = onPadDragMove,
                            onDragEnd = onPadDragEnd,
                            onDragCancel = onPadDragCancel
                        )
                    }
                }
            }
        }

        // Floating drag ghost rendered above the finger
        val activeDragDigit = draggingDigit
        if (activeDragDigit != null) {
            val ghostX = (dragPointerInWindow.x - rootOriginInWindow.x - ghostRadiusPx).roundToInt()
            val ghostY = (dragPointerInWindow.y - rootOriginInWindow.y - dragTargetOffsetPx - ghostRadiusPx).roundToInt()
            Surface(
                modifier = Modifier
                    .offset { IntOffset(ghostX, ghostY) }
                    .size(52.dp),
                shape = CircleShape,
                color = if (state.isNotesMode) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
                shadowElevation = 8.dp,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = activeDragDigit.toString(),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isNotesMode) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    )
                }
            }
        }

        ScreenErrorOverlay(
            triggerKey = errorFeedbackKey,
            isGameOver = errorIsGameOver
        )

        VictoryCelebrationOverlay(
            celebrationKey = victoryCelebrationKey,
            praiseText = victoryPraiseText,
            isPerfect = state.mistakes == 0
        )
    }

    val initialTab = activePlayHubTab
    if (initialTab != null) {
        PlayHubDialog(
            initialTab = initialTab,
            currentSize = state.size,
            currentDifficulty = state.difficulty,
            difficultyCounts = state.difficultyCounts,
            currentGameMode = state.preferredFreePlayMode,
            completedDates = state.stats.completedDailyDates,
            onQuickNext = viewModel::startNextPuzzle,
            onRestart = {
                feedback.stopVoice()
                viewModel.restartCurrentPuzzle()
            },
            onStartFreeGame = { sz, diff, mode ->
                viewModel.startNewGame(sz, diff, gameMode = mode)
            },
            onStartDailyDate = { y, m, d ->
                viewModel.startDailyChallenge(y, m, d)
            },
            onDismiss = { activePlayHubTab = null }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            themeMode = state.themeMode,
            language = state.language,
            gameMode = state.gameMode,
            autoCheckMistakes = state.autoCheckMistakes,
            oneTapFinishEnabled = state.oneTapFinishEnabled,
            soundEnabled = state.soundEnabled,
            hapticEnabled = state.hapticEnabled,
            voicePersona = state.voicePersona,
            highlightMode = state.highlightMode,
            engineVersion = state.engineVersion,
            onThemeChange = viewModel::setThemeMode,
            onLanguageChange = viewModel::setLanguage,
            onAutoCheckChange = viewModel::toggleAutoCheckMistakes,
            onOneTapFinishChange = viewModel::toggleOneTapFinish,
            onSoundChange = viewModel::toggleSoundEnabled,
            onHapticChange = viewModel::toggleHapticEnabled,
            onVoicePersonaChange = { persona ->
                viewModel.setVoicePersona(persona)
                val line = voicePicker.next(
                    poolKey = "preview_${persona.name}",
                    pool = VoiceFeedbackCatalog.previewPool()
                )
                feedback.previewVoicePersona(
                    persona = persona,
                    clipId = line.clipId,
                    locale = localizedContext.resources.configuration.locales[0],
                    fallbackText = localizedContext.getString(line.textRes)
                )
            },
            onHighlightModeChange = viewModel::setHighlightMode,
            onDismiss = {
                feedback.stopVoice()
                showSettingsDialog = false
            }
        )
    }

    if (showStatsDialog) {
        StatsDialog(
            stats = state.stats,
            onDismiss = { showStatsDialog = false }
        )
    }

    if (state.isGameOver && gameOverDialogReady && !dismissGameOver) {
        GameOverDialog(
            elapsedSeconds = state.elapsedSeconds,
            mistakes = state.mistakes,
            maxMistakes = state.maxMistakes ?: SudokuViewModel.CHALLENGE_MAX_MISTAKES,
            isDaily = state.isDaily,
            encourageText = gameOverEncourageText,
            onRestart = {
                dismissGameOver = true
                feedback.stopVoice()
                viewModel.restartCurrentPuzzle()
            },
            onContinuePractice = {
                dismissGameOver = true
                viewModel.continueInPracticeMode()
            },
            onDismiss = { dismissGameOver = true }
        )
    }

    if (state.isSolved && victoryDialogReady && !dismissVictory) {
        VictoryDialog(
            size = state.size,
            difficulty = state.difficulty,
            elapsedSeconds = state.elapsedSeconds,
            mistakes = state.mistakes,
            hintsUsed = state.hintsUsed,
            praiseText = victoryPraiseText,
            onNextPuzzle = {
                dismissVictory = true
                viewModel.startNextPuzzle()
            },
            onChangeMode = {
                dismissVictory = true
                activePlayHubTab = PlayHubTab.FREE_PLAY
            },
            onDismiss = { dismissVictory = true }
        )
    }
}

@Composable
private fun HeaderTitleBlock(
    state: SudokuUiState,
    onResume: () -> Unit,
    compact: Boolean
) {
    var prevMistakes by remember { mutableIntStateOf(state.mistakes) }
    var mistakeFlashing by remember { mutableStateOf(false) }
    val mistakeScale = remember { Animatable(1f) }
    LaunchedEffect(state.mistakes) {
        if (state.mistakes > prevMistakes) {
            mistakeFlashing = true
            mistakeScale.snapTo(1f)
            mistakeScale.animateTo(1.08f, animationSpec = tween(durationMillis = 120))
            mistakeScale.animateTo(1f, animationSpec = tween(durationMillis = 200))
            delay(100L)
            mistakeFlashing = false
        }
        prevMistakes = state.mistakes
    }
    val statusColor by animateColorAsState(
        targetValue = when {
            mistakeFlashing -> MaterialTheme.colorScheme.error
            state.isPaused -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 180),
        label = "headerStatusColor"
    )

    BoxWithConstraints {
        val useShortPaused = maxWidth < 210.dp
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(
                        R.string.title_size_diff,
                        state.size,
                        stringResource(state.difficulty.labelRes)
                    ),
                    style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.isJigsaw) {
                    Spacer(modifier = Modifier.width(6.dp))
                    SmallBadge(stringResource(R.string.badge_jigsaw))
                }
                if (state.isDaily) {
                    Spacer(modifier = Modifier.width(6.dp))
                    SmallBadge(stringResource(R.string.badge_daily))
                } else if (state.gameMode == GameMode.CHALLENGE) {
                    Spacer(modifier = Modifier.width(6.dp))
                    SmallBadge(stringResource(R.string.badge_challenge))
                }
            }
            Text(
                text = buildString {
                    val limit = state.maxMistakes
                    if (limit != null) {
                        append(
                            stringResource(
                                R.string.status_timer_mistakes_limit,
                                formatDuration(state.elapsedSeconds),
                                state.mistakes,
                                limit
                            )
                        )
                    } else {
                        append(
                            stringResource(
                                R.string.status_timer_mistakes,
                                formatDuration(state.elapsedSeconds),
                                state.mistakes
                            )
                        )
                    }
                    if (state.isPaused) {
                        append(
                            stringResource(
                                if (useShortPaused) R.string.status_paused_suffix
                                else R.string.paused_tap_resume_hint
                            )
                        )
                    }
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = statusColor,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = mistakeScale.value
                        scaleY = mistakeScale.value
                    }
                    .then(
                        if (state.isPaused) {
                            Modifier.clickable { onResume() }
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}

@Composable
private fun TopActionButtons(
    isPaused: Boolean,
    compact: Boolean,
    onTogglePause: () -> Unit,
    onOpenDaily: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNewGame: () -> Unit
) {
    val btnModifier = if (compact) Modifier.size(36.dp) else Modifier.size(40.dp)
    val iconModifier = if (compact) Modifier.size(20.dp) else Modifier.size(22.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 0.dp)
    ) {
        IconButton(onClick = onTogglePause, modifier = btnModifier) {
            Icon(
                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = stringResource(R.string.cd_pause_resume),
                modifier = iconModifier
            )
        }
        IconButton(onClick = onOpenDaily, modifier = btnModifier) {
            Icon(
                Icons.Rounded.CalendarMonth,
                contentDescription = stringResource(R.string.cd_daily_calendar),
                modifier = iconModifier
            )
        }
        IconButton(onClick = onOpenStats, modifier = btnModifier) {
            Icon(
                Icons.Rounded.BarChart,
                contentDescription = stringResource(R.string.cd_stats),
                modifier = iconModifier
            )
        }
        IconButton(onClick = onOpenSettings, modifier = btnModifier) {
            Icon(
                Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_settings),
                modifier = iconModifier
            )
        }
        FilledTonalIconButton(onClick = onOpenNewGame, modifier = btnModifier) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_new_game),
                modifier = iconModifier
            )
        }
    }
}

@Composable
private fun QuickControlStrip(
    state: SudokuUiState,
    boardColors: SudokuBoardColors,
    chipHeight: Dp,
    compact: Boolean = false,
    onCycleHighlight: () -> Unit,
    onToggleInputMode: () -> Unit
) {
    val dotSize = if (compact) 6.dp else 8.dp
    val dotGap = if (compact) 4.dp else 6.dp
    val chipPadH = if (compact) 6.dp else 8.dp
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val assistActive = state.highlightMode != HighlightMode.OFF
        QuickControlChip(
            modifier = Modifier.weight(1f),
            height = chipHeight,
            horizontalPadding = chipPadH,
            active = assistActive,
            onClick = onCycleHighlight
        ) {
            when (state.highlightMode) {
                HighlightMode.THREE_COLOR -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ColorDot(boardColors.rowAssistAccent, dotSize)
                        ColorDot(boardColors.colAssistAccent, dotSize)
                        ColorDot(boardColors.boxAssistAccent, dotSize)
                    }
                }
                HighlightMode.MIXED -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ColorDot(boardColors.rowAssistAccent, dotSize)
                        ColorDot(boardColors.colAssistAccent, dotSize)
                        ColorDot(boardColors.boxAssistAccent, dotSize)
                        ColorDot(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), dotSize)
                    }
                }
                HighlightMode.GRAY_BLOCK -> {
                    ColorDot(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f), dotSize)
                }
                HighlightMode.OFF -> {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(if (compact) 14.dp else 16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(dotGap))
            Text(
                text = stringResource(
                    R.string.assist_chip_label,
                    stringResource(state.highlightMode.labelRes)
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (assistActive) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }

        val digitFirst = state.inputMode == InputMode.DIGIT_FIRST
        QuickControlChip(
            modifier = Modifier.weight(1f),
            height = chipHeight,
            horizontalPadding = chipPadH,
            active = digitFirst,
            onClick = onToggleInputMode
        ) {
            Icon(
                imageVector = Icons.Rounded.TouchApp,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 14.dp else 16.dp),
                tint = if (digitFirst) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Spacer(modifier = Modifier.width(dotGap))
            Text(
                text = stringResource(
                    R.string.input_chip_label,
                    stringResource(state.inputMode.labelRes)
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (digitFirst) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun BoardArea(
    state: SudokuUiState,
    boardSide: Dp,
    draggingDigit: Int?,
    dragHoveredIndex: Int?,
    activeEffect: BoardVisualEffect?,
    onCellClick: (Int) -> Unit,
    onBoardBoundsChanged: (Rect) -> Unit
) {
    if (state.isLoading) {
        Box(
            modifier = Modifier.size(boardSide),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.loading_puzzle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        SudokuBoard(
            state = state,
            onCellClick = onCellClick,
            draggingDigit = draggingDigit,
            dragHoveredIndex = dragHoveredIndex,
            activeEffect = activeEffect,
            modifier = Modifier
                .size(boardSide)
                .onGloballyPositioned { coords ->
                    onBoardBoundsChanged(coords.boundsInWindow())
                }
        )
    }
}

@Composable
private fun ActionToolbar(
    state: SudokuUiState,
    compact: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onErase: () -> Unit,
    onToggleNotes: () -> Unit,
    onToggleAutoNotes: () -> Unit,
    onRecomputeAutoNotes: () -> Unit,
    onTeach: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)
    ) {
        ToolActionButton(
            icon = Icons.AutoMirrored.Rounded.Undo,
            label = stringResource(R.string.action_undo),
            enabled = state.canUndo,
            compact = compact,
            modifier = Modifier.weight(1f),
            onClick = onUndo
        )
        ToolActionButton(
            icon = Icons.AutoMirrored.Rounded.Redo,
            label = stringResource(R.string.action_redo),
            enabled = state.canRedo,
            compact = compact,
            modifier = Modifier.weight(1f),
            onClick = onRedo
        )
        ToolActionButton(
            icon = Icons.AutoMirrored.Rounded.Backspace,
            label = stringResource(R.string.action_erase),
            compact = compact,
            modifier = Modifier.weight(1f),
            onClick = onErase
        )
        ToolActionButton(
            icon = Icons.Rounded.EditNote,
            label = stringResource(R.string.action_notes),
            highlighted = state.isNotesMode,
            compact = compact,
            modifier = Modifier.weight(1f),
            onClick = onToggleNotes
        )
        ToolActionButton(
            icon = Icons.Rounded.GridOn,
            label = stringResource(R.string.action_auto_notes),
            highlighted = state.notesVisible && state.notes.any { it != 0 },
            compact = compact,
            modifier = Modifier.weight(1f),
            onClick = onToggleAutoNotes,
            onLongClick = onRecomputeAutoNotes
        )
        ToolActionButton(
            icon = Icons.Rounded.AutoAwesome,
            label = stringResource(R.string.action_teach),
            highlighted = state.teachingStep != null,
            compact = compact,
            modifier = Modifier.weight(1f),
            onClick = onTeach
        )
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(10.dp)
        )
    }
}

@Composable
private fun GameOverBanner(
    onRestart: () -> Unit,
    onContinuePractice: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = stringResource(R.string.game_over_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.game_over_banner_desc),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onContinuePractice,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.mode_practice),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onRestart,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_restart_puzzle),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun OneTapFinishBanner(
    remainingCells: Int,
    onFinish: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = stringResource(R.string.one_tap_finish_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.one_tap_finish_desc, remainingCells),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onFinish,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.action_one_tap_finish),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SolvedBanner(
    state: SudokuUiState,
    onNextPuzzle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.solved_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(
                        R.string.quick_next_desc,
                        state.size,
                        stringResource(state.difficulty.labelRes)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
            Button(
                onClick = onNextPuzzle,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(stringResource(R.string.action_next_puzzle))
            }
        }
    }
}

@Composable
private fun SmallBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ColorDot(color: Color, size: Dp = 8.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun QuickControlChip(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 38.dp,
    horizontalPadding: Dp = 8.dp,
    content: @Composable () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "chipContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(durationMillis = 180),
        label = "chipBorder"
    )

    Surface(
        modifier = modifier.height(height),
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(width = 1.dp, color = borderColor),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolActionButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val tint by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
            highlighted -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 180),
        label = "toolTint"
    )
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 180),
        label = "toolBg"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = if (compact) 2.dp else 4.dp, vertical = if (compact) 4.dp else 6.dp)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(if (compact) 20.dp else 22.dp)
            )
            if (highlighted) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = if (compact) 10.sp else 11.sp,
            lineHeight = if (compact) 12.sp else 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = tint,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal
        )
    }
}
