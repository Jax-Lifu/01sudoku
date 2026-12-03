# android-app Rules

## Architecture & State
- All game state, undo/redo stacks, validation, and preferences live in `SudokuViewModel` (`SudokuUiState`), including the `voicePicker` (`NonRepeatingVoicePicker`) hoisted across configuration changes.
- Pure Kotlin game-rule helpers (Live-Check vs Free-Edit mode, Practice vs Challenge mode with `CHALLENGE_MAX_MISTAKES = 3`, Full-House Cascade One-Tap Finish) live in `model/SudokuRules.kt` and are unit-tested under `app/src/test/`.
- Guard user mutations (`onCellClicked`, `onDigitClicked`, `onEraseClicked`, `onUndoClicked`, `onRedoClicked`, `toggleAutoNotes`, `requestOptimalTeachingStep`) against `isPaused || isSolved || isGameOver || isAutoFinishing`.
- Live-Check wrong placements auto-clear after `WRONG_AUTO_CLEAR_DELAY_MS` (1000ms) while restoring prior notes (except fatal Challenge Game Over). Strip pending auto-clear mistakes via `valuesWithoutPendingMistakes` before undo/redo snapshots or `persistCurrentGame()`, and call `flushPendingWrongClears()` on `onAppBackgrounded`, `requestOptimalTeachingStep`, `toggleAutoCheckMistakes`, and `recomputeAutoNotes`.
- `GameStorage` uses `preferencesJson` (`encodeDefaults = true`) and preserves 0.0.2 preference defaults (`HighlightMode.MIXED`, `oneTapFinishEnabled = true`) when migrating incomplete 0.0.2 records alongside 0.0.3 defaults (`HighlightMode.THREE_COLOR`, `oneTapFinishEnabled = false`).
- `MainActivity` must trigger `vm.onAppBackgrounded()` on `Lifecycle.Event.ON_STOP` so the timer pauses and state persists when backgrounded.
- Preserve ProGuard `-keep` rules in `app/proguard-rules.pro` for `SudokuNativeBridge` native methods and `com.flytech.sudoku.model.**` kotlinx-serialization serializers.

## Release Signing, Localization & Voice Assets
- Release signing in `app/build.gradle.kts` checks `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD` env vars first, then falls back to gitignored `apps/android/keystore.properties`, guarded by `verifyReleaseSigning`.
- Keep string resources in `values`, `values-zh`, `values-zh-rHK`, `values-zh-rTW`, `values-ja`, and `values-ko` in 100% key parity and synced with `resourceConfigurations` in `app/build.gradle.kts`.
- Because `Dialog`, `ModalBottomSheet`, and `AlertDialog` create separate `AndroidComposeView` windows that reset `LocalContext`/`LocalConfiguration` to the Activity's unmodified system locale, provide `LocalAppLocaleOverride` in `MainActivity` and wrap all dialog/sheet content slots in `WithAppLocale` (`ui/AppLocalization.kt`). Store dynamic UI feedback strings (e.g., victory praise / game-over encouragement) as `@StringRes` IDs and resolve via `stringResource(...)` so in-place locale switches update active dialogs immediately.
- `FeedbackHelper.kt` (`VictoryVoiceSpeaker`):
  - Route bundled `.webm` assets (`noCompress += "webm"`) by active language: `zh` -> `persona.assetDir`, `en` -> `"en"`, `ja` -> `"ja"`, `ko` -> `"ko"`, wrapping `assets.openFd(...).use { ... }` to avoid FD leaks.
  - Initialize `TextToSpeech` lazily on fallback only (requires `<queries>` `TTS_SERVICE` in `AndroidManifest.xml`), and release `MediaPlayer` / stop voice cleanly on puzzle reset, state exit, sound mute, or lifecycle stop.
  - Show the 4 Chinese `VoicePersona` options in `SettingsDialog` only when the active locale language is `zh`.

## UI & Visual Conventions
- **Board (`SudokuBoard.kt`)**:
  - Draw the rounded outer frame via `Modifier.border(..., shape = RoundedCornerShape(12.dp))` aligned with `.clip(...)`, and use `StrokeCap.Square` for internal region dividers.
  - Use `computeRegionShades` to shade adjacent boxes (`cellDefault` / `cellAlt` / `cellAlt2`) distinctly.
  - Keep the board visible when paused (do not add a full-board pause overlay).
  - Highlight modes (`HighlightMode`: `THREE_COLOR`, `GRAY_BLOCK`, `MIXED`, `OFF`; default `THREE_COLOR`): `THREE_COLOR` highlights the selected cell's box/row/col in 3 colors; `GRAY_BLOCK` grays out and disables empty cells excluded by the focused digit; `MIXED` combines both; suppress assist fills during `teachingStep != null`.
- **Feedback Overlays (`ScreenFeedbackOverlays.kt`)**:
  - Whole-screen damped horizontal shake on `WRONG` / `GAME_OVER`, edge red vignette flash (`ScreenErrorOverlay`), and aerial fireworks/confetti + praise callout (`VictoryCelebrationOverlay`).
- **Notes (`notesVisible`)**:
  - `toggleAutoNotes()` toggles visibility when notes already exist on the board, or generates auto-candidates off-thread when empty. Turning on manual notes mode (`toggleNotesMode`) or entering a note makes notes visible.
- **NumberPad (`NumberPad.kt`)**:
  - Multi-row layouts (`size > 5`) must pad odd/shorter rows symmetrically with `Spacer(Modifier.weight(...))` so all digit buttons keep equal width and stay centered.
  - Display the remaining count as a plain number (`remaining.toString()`).
- **Dialogs (`Dialogs.kt`)**:
  - `PlayHubDialog` displays `4×4`, `6×6`, `8×8`, `9×9` by default and reveals `5×5` / `7×7` jigsaw sizes only when the jigsaw toggle is enabled.
  - `AdaptiveModalSheet` renders a portrait `ModalBottomSheet` or a centered landscape `Dialog` (`WindowCompat.setDecorFitsSystemWindows(w, false)`, `FLAG_LAYOUT_IN_SCREEN`, `fitInsetsTypes = 0`, cutout mode `ALWAYS`/`SHORT_EDGES`, symmetric `safeDrawing` padding).
  - Keep `SheetHeader` (title + close `X` button) pinned outside `.weight(1f, fill = false).verticalScroll(rememberScrollState())` across `PlayHubDialog`, `SettingsDialog`, and `StatsDialog` so scrolling never hides the close button.
