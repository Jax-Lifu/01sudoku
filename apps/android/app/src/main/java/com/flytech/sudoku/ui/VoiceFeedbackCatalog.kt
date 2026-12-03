package com.flytech.sudoku.ui

import androidx.annotation.StringRes
import com.flytech.sudoku.R
import com.flytech.sudoku.model.DifficultyLevel
import kotlin.random.Random

data class VoiceLine(
    val clipId: String,
    @StringRes val textRes: Int
)

object VoiceFeedbackCatalog {
    private val generalPraiseLines = listOf(
        VoiceLine("praise_1", R.string.victory_praise_1),
        VoiceLine("praise_2", R.string.victory_praise_2),
        VoiceLine("praise_3", R.string.victory_praise_3),
        VoiceLine("praise_4", R.string.victory_praise_perfect)
    )

    private val perfectLines = listOf(
        VoiceLine("victory_perfect_1", R.string.victory_perfect_1),
        VoiceLine("victory_perfect_2", R.string.victory_perfect_2)
    )

    private val enlightenmentLines = listOf(
        VoiceLine("victory_enlightenment_1", R.string.victory_enlightenment_1),
        VoiceLine("victory_enlightenment_2", R.string.victory_enlightenment_2),
        VoiceLine("victory_enlightenment_3", R.string.victory_enlightenment_3)
    )

    private val beginnerLines = listOf(
        VoiceLine("victory_beginner_1", R.string.victory_beginner_1),
        VoiceLine("victory_beginner_2", R.string.victory_beginner_2),
        VoiceLine("victory_beginner_3", R.string.victory_beginner_3)
    )

    private val intermediateLines = listOf(
        VoiceLine("victory_intermediate_1", R.string.victory_intermediate_1),
        VoiceLine("victory_intermediate_2", R.string.victory_intermediate_2),
        VoiceLine("victory_intermediate_3", R.string.victory_intermediate_3)
    )

    private val expertLines = listOf(
        VoiceLine("victory_expert_1", R.string.victory_expert_1),
        VoiceLine("victory_expert_2", R.string.victory_expert_2),
        VoiceLine("victory_expert_3", R.string.victory_expert_3)
    )

    private val masterLines = listOf(
        VoiceLine("victory_master_1", R.string.victory_master_1),
        VoiceLine("victory_master_2", R.string.victory_master_2),
        VoiceLine("victory_master_3", R.string.victory_master_3)
    )

    private val wrongLines = listOf(
        VoiceLine("wrong_1", R.string.encourage_wrong_1),
        VoiceLine("wrong_2", R.string.encourage_wrong_2),
        VoiceLine("wrong_3", R.string.encourage_wrong_3),
        VoiceLine("wrong_4", R.string.encourage_wrong_4),
        VoiceLine("wrong_5", R.string.encourage_wrong_5),
        VoiceLine("wrong_6", R.string.encourage_wrong_6)
    )

    private val gameOverLines = listOf(
        VoiceLine("gameover_1", R.string.encourage_gameover_1),
        VoiceLine("gameover_2", R.string.encourage_gameover_2),
        VoiceLine("gameover_3", R.string.encourage_gameover_3)
    )

    fun victoryPool(difficulty: DifficultyLevel, isPerfect: Boolean): List<VoiceLine> {
        val diffLines = when (difficulty) {
            DifficultyLevel.ENLIGHTENMENT -> enlightenmentLines
            DifficultyLevel.BEGINNER -> beginnerLines
            DifficultyLevel.INTERMEDIATE -> intermediateLines
            DifficultyLevel.EXPERT -> expertLines
            DifficultyLevel.MASTER -> masterLines
        }
        return if (isPerfect) {
            perfectLines + diffLines + listOf(generalPraiseLines[0], generalPraiseLines[3])
        } else {
            diffLines + generalPraiseLines
        }
    }

    fun wrongPool(): List<VoiceLine> = wrongLines

    fun gameOverPool(): List<VoiceLine> = gameOverLines

    fun previewPool(): List<VoiceLine> = generalPraiseLines
}

class NonRepeatingVoicePicker(private val random: Random = Random.Default) {
    private val queuesByKey = mutableMapOf<String, ArrayDeque<VoiceLine>>()
    private val lastClipByKey = mutableMapOf<String, String>()

    fun next(poolKey: String, pool: List<VoiceLine>): VoiceLine {
        require(pool.isNotEmpty()) { "Voice pool must not be empty" }
        val queue = queuesByKey.getOrPut(poolKey) { ArrayDeque() }
        if (queue.isEmpty()) {
            val shuffled = pool.shuffled(random).toMutableList()
            val lastId = lastClipByKey[poolKey]
            if (shuffled.size > 1 && shuffled.first().clipId == lastId) {
                val tmp = shuffled[0]
                shuffled[0] = shuffled[shuffled.lastIndex]
                shuffled[shuffled.lastIndex] = tmp
            }
            queue.addAll(shuffled)
        }
        val picked = queue.removeFirst()
        lastClipByKey[poolKey] = picked.clipId
        return picked
    }
}
