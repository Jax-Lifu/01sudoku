package com.flytech.sudoku.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.flytech.sudoku.R
import com.flytech.sudoku.data.GameStorage
import com.flytech.sudoku.model.AppLanguage
import com.flytech.sudoku.model.AppThemeMode
import com.flytech.sudoku.model.AutoFinishStep
import com.flytech.sudoku.model.BoardStateRequest
import com.flytech.sudoku.model.DifficultyLevel
import com.flytech.sudoku.model.GameMode
import com.flytech.sudoku.model.GamePayload
import com.flytech.sudoku.model.GameStats
import com.flytech.sudoku.model.HighlightMode
import com.flytech.sudoku.model.InputMode
import com.flytech.sudoku.model.SavedBoardSnapshot
import com.flytech.sudoku.model.SavedGameState
import com.flytech.sudoku.model.SudokuRules
import com.flytech.sudoku.model.TeachingAction
import com.flytech.sudoku.model.TeachingStep
import com.flytech.sudoku.model.UserPreferences
import com.flytech.sudoku.model.VoicePersona
import com.flytech.sudoku.nativebridge.SudokuNativeBridge
import com.flytech.sudoku.ui.NonRepeatingVoicePicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

data class BoardSnapshot(
    val values: List<Int>,
    val notes: List<Int>
)

enum class FeedbackEvent {
    CORRECT,
    UNIT_COMPLETE,
    WRONG,
    GAME_OVER,
    NOTE,
    REJECTED,
    VICTORY
}

sealed interface BoardVisualEffect {
    val id: Long

    data class CorrectPlacement(
        override val id: Long,
        val cellIndex: Int,
        val completedRow: Int? = null,
        val completedCol: Int? = null,
        val completedRegion: Int? = null,
        val completedDigit: Int? = null
    ) : BoardVisualEffect

    data class WrongPlacement(
        override val id: Long,
        val cellIndex: Int
    ) : BoardVisualEffect

    data class RejectedAction(
        override val id: Long,
        val cellIndex: Int?
    ) : BoardVisualEffect

    data class PuzzleSolved(
        override val id: Long,
        val originCellIndex: Int
    ) : BoardVisualEffect
}

data class SudokuUiState(
    val size: Int = 9,
    val difficulty: DifficultyLevel = DifficultyLevel.BEGINNER,
    val seed: Long = 0L,
    val isJigsaw: Boolean = false,
    val isDaily: Boolean = false,
    val dailyDateKey: String? = null,
    val rating: Int = 0,
    val regions: List<Int> = emptyList(),
    val givens: List<Int> = emptyList(),
    val values: List<Int> = emptyList(),
    val notes: List<Int> = emptyList(),
    val solution: List<Int> = emptyList(),
    val selectedIndex: Int? = null,
    val lockedDigit: Int? = null,
    val inputMode: InputMode = InputMode.CELL_FIRST,
    val isNotesMode: Boolean = false,
    val notesVisible: Boolean = true,
    val highlightMode: HighlightMode = HighlightMode.THREE_COLOR,
    val gameMode: GameMode = GameMode.PRACTICE,
    val preferredFreePlayMode: GameMode = GameMode.PRACTICE,
    val autoCheckMistakes: Boolean = true,
    val oneTapFinishEnabled: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val voicePersona: VoicePersona = VoicePersona.DOUBAO_CANCAN,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val remainingCounts: List<Int> = emptyList(),
    val conflictIndices: Set<Int> = emptySet(),
    val wrongIndices: Set<Int> = emptySet(),
    val teachingStep: TeachingStep? = null,
    val autoFinishSteps: List<AutoFinishStep> = emptyList(),
    val isAutoFinishing: Boolean = false,
    val hintsUsed: Int = 0,
    val hintedBoards: Set<String> = emptySet(),
    val fullBoardHasErrors: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val hasStarted: Boolean = false,
    val isPaused: Boolean = false,
    val mistakes: Int = 0,
    val isSolved: Boolean = false,
    val isGameOver: Boolean = false,
    val isLoading: Boolean = true,
    val engineVersion: String = "",
    val difficultyCounts: List<Int> = emptyList(),
    val errorMessage: String? = null,
    val stats: GameStats = GameStats()
) {
    val maxMistakes: Int?
        get() = if (gameMode == GameMode.CHALLENGE) SudokuViewModel.CHALLENGE_MAX_MISTAKES else null

    val focusDigit: Int?
        get() = when (inputMode) {
            InputMode.DIGIT_FIRST -> lockedDigit
            InputMode.CELL_FIRST -> selectedIndex?.let(values::getOrNull)?.takeIf { it != 0 } ?: lockedDigit
        }

    val effectiveAutoCheck: Boolean
        get() = autoCheckMistakes || gameMode == GameMode.CHALLENGE

    val canUseTeaching: Boolean
        get() = !isPaused && !isSolved && !isGameOver && !isLoading && !isAutoFinishing

    fun boardRequest(includeSolution: Boolean = effectiveAutoCheck) =
        BoardStateRequest(size, regions, values, notes, if (includeSolution) solution else emptyList())

    fun showTeachingStep(step: TeachingStep): SudokuUiState {
        val counts = step.action !is TeachingAction.AlreadySolved && step.action !is TeachingAction.NoLogicalStep
        val key = if (counts) values.joinToString("") + "/" + notes.joinToString(",") else null
        val firstDisplay = key != null && key !in hintedBoards
        return copy(
            teachingStep = step,
            selectedIndex = step.primaryCells.firstOrNull() ?: selectedIndex,
            hintsUsed = hintsUsed + if (firstDisplay) 1 else 0,
            hintedBoards = if (key != null && firstDisplay) hintedBoards + key else hintedBoards
        )
    }
}

class SudokuViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val CHALLENGE_MAX_MISTAKES = SudokuRules.CHALLENGE_MAX_MISTAKES
        const val DAILY_SIZE = SudokuRules.DAILY_SIZE
        const val WRONG_AUTO_CLEAR_DELAY_MS = 1000L
    }

    private val storage = GameStorage(application.applicationContext)
    private val _uiState = MutableStateFlow(SudokuUiState())
    val uiState: StateFlow<SudokuUiState> = _uiState.asStateFlow()
    private val _feedbackEvents = MutableSharedFlow<FeedbackEvent>(extraBufferCapacity = 16)
    val feedbackEvents: SharedFlow<FeedbackEvent> = _feedbackEvents.asSharedFlow()
    private val _visualEffects = MutableSharedFlow<BoardVisualEffect>(extraBufferCapacity = 16)
    val visualEffects: SharedFlow<BoardVisualEffect> = _visualEffects.asSharedFlow()
    private val _uiMessages = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    val uiMessages: SharedFlow<Int> = _uiMessages.asSharedFlow()
    private var effectSeq = 0L

    private fun nextEffectId(): Long = ++effectSeq

    private data class PendingWrongClear(
        val seed: Long,
        val wrongValue: Int,
        val prevNotesMask: Int,
        val job: Job
    )

    val voicePicker = NonRepeatingVoicePicker()

    private val undoStack = ArrayDeque<BoardSnapshot>()
    private val redoStack = ArrayDeque<BoardSnapshot>()
    private var isAppForeground = true
    private var timerJob: Job? = null
    private var validationJob: Job? = null
    private var autoFinishJob: Job? = null
    private var teachingJob: Job? = null
    private var newGameJob: Job? = null
    private val wrongAutoClearJobs = mutableMapOf<Int, PendingWrongClear>()

    private fun cancelWrongAutoClear(cellIndex: Int? = null) {
        if (cellIndex != null) {
            wrongAutoClearJobs.remove(cellIndex)?.job?.cancel()
        } else {
            wrongAutoClearJobs.values.forEach { it.job.cancel() }
            wrongAutoClearJobs.clear()
        }
    }

    private fun flushPendingWrongClears() {
        if (wrongAutoClearJobs.isEmpty()) return
        val pending = wrongAutoClearJobs.entries.map { it.key to it.value }
        cancelWrongAutoClear()
        val latest = _uiState.value
        if (!latest.effectiveAutoCheck || latest.isSolved || latest.isGameOver || latest.isAutoFinishing) return
        val clearedValues = latest.values.toMutableList()
        val clearedNotes = latest.notes.toMutableList()
        var changed = false
        for ((idx, item) in pending) {
            if (latest.seed == item.seed && clearedValues.getOrNull(idx) == item.wrongValue) {
                clearedValues[idx] = 0
                clearedNotes[idx] = item.prevNotesMask
                changed = true
            }
        }
        if (!changed) return
        if (pending.size == 1 && undoStack.lastOrNull() == BoardSnapshot(clearedValues, clearedNotes)) {
            undoStack.removeLast()
        }
        updateBoardState(
            newValues = clearedValues,
            newNotes = clearedNotes,
            incrementMistake = false,
            keepStacks = true
        )
    }

    init {
        val prefs = storage.loadPreferences()
        val stats = storage.loadStats()
        val theme = runCatching { AppThemeMode.valueOf(prefs.themeModeName) }.getOrDefault(AppThemeMode.LIGHT)
        val inputMode = runCatching { InputMode.valueOf(prefs.inputModeName) }.getOrDefault(InputMode.CELL_FIRST)
        val highlightMode = runCatching { HighlightMode.valueOf(prefs.highlightModeName) }
            .getOrDefault(HighlightMode.THREE_COLOR)
        val language = runCatching { AppLanguage.valueOf(prefs.languageName) }
            .getOrDefault(AppLanguage.SYSTEM)
        val preferredMode = runCatching { GameMode.valueOf(prefs.gameModeName) }
            .getOrDefault(GameMode.PRACTICE)
        val voicePersona = runCatching { VoicePersona.valueOf(prefs.voicePersonaName) }
            .getOrDefault(VoicePersona.DOUBAO_CANCAN)
        _uiState.update {
            it.copy(
                highlightMode = highlightMode,
                gameMode = preferredMode,
                preferredFreePlayMode = preferredMode,
                autoCheckMistakes = prefs.autoCheckMistakes,
                oneTapFinishEnabled = prefs.oneTapFinishEnabled,
                soundEnabled = prefs.soundEnabled,
                hapticEnabled = prefs.hapticEnabled,
                voicePersona = voicePersona,
                themeMode = theme,
                language = language,
                inputMode = inputMode,
                stats = stats
            )
        }

        viewModelScope.launch {
            val metadata = withContext(Dispatchers.Default) {
                runCatching { SudokuNativeBridge.getEngineVersion() to SudokuNativeBridge.difficultyCounts() }
            }
            metadata.onSuccess { (version, counts) ->
                _uiState.update { it.copy(engineVersion = version, difficultyCounts = counts) }
            }
            val saved = storage.loadGame()
            if (saved != null && saved.values.size == saved.size * saved.size) {
                restoreSavedGame(saved)
            } else {
                startNewGame(size = 9, difficulty = DifficultyLevel.BEGINNER)
            }
        }
    }

    private fun restoreSavedGame(saved: SavedGameState) {
        cancelWrongAutoClear()
        autoFinishJob?.cancel()
        undoStack.clear()
        redoStack.clear()
        val expectedLen = saved.size * saved.size
        for (snap in saved.undoHistory) {
            if (snap.values.size == expectedLen && snap.notes.size == expectedLen) {
                undoStack.addLast(BoardSnapshot(snap.values, snap.notes))
            }
        }
        teachingJob?.cancel()
        val remaining = computeRemainingLocal(saved.size, saved.values)
        val autoFinish = if (_uiState.value.oneTapFinishEnabled) {
            SudokuRules.computeFullHouseCascade(saved.size, saved.regions, saved.givens, saved.values)
        } else {
            emptyList()
        }
        val resumeFinish = saved.autoFinishInProgress && autoFinish.isNotEmpty()
        val restoredGameMode = runCatching { GameMode.valueOf(saved.gameModeName) }
            .getOrDefault(_uiState.value.gameMode)
        _uiState.update {
            it.copy(
                size = saved.size,
                difficulty = DifficultyLevel.fromCode(saved.difficultyCode),
                seed = saved.seed,
                isJigsaw = saved.isJigsaw,
                isDaily = saved.isDaily,
                dailyDateKey = saved.dailyDateKey,
                rating = saved.rating,
                regions = saved.regions,
                givens = saved.givens,
                values = saved.values,
                notes = saved.notes,
                solution = saved.solution,
                remainingCounts = remaining,
                elapsedSeconds = saved.elapsedSeconds,
                hasStarted = saved.hasStarted,
                mistakes = saved.mistakes,
                hintsUsed = saved.hintsUsed,
                hintedBoards = saved.hintedBoards,
                gameMode = restoredGameMode,
                autoFinishSteps = autoFinish,
                isAutoFinishing = resumeFinish,
                fullBoardHasErrors = false,
                isSolved = false,
                isGameOver = false,
                isPaused = !isAppForeground || resumeFinish,
                isLoading = false,
                notesVisible = true,
                selectedIndex = null,
                teachingStep = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                errorMessage = null
            )
        }
        refreshBoardValidation()
        if (_uiState.value.isAutoFinishing) runAutoFinish(_uiState.value)
        startTimer()
    }

    fun startNewGame(
        size: Int,
        difficulty: DifficultyLevel,
        seed: Long = 0L,
        isDaily: Boolean = false,
        dailyDateKey: String? = null,
        gameMode: GameMode = _uiState.value.preferredFreePlayMode
    ) {
        if (!SudokuNativeBridge.isAvailable()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = SudokuNativeBridge.getLoadError()
                )
            }
            return
        }
        timerJob?.cancel()
        validationJob?.cancel()
        autoFinishJob?.cancel()
        teachingJob?.cancel()
        cancelWrongAutoClear()
        _uiState.update {
            it.copy(
                isLoading = true,
                isPaused = !isAppForeground,
                errorMessage = null,
                teachingStep = null,
                autoFinishSteps = emptyList(),
                isAutoFinishing = false,
                fullBoardHasErrors = false
            )
        }

        newGameJob?.cancel()
        newGameJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching { SudokuNativeBridge.newGame(size, difficulty.code, seed) }
            }
            result.onSuccess { payload ->
                applyNewPayload(payload, isDaily, dailyDateKey, gameMode)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "生成数独失败"
                    )
                }
            }
        }
    }

    fun startNextPuzzle() {
        val state = _uiState.value
        val nextMode = if (state.isDaily) state.preferredFreePlayMode else state.gameMode
        startNewGame(size = state.size, difficulty = state.difficulty, gameMode = nextMode)
    }

    private fun statsAfterLeaving(state: SudokuUiState): GameStats =
        if (state.hasStarted && !state.isSolved && !state.isGameOver) storage.resetStreak() else state.stats

    fun restartCurrentPuzzle() {
        val state = _uiState.value
        if (state.isLoading || state.givens.isEmpty()) return
        cancelWrongAutoClear()
        autoFinishJob?.cancel()
        undoStack.clear()
        redoStack.clear()
        teachingJob?.cancel()
        val stats = statsAfterLeaving(state)
        val resetValues = state.givens.toList()
        val resetNotes = List(state.givens.size) { 0 }
        val remaining = computeRemainingLocal(state.size, resetValues)
        val autoFinish = if (state.oneTapFinishEnabled) {
            SudokuRules.computeFullHouseCascade(state.size, state.regions, state.givens, resetValues)
        } else {
            emptyList()
        }
        _uiState.update {
            it.copy(
                values = resetValues,
                notes = resetNotes,
                remainingCounts = remaining,
                selectedIndex = null,
                lockedDigit = null,
                notesVisible = true,
                conflictIndices = emptySet(),
                wrongIndices = emptySet(),
                teachingStep = null,
                autoFinishSteps = autoFinish,
                isAutoFinishing = false,
                hintsUsed = 0,
                hintedBoards = emptySet(),
                fullBoardHasErrors = false,
                canUndo = false,
                canRedo = false,
                elapsedSeconds = 0L,
                hasStarted = false,
                stats = stats,
                isPaused = !isAppForeground,
                mistakes = 0,
                isSolved = false,
                isGameOver = false,
                errorMessage = null
            )
        }
        refreshBoardValidation()
        persistCurrentGame()
        startTimer()
    }

    fun startDailyChallenge(
        year: Int? = null,
        month: Int? = null,
        day: Int? = null
    ) {
        val cal = Calendar.getInstance()
        val y = year ?: cal.get(Calendar.YEAR)
        val m = month ?: (cal.get(Calendar.MONTH) + 1)
        val d = day ?: cal.get(Calendar.DAY_OF_MONTH)
        val size = DAILY_SIZE
        val difficulty = SudokuRules.dailyDifficultyForDate(y, m, d)
        val dailySeed = (y.toLong() * 10000L + m.toLong() * 100L + d.toLong()) * 100L +
            size * 10L + difficulty.code
        val dateKey = "%04d-%02d-%02d".format(y, m, d)
        startNewGame(
            size = size,
            difficulty = difficulty,
            seed = dailySeed,
            isDaily = true,
            dailyDateKey = dateKey,
            gameMode = GameMode.CHALLENGE
        )
    }

    private fun applyNewPayload(
        payload: GamePayload,
        isDaily: Boolean,
        dailyDateKey: String?,
        gameMode: GameMode
    ) {
        val previous = _uiState.value
        val stats = statsAfterLeaving(previous)
        cancelWrongAutoClear()
        autoFinishJob?.cancel()
        undoStack.clear()
        redoStack.clear()
        teachingJob?.cancel()
        val remaining = computeRemainingLocal(payload.size, payload.values)
        val autoFinish = if (_uiState.value.oneTapFinishEnabled) {
            SudokuRules.computeFullHouseCascade(payload.size, payload.regions, payload.givens, payload.values)
        } else {
            emptyList()
        }
        _uiState.update {
            it.copy(
                gameMode = gameMode,
                preferredFreePlayMode = if (isDaily) it.preferredFreePlayMode else gameMode,
                size = payload.size,
                difficulty = payload.difficulty,
                seed = payload.seed,
                isJigsaw = payload.isJigsaw,
                isDaily = isDaily,
                dailyDateKey = dailyDateKey,
                rating = payload.rating,
                regions = payload.regions,
                givens = payload.givens,
                values = payload.values,
                notes = payload.notes,
                solution = payload.solution,
                selectedIndex = null,
                lockedDigit = null,
                notesVisible = true,
                remainingCounts = remaining,
                conflictIndices = emptySet(),
                wrongIndices = emptySet(),
                teachingStep = null,
                autoFinishSteps = autoFinish,
                isAutoFinishing = false,
                hintsUsed = 0,
                hintedBoards = emptySet(),
                fullBoardHasErrors = false,
                canUndo = false,
                canRedo = false,
                elapsedSeconds = 0L,
                hasStarted = false,
                stats = stats,
                isPaused = it.isPaused || !isAppForeground,
                mistakes = 0,
                isSolved = false,
                isGameOver = false,
                isLoading = false,
                errorMessage = null
            )
        }
        if (!isDaily && previous.preferredFreePlayMode != gameMode) saveUserPrefs()
        persistCurrentGame()
        startTimer()
    }

    fun resumeIfPaused(): Boolean {
        if (_uiState.value.isPaused) {
            if (isAppForeground) _uiState.update { it.copy(isPaused = false) }
            return true
        }
        return false
    }

    fun onCellClicked(index: Int) {
        if (resumeIfPaused()) return
        val state = _uiState.value
        if (state.isSolved || state.isGameOver || state.isLoading || state.isAutoFinishing) return
        if (index !in state.values.indices) return
        if (isCellBlockedForFocusDigit(state, index)) return

        // In Digit-First mode: if a digit is locked and the cell is editable, directly place/toggle note
        if (state.inputMode == InputMode.DIGIT_FIRST && state.lockedDigit != null && !isCellLocked(state, index)) {
            _uiState.update { it.copy(selectedIndex = index) }
            applyDigitToCell(index, state.lockedDigit)
            return
        }

        // In Cell-First mode, tapping the already-selected filled cell exits digit focus cleanly.
        if (state.inputMode == InputMode.CELL_FIRST &&
            state.selectedIndex == index &&
            state.values[index] != 0
        ) {
            _uiState.update { it.copy(selectedIndex = null, lockedDigit = null) }
            return
        }

        _uiState.update {
            it.copy(
                selectedIndex = index,
                // Clicking a filled cell also updates lockedDigit subtly if in digit-first mode;
                // selecting an empty cell in cell-first mode clears any prior lockedDigit.
                lockedDigit = when {
                    it.inputMode == InputMode.DIGIT_FIRST && it.values[index] != 0 -> it.values[index]
                    it.inputMode == InputMode.CELL_FIRST && it.values[index] == 0 -> null
                    else -> it.lockedDigit
                }
            )
        }
    }

    fun onDigitDroppedOnCell(index: Int, digit: Int) {
        val validIndex = index.takeIf { it in _uiState.value.values.indices }
        if (resumeIfPaused()) {
            _feedbackEvents.tryEmit(FeedbackEvent.REJECTED)
            _visualEffects.tryEmit(BoardVisualEffect.RejectedAction(nextEffectId(), validIndex))
            return
        }
        val state = _uiState.value
        if (state.isSolved || state.isGameOver || state.isLoading || state.isAutoFinishing) {
            _feedbackEvents.tryEmit(FeedbackEvent.REJECTED)
            _visualEffects.tryEmit(BoardVisualEffect.RejectedAction(nextEffectId(), validIndex))
            return
        }
        if (index !in state.values.indices || digit !in 1..state.size) {
            _feedbackEvents.tryEmit(FeedbackEvent.REJECTED)
            _visualEffects.tryEmit(BoardVisualEffect.RejectedAction(nextEffectId(), validIndex))
            return
        }
        if (isCellLocked(state, index)) {
            _feedbackEvents.tryEmit(FeedbackEvent.REJECTED)
            _visualEffects.tryEmit(BoardVisualEffect.RejectedAction(nextEffectId(), index))
            return
        }
        if (isCellBlockedForFocusDigit(state, index, explicitFocusDigit = digit)) {
            _feedbackEvents.tryEmit(FeedbackEvent.REJECTED)
            _visualEffects.tryEmit(BoardVisualEffect.RejectedAction(nextEffectId(), index))
            return
        }

        if (state.isNotesMode) {
            if (state.values[index] != 0) {
                _feedbackEvents.tryEmit(FeedbackEvent.REJECTED)
                _visualEffects.tryEmit(BoardVisualEffect.RejectedAction(nextEffectId(), index))
                return
            }
            _uiState.update { it.copy(selectedIndex = index) }
            applyDigitToCell(index, digit)
            return
        }

        if (state.values[index] == digit) {
            _feedbackEvents.tryEmit(FeedbackEvent.REJECTED)
            _visualEffects.tryEmit(BoardVisualEffect.RejectedAction(nextEffectId(), index))
            return
        }
        _uiState.update { it.copy(selectedIndex = index) }
        applyDigitToCell(index, digit)
    }

    /**
     * Returns true if the cell is immutable: either a Given clue or, in Live-Check Mode,
     * a Confirmed Cell verified against the unique solution. Free-Edit Mode never locks user entries.
     */
    private fun isCellLocked(state: SudokuUiState, index: Int): Boolean {
        if (state.givens[index] != 0) return true
        if (!state.effectiveAutoCheck) return false
        val v = state.values[index]
        return v != 0 &&
            state.solution.size == state.values.size &&
            state.solution[index] != 0 &&
            v == state.solution[index]
    }

    private fun isCellBlockedForFocusDigit(
        state: SudokuUiState,
        index: Int,
        explicitFocusDigit: Int? = null
    ): Boolean {
        val useGrayBlock = state.highlightMode == HighlightMode.GRAY_BLOCK ||
            state.highlightMode == HighlightMode.MIXED
        if (!useGrayBlock || state.teachingStep != null) return false
        if (state.values[index] != 0) return false
        val focusDigit = explicitFocusDigit ?: state.focusDigit ?: return false

        val n = state.size
        val targetRow = index / n
        val targetCol = index % n
        val targetBox = state.regions[index]
        for (i in state.values.indices) {
            if (state.values[i] == focusDigit) {
                if (i / n == targetRow || i % n == targetCol || state.regions[i] == targetBox) {
                    return true
                }
            }
        }
        return false
    }

    fun onDigitClicked(digit: Int) {
        if (resumeIfPaused()) return
        val state = _uiState.value
        if (state.isSolved || state.isGameOver || state.isLoading || state.isAutoFinishing) return
        if (digit < 1 || digit > state.size) return

        if (state.inputMode == InputMode.DIGIT_FIRST) {
            val newLock = if (state.lockedDigit == digit) null else digit
            _uiState.update { it.copy(lockedDigit = newLock) }
            return
        }

        val target = state.selectedIndex ?: run {
            // If no cell is selected yet, highlight this digit across the board by locking it temporarily
            _uiState.update { it.copy(lockedDigit = if (it.lockedDigit == digit) null else digit) }
            return
        }

        if (isCellLocked(state, target)) {
            // Locked cell cannot be modified; switch focus to highlighting the tapped digit
            _uiState.update {
                it.copy(
                    selectedIndex = null,
                    lockedDigit = if (it.lockedDigit == digit) null else digit
                )
            }
            return
        }

        applyDigitToCell(target, digit)
    }

    private fun applyDigitToCell(index: Int, digit: Int) {
        val state = _uiState.value
        if (state.isAutoFinishing || state.isSolved || state.isGameOver) return
        if (isCellLocked(state, index)) {
            _feedbackEvents.tryEmit(FeedbackEvent.REJECTED)
            _visualEffects.tryEmit(BoardVisualEffect.RejectedAction(nextEffectId(), index))
            return
        }
        cancelWrongAutoClear(index)

        val newValues = state.values.toMutableList()
        val newNotes = state.notes.toMutableList()

        if (state.isNotesMode) {
            if (newValues[index] != 0) {
                _feedbackEvents.tryEmit(FeedbackEvent.REJECTED)
                _visualEffects.tryEmit(BoardVisualEffect.RejectedAction(nextEffectId(), index))
                return
            }
            pushUndo(state)
            val bit = 1 shl (digit - 1)
            newNotes[index] = newNotes[index] xor bit
            if (!state.notesVisible) {
                _uiState.update { it.copy(notesVisible = true) }
            }
            updateBoardState(newValues, newNotes, incrementMistake = false)
            _feedbackEvents.tryEmit(FeedbackEvent.NOTE)
            return
        }

        val prevVal = newValues[index]
        val nextVal = if (prevVal == digit) 0 else digit
        if (prevVal == nextVal) return

        // Free-Edit Mode: never peek at solution, never lock Confirmed Cells, never emit right/wrong cues.
        if (!state.effectiveAutoCheck) {
            pushUndo(state)
            newValues[index] = nextVal
            if (nextVal != 0) {
                newNotes[index] = 0
                clearPeerNotes(state.size, state.regions, index, nextVal, newNotes)
            }
            updateBoardState(
                newValues = newValues,
                newNotes = newNotes,
                incrementMistake = false,
                clearFocus = false
            )
            _feedbackEvents.tryEmit(FeedbackEvent.NOTE)
            return
        }

        val hasSolution = state.solution.size == state.values.size && state.solution[index] != 0
        val isCorrectPlacement = nextVal != 0 && hasSolution && nextVal == state.solution[index]
        val isMistake = nextVal != 0 && hasSolution && nextVal != state.solution[index]

        if (isCorrectPlacement) {
            newValues[index] = nextVal
            newNotes[index] = 0
            // Auto-clear same digit from peer notes
            clearPeerNotes(state.size, state.regions, index, nextVal, newNotes)
            lockCellInHistory(index, nextVal, newValues, newNotes)
            updateBoardState(
                newValues = newValues,
                newNotes = newNotes,
                incrementMistake = false,
                keepStacks = true,
                clearFocus = true
            )
            val boardCompleted = newValues.indices.all { newValues[it] == state.solution[it] }
            val completedAnyUnitOrDigit = emitCorrectVisualEffect(
                state,
                newValues,
                index,
                nextVal,
                boardCompleted
            )
            _feedbackEvents.tryEmit(
                when {
                    boardCompleted -> FeedbackEvent.VICTORY
                    completedAnyUnitOrDigit -> FeedbackEvent.UNIT_COMPLETE
                    else -> FeedbackEvent.CORRECT
                }
            )
        } else {
            val prevNotesMask = state.notes[index]
            val nextMistakes = if (isMistake) state.mistakes + 1 else state.mistakes
            val hitLimit = isMistake && state.maxMistakes != null && nextMistakes >= state.maxMistakes!!
            pushUndo(state)
            newValues[index] = nextVal
            if (nextVal != 0 && !isMistake) {
                newNotes[index] = 0
                // Auto-clear same digit from peer notes only when not a mistake
                clearPeerNotes(state.size, state.regions, index, nextVal, newNotes)
            } else if (nextVal != 0) {
                newNotes[index] = 0
            }
            if (hitLimit) {
                timerJob?.cancel()
                cancelWrongAutoClear()
                _uiState.update {
                    it.copy(
                        isGameOver = true,
                        autoFinishSteps = emptyList(),
                        teachingStep = null
                    )
                }
            }
            updateBoardState(
                newValues = newValues,
                newNotes = newNotes,
                incrementMistake = isMistake,
                clearFocus = hitLimit
            )
            _feedbackEvents.tryEmit(
                when {
                    hitLimit -> FeedbackEvent.GAME_OVER
                    isMistake -> FeedbackEvent.WRONG
                    else -> FeedbackEvent.NOTE
                }
            )
            if (isMistake) {
                _visualEffects.tryEmit(BoardVisualEffect.WrongPlacement(nextEffectId(), index))
                if (!hitLimit) {
                    val puzzleSeed = state.seed
                    val clearJob = viewModelScope.launch {
                        delay(WRONG_AUTO_CLEAR_DELAY_MS)
                        if (_uiState.value.isPaused) uiState.first { !it.isPaused }
                        wrongAutoClearJobs.remove(index)
                        val latest = _uiState.value
                        if (latest.seed != puzzleSeed ||
                            !latest.effectiveAutoCheck ||
                            latest.isSolved ||
                            latest.isGameOver ||
                            latest.isAutoFinishing ||
                            latest.values.getOrNull(index) != nextVal
                        ) {
                            return@launch
                        }
                        val clearedValues = latest.values.toMutableList().apply { this[index] = 0 }
                        val clearedNotes = latest.notes.toMutableList().apply { this[index] = prevNotesMask }
                        val expectedPrev = BoardSnapshot(clearedValues, clearedNotes)
                        if (undoStack.lastOrNull() == expectedPrev) {
                            undoStack.removeLast()
                        }
                        updateBoardState(
                            newValues = clearedValues,
                            newNotes = clearedNotes,
                            incrementMistake = false,
                            keepStacks = true
                        )
                    }
                    wrongAutoClearJobs[index] = PendingWrongClear(
                        seed = puzzleSeed,
                        wrongValue = nextVal,
                        prevNotesMask = prevNotesMask,
                        job = clearJob
                    )
                }
            }
            if (hitLimit) {
                val resetStats = storage.resetStreak(clearGame = true)
                _uiState.update { it.copy(stats = resetStats) }
            }
        }
    }

    fun onEraseClicked() {
        if (resumeIfPaused()) return
        val state = _uiState.value
        val idx = state.selectedIndex ?: return
        if (state.isSolved || state.isGameOver || state.isAutoFinishing) return
        if (isCellLocked(state, idx)) {
            _feedbackEvents.tryEmit(FeedbackEvent.REJECTED)
            _visualEffects.tryEmit(BoardVisualEffect.RejectedAction(nextEffectId(), idx))
            return
        }
        if (state.values[idx] == 0 && state.notes[idx] == 0) return

        cancelWrongAutoClear(idx)
        pushUndo(state)
        val newValues = state.values.toMutableList()
        val newNotes = state.notes.toMutableList()
        newValues[idx] = 0
        newNotes[idx] = 0
        updateBoardState(newValues, newNotes, incrementMistake = false)
        _feedbackEvents.tryEmit(FeedbackEvent.NOTE)
    }

    fun onUndoClicked() {
        if (resumeIfPaused()) return
        val current = _uiState.value
        if (current.isSolved || current.isGameOver || current.isAutoFinishing) return
        val prev = undoStack.removeLastOrNull() ?: return
        cancelWrongAutoClear()
        val restored = preserveLockedCells(current, prev)
        redoStack.addLast(BoardSnapshot(current.values, current.notes))
        updateBoardState(restored.values, restored.notes, incrementMistake = false, keepStacks = true)
    }

    fun onRedoClicked() {
        if (resumeIfPaused()) return
        val current = _uiState.value
        if (current.isSolved || current.isGameOver || current.isAutoFinishing) return
        val next = redoStack.removeLastOrNull() ?: return
        cancelWrongAutoClear()
        val restored = preserveLockedCells(current, next)
        undoStack.addLast(BoardSnapshot(current.values, current.notes))
        updateBoardState(restored.values, restored.notes, incrementMistake = false, keepStacks = true)
    }

    fun toggleNotesMode() {
        resumeIfPaused()
        _uiState.update {
            val next = !it.isNotesMode
            it.copy(
                isNotesMode = next,
                notesVisible = if (next) true else it.notesVisible
            )
        }
    }

    fun setHighlightMode(mode: HighlightMode) {
        _uiState.update { it.copy(highlightMode = mode) }
        saveUserPrefs()
    }

    fun cycleHighlightMode() {
        resumeIfPaused()
        _uiState.update {
            val next = when (it.highlightMode) {
                HighlightMode.MIXED -> HighlightMode.THREE_COLOR
                HighlightMode.THREE_COLOR -> HighlightMode.GRAY_BLOCK
                HighlightMode.GRAY_BLOCK -> HighlightMode.OFF
                HighlightMode.OFF -> HighlightMode.MIXED
            }
            it.copy(highlightMode = next)
        }
        saveUserPrefs()
    }

    fun toggleAutoCheckMistakes(enabled: Boolean) {
        cancelWrongAutoClear()
        dismissTeachingStep()
        _uiState.update { it.copy(autoCheckMistakes = enabled, fullBoardHasErrors = false, wrongIndices = emptySet()) }
        refreshBoardValidation()
        saveUserPrefs()
    }

    fun continueInPracticeMode() {
        val state = _uiState.value
        if (!state.isGameOver) return
        val autoFinish = if (state.oneTapFinishEnabled && !state.isSolved) {
            SudokuRules.computeFullHouseCascade(state.size, state.regions, state.givens, state.values)
        } else {
            emptyList()
        }
        _uiState.update {
            it.copy(
                gameMode = GameMode.PRACTICE,
                isDaily = false,
                dailyDateKey = null,
                isGameOver = false,
                isPaused = !isAppForeground,
                autoFinishSteps = autoFinish
            )
        }
        persistCurrentGame()
        startTimer()
    }

    fun toggleOneTapFinish(enabled: Boolean) {
        if (!enabled) autoFinishJob?.cancel()
        _uiState.update {
            val steps = if (enabled && !it.isSolved && !it.isGameOver && !it.isLoading) {
                SudokuRules.computeFullHouseCascade(it.size, it.regions, it.givens, it.values)
            } else {
                emptyList()
            }
            it.copy(oneTapFinishEnabled = enabled, autoFinishSteps = steps, isAutoFinishing = enabled && it.isAutoFinishing)
        }
        saveUserPrefs()
    }

    fun triggerOneTapFinish() {
        if (resumeIfPaused()) return
        val state = _uiState.value
        if (!state.oneTapFinishEnabled || state.isSolved || state.isGameOver || state.isLoading || state.isAutoFinishing) return
        if (state.autoFinishSteps.isEmpty()) return

        cancelWrongAutoClear()
        validationJob?.cancel()
        autoFinishJob?.cancel()
        _uiState.update {
            it.copy(
                isAutoFinishing = true,
                teachingStep = null,
                selectedIndex = null,
                lockedDigit = null
            )
        }

        persistCurrentGame()
        runAutoFinish(_uiState.value)
    }

    private fun runAutoFinish(state: SudokuUiState) {
        val steps = state.autoFinishSteps
        autoFinishJob = viewModelScope.launch {
            val workValues = state.values.toMutableList()
            val workNotes = state.notes.toMutableList()
            for ((i, step) in steps.withIndex()) {
                if (_uiState.value.isPaused) uiState.first { !it.isPaused }
                workValues[step.cellIndex] = step.digit
                workNotes[step.cellIndex] = 0
                clearPeerNotes(state.size, state.regions, step.cellIndex, step.digit, workNotes)
                val remaining = computeRemainingLocal(state.size, workValues)
                _uiState.update {
                    it.copy(
                        values = workValues.toList(),
                        notes = workNotes.toList(),
                        remainingCounts = remaining,
                        autoFinishSteps = steps.drop(i + 1)
                    )
                }
                if (i != steps.lastIndex) {
                    _feedbackEvents.tryEmit(FeedbackEvent.CORRECT)
                    emitCorrectVisualEffect(
                        state = _uiState.value,
                        newValues = workValues,
                        placedIndex = step.cellIndex,
                        digit = step.digit,
                        boardCompleted = false
                    )
                    delay(65L)
                }
            }
            _uiState.update {
                it.copy(
                    isAutoFinishing = false,
                    autoFinishSteps = emptyList()
                )
            }
            refreshBoardValidation(autoFinishCell = steps.last().cellIndex)
        }
    }

    fun toggleSoundEnabled(enabled: Boolean) {
        _uiState.update { it.copy(soundEnabled = enabled) }
        saveUserPrefs()
    }

    fun setVoicePersona(persona: VoicePersona) {
        _uiState.update { it.copy(voicePersona = persona) }
        saveUserPrefs()
    }

    fun toggleHapticEnabled(enabled: Boolean) {
        _uiState.update { it.copy(hapticEnabled = enabled) }
        saveUserPrefs()
    }

    fun toggleInputMode() {
        resumeIfPaused()
        _uiState.update {
            val next = if (it.inputMode == InputMode.CELL_FIRST) InputMode.DIGIT_FIRST else InputMode.CELL_FIRST
            it.copy(inputMode = next, lockedDigit = null)
        }
        saveUserPrefs()
    }

    fun setThemeMode(mode: AppThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        saveUserPrefs()
    }

    fun setLanguage(language: AppLanguage) {
        _uiState.update { it.copy(language = language) }
        saveUserPrefs()
    }

    fun togglePause() {
        if (!isAppForeground) return
        _uiState.update { it.copy(isPaused = !it.isPaused) }
        if (_uiState.value.isPaused) persistCurrentGame()
    }

    fun onAppForegrounded() {
        isAppForeground = true
    }

    fun onAppBackgrounded() {
        isAppForeground = false
        flushPendingWrongClears()
        val s = _uiState.value
        if (!s.isSolved && !s.isGameOver) {
            _uiState.update { it.copy(isPaused = true) }
            if (!s.isLoading) persistCurrentGame()
        }
    }

    fun dismissTeachingStep() {
        teachingJob?.cancel()
        _uiState.update { it.copy(teachingStep = null) }
    }

    fun toggleAutoNotes() {
        if (resumeIfPaused()) return
        val state = _uiState.value
        if (state.isSolved || state.isGameOver || state.isAutoFinishing || !SudokuNativeBridge.isAvailable()) return

        if (state.notes.any { it != 0 }) {
            _uiState.update { it.copy(notesVisible = !it.notesVisible) }
            return
        }

        recomputeAutoNotes(notifyUser = false)
    }

    fun recomputeAutoNotes(notifyUser: Boolean = true) {
        if (resumeIfPaused()) return
        val state = _uiState.value
        if (state.isSolved || state.isGameOver || state.isAutoFinishing || !SudokuNativeBridge.isAvailable()) return

        viewModelScope.launch {
            val req = state.boardRequest(includeSolution = false)
            val result = withContext(Dispatchers.Default) {
                runCatching { SudokuNativeBridge.autoCandidates(req) }
            }
            result.onSuccess { resp ->
                if (!isCurrentTeachingBoard(state)) return@launch
                pushUndo(_uiState.value)
                _uiState.update { it.copy(notesVisible = true) }
                updateBoardState(_uiState.value.values, resp.candidates, incrementMistake = false)
                _feedbackEvents.tryEmit(FeedbackEvent.NOTE)
                if (notifyUser) {
                    _uiMessages.tryEmit(R.string.snackbar_notes_recomputed)
                }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    private fun isCurrentTeachingBoard(snapshot: SudokuUiState): Boolean {
        val current = _uiState.value
        return current.canUseTeaching && current.seed == snapshot.seed &&
            current.values === snapshot.values && current.notes === snapshot.notes &&
            current.effectiveAutoCheck == snapshot.effectiveAutoCheck
    }

    fun requestOptimalTeachingStep() {
        if (resumeIfPaused()) return
        flushPendingWrongClears()
        val state = _uiState.value
        if (!state.canUseTeaching || !SudokuNativeBridge.isAvailable()) return
        teachingJob?.cancel()
        teachingJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching { SudokuNativeBridge.getTeachingStep(state.boardRequest()) }
            }
            if (!isCurrentTeachingBoard(state)) return@launch
            result.onSuccess { step ->
                val current = _uiState.value
                val updated = current.showTeachingStep(step)
                _uiState.value = updated
                if (updated.hintsUsed != current.hintsUsed) persistCurrentGame()
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun revealOneCell() {
        val state = _uiState.value
        if (!state.canUseTeaching || state.teachingStep?.techniqueId != "no_step") return
        val target = state.selectedIndex?.takeIf { state.values.getOrNull(it) == 0 }
            ?: state.values.indexOf(0)
        val digit = state.solution.getOrNull(target) ?: return
        if (digit in 1..state.size) placeTeachingValue(state, target, digit)
    }

    private fun placeTeachingValue(state: SudokuUiState, index: Int, digit: Int) {
        val values = state.values.toMutableList()
        val notes = state.notes.toMutableList()
        values[index] = digit
        notes[index] = 0
        clearPeerNotes(state.size, state.regions, index, digit, notes)
        val lock = state.effectiveAutoCheck && state.solution.getOrNull(index) == digit
        if (lock) lockCellInHistory(index, digit, values, notes) else pushUndo(state)
        updateBoardState(values, notes, incrementMistake = false, keepStacks = lock, clearFocus = lock)
        if (lock) {
            val solved = values == state.solution
            _feedbackEvents.tryEmit(if (solved) FeedbackEvent.VICTORY else FeedbackEvent.CORRECT)
            emitCorrectVisualEffect(state, values, index, digit, solved)
        } else if (0 in values) {
            _feedbackEvents.tryEmit(FeedbackEvent.NOTE)
        }
    }

    fun applyTeachingStep() {
        val state = _uiState.value
        if (!state.canUseTeaching) return
        val step = state.teachingStep ?: return
        when (val action = step.action) {
            is TeachingAction.PlaceValue -> placeTeachingValue(state, action.cellIndex, action.value)
            is TeachingAction.FixMistake -> if (state.effectiveAutoCheck) {
                placeTeachingValue(state, action.cellIndex, action.correctValue)
            }
            is TeachingAction.EliminateCandidates -> {
                viewModelScope.launch {
                    val candidates = withContext(Dispatchers.Default) {
                        runCatching { SudokuNativeBridge.autoCandidates(state.boardRequest(false)).candidates }
                    }
                    if (!isCurrentTeachingBoard(state) || _uiState.value.teachingStep !== step) return@launch
                    val legal = candidates.getOrElse { err ->
                        _uiState.update { it.copy(errorMessage = err.message) }
                        return@launch
                    }
                    val currentNotes = state.notes.toMutableList()
                    for (elim in action.eliminations) {
                        val idx = elim.cellIndex
                        val removed = elim.digits.fold(0) { mask, d -> mask or (1 shl (d - 1)) }
                        val remaining = legal[idx] and removed.inv()
                        val marked = currentNotes[idx] and remaining
                        // Zero represents an unannotated cell. Preserve the deduction if all
                        // of the player's pencil marks were just ruled out.
                        currentNotes[idx] = if (marked == 0) remaining else marked
                    }
                    pushUndo(state)
                    _uiState.update { it.copy(teachingStep = null) }
                    updateBoardState(state.values, currentNotes, incrementMistake = false)
                }
            }
            TeachingAction.AlreadySolved, TeachingAction.NoLogicalStep -> {
                _uiState.update { it.copy(teachingStep = null) }
            }
        }
    }

    private fun emitCorrectVisualEffect(
        state: SudokuUiState,
        newValues: List<Int>,
        placedIndex: Int,
        digit: Int,
        boardCompleted: Boolean
    ): Boolean {
        if (boardCompleted) {
            _visualEffects.tryEmit(BoardVisualEffect.PuzzleSolved(nextEffectId(), placedIndex))
            return true
        }
        val n = state.size
        if (n <= 0 || state.regions.size != n * n) return false
        val row = placedIndex / n
        val col = placedIndex % n
        val region = state.regions[placedIndex]

        fun isCellCorrect(i: Int): Boolean =
            newValues[i] != 0 && (!state.effectiveAutoCheck || newValues[i] == state.solution.getOrNull(i))

        val completedRow = row.takeIf { r ->
            (0 until n).all { c -> isCellCorrect(r * n + c) }
        }
        val completedCol = col.takeIf { c ->
            (0 until n).all { r -> isCellCorrect(r * n + c) }
        }
        val completedRegion = region.takeIf { reg ->
            newValues.indices.all { i -> state.regions[i] != reg || isCellCorrect(i) }
        }
        val completedDigit = digit.takeIf { d ->
            newValues.count { it == d } == n
        }

        _visualEffects.tryEmit(
            BoardVisualEffect.CorrectPlacement(
                id = nextEffectId(),
                cellIndex = placedIndex,
                completedRow = completedRow,
                completedCol = completedCol,
                completedRegion = completedRegion,
                completedDigit = completedDigit
            )
        )
        return completedRow != null ||
            completedCol != null ||
            completedRegion != null ||
            completedDigit != null
    }

    private fun pushUndo(state: SudokuUiState) {
        undoStack.addLast(BoardSnapshot(state.values, state.notes))
        if (undoStack.size > 100) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    private fun lockCellInHistory(
        index: Int,
        lockedValue: Int,
        currentValues: List<Int>,
        currentNotes: List<Int>
    ) {
        redoStack.clear()
        if (undoStack.isEmpty()) return
        val updated = ArrayDeque<BoardSnapshot>(undoStack.size)
        for (snap in undoStack) {
            val vals = snap.values.toMutableList()
            val nts = snap.notes.toMutableList()
            vals[index] = lockedValue
            nts[index] = 0
            val candidate = BoardSnapshot(vals, nts)
            if (updated.isEmpty() || updated.last() != candidate) {
                updated.addLast(candidate)
            }
        }
        val currentSnap = BoardSnapshot(currentValues, currentNotes)
        while (updated.isNotEmpty() && updated.last() == currentSnap) {
            updated.removeLast()
        }
        undoStack.clear()
        undoStack.addAll(updated)
    }

    private fun preserveLockedCells(
        current: SudokuUiState,
        snapshot: BoardSnapshot
    ): BoardSnapshot {
        val vals = snapshot.values.toMutableList()
        val nts = snapshot.notes.toMutableList()
        for (i in current.values.indices) {
            if (isCellLocked(current, i)) {
                vals[i] = current.values[i]
                nts[i] = 0
            }
        }
        return BoardSnapshot(vals, nts)
    }

    private fun updateBoardState(
        newValues: List<Int>,
        newNotes: List<Int>,
        incrementMistake: Boolean,
        keepStacks: Boolean = false,
        clearFocus: Boolean = false
    ) {
        teachingJob?.cancel()
        val current = _uiState.value
        val remaining = computeRemainingLocal(current.size, newValues)
        val autoFinish = if (current.oneTapFinishEnabled && !current.isGameOver) {
            SudokuRules.computeFullHouseCascade(current.size, current.regions, current.givens, newValues)
        } else {
            emptyList()
        }
        _uiState.update {
            val clearedLock = when {
                !clearFocus -> it.lockedDigit
                it.inputMode == InputMode.CELL_FIRST -> null
                it.lockedDigit != null && remaining.getOrElse(it.lockedDigit - 1) { 0 } == 0 -> null
                else -> it.lockedDigit
            }
            it.copy(
                hasStarted = it.hasStarted || newValues != it.values || newNotes != it.notes,
                values = newValues,
                notes = newNotes,
                remainingCounts = remaining,
                autoFinishSteps = autoFinish,
                fullBoardHasErrors = false,
                mistakes = if (incrementMistake) it.mistakes + 1 else it.mistakes,
                selectedIndex = if (clearFocus) null else it.selectedIndex,
                lockedDigit = clearedLock,
                teachingStep = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = if (keepStacks) redoStack.isNotEmpty() else false
            )
        }
        refreshBoardValidation()
        persistCurrentGame()
    }

    private fun refreshBoardValidation(autoFinishCell: Int? = null) {
        val state = _uiState.value
        if (!SudokuNativeBridge.isAvailable() || state.values.isEmpty()) return

        validationJob?.cancel()
        validationJob = viewModelScope.launch {
            val boardFull = state.values.none { it == 0 }
            val req = state.boardRequest(includeSolution = state.effectiveAutoCheck || boardFull)
            val resp = withContext(Dispatchers.Default) {
                runCatching { SudokuNativeBridge.checkBoard(req) }.getOrNull()
            } ?: return@launch

            if (resp.isSolved && _uiState.value.isPaused) uiState.first { !it.isPaused }
            val wasSolved = _uiState.value.isSolved
            val wasFullErrors = _uiState.value.fullBoardHasErrors
            val hasFullErrors = boardFull && !resp.isSolved

            _uiState.update {
                it.copy(
                    conflictIndices = resp.conflictIndices.toSet(),
                    wrongIndices = resp.wrongIndices.toSet(),
                    remainingCounts = resp.remainingCounts,
                    isSolved = resp.isSolved,
                    fullBoardHasErrors = hasFullErrors,
                    autoFinishSteps = if (resp.isSolved) emptyList() else it.autoFinishSteps
                )
            }

            if ((autoFinishCell != null || !state.effectiveAutoCheck) && boardFull && !wasSolved) {
                if (resp.isSolved) {
                    _feedbackEvents.tryEmit(FeedbackEvent.VICTORY)
                    _visualEffects.tryEmit(
                        BoardVisualEffect.PuzzleSolved(nextEffectId(), autoFinishCell ?: state.selectedIndex ?: 0)
                    )
                } else if (!wasFullErrors) {
                    _feedbackEvents.tryEmit(FeedbackEvent.WRONG)
                }
            }

            if (resp.isSolved && !wasSolved) {
                timerJob?.cancel()
                val latest = _uiState.value
                val updatedStats = storage.recordWin(
                    size = state.size,
                    difficultyCode = state.difficulty.code,
                    elapsedSeconds = latest.elapsedSeconds,
                    dailyDateKey = if (state.isDaily) state.dailyDateKey else null,
                    mistakes = latest.mistakes,
                    hintsUsed = latest.hintsUsed,
                    isChallenge = latest.gameMode == GameMode.CHALLENGE
                )
                _uiState.update { it.copy(stats = updatedStats) }
            }
        }
    }

    private fun clearPeerNotes(
        size: Int,
        regions: List<Int>,
        placedIndex: Int,
        digit: Int,
        notes: MutableList<Int>
    ) {
        val r = placedIndex / size
        val c = placedIndex % size
        val b = regions[placedIndex]
        val clearMask = (1 shl (digit - 1)).inv()
        for (i in notes.indices) {
            if (i == placedIndex || notes[i] == 0) continue
            if (i / size == r || i % size == c || regions[i] == b) {
                notes[i] = notes[i] and clearMask
            }
        }
    }

    private fun computeRemainingLocal(size: Int, values: List<Int>): List<Int> {
        val counts = IntArray(size)
        for (v in values) {
            if (v in 1..size) counts[v - 1]++
        }
        return counts.map { (size - it).coerceAtLeast(0) }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val s = _uiState.value
                if (!s.isPaused && !s.isSolved && !s.isGameOver && !s.isLoading) {
                    _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1L) }
                    if (_uiState.value.elapsedSeconds % 5L == 0L) {
                        persistCurrentGame()
                    }
                }
            }
        }
    }

    private fun persistCurrentGame() {
        val s = _uiState.value
        if (s.values.isEmpty() || s.isSolved || s.isGameOver) return
        val snapshot = SavedGameState(
            size = s.size,
            difficultyCode = s.difficulty.code,
            seed = s.seed,
            isJigsaw = s.isJigsaw,
            regions = s.regions,
            givens = s.givens,
            values = s.values,
            notes = s.notes,
            solution = s.solution,
            rating = s.rating,
            elapsedSeconds = s.elapsedSeconds,
            hasStarted = s.hasStarted,
            autoFinishInProgress = s.isAutoFinishing,
            mistakes = s.mistakes,
            isDaily = s.isDaily,
            dailyDateKey = s.dailyDateKey,
            hintsUsed = s.hintsUsed,
            hintedBoards = s.hintedBoards,
            undoHistory = undoStack.takeLast(30).map { SavedBoardSnapshot(it.values, it.notes) },
            gameModeName = s.gameMode.name
        )
        storage.saveGame(snapshot)
    }

    private fun saveUserPrefs() {
        val s = _uiState.value
        val prefs = UserPreferences(
            threeColorAssistEnabled = s.highlightMode == HighlightMode.THREE_COLOR ||
                s.highlightMode == HighlightMode.MIXED,
            highlightModeName = s.highlightMode.name,
            autoCheckMistakes = s.autoCheckMistakes,
            oneTapFinishEnabled = s.oneTapFinishEnabled,
            soundEnabled = s.soundEnabled,
            hapticEnabled = s.hapticEnabled,
            themeModeName = s.themeMode.name,
            inputModeName = s.inputMode.name,
            languageName = s.language.name,
            gameModeName = s.preferredFreePlayMode.name,
            voicePersonaName = s.voicePersona.name
        )
        storage.savePreferences(prefs)
    }
}
