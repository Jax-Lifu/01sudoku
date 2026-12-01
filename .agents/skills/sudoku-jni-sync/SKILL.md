---
name: sudoku-jni-sync
description: >-
  Synchronize Rust core FFI/JSON models, JNI bindings, ProGuard rules, and Android
  native .so libraries. Use when modifying crates/sudoku-core/src/model.rs,
  engine.rs, crates/sudoku-jni/src/lib.rs, SudokuNativeBridge.kt, or SudokuModels.kt.
---

# Sudoku JNI Sync Workflow

Use this workflow whenever changing data structures, JNI signatures, or Rust engine logic shared between `crates/` and `apps/android/`.

## Steps

1. **Align Serialization Contracts**
   - Check Rust structs/enums in `crates/sudoku-core/src/model.rs` (`#[serde(rename_all = "camelCase")]`, `TeachingAction` tagged with `type` in `snake_case`) against `apps/android/app/src/main/java/com/flytech/sudoku/model/SudokuModels.kt`.
   - Ensure every unsigned 64-bit value serialized to Kotlin `Long` (such as `GamePayload.seed`) fits within `1..=(i64::MAX as u64)`.
   - Verify any new JNI function name matches `Java_com_flytech_sudoku_nativebridge_SudokuNativeBridge_<method>` in `crates/sudoku-jni/src/lib.rs` and `SudokuNativeBridge.kt`.

2. **Check ProGuard & Error Handling**
   - Confirm `apps/android/app/proguard-rules.pro` still keeps `SudokuNativeBridge` native methods and `com.flytech.sudoku.model.**` serializers.
   - Ensure `crates/sudoku-jni/src/lib.rs` executes every JNI entrypoint inside `run_safe` (`catch_unwind`).
   - Ensure `SudokuNativeBridge` calls run inside `withContext(Dispatchers.Default)` and never block the main thread.

3. **Run Rust Workspace Tests & Checks**
   ```bash
   cargo test --workspace && cargo check --workspace
   ```
   Confirm 0 compiler warnings and all tests pass.

4. **Rebuild All 3 Android ABIs**
   ```bash
   ./tools/scripts/build_rust_android.sh
   ```
   Confirm fresh `.so` files exist under `apps/android/app/src/main/jniLibs/{arm64-v8a,armeabi-v7a,x86_64}/libsudoku_core.so`.

5. **Verify Android Build**
   ```bash
   cd apps/android && ./gradlew :app:assembleDebug
   ```
   Confirm `BUILD SUCCESSFUL`.
