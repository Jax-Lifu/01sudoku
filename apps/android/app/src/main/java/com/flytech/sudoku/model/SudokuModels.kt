package com.flytech.sudoku.model

import androidx.annotation.StringRes
import com.flytech.sudoku.R
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class DifficultyLevel(
    val code: Int,
    val labelZh: String,
    val subtitleZh: String,
    @StringRes val labelRes: Int,
    @StringRes val subtitleRes: Int,
    @StringRes val compactSubtitleRes: Int
) {
    @SerialName("enlightenment")
    ENLIGHTENMENT(
        0, "启蒙", "唯一余数 · 轻松上手",
        R.string.diff_enlightenment, R.string.diff_enlightenment_sub, R.string.diff_compact_enlightenment_sub
    ),

    @SerialName("beginner")
    BEGINNER(
        1, "入门", "宫/行/列基础排除",
        R.string.diff_beginner, R.string.diff_beginner_sub, R.string.diff_compact_beginner_sub
    ),

    @SerialName("intermediate")
    INTERMEDIATE(
        2, "进阶", "区块排除 · 显性数对",
        R.string.diff_intermediate, R.string.diff_intermediate_sub, R.string.diff_compact_intermediate_sub
    ),

    @SerialName("expert")
    EXPERT(
        3, "高手", "隐性数对 · X-Wing",
        R.string.diff_expert, R.string.diff_expert_sub, R.string.diff_compact_expert_sub
    ),

    @SerialName("master")
    MASTER(
        4, "大师", "XY-Wing",
        R.string.diff_master, R.string.diff_master_sub, R.string.diff_compact_master_sub
    );

    @StringRes
    fun subtitleResForSize(size: Int): Int =
        if (size == 4 || size == 6) compactSubtitleRes else subtitleRes

    companion object {
        fun fromCode(code: Int): DifficultyLevel =
            entries.firstOrNull { it.code == code } ?: ENLIGHTENMENT
    }
}

enum class AppThemeMode(val labelZh: String, @StringRes val labelRes: Int) {
    LIGHT("经典白", R.string.theme_light),
    PAPER("护眼纸", R.string.theme_paper),
    DARK("深邃夜", R.string.theme_dark)
}

enum class InputMode(val labelZh: String, @StringRes val labelRes: Int) {
    CELL_FIRST("先选格", R.string.input_cell_first),
    DIGIT_FIRST("先锁数", R.string.input_digit_first)
}

enum class HighlightMode(val labelZh: String, @StringRes val labelRes: Int) {
    THREE_COLOR("三色", R.string.highlight_three_color),
    GRAY_BLOCK("灰色", R.string.highlight_gray_block),
    MIXED("混合", R.string.highlight_mixed),
    OFF("关闭", R.string.highlight_off)
}

enum class GameMode(
    @StringRes val labelRes: Int,
    @StringRes val descRes: Int
) {
    PRACTICE(R.string.mode_practice, R.string.mode_practice_desc),
    CHALLENGE(R.string.mode_challenge, R.string.mode_challenge_desc)
}

enum class AppLanguage(val tag: String?, @StringRes val labelRes: Int) {
    SYSTEM(null, R.string.lang_system),
    ZH("zh", R.string.lang_zh),
    EN("en", R.string.lang_en),
    JA("ja", R.string.lang_ja),
    KO("ko", R.string.lang_ko)
}

enum class VoicePersona(
    @StringRes val labelRes: Int,
    val assetDir: String,
    val ttsPitch: Float,
    val ttsRate: Float
) {
    DOUBAO_CANCAN(R.string.voice_doubao_cancan, "doubao_cancan", 1.12f, 1.05f),
    SUN_SPARK(R.string.voice_sun_spark, "sun_spark", 1.22f, 1.12f),
    WARM_STORYTELLER(R.string.voice_warm_storyteller, "warm_storyteller", 0.98f, 0.91f),
    EXPLORER_GUIDE(R.string.voice_explorer_guide, "explorer_guide", 0.86f, 0.98f)
}

@Serializable
data class GamePayload(
    val size: Int,
    val difficulty: DifficultyLevel,
    val difficultyLabel: String,
    val seed: Long,
    val isJigsaw: Boolean,
    val regions: List<Int>,
    val givens: List<Int>,
    val values: List<Int>,
    val notes: List<Int>,
    val solution: List<Int>,
    val rating: Int
)

