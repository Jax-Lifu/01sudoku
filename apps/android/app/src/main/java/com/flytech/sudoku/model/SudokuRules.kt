package com.flytech.sudoku.model

import java.util.Calendar

data class AutoFinishStep(
    val cellIndex: Int,
    val digit: Int
)

/**
 * Pure, platform-agnostic Sudoku game rules and endgame deduction helpers.
 */
object SudokuRules {
    const val CHALLENGE_MAX_MISTAKES = 3
    const val DAILY_SIZE = 9

    fun dailyDifficultyForDate(year: Int, month: Int, day: Int): DifficultyLevel {
        val dow = Calendar.getInstance().apply { set(year, month - 1, day) }
            .get(Calendar.DAY_OF_WEEK)
        return when (dow) {
            Calendar.MONDAY, Calendar.TUESDAY -> DifficultyLevel.BEGINNER
            Calendar.WEDNESDAY, Calendar.THURSDAY -> DifficultyLevel.INTERMEDIATE
            Calendar.FRIDAY, Calendar.SATURDAY -> DifficultyLevel.EXPERT
            else -> DifficultyLevel.MASTER
        }
    }

    /**
     * Pure-logic Full-House Cascade solver: never inspects `solution`, so it is safe in Free-Edit Mode.
     * Requires at least one player placement (`values != givens`). Returns an ordered list of fills
     * if every remaining empty cell can be deduced solely by single-empty-cell rows, columns, or
     * regions without conflicts; otherwise returns emptyList().
     */
    fun computeFullHouseCascade(
        size: Int,
        regions: List<Int>,
        givens: List<Int>,
        values: List<Int>
    ): List<AutoFinishStep> {
        if (size <= 0 || values.size != size * size || regions.size != size * size) {
            return emptyList()
        }
        if (givens.size == values.size && values == givens) {
            return emptyList()
        }
        val work = values.toIntArray()
        var emptyCount = work.count { it == 0 }
        if (emptyCount == 0) return emptyList()

        val fullMask = (1 shl size) - 1
        val rowMasks = IntArray(size)
        val colMasks = IntArray(size)
        val boxMasks = IntArray(size)

        for (i in work.indices) {
            val v = work[i]
            if (v == 0) continue
            if (v !in 1..size) return emptyList()
            val bit = 1 shl (v - 1)
            val r = i / size
            val c = i % size
            val b = regions[i]
            if (b !in 0 until size) return emptyList()
            if ((rowMasks[r] and bit) != 0 || (colMasks[c] and bit) != 0 || (boxMasks[b] and bit) != 0) {
                return emptyList()
            }
            rowMasks[r] = rowMasks[r] or bit
            colMasks[c] = colMasks[c] or bit
            boxMasks[b] = boxMasks[b] or bit
        }

        val boxCells = Array(size) { ArrayList<Int>(size) }
        for (i in regions.indices) {
            val reg = regions[i]
            if (reg !in 0 until size) return emptyList()
            boxCells[reg].add(i)
        }

        val steps = ArrayList<AutoFinishStep>(emptyCount)

        fun tryPlace(idx: Int): Boolean {
            val r = idx / size
            val c = idx % size
            val b = regions[idx]
            val used = rowMasks[r] or colMasks[c] or boxMasks[b]
            val available = fullMask and used.inv()
            if (Integer.bitCount(available) != 1) return false
            val digit = Integer.numberOfTrailingZeros(available) + 1
            val bit = 1 shl (digit - 1)
            work[idx] = digit
            rowMasks[r] = rowMasks[r] or bit
            colMasks[c] = colMasks[c] or bit
            boxMasks[b] = boxMasks[b] or bit
            emptyCount--
            steps.add(AutoFinishStep(idx, digit))
            return true
        }

        while (emptyCount > 0) {
            var progressed = false

            // Check rows
            for (r in 0 until size) {
                var emptyIdx = -1
                var count = 0
                for (c in 0 until size) {
                    val idx = r * size + c
                    if (work[idx] == 0) {
                        emptyIdx = idx
                        count++
                        if (count > 1) break
                    }
                }
                if (count == 1) {
                    if (!tryPlace(emptyIdx)) return emptyList()
                    progressed = true
                }
            }

            // Check cols
            for (c in 0 until size) {
                var emptyIdx = -1
                var count = 0
                for (r in 0 until size) {
                    val idx = r * size + c
                    if (work[idx] == 0) {
                        emptyIdx = idx
                        count++
                        if (count > 1) break
                    }
                }
                if (count == 1) {
                    if (!tryPlace(emptyIdx)) return emptyList()
                    progressed = true
                }
            }

            // Check regions
            for (b in 0 until size) {
                var emptyIdx = -1
                var count = 0
                for (idx in boxCells[b]) {
                    if (work[idx] == 0) {
                        emptyIdx = idx
                        count++
                        if (count > 1) break
                    }
                }
                if (count == 1) {
                    if (!tryPlace(emptyIdx)) return emptyList()
                    progressed = true
                }
            }

            if (!progressed) {
                return emptyList()
            }
        }

        return steps
    }
}
