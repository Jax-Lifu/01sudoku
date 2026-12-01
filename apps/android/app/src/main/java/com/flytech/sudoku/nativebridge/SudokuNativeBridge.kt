package com.flytech.sudoku.nativebridge

import com.flytech.sudoku.model.AutoCandidatesResponse
import com.flytech.sudoku.model.BoardCheckResponse
import com.flytech.sudoku.model.BoardStateRequest
import com.flytech.sudoku.model.GamePayload
import com.flytech.sudoku.model.NativeErrorResponse
import com.flytech.sudoku.model.TeachingStep
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * JNI bridge to the Rust `libsudoku_core.so` engine.
 */
object SudokuNativeBridge {

    private val json = Json {
        ignoreUnknownKeys = true
        classDiscriminator = "type"
    }

    @Volatile
    private var nativeLoaded: Boolean = false

    @Volatile
    private var loadError: String? = null

    init {
        try {
            System.loadLibrary("sudoku_core")
            nativeLoaded = true
        } catch (e: UnsatisfiedLinkError) {
            nativeLoaded = false
            loadError = "未找到 Rust 原生库 libsudoku_core.so，请先运行 tools/scripts/build_rust_android.sh 编译。(${e.message})"
        }
    }

    fun isAvailable(): Boolean = nativeLoaded
    fun getLoadError(): String? = loadError

    private external fun nativeGetEngineVersion(): String
    private external fun nativeDifficultyCounts(): String
    private external fun nativeNewGame(size: Int, difficulty: Int, seed: Long): String
    private external fun nativeCheckBoard(boardJson: String): String
    private external fun nativeAutoCandidates(boardJson: String): String
    private external fun nativeGetTeachingStep(boardJson: String): String
    private external fun nativeSolveBoard(boardJson: String): String

    private fun ensureLoaded() {
        if (!nativeLoaded) {
            throw IllegalStateException(loadError ?: "Native library libsudoku_core.so not loaded")
        }
    }

    private inline fun <reified T> decodeOrThrow(raw: String): T {
        if (raw.trimStart().startsWith("{\"error\":")) {
            val err = runCatching { json.decodeFromString<NativeErrorResponse>(raw) }.getOrNull()
            if (err != null) {
                throw IllegalStateException("Rust 引擎错误: ${err.error}")
            }
        }
        return json.decodeFromString(raw)
    }

    fun getEngineVersion(): String {
        ensureLoaded()
        return nativeGetEngineVersion()
    }

    fun difficultyCounts(): List<Int> {
        ensureLoaded()
        return decodeOrThrow(nativeDifficultyCounts())
    }

    fun newGame(size: Int, difficultyCode: Int, seed: Long = 0L): GamePayload {
        ensureLoaded()
        val raw = nativeNewGame(size, difficultyCode, seed)
        return decodeOrThrow(raw)
    }

    fun checkBoard(req: BoardStateRequest): BoardCheckResponse {
        ensureLoaded()
        val raw = nativeCheckBoard(json.encodeToString(req))
        return decodeOrThrow(raw)
    }

    fun autoCandidates(req: BoardStateRequest): AutoCandidatesResponse {
        ensureLoaded()
        val raw = nativeAutoCandidates(json.encodeToString(req))
        return decodeOrThrow(raw)
    }

    fun getTeachingStep(req: BoardStateRequest): TeachingStep {
        ensureLoaded()
        val raw = nativeGetTeachingStep(json.encodeToString(req))
        return decodeOrThrow(raw)
    }

    fun solveBoard(req: BoardStateRequest): List<Int> {
        ensureLoaded()
        val raw = nativeSolveBoard(json.encodeToString(req))
        return decodeOrThrow(raw)
    }
}
