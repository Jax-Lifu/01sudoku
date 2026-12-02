#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
JNILIBS_DIR="$ROOT_DIR/apps/android/app/src/main/jniLibs"
PROFILE="release"

while [[ $# -gt 0 ]]; do
  case "$1" in
    -r|--release)
      PROFILE="release"
      shift
      ;;
    -d|--debug)
      PROFILE="debug"
      shift
      ;;
    -h|--help)
      echo "Usage: $0 [--release|--debug]"
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      exit 1
      ;;
  esac
done

echo "==> Checking rustup Android targets..."
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "==> cargo-ndk not found. Installing cargo-ndk..."
  cargo install cargo-ndk
fi

mkdir -p "$JNILIBS_DIR"

echo "==> Building sudoku-jni (libsudoku_core.so, ${PROFILE}) for arm64-v8a, armeabi-v7a, x86_64..."
cd "$ROOT_DIR"
CARGO_ARGS=(build -p sudoku-jni)
if [[ "$PROFILE" == "release" ]]; then
  CARGO_ARGS+=(--release)
fi

cargo ndk \
  -t arm64-v8a \
  -t armeabi-v7a \
  -t x86_64 \
  -o "$JNILIBS_DIR" \
  "${CARGO_ARGS[@]}"

if [[ "$PROFILE" == "release" ]]; then
  NDK_STRIP="$(find "${ANDROID_NDK_HOME:-${HOME}/Library/Android/sdk/ndk}" -name llvm-strip 2>/dev/null | head -n 1 || true)"
  if [[ -n "$NDK_STRIP" && -x "$NDK_STRIP" ]]; then
    echo "==> Stripping .comment and unused metadata with llvm-strip..."
    find "$JNILIBS_DIR" -name "*.so" -exec "$NDK_STRIP" --strip-all -R .comment {} +
  fi
fi

echo "==> Done! Generated .so libraries:"
find "$JNILIBS_DIR" -name "*.so" -exec ls -lh {} \;
