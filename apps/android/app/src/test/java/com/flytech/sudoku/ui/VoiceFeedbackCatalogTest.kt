package com.flytech.sudoku.ui

import com.flytech.sudoku.R
import com.flytech.sudoku.model.DifficultyLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class VoiceFeedbackCatalogTest {

    @Test
    fun victoryPoolsDifferByDifficultyAndHaveSevenUniqueLines() {
        val diffSpecificSets = DifficultyLevel.entries.map { diff ->
            val pool = VoiceFeedbackCatalog.victoryPool(diff, isPerfect = false)
            assertEquals(7, pool.size)
            assertEquals(7, pool.map { it.clipId }.toSet().size)
            assertTrue(pool.none { it.textRes in setOf(R.string.victory_perfect_1, R.string.victory_perfect_2) })
            assertEquals(R.string.victory_praise_4, pool.single { it.clipId == "praise_4" }.textRes)
            pool.take(3).map { it.clipId }.toSet()
        }
        assertEquals(DifficultyLevel.entries.size, diffSpecificSets.toSet().size)

        for (diff in DifficultyLevel.entries) {
            val perfectPool = VoiceFeedbackCatalog.victoryPool(diff, isPerfect = true)
            assertEquals(7, perfectPool.size)
            assertEquals(7, perfectPool.map { it.clipId }.toSet().size)
            assertTrue(perfectPool.any { it.clipId == "victory_perfect_1" })
            assertTrue(perfectPool.any { it.clipId == "victory_perfect_2" })
        }
    }

    @Test
    fun wrongAndGameOverPoolsArePopulatedAndUnique() {
        val wrong = VoiceFeedbackCatalog.wrongPool()
        assertEquals(6, wrong.size)
        assertEquals(6, wrong.map { it.clipId }.toSet().size)

        val gameOver = VoiceFeedbackCatalog.gameOverPool()
        assertEquals(3, gameOver.size)
        assertEquals(3, gameOver.map { it.clipId }.toSet().size)
    }

    @Test
    fun nonRepeatingPickerExhaustsFullCycleAndAvoidsBoundaryRepeats() {
        val picker = NonRepeatingVoicePicker(Random(42))
        val pool = VoiceFeedbackCatalog.victoryPool(DifficultyLevel.INTERMEDIATE, isPerfect = false)

        val firstCycle = List(pool.size) { picker.next("test_victory", pool).clipId }
        assertEquals(pool.map { it.clipId }.toSet(), firstCycle.toSet())

        val secondCycle = List(pool.size) { picker.next("test_victory", pool).clipId }
        assertEquals(pool.map { it.clipId }.toSet(), secondCycle.toSet())
        assertNotEquals(firstCycle.last(), secondCycle.first())

        var prev = secondCycle.last()
        repeat(20) {
            val next = picker.next("test_victory", pool).clipId
            assertNotEquals(prev, next)
            prev = next
        }
    }
}
