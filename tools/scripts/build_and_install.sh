#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
SKIP_RUST=false
SERIAL="${ANDROID_SERIAL:-}"

while [[ $# -gt 0 ]]; do
  case "$1" in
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
      echo "Usage: $0 [--skip-rust] [-s <adb-serial>]"
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      exit 1
      ;;
  esac
done

if [[ "$SKIP_RUST" == "false" ]]; then
  echo "==> Running Rust workspace tests..."
  (cd "$ROOT_DIR" && cargo test --workspace)

  echo "==> Building Rust Android .so libraries..."
  "$ROOT_DIR/tools/scripts/build_rust_android.sh"
fi

echo "==> Building Android Debug APK..."
(cd "$ROOT_DIR/apps/android" && ./gradlew :app:assembleDebug)

DEBUG_APK_DIR="$ROOT_DIR/apps/android/app/build/outputs/apk/debug"
APK_PATH=""
for candidate in \
  "$DEBUG_APK_DIR/app-universal-debug.apk" \
  "$DEBUG_APK_DIR/app-debug.apk"; do
  if [[ -f "$candidate" ]]; then
    APK_PATH="$candidate"
    break
  fi
done
if [[ -z "$APK_PATH" ]]; then
  echo "APK not found in $DEBUG_APK_DIR" >&2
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
if [[ -n "$DEVICE_ABI" && -f "$DEBUG_APK_DIR/app-${DEVICE_ABI}-debug.apk" ]]; then
  APK_PATH="$DEBUG_APK_DIR/app-${DEVICE_ABI}-debug.apk"
fi

echo "==> Installing $APK_PATH to device $SERIAL..."
adb -s "$SERIAL" install -r "$APK_PATH"
echo "==> Launching com.flytech.sudoku/.MainActivity..."
adb -s "$SERIAL" shell am start -n com.flytech.sudoku/.MainActivity
