#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
BUILD_TYPE="debug"
SKIP_RUST=false
SERIAL="${ANDROID_SERIAL:-}"

while [[ $# -gt 0 ]]; do
  case "$1" in
    -r|--release)
      BUILD_TYPE="release"
      shift
      ;;
    -d|--debug)
      BUILD_TYPE="debug"
      shift
      ;;
    --skip-rust)
      SKIP_RUST=true
      shift
      ;;
    -s|--serial)
      if [[ $# -lt 2 ]]; then
        echo "Missing value for $1" >&2
        exit 1
      fi
      SERIAL="$2"
      shift 2
      ;;
    -h|--help)
      echo "Usage: $0 [--debug|--release] [--skip-rust] [-s <adb-serial>]"
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      exit 1
      ;;
  esac
done

if [[ "$BUILD_TYPE" == "release" ]]; then
  GRADLE_TASK=":app:assembleRelease"
  BUILD_LABEL="Release"
else
  GRADLE_TASK=":app:assembleDebug"
  BUILD_LABEL="Debug"
fi

if [[ "$SKIP_RUST" == "false" ]]; then
  echo "==> Running Rust workspace tests..."
  (cd "$ROOT_DIR" && cargo test --workspace)

  echo "==> Building Rust Android .so libraries..."
  "$ROOT_DIR/tools/scripts/build_rust_android.sh" --release
fi

echo "==> Building Android ${BUILD_LABEL} APK..."
(cd "$ROOT_DIR/apps/android" && ./gradlew "$GRADLE_TASK")

shopt -s nullglob
APK_DIR="$ROOT_DIR/apps/android/app/build/outputs/apk/${BUILD_TYPE}"

pick_newest_apk() {
  local newest=""
  local f
  for f in "$@"; do
    if [[ -f "$f" ]] && [[ -z "$newest" || "$f" -nt "$newest" ]]; then
      newest="$f"
    fi
  done
  printf '%s' "$newest"
}

APK_PATH="$(pick_newest_apk \
  "$APK_DIR"/01sudoku-*-universal-"${BUILD_TYPE}".apk \
  "$APK_DIR"/01sudoku-universal-"${BUILD_TYPE}".apk)"
if [[ -z "$APK_PATH" ]]; then
  APK_PATH="$(pick_newest_apk \
    "$APK_DIR"/01sudoku-*-"${BUILD_TYPE}".apk \
    "$APK_DIR"/01sudoku-"${BUILD_TYPE}".apk)"
fi
if [[ -z "$APK_PATH" ]]; then
  echo "APK not found in $APK_DIR" >&2
  exit 1
fi

if ! command -v adb >/dev/null 2>&1; then
  echo "==> adb not found; skipping device install. APK ready at: $APK_PATH"
  exit 0
fi

if [[ -z "$SERIAL" ]]; then
  DEVICES=()
  while IFS= read -r line; do
    [[ -n "$line" ]] && DEVICES+=("$line")
  done < <(adb devices | awk 'NR>1 && $2=="device" {print $1}')
  if [[ ${#DEVICES[@]} -eq 1 ]]; then
    SERIAL="${DEVICES[0]}"
  elif [[ ${#DEVICES[@]} -gt 1 ]]; then
    echo "==> Multiple ADB devices connected (${DEVICES[*]}). Pass -s <serial> to install. APK ready at: $APK_PATH"
    exit 0
  else
    echo "==> No ADB devices connected. APK ready at: $APK_PATH"
    exit 0
  fi
fi

DEVICE_ABI="$(adb -s "$SERIAL" shell getprop ro.product.cpu.abi 2>/dev/null | tr -d '\r\n' || true)"
if [[ -n "$DEVICE_ABI" ]]; then
  ABI_APK="$(pick_newest_apk \
    "$APK_DIR"/01sudoku-*-"${DEVICE_ABI}"-"${BUILD_TYPE}".apk \
    "$APK_DIR"/01sudoku-"${DEVICE_ABI}"-"${BUILD_TYPE}".apk)"
  if [[ -n "$ABI_APK" ]]; then
    APK_PATH="$ABI_APK"
  fi
fi

echo "==> Installing $APK_PATH to device $SERIAL..."
if INSTALL_OUTPUT="$(adb -s "$SERIAL" install -r "$APK_PATH" 2>&1)"; then
  printf '%s\n' "$INSTALL_OUTPUT"
elif [[ "$INSTALL_OUTPUT" == *"INSTALL_FAILED_UPDATE_INCOMPATIBLE"* ]]; then
  echo "==> Signature mismatch detected (e.g. Debug vs Release). Uninstalling com.flytech.sudoku and retrying..."
  adb -s "$SERIAL" uninstall com.flytech.sudoku
  adb -s "$SERIAL" install -r "$APK_PATH"
else
  printf '%s\n' "$INSTALL_OUTPUT" >&2
  exit 1
fi
echo "==> Launching com.flytech.sudoku/.MainActivity..."
adb -s "$SERIAL" shell am start -n com.flytech.sudoku/.MainActivity
