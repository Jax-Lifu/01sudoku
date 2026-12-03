package com.flytech.sudoku

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.flytech.sudoku.data.GameStorage
import com.flytech.sudoku.model.DifficultyLevel
import com.flytech.sudoku.model.GameMode
import com.flytech.sudoku.model.HighlightMode
import com.flytech.sudoku.model.InputMode
import com.flytech.sudoku.model.SavedGameState
import com.flytech.sudoku.model.TeachingAction
import com.flytech.sudoku.model.UserPreferences
import com.flytech.sudoku.model.VoicePersona
import com.flytech.sudoku.viewmodel.FeedbackEvent
import com.flytech.sudoku.viewmodel.SudokuUiState
import com.flytech.sudoku.viewmodel.SudokuViewModel
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class GameLifecycleTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val target = instrumentation.targetContext
    private val prefsName = "test-sudoku-" + UUID.randomUUID()
    private val context = object : ContextWrapper(target) {
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            target.getSharedPreferences(prefsName, mode)
    }
    private val app = object : Application() {
        override fun getApplicationContext(): Context = context
    }
    private val storage = GameStorage(context)
    private lateinit var vm: SudokuViewModel

    private fun onMain(action: () -> Unit) = instrumentation.runOnMainSync { action() }
    private fun awaitState(predicate: (SudokuUiState) -> Boolean): SudokuUiState =
        runBlocking { withTimeout(10_000) { vm.uiState.first(predicate) } }

    private fun launch(saved: SavedGameState) {
        storage.saveGame(saved)
        onMain { vm = SudokuViewModel(app) }
        awaitState { !it.isLoading }
    }

    @After fun close() {
        if (::vm.isInitialized) onMain { vm.viewModelScope.cancel() }
        target.deleteSharedPreferences(prefsName)
    }

    private fun almostSolved(): SavedGameState {
        val solution = "1234341221434321".map { it.digitToInt() }
        val values = solution.toMutableList().apply { this[0] = 0 }
        return SavedGameState(
            size = 4, difficultyCode = 0, seed = 1, isJigsaw = false,
            regions = List(16) { (it / 8) * 2 + (it % 4) / 2 },
            givens = values, values = values, notes = List(16) { 0 }, solution = solution,
            rating = 2, elapsedSeconds = 0, mistakes = 0
        )
    }

    private fun twoEmptyCellsWithNotes(): SavedGameState {
        val base = almostSolved()
        val values = base.values.toMutableList().apply { this[1] = 0 }
        val notes = base.notes.toMutableList().apply { this[0] = 0b0011 }
        return base.copy(givens = values, values = values, notes = notes)
    }

    @Test fun clearedMistakeStaysOutOfUndoRedoAndSave() {
        val base = twoEmptyCellsWithNotes()
        launch(base)
        onMain {
            vm.onCellClicked(0)
            vm.onDigitClicked(4)
            assertEquals(4, vm.uiState.value.values[0])
            vm.onCellClicked(1)
            vm.toggleNotesMode()
            vm.onDigitClicked(2)
            val saved = storage.loadGame()!!
            assertEquals(base.values, saved.values)
            assertTrue(saved.undoHistory.all { it.values[0] == 0 })
        }
        awaitState { it.values[0] == 0 }
        onMain {
            vm.onUndoClicked()
            assertEquals(base.values, vm.uiState.value.values)
            assertEquals(base.notes, vm.uiState.value.notes)
            vm.onRedoClicked()
            assertEquals(base.values, vm.uiState.value.values)
            assertEquals(0b0010, vm.uiState.value.notes[1])
            assertEquals(1, vm.uiState.value.mistakes)
        }
    }

    @Test fun undoDuringMistakeCannotRedoTemporaryDigit() {
        val base = twoEmptyCellsWithNotes()
        launch(base)
        onMain {
            vm.onCellClicked(0)
            vm.onDigitClicked(4)
            vm.onCellClicked(1)
            vm.toggleNotesMode()
            vm.onDigitClicked(2)
            vm.onUndoClicked()
            assertEquals(base.values, vm.uiState.value.values)
            vm.onRedoClicked()
            assertEquals(base.values, vm.uiState.value.values)
            assertEquals(0b0010, vm.uiState.value.notes[1])
        }
    }

    @Test fun repeatedMistakesAndRejectedNotePreserveNotesAndClearOnTime() {
        val base = twoEmptyCellsWithNotes()
        launch(base)
        onMain {
            vm.onCellClicked(0)
            vm.onDigitClicked(3)
            vm.onDigitClicked(4)
            vm.toggleNotesMode()
            vm.onDigitClicked(2)
            assertEquals(4, vm.uiState.value.values[0])
        }
        val cleared = awaitState { it.values[0] == 0 }
        assertEquals(base.notes, cleared.notes)
        assertEquals(2, cleared.mistakes)
        assertFalse(cleared.canUndo)
    }

    @Test fun clearingMistakePreservesPeerEliminationsWhenBackgrounded() {
        launch(twoEmptyCellsWithNotes())
        onMain {
            vm.onCellClicked(0)
            vm.onDigitClicked(4)
            vm.onCellClicked(1)
            vm.onDigitClicked(2)
            vm.onAppBackgrounded()
            val saved = storage.loadGame()!!
            assertEquals(0, saved.values[0])
            assertEquals(1, saved.notes[0])
            assertEquals(2, saved.values[1])
        }
    }

    @Test fun correctingOneOfTwoPendingMistakesKeepsTheConfirmedCell() {
        launch(twoEmptyCellsWithNotes())
        onMain {
            vm.onCellClicked(0)
            vm.onDigitClicked(4)
            vm.onCellClicked(1)
            vm.onDigitClicked(3)
            vm.onDigitClicked(2)
        }
        val cleared = awaitState { it.values[0] == 0 }
        assertEquals(2, cleared.values[1])
        assertEquals(1, cleared.notes[0])
        assertEquals(2, cleared.mistakes)
        assertFalse(cleared.canUndo)
    }

    @Test fun preferencesDistinguishFreshInstallAndLegacyOmittedDefaults() {
        val fresh = UserPreferences()
        assertEquals(fresh, storage.loadPreferences())
        val rawPrefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        rawPrefs.edit().putString("user_prefs_v1", """{"soundEnabled":false}""").apply()
        val old = storage.loadPreferences()
        assertEquals(HighlightMode.MIXED.name, old.highlightModeName)
        assertTrue(old.oneTapFinishEnabled)
        assertFalse(old.soundEnabled)
        assertEquals(old, storage.loadPreferences())
        storage.savePreferences(fresh)
        assertEquals(fresh, storage.loadPreferences())

        rawPrefs.edit().putString("user_prefs_v1", """{"voicePersonaName":"SUN_SPARK"}""").apply()
        assertEquals(fresh.copy(voicePersonaName = VoicePersona.SUN_SPARK.name), storage.loadPreferences())
        rawPrefs.edit().putString("user_prefs_v1", """{"oneTapFinishEnabled":false}""").apply()
        assertEquals(HighlightMode.MIXED.name, storage.loadPreferences().highlightModeName)
        assertFalse(storage.loadPreferences().oneTapFinishEnabled)
    }

    @Test fun hintSurvivesUndoAndRelaunchAndPausedApplyCannotFinish() {
        launch(almostSolved())
        onMain { vm.requestOptimalTeachingStep() }
        awaitState { it.hintsUsed == 1 }
        onMain {
            vm.dismissTeachingStep()
            vm.toggleNotesMode()
            vm.onCellClicked(0)
            vm.onDigitClicked(1)
            vm.onUndoClicked()
            vm.requestOptimalTeachingStep()
        }
        assertEquals(1, awaitState { it.teachingStep != null }.hintsUsed)
        onMain {
            vm.onAppBackgrounded()
            vm.viewModelScope.cancel()
            vm = SudokuViewModel(app)
        }
        awaitState { !it.isLoading }
        onMain { vm.requestOptimalTeachingStep() }
        assertEquals(1, awaitState { it.teachingStep != null }.hintsUsed)
        onMain {
            vm.togglePause()
            vm.applyTeachingStep()
            assertTrue(vm.uiState.value.isPaused)
            assertEquals(0, vm.uiState.value.values[0])
            vm.togglePause()
            vm.applyTeachingStep()
        }
        awaitState { it.stats.totalWins == 1 }
        assertNull(storage.loadGame())
        onMain {
            vm.viewModelScope.cancel()
            vm = SudokuViewModel(app)
        }
        val next = awaitState { !it.isLoading }
        assertFalse(next.isSolved)
        assertEquals(1, storage.loadStats().totalWins)
        onMain { assertEquals(next.seed, storage.loadGame()?.seed) }
    }

    @Test fun pinnedDigitControlsBothGrayBlocksAndPlacement() {
        storage.savePreferences(UserPreferences(inputModeName = InputMode.DIGIT_FIRST.name))
        launch(almostSolved())
        onMain { vm.startNewGame(4, DifficultyLevel.ENLIGHTENMENT, seed = 1L) }
        awaitState { !it.isLoading && it.givens[4] == 1 && it.givens[5] == 0 }
        onMain {
            vm.onCellClicked(4)
            vm.onDigitClicked(2)
            assertEquals(2, vm.uiState.value.focusDigit)
            vm.onCellClicked(5)
            assertEquals(2, vm.uiState.value.values[5])
            assertEquals(0, vm.uiState.value.mistakes)
            assertTrue(vm.uiState.value.hasStarted)
        }
    }

    @Test fun loadingInBackgroundLeavesNewBoardPaused() {
        launch(almostSolved())
        onMain {
            vm.startNewGame(9, DifficultyLevel.MASTER, seed = 42L)
            vm.onAppBackgrounded()
        }
        val generated = awaitState { !it.isLoading && it.seed == 42L }
        assertTrue(generated.isPaused)
        val tick = runBlocking { withTimeoutOrNull(1250) { vm.uiState.first { it.elapsedSeconds > 0 } } }
        assertNull(tick)
        onMain {
            vm.onAppForegrounded()
            assertTrue(vm.uiState.value.isPaused)
            vm.resumeIfPaused()
        }
        awaitState { it.elapsedSeconds > 0 }
    }

    @Test fun pausedAutoFinishResumesAfterRestoreAndCelebratesOnce() {
        storage.savePreferences(UserPreferences(autoCheckMistakes = false, oneTapFinishEnabled = true))
        val base = almostSolved()
        val values = base.solution.toMutableList().apply {
            for (i in listOf(0, 5, 10, 15)) this[i] = 0
        }
        launch(base.copy(givens = values.toMutableList().apply { this[1] = 0 }, values = values, hasStarted = true))
        onMain {
            vm.triggerOneTapFinish()
            vm.togglePause()
        }
        val frozen = vm.uiState.value
        assertTrue(frozen.isAutoFinishing && frozen.isPaused)
        assertTrue(frozen.autoFinishSteps.size in 1..3)
        val unexpectedMove = runBlocking {
            withTimeoutOrNull(400) { vm.uiState.first { it.values != frozen.values || it.isSolved } }
        }
        assertNull(unexpectedMove)
        onMain {
            vm.onAppBackgrounded()
            vm.viewModelScope.cancel()
            vm = SudokuViewModel(app)
        }
        val restored = awaitState { !it.isLoading }
        assertEquals(frozen.values, restored.values)
        assertTrue(restored.isAutoFinishing && restored.isPaused)
        var victories = 0
        onMain {
            vm.viewModelScope.launch { vm.feedbackEvents.collect { if (it == FeedbackEvent.VICTORY) victories++ } }
            vm.resumeIfPaused()
        }
        awaitState { it.stats.totalWins == 1 }
        onMain {
            assertEquals(base.solution, vm.uiState.value.values)
            assertEquals(1, victories)
            assertNull(storage.loadGame())
        }
    }

    @Test fun streakDependsOnActualEditsEvenAfterUndoAndRestore() {
        storage.recordWin(4, 0, 10)
        launch(almostSolved().copy(elapsedSeconds = 10))
        onMain {
            vm.onCellClicked(0)
            assertFalse(vm.uiState.value.hasStarted)
            vm.startDailyChallenge(2026, 11, 29)
        }
        val daily = awaitState { !it.isLoading && it.isDaily }
        assertEquals(1, daily.stats.currentStreak)
        onMain {
            vm.toggleNotesMode()
            vm.onCellClicked(daily.values.indexOf(0))
            vm.onDigitClicked(1)
            vm.onUndoClicked()
            assertEquals(daily.notes, vm.uiState.value.notes)
            assertTrue(vm.uiState.value.hasStarted)
            vm.onAppBackgrounded()
            vm.viewModelScope.cancel()
            vm = SudokuViewModel(app)
        }
        assertTrue(awaitState { !it.isLoading }.hasStarted)
        onMain { vm.startNextPuzzle() }
        val next = awaitState { !it.isLoading && !it.isDaily }
        assertEquals(0, next.stats.currentStreak)
        assertFalse(next.hasStarted)
    }

    @Test fun freeEditOnlyRevealsOnExplicitRequest() {
        val givens = "007020060400005092050040080060700000301000006500068000290001500005000030000070000"
        val values = "987123465413685792652947080860710050301059806500368010296031500745090030138570000"
        val answer = "987123465413685792652947381864712953321459876579368214296831547745296138138574629"
        val saved = SavedGameState(
            size = 9, difficultyCode = 4, seed = 17, isJigsaw = false,
            regions = List(81) { (it / 27) * 3 + (it % 9) / 3 },
            givens = givens.map { it.digitToInt() }, values = values.map { it.digitToInt() },
            notes = List(81) { 0 }, solution = answer.map { it.digitToInt() },
            rating = 0, elapsedSeconds = 0, mistakes = 0, gameModeName = GameMode.PRACTICE.name
        )
        storage.savePreferences(UserPreferences(autoCheckMistakes = false))
        launch(saved)
        onMain { vm.requestOptimalTeachingStep() }
        val state = awaitState { it.teachingStep != null }
        assertEquals(TeachingAction.NoLogicalStep, state.teachingStep?.action)
        assertEquals("no_step", state.teachingStep?.techniqueId)
        assertEquals(0, state.hintsUsed)
        assertTrue(state.boardRequest().solution.isEmpty())
        val cell = saved.values.indexOf(0)
        onMain {
            vm.togglePause()
            vm.revealOneCell()
            assertEquals(saved.values, vm.uiState.value.values)
            vm.togglePause()
            vm.revealOneCell()
            assertEquals(saved.solution[cell], vm.uiState.value.values[cell])
            assertTrue(vm.uiState.value.canUndo)
            vm.onUndoClicked()
            assertEquals(saved.values, vm.uiState.value.values)
        }
    }
}
