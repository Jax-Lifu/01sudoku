package com.flytech.sudoku.data

import android.content.Context
import com.flytech.sudoku.model.GameStats
import com.flytech.sudoku.model.HighlightMode
import com.flytech.sudoku.model.RecordBucket
import com.flytech.sudoku.model.SavedGameState
import com.flytech.sudoku.model.UserPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

class GameStorage(context: Context) {
    private val prefs = context.getSharedPreferences("rust_compose_sudoku_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val preferencesJson = Json(json) { encodeDefaults = true }

    // Call mutations on the ViewModel main thread. apply() publishes in order and writes disk asynchronously.
    fun saveGame(state: SavedGameState) {
        prefs.edit().putString(KEY_SAVED_GAME, json.encodeToString(state)).apply()
    }

    fun loadGame(): SavedGameState? {
        val raw = prefs.getString(KEY_SAVED_GAME, null) ?: return null
        return runCatching { json.decodeFromString<SavedGameState>(raw) }.getOrNull()
    }

    fun savePreferences(userPrefs: UserPreferences) {
        prefs.edit().putString(KEY_PREFS, preferencesJson.encodeToString(userPrefs)).apply()
    }

    fun loadPreferences(): UserPreferences {
        val raw = prefs.getString(KEY_PREFS, null) ?: return UserPreferences()
        return runCatching {
            val fields = preferencesJson.parseToJsonElement(raw).jsonObject
            val decoded = preferencesJson.decodeFromJsonElement<UserPreferences>(fields)
            if ("highlightModeName" in fields && "oneTapFinishEnabled" in fields) return decoded

            // Both earlier writers omitted defaults. These fields/values could only be
            // emitted by 0.0.3. Ambiguous records retain the 0.0.2 defaults on upgrade.
            val usesNewDefaults = "voicePersonaName" in fields ||
                fields["highlightModeName"] == JsonPrimitive(HighlightMode.MIXED.name) ||
                fields["oneTapFinishEnabled"] == JsonPrimitive(true)
            val migrated = if (usesNewDefaults) decoded else decoded.copy(
                highlightModeName = if ("highlightModeName" in fields) decoded.highlightModeName else HighlightMode.MIXED.name,
                oneTapFinishEnabled = if ("oneTapFinishEnabled" in fields) decoded.oneTapFinishEnabled else true
            )
            migrated.also(::savePreferences)
        }.getOrDefault(UserPreferences())
    }

    fun loadStats(): GameStats {
        val raw = prefs.getString(KEY_STATS, null) ?: return GameStats()
        return runCatching { json.decodeFromString<GameStats>(raw) }.getOrDefault(GameStats())
    }

    fun recordWin(
        size: Int,
        difficultyCode: Int,
        elapsedSeconds: Long,
        dailyDateKey: String? = null,
        mistakes: Int = 0,
        hintsUsed: Int = 0,
        isChallenge: Boolean = false
    ): GameStats {
        val current = loadStats()
        val key = "${size}x${size}_$difficultyCode"
        val oldBucket = current.buckets[key] ?: RecordBucket()
        val isPerfect = mistakes == 0
        val updatedBucket = RecordBucket(
            wins = oldBucket.wins + 1,
            bestTimeSeconds = oldBucket.bestTimeSeconds?.let { minOf(it, elapsedSeconds) } ?: elapsedSeconds,
            totalTimeSeconds = oldBucket.totalTimeSeconds + elapsedSeconds,
            perfectWins = oldBucket.perfectWins + if (isPerfect) 1 else 0,
            totalHints = oldBucket.totalHints + hintsUsed
        )
        val newStreak = current.currentStreak + 1
        val updatedDates = if (dailyDateKey != null) {
            current.completedDailyDates + dailyDateKey
        } else {
            current.completedDailyDates
        }
        val updated = current.copy(
            totalWins = current.totalWins + 1,
            currentStreak = newStreak,
            bestStreak = maxOf(current.bestStreak, newStreak),
            perfectWins = current.perfectWins + if (isPerfect) 1 else 0,
            challengeWins = current.challengeWins + if (isChallenge) 1 else 0,
            totalHints = current.totalHints + hintsUsed,
            buckets = current.buckets + (key to updatedBucket),
            completedDailyDates = updatedDates
        )
        prefs.edit().putString(KEY_STATS, json.encodeToString(updated)).remove(KEY_SAVED_GAME).apply()
        return updated
    }

    fun resetStreak(clearGame: Boolean = false): GameStats {
        val current = loadStats()
        if (current.currentStreak == 0 && !clearGame) return current
        val updated = current.copy(currentStreak = 0)
        val editor = prefs.edit().putString(KEY_STATS, json.encodeToString(updated))
        if (clearGame) editor.remove(KEY_SAVED_GAME)
        editor.apply()
        return updated
    }

    companion object {
        private const val KEY_SAVED_GAME = "saved_game_v1"
        private const val KEY_PREFS = "user_prefs_v1"
        private const val KEY_STATS = "game_stats_v1"
    }
}
