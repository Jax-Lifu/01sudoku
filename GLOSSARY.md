# 01 Sudoku

A cross-platform Sudoku game and human-technique teaching engine supporting 4×4–9×9 regular and jigsaw grids.

## Language

**Given**:
An initial clue provided by the puzzle that cannot be edited or erased.
_Avoid_: Locked cell, fixed number

**Confirmed Cell**:
A player-filled cell verified against the unique solution in Live-Check Mode, which becomes immutable to prevent accidental overwrites.
_Avoid_: Locked cell, fixed cell

**Pinned Digit**:
A digit selected on the number pad in Digit-First input mode so subsequent cell taps place or note that digit.
_Avoid_: Locked digit, active number

**Region**:
A contiguous group of `N` cells that must contain digits `1..N` without repetition; rectangular for 4×4/6×6/8×8/9×9 and irregular (Jigsaw) for 5×5/7×7.
_Avoid_: Box (when referring to jigsaw grids), block

**Live-Check Mode**:
The default play mode where every digit placement is immediately validated against the unique solution, locking Confirmed Cells and counting mistakes in real time.
_Avoid_: Auto-check

**Free-Edit Mode**:
The paper-like play mode (when Live-Check Mode is off) where placements are never judged against the solution or locked until the board is completely filled; only direct row/column/region duplicate conflicts are highlighted.
_Avoid_: No-check mode, blind mode

**One-Tap Finish**:
An optional endgame shortcut activated only after the player has made at least one entry and all remaining empty cells can be filled to a valid complete board purely by repeated Full House deductions (a row, column, or region with exactly one empty cell remaining).
_Avoid_: Auto-solve, skip

**Hint**:
A logical next-step explanation requested by the player from the teaching engine, counted on first display for each distinct arrangement of values and pencil notes in a game.
_Avoid_: Answer reveal, cheat

**Cell Reveal**:
A player-requested placement of one answer digit when the available teaching techniques cannot supply a next step. The player can undo a Cell Reveal in Free-Edit Mode.

**Win Streak**:
Consecutive wins. A loss or abandoning an unfinished game after the first digit or pencil-note edit ends the streak. Restarting such a game starts a fresh attempt. Undoing an edit still counts as having played that game.

**Practice Mode**:
A relaxed play mode with unlimited mistakes; supports both Live-Check Mode and Free-Edit Mode.
_Avoid_: Normal mode, casual mode

**Challenge Mode**:
A strict play mode limited to 3 mistakes (`CHALLENGE_MAX_MISTAKES = 3`) with Live-Check Mode enforced; reaching 3 mistakes ends the game unless the player restarts or switches to Practice Mode.
_Avoid_: Hardcore mode, survival mode

**Daily Challenge**:
A deterministic daily 9×9 puzzle played under Challenge Mode (max 3 mistakes) whose difficulty rotates by day of the week, tracked on the monthly calendar upon completion.
_Avoid_: Daily random game
