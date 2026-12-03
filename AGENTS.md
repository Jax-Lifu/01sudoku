# 01sudoku Monorepo Rules

This repository is structured as a cross-platform Monorepo:
- `crates/sudoku-core/` — Pure, platform-agnostic Rust Sudoku engine (`rlib`): generator, bitmask MRV solver, and human-technique teaching engine.
- `crates/sudoku-jni/` — Thin Android JNI FFI layer (`cdylib`, outputs `libsudoku_core.so`).
- `apps/android/` — Android Jetpack Compose (Material 3) client calling `crates/sudoku-jni` through `SudokuNativeBridge`.
- `tools/scripts/` — NDK cross-compilation, ADB install, voice asset generation, and APK ABI verification scripts (exposed via root `Makefile`).
- `.github/workflows/` — GitHub Actions CI (`ci.yml`) and signed Android Release (`release.yml`).
- `docs/` — Evergreen architecture documentation (`docs/architecture.md`) and concise ADRs (`docs/adr/`).
- `GLOSSARY.md` — Canonical domain terminology across Rust, Android, and documentation.

## Critical Cross-Boundary Invariants

1. **JSON / JNI Serialization Contract**
   - `crates/sudoku-core/src/model.rs` (`#[serde(rename_all = "camelCase")]`, `TeachingAction` tagged with `type` in `snake_case`) must stay strictly aligned with `apps/android/app/src/main/java/com/flytech/sudoku/model/SudokuModels.kt`.
   - Kotlin `Long` is signed 64-bit (`i64::MAX`). Rust must never return `u64` seeds exceeding `i64::MAX` (`crates/sudoku-core/src/generator.rs` enforces `1..=(i64::MAX as u64)`).
   - `SudokuNativeBridge.decodeOrThrow` checks `raw.trimStart().startsWith("{\"error\":")` rather than substring matching.

2. **Native `.so` Rebuild & ABI Split Requirement**
   - Editing anything in `crates/sudoku-core/` or `crates/sudoku-jni/` does **not** automatically update Android `.so` binaries during `:app:assembleDebug` or `:app:assembleRelease`.
   - Always run `./tools/scripts/build_rust_android.sh` (or `make build-jni`) before building or testing the Android app after Rust changes.
   - Keep `arm64-v8a`, `armeabi-v7a`, and `x86_64` in `ndk.abiFilters` (`apps/android/app/build.gradle.kts`) so `tools/scripts/verify_apk_abis.py` passes on the Universal Release APK and ABI splits.

3. **Threading & Concurrency**
   - Never call `SudokuNativeBridge.*` synchronously on the main/UI thread. Wrap JNI calls in `withContext(Dispatchers.Default)` inside `viewModelScope`.
   - Cancel any in-flight `validationJob` before launching a new board validation check, and flush pending wrong-placement auto-clears before backgrounding or board-wide actions (`flushPendingWrongClears()`).

4. **Product & UI Conventions**
   - `PlayHubDialog` size picker defaults to standard rectangular grids (`4×4`, `6×6`, `8×8`, `9×9`); `5×5` and `7×7` jigsaw sizes are opt-in via the toggle.
   - Pausing keeps the default board visible (no opaque full-board cover) and indicates `已暂停` in the top bar.
   - Follow `GLOSSARY.md` and `docs/adr/0001-live-check-vs-free-edit-and-full-house-cascade.md` for **Live-Check Mode** vs **Free-Edit Mode**, **Challenge Mode** (`CHALLENGE_MAX_MISTAKES = 3`), and **One-Tap Finish** (Full-House Cascade).
   - Default preferences: `highlightMode = HighlightMode.THREE_COLOR`, `oneTapFinishEnabled = false` (`GameStorage.loadPreferences()` preserves 0.0.2 defaults on upgrade).
   - Keep `SheetHeader` (title + close button) pinned outside `.verticalScroll(...)` across `PlayHubDialog`, `SettingsDialog`, and `StatsDialog`, and keep landscape `AdaptiveModalSheet` `Dialog` windows edge-to-edge centered across cutouts/system bars.

5. **Localization & Voice Assets**
   - Keep all 6 locale string tables (`values`, `values-zh`, `values-zh-rHK`, `values-zh-rTW`, `values-ja`, `values-ko`) in 100% key parity and synced with `resourceConfigurations` in `apps/android/app/build.gradle.kts`.
   - Wrap separate-window Compose surfaces (`Dialog`, `ModalBottomSheet`, `AlertDialog`) in `WithAppLocale` (`apps/android/app/src/main/java/com/flytech/sudoku/ui/AppLocalization.kt`) so in-place language switching propagates immediately.
   - Bundled voice clips (`apps/android/app/src/main/assets/audio/voice/`) use 18 kbps mono 24 kHz Opus `.webm` (`noCompress += "webm"`, generated via `tools/scripts/generate_voice_assets.py`); Chinese uses 4 persona folders while `en`, `ja`, and `ko` use curated per-language folders, falling back lazily to system TTS otherwise.

6. **Release Signing & Secrets Hygiene**
   - `apps/android/app/build.gradle.kts` resolves `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD` environment variables first, falling back to gitignored `apps/android/keystore.properties` (referencing `apps/android/sudoku.jks`).
   - Never hardcode keystore passwords in `build.gradle.kts` or commit `*.jks`, `*.keystore`, or `keystore.properties`.

## Documentation & Git Hygiene

- `docs/` is strictly for evergreen architecture and concise ADRs (`docs/architecture.md`, `docs/adr/`).
- **Never** save or commit debugging processes, troubleshooting logs, temporary investigation notes, or screenshots under `docs/`.
- Use the canonical terms defined in `GLOSSARY.md` across code comments, UI copy, and docs.

## Standard Verification Commands

- Rust workspace tests & check: `make test && make check` (`cargo test --workspace && cargo check --workspace`)
- Rust Android `.so` build: `make build-jni` (`./tools/scripts/build_rust_android.sh`, supports `MODE=debug|release`)
- Android unit & instrumentation compilation: `cd apps/android && ./gradlew :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin`
- Android Debug / Release APK: `make build-debug` / `make build-release` (`MODE=release` with `make build` / `make install`)
- Release APK ABI check: `python3 tools/scripts/verify_apk_abis.py apps/android/app/build/outputs/apk/release`
- Full build + device install: `make install SERIAL=<adb-serial>` (`./tools/scripts/build_and_install.sh -s <adb-serial>`, add `SKIP_RUST=1` to skip NDK rebuild)
