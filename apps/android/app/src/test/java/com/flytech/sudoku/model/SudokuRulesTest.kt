package com.flytech.sudoku.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuRulesTest {

    // 4x4 rectangular 2x2 regions
    private val regions4 = listOf(
        0, 0, 1, 1,
        0, 0, 1, 1,
        2, 2, 3, 3,
        2, 2, 3, 3
    )

    // Valid solved 4x4 grid:
    // 1 2 | 3 4
    // 3 4 | 1 2
    // ----+----
    // 2 1 | 4 3
    // 4 3 | 2 1
    private val solved4 = listOf(
        1, 2, 3, 4,
        3, 4, 1, 2,
        2, 1, 4, 3,
        4, 3, 2, 1
    )

    @Test
    fun dailyDifficultyForDate_mapsAllSevenDaysOfWeek() {
        // 2026-11-30 is Monday, 2026-12-06 is Sunday
        assertEquals(DifficultyLevel.BEGINNER, SudokuRules.dailyDifficultyForDate(2026, 11, 30)) // Mon
        assertEquals(DifficultyLevel.BEGINNER, SudokuRules.dailyDifficultyForDate(2026, 12, 1))  // Tue
        assertEquals(DifficultyLevel.INTERMEDIATE, SudokuRules.dailyDifficultyForDate(2026, 12, 2)) // Wed
        assertEquals(DifficultyLevel.INTERMEDIATE, SudokuRules.dailyDifficultyForDate(2026, 12, 3)) // Thu
        assertEquals(DifficultyLevel.EXPERT, SudokuRules.dailyDifficultyForDate(2026, 12, 4))   // Fri
        assertEquals(DifficultyLevel.EXPERT, SudokuRules.dailyDifficultyForDate(2026, 12, 5))   // Sat
        assertEquals(DifficultyLevel.MASTER, SudokuRules.dailyDifficultyForDate(2026, 12, 6))   // Sun
    }

    @Test
    fun computeFullHouseCascade_returnsEmptyOnMoveZero() {
        val board = solved4.toMutableList().apply { this[0] = 0 }
        val steps = SudokuRules.computeFullHouseCascade(
            size = 4,
            regions = regions4,
            givens = board,
            values = board
        )
        assertTrue(steps.isEmpty())
    }

    @Test
    fun computeFullHouseCascade_returnsEmptyWhenBoardHasConflict() {
        val givens = List(16) { 0 }
        val board = solved4.toMutableList().apply {
            this[0] = 2 // conflicts with col/row/box digit 2
            this[15] = 0
        }
        val steps = SudokuRules.computeFullHouseCascade(
            size = 4,
            regions = regions4,
            givens = givens,
            values = board
        )
        assertTrue(steps.isEmpty())
    }

    @Test
    fun computeFullHouseCascade_returnsEmptyWhenNotDeducibleByFullHouseAlone() {
        // Leave all 4 cells of Box 0 empty (0, 1, 4, 5):
        // Row 0 has 2 empty, Row 1 has 2 empty, Col 0 has 2 empty, Col 1 has 2 empty, Box 0 has 4 empty.
        val givens = List(16) { 0 }
        val board = solved4.toMutableList().apply {
            this[0] = 0
            this[1] = 0
            this[4] = 0
            this[5] = 0
        }
        val steps = SudokuRules.computeFullHouseCascade(
            size = 4,
            regions = regions4,
            givens = givens,
            values = board
        )
        assertTrue(steps.isEmpty())
    }

    @Test
    fun computeFullHouseCascade_solvesChainedSingleEmptyUnitsInOrder() {
        // Leave cells 3 (row 0), 7 (col 3 -> after 3 is filled, box 1/col 3 has 1 empty),
        // and 15 (col 3/row 3) empty:
        // Row 0 has only cell 3 empty -> resolves 4.
        // Then Box 1 has only cell 7 empty -> resolves 2.
        // Then Col 3 has only cell 15 empty -> resolves 1.
        val givens = solved4.toMutableList().apply {
            this[12] = 0
            this[3] = 0
            this[7] = 0
            this[15] = 0
        }
        val values = solved4.toMutableList().apply {
            // Player already placed cell 12
            this[3] = 0
            this[7] = 0
            this[15] = 0
        }
        val steps = SudokuRules.computeFullHouseCascade(
            size = 4,
            regions = regions4,
            givens = givens,
            values = values
        )
        assertEquals(
            listOf(
                AutoFinishStep(3, 4),
                AutoFinishStep(7, 2),
                AutoFinishStep(15, 1)
            ),
            steps
        )
    }
}
