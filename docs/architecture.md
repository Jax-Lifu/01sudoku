# 01sudoku Monorepo Architecture

## Repository Layout

```text
01sudoku/
├── Cargo.toml                  # Root Rust Workspace (crates/sudoku-core + crates/sudoku-jni)
├── Makefile                    # Unified workspace test / build / install commands
├── GLOSSARY.md                 # Canonical domain terminology
├── .github/workflows/          # CI (ci.yml) and signed Release (release.yml) workflows
├── apps/
│   └── android/                # Android Jetpack Compose client (Material 3)
├── crates/
│   ├── sudoku-core/            # Pure Rust Sudoku engine (rlib, zero platform deps)
│   └── sudoku-jni/             # Thin Android JNI FFI cdylib (outputs libsudoku_core.so)
├── tools/
│   └── scripts/                # NDK cross-compile & ADB install helper scripts
├── docs/
│   ├── architecture.md         # This document
│   └── adr/                    # Concise Architecture Decision Records
└── .agents/skills/             # Antigravity project workflows
```

## Dependency Graph

```text
apps/android (Kotlin / Jetpack Compose)
       │  JNI (System.loadLibrary("sudoku_core"))
       ▼
crates/sudoku-jni (cdylib: libsudoku_core.so)
       │  Rust crate dependency
       ▼
crates/sudoku-core (rlib: pure generator / MRV solver / human teaching engine)
```

## Cross-Boundary JSON / JNI Contract

- `crates/sudoku-core/src/model.rs` defines the canonical JSON payload types (`#[serde(rename_all = "camelCase")]`, `TeachingAction` tagged with `type` in `snake_case`).
- `apps/android/app/src/main/java/com/flytech/sudoku/model/SudokuModels.kt` mirrors those exact types using `kotlinx.serialization`.
- `crates/sudoku-jni/src/lib.rs` wraps every JNI entry point in `std::panic::catch_unwind` and returns `{"error": "..."}` JSON on failure instead of aborting the JVM.
- Generated puzzle seeds are clamped to `1..=(i64::MAX as u64)` in `crates/sudoku-core/src/generator.rs` so they always fit Kotlin's signed 64-bit `Long`.

## Build & Release Pipeline

- **Native JNI libraries**: `tools/scripts/build_rust_android.sh` compiles `sudoku-jni` for `arm64-v8a`, `armeabi-v7a`, and `x86_64` via `cargo-ndk` into `apps/android/app/src/main/jniLibs/`.
- **Release signing**: `apps/android/app/build.gradle.kts` reads `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD` from environment variables first, falling back to the gitignored `apps/android/keystore.properties`.
- **GitHub Actions**:
  - `.github/workflows/ci.yml` runs Rust workspace checks/tests, rebuilds JNI `.so` libraries, executes `:app:testDebugUnitTest`, and builds Debug APKs.
  - `.github/workflows/release.yml` decodes `RELEASE_KEYSTORE_BASE64` in `$RUNNER_TEMP`, runs `:app:testReleaseUnitTest :app:assembleRelease`, cleans up the keystore, and publishes tag (`v*`) releases.

## Documentation Scope

- Keep `docs/` limited to evergreen architecture documentation (`docs/architecture.md`) and concise ADRs (`docs/adr/`). Do not commit debugging processes, scratch logs, or temporary notes under `docs/`.

## Extending the Monorepo

Because `crates/sudoku-core` has zero JNI or Android dependencies, new platform bindings or apps can be added cleanly alongside Android:

- **Web / WASM**: add `crates/sudoku-wasm` depending on `sudoku-core` + `apps/web`.
- **iOS / Apple**: add `crates/sudoku-ffi` (C ABI / UniFFI) depending on `sudoku-core` + `apps/ios`.
- **CLI / Benchmarks**: add `crates/sudoku-cli` as a binary workspace member.
