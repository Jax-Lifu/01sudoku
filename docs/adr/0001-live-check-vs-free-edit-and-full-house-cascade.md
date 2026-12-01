# Live-Check vs Free-Edit Mode and Full-House Cascade One-Tap Finish

## Context

Previously, disabling real-time mistake checking only hid the red conflict highlights while still validating every placement against the unique solution, incrementing mistake counters, playing right/wrong audio-visual feedback, and locking correct cells. Meanwhile, players wanted an optional One-Tap Finish shortcut when only single-empty-cell rows, columns, or regions remain at the endgame.

## Decisions

We split play validation into two distinct modes: **Live-Check Mode** (default) validates each placement against the unique solution and promotes correct entries to immutable Confirmed Cells, whereas **Free-Edit Mode** validates moves and computes hints from the current board during play. Player entries stay editable, and the board highlights direct row/column/region duplicates until it is full. When the supported techniques run out, the teaching card offers an explicit Cell Reveal. Only selecting that action reads and places an answer digit before settlement. When the board becomes full in Free-Edit Mode, full-board settlement reveals any errors or triggers victory.

We also implement **One-Tap Finish** using pure logical **Full-House Cascade** deduction (iteratively resolving any row, column, or region with a single empty cell and checking Sudoku constraints without peeking at `solution`). This guarantees One-Tap Finish never leaks answers in Free-Edit Mode and only activates once all non-trivial reasoning is complete.

Pausing during One-Tap Finish preserves the filled cells and remaining deductions. Explicitly resuming the game continues from the next cell and settles the win once the cascade finishes. A board generated in the background starts paused.
