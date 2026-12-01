# android-app Rules

## Architecture & State
- All game state, undo/redo stacks, validation, and preferences live in `SudokuViewModel` (`SudokuUiState`).
- Pure Kotlin game-rule helpers (Live-Check vs Free-Edit mode, Practice vs Challenge mode with `CHALLENGE_MAX_MISTAKES = 3`, Full-House Cascade One-Tap Finish) live in `model/SudokuRules.kt` and are unit-tested under `app/src/test/`.
- Guard user mutations (`onCellClicked`, `onDigitClicked`, `onEraseClicked`, `onUndoClicked`, `onRedoClicked`, `toggleAutoNotes`, `requestOptimalTeachingStep`) against `isPaused || isSolved`.
- `MainActivity` must trigger `vm.onAppBackgrounded()` on `Lifecycle.Event.ON_STOP` so the timer pauses and state persists when backgrounded.
- Preserve ProGuard `-keep` rules in `app/proguard-rules.pro` for `SudokuNativeBridge` native methods and `com.flytech.sudoku.model.**` kotlinx-serialization serializers.

## Release Signing & Localization
- Release signing in `app/build.gradle.kts` checks `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD` env vars first, then falls back to gitignored `apps/android/keystore.properties`, guarded by `verifyReleaseSigning`.
- Keep string resources in `values`, `values-zh`, `values-zh-rHK`, `values-zh-rTW`, and `values-ja` in sync with `resourceConfigurations` in `app/build.gradle.kts`.

## UI & Visual Conventions
- **Board (`SudokuBoard.kt`)**:
  - Draw the rounded outer frame via `Modifier.border(..., shape = RoundedCornerShape(12.dp))` aligned with `.clip(...)`, and use `StrokeCap.Square` for internal region dividers.
  - Use `computeRegionShades` to shade adjacent boxes (`cellDefault` / `cellAlt` / `cellAlt2`) distinctly.
  - Keep the board visible when paused (do not add a full-board pause overlay).
  - Highlight modes (`HighlightMode`: `THREE_COLOR`, `GRAY_BLOCK`, `MIXED`, `OFF`): `THREE_COLOR` highlights the selected cell's box/row/col in 3 colors; `GRAY_BLOCK` grays out and disables empty cells excluded by the focused digit; `MIXED` combines both; suppress assist fills during `teachingStep != null`.
- **Notes (`notesVisible`)**:
  - `toggleAutoNotes()` toggles visibility when notes already exist on the board, or generates auto-candidates off-thread when empty. Turning on manual notes mode (`toggleNotesMode`) or entering a note makes notes visible.
- **NumberPad (`NumberPad.kt`)**:
  - Multi-row layouts (`size > 5`) must pad odd/shorter rows symmetrically with `Spacer(Modifier.weight(...))` so all digit buttons keep equal width and stay centered.
  - Display the remaining count as a plain number (`remaining.toString()`).
- **Dialogs (`Dialogs.kt`)**:
  - `NewGameDialog` displays `4×4`, `6×6`, `8×8`, `9×9` by default and reveals `5×5` / `7×7` jigsaw sizes only when the jigsaw toggle is enabled.
