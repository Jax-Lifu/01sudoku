---
name: sudoku-android-verify
description: >-
  Build, install, launch, screenshot, and inspect logcat for the Sudoku Android app
  on a connected device or emulator. Use when verifying UI changes, layout fixes,
  or runtime crashes on hardware via ADB.
---

# Sudoku Android Device Verification

Use this workflow to build the Debug APK and verify behavior on a physical Android device or emulator.

## Steps

1. **Discover Target Device**
   ```bash
   adb devices -l
   ```
   If multiple devices are connected, always pass `-s <serial>` to every `adb` command.

2. **Build & Install**
   - Full Rust + Android build and install:
     ```bash
     ./tools/scripts/build_and_install.sh -s <serial>
     ```
   - Android-only quick rebuild and install (when `crates/` was not modified):
     ```bash
     ./tools/scripts/build_and_install.sh --skip-rust -s <serial>
     ```

3. **Capture Screen for Visual Inspection**
   ```bash
   adb -s <serial> exec-out screencap -p > /tmp/sudoku_screen.png
   ```
   Inspect `/tmp/sudoku_screen.png` to verify board borders, region shading, assist highlights, and number pad alignment.

4. **Inspect Runtime Logs**
   ```bash
   adb -s <serial> logcat -d -t 400 | grep -E "com\.sudoku|AndroidRuntime|FATAL|sudoku_core|SudokuNativeBridge"
   ```
   Confirm there are no `FATAL` exceptions, `JsonDecodingException` errors, or JNI failures.
