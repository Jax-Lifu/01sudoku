use std::panic::{catch_unwind, AssertUnwindSafe};

use jni::objects::{JClass, JString};
use jni::sys::{jint, jlong, jstring};
use jni::JNIEnv;

use engine_core::engine;
use engine_core::model::{BoardStateRequest, ErrorResponse};

fn to_jstring(env: &mut JNIEnv, text: &str) -> jstring {
    env.new_string(text)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn error_json(msg: impl Into<String>) -> String {
    serde_json::to_string(&ErrorResponse { error: msg.into() })
        .unwrap_or_else(|_| r#"{"error":"serialization_failed"}"#.to_string())
}

fn run_safe<F>(env: &mut JNIEnv, f: F) -> jstring
where
    F: FnOnce(&mut JNIEnv) -> Result<String, String>,
{
    let result = catch_unwind(AssertUnwindSafe(|| f(env)));
    let payload = match result {
        Ok(Ok(json)) => json,
        Ok(Err(err)) => error_json(err),
        Err(_) => error_json("Rust native engine panicked unexpectedly"),
    };
    to_jstring(env, &payload)
}

fn read_jstring(env: &mut JNIEnv, input: &JString) -> Result<String, String> {
    env.get_string(input)
        .map(|s| s.into())
        .map_err(|e| format!("Failed to read JNI string: {}", e))
}

#[no_mangle]
pub extern "system" fn Java_com_flytech_sudoku_nativebridge_SudokuNativeBridge_nativeGetEngineVersion(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    run_safe(&mut env, |_| {
        Ok(format!(
            "sudoku_core v{} (Rust 4x4-9x9 + Human Teaching Engine)",
            env!("CARGO_PKG_VERSION")
        ))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_flytech_sudoku_nativebridge_SudokuNativeBridge_nativeDifficultyCounts(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    run_safe(&mut env, |_| {
        serde_json::to_string(&engine::difficulty_counts()).map_err(|e| e.to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_flytech_sudoku_nativebridge_SudokuNativeBridge_nativeNewGame(
    mut env: JNIEnv,
    _class: JClass,
    size: jint,
    difficulty: jint,
    seed: jlong,
) -> jstring {
    run_safe(&mut env, |_| {
        let game = engine::new_game(size.max(4) as usize, difficulty, seed as u64);
        serde_json::to_string(&game).map_err(|e| e.to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_flytech_sudoku_nativebridge_SudokuNativeBridge_nativeCheckBoard(
    mut env: JNIEnv,
    _class: JClass,
    board_json: JString,
) -> jstring {
    run_safe(&mut env, |env| {
        let raw = read_jstring(env, &board_json)?;
        let req: BoardStateRequest =
            serde_json::from_str(&raw).map_err(|e| format!("Invalid board JSON: {}", e))?;
        let resp = engine::check_board(&req)?;
        serde_json::to_string(&resp).map_err(|e| e.to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_flytech_sudoku_nativebridge_SudokuNativeBridge_nativeAutoCandidates(
    mut env: JNIEnv,
    _class: JClass,
    board_json: JString,
) -> jstring {
    run_safe(&mut env, |env| {
        let raw = read_jstring(env, &board_json)?;
        let req: BoardStateRequest =
            serde_json::from_str(&raw).map_err(|e| format!("Invalid board JSON: {}", e))?;
        let resp = engine::auto_candidates(&req)?;
        serde_json::to_string(&resp).map_err(|e| e.to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_flytech_sudoku_nativebridge_SudokuNativeBridge_nativeGetTeachingStep(
    mut env: JNIEnv,
    _class: JClass,
    board_json: JString,
) -> jstring {
    run_safe(&mut env, |env| {
        let raw = read_jstring(env, &board_json)?;
        let req: BoardStateRequest =
            serde_json::from_str(&raw).map_err(|e| format!("Invalid board JSON: {}", e))?;
        let step = engine::get_teaching_step(&req)?;
        serde_json::to_string(&step).map_err(|e| e.to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_flytech_sudoku_nativebridge_SudokuNativeBridge_nativeSolveBoard(
    mut env: JNIEnv,
    _class: JClass,
    board_json: JString,
) -> jstring {
    run_safe(&mut env, |env| {
        let raw = read_jstring(env, &board_json)?;
        let req: BoardStateRequest =
            serde_json::from_str(&raw).map_err(|e| format!("Invalid board JSON: {}", e))?;
        let solution = engine::solve_board(&req)?;
        serde_json::to_string(&solution).map_err(|e| e.to_string())
    })
}
