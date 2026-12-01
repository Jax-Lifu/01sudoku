#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
JNILIBS_DIR="$ROOT_DIR/apps/android/app/src/main/jniLibs"

echo "==> Checking rustup Android targets..."
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "==> cargo-ndk not found. Installing cargo-ndk..."
  cargo install cargo-ndk
fi

mkdir -p "$JNILIBS_DIR"

echo "==> Building sudoku-jni (libsudoku_core.so) for arm64-v8a, armeabi-v7a, x86_64..."
cd "$ROOT_DIR"
cargo ndk \
  -t arm64-v8a \
  -t armeabi-v7a \
  -t x86_64 \
  -o "$JNILIBS_DIR" \
  build -p sudoku-jni --release

NDK_STRIP="$(find "${ANDROID_NDK_HOME:-${HOME}/Library/Android/sdk/ndk}" -name llvm-strip 2>/dev/null | head -n 1 || true)"
if [[ -n "$NDK_STRIP" && -x "$NDK_STRIP" ]]; then
  echo "==> Stripping .comment and unused metadata with llvm-strip..."
  find "$JNILIBS_DIR" -name "*.so" -exec "$NDK_STRIP" --strip-all -R .comment {} +
fi

echo "==> Done! Generated .so libraries:"
find "$JNILIBS_DIR" -name "*.so" -exec ls -lh {} \;