@Serializable
data class BoardStateRequest(
    val size: Int,
    val regions: List<Int>,
    val values: List<Int>,
    val notes: List<Int> = emptyList(),
    val solution: List<Int> = emptyList()
)

@Serializable
data class BoardCheckResponse(
    val conflictIndices: List<Int>,
    val wrongIndices: List<Int>,
    val remainingCounts: List<Int>,
    val isSolved: Boolean
)

@Serializable
data class AutoCandidatesResponse(
    val candidates: List<Int>
)

@Serializable
data class CandidateElimination(
    val cellIndex: Int,
    val digits: List<Int>
)

@Serializable
sealed class TeachingAction {
    @Serializable
    @SerialName("place_value")
    data class PlaceValue(
        @SerialName("cell_index") val cellIndex: Int,
        val row: Int,
        val col: Int,
        val value: Int
    ) : TeachingAction()

    @Serializable
    @SerialName("eliminate_candidates")
    data class EliminateCandidates(
        val eliminations: List<CandidateElimination>
    ) : TeachingAction()

    @Serializable
    @SerialName("already_solved")
    data object AlreadySolved : TeachingAction()

    @Serializable
    @SerialName("no_logical_step")
    data object NoLogicalStep : TeachingAction()

    @Serializable
    @SerialName("fix_mistake")
    data class FixMistake(
        @SerialName("cell_index") val cellIndex: Int,
        val row: Int,
        val col: Int,
        @SerialName("wrong_value") val wrongValue: Int,
        @SerialName("correct_value") val correctValue: Int
    ) : TeachingAction()
}

@Serializable
data class TeachingStep(
    val techniqueId: String,
    val techniqueName: String,
    val difficultyLevel: Int,
    val title: String,
    val explanation: String,
    val primaryCells: List<Int>,
    val causeCells: List<Int>,
    val scopeType: String,
    val scopeIndex: Int? = null,
    val action: TeachingAction
)

@Serializable
data class NativeErrorResponse(
    val error: String
)

@Serializable
data class SavedBoardSnapshot(
    val values: List<Int>,
    val notes: List<Int>
)

@Serializable
data class SavedGameState(
    val size: Int,
    val difficultyCode: Int,
    val seed: Long,
    val isJigsaw: Boolean,
    val regions: List<Int>,
    val givens: List<Int>,
    val values: List<Int>,
    val notes: List<Int>,
    val solution: List<Int>,
    val rating: Int,
    val elapsedSeconds: Long,
    val mistakes: Int,
    val isDaily: Boolean = false,
    val dailyDateKey: String? = null,
    val hintsUsed: Int = 0,
    val hintedBoards: Set<String> = emptySet(),
    val undoHistory: List<SavedBoardSnapshot> = emptyList(),
    val gameModeName: String = GameMode.PRACTICE.name,
    val hasStarted: Boolean = values != givens || notes.any { it != 0 } || mistakes > 0 || undoHistory.isNotEmpty(),
    val autoFinishInProgress: Boolean = false
)

@Serializable
data class RecordBucket(
    val wins: Int = 0,
    val bestTimeSeconds: Long? = null,
    val totalTimeSeconds: Long = 0,
    val perfectWins: Int = 0,
    val totalHints: Int = 0
)

@Serializable
data class GameStats(
    val totalWins: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val perfectWins: Int = 0,
    val challengeWins: Int = 0,
    val totalHints: Int = 0,
    /** Key format: "${size}x${size}_${difficultyCode}" */
    val buckets: Map<String, RecordBucket> = emptyMap(),
    /** ISO dates ("YYYY-MM-DD") completed in Daily Challenge. */
    val completedDailyDates: Set<String> = emptySet()
)

@Serializable
data class UserPreferences(
    val threeColorAssistEnabled: Boolean = true,
    val highlightModeName: String = HighlightMode.THREE_COLOR.name,
    val autoCheckMistakes: Boolean = true,
    val oneTapFinishEnabled: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val themeModeName: String = AppThemeMode.LIGHT.name,
    val inputModeName: String = InputMode.CELL_FIRST.name,
    val languageName: String = AppLanguage.SYSTEM.name,
    val gameModeName: String = GameMode.PRACTICE.name,
    val voicePersonaName: String = VoicePersona.DOUBAO_CANCAN.name
)
