---
name: sudoku-solver-tuning
description: >-
  Add or tune human-solving techniques, difficulty grading, puzzle generation, or
  region topologies in crates/sudoku-core. Use when editing human_solver.rs,
  generator.rs, solver.rs, or regions.rs.
---

# Sudoku Solver & Teaching Tuning

Use this workflow when extending solving techniques, adjusting difficulty thresholds, or modifying grid topologies in `crates/sudoku-core/`.

## Steps

1. **Respect Region & Request Bounds**
   - Any new region templates in `crates/sudoku-core/src/regions.rs` must ensure each region `0..size` has exact length `size` and is orthogonally connected.
   - Keep `engine::validate_request` checks strict so invalid indices/values return `Err(...)` instead of panicking.

2. **Respect Teaching Ladder & User Notes**
   - Evaluate techniques in `human_solver::find_next_step_with_candidates` from lowest difficulty level (1) to highest (5).
   - Keep `find_optimal_teaching_step` intersecting legal candidates with valid `user_notes` so `EliminateCandidates` steps advance on subsequent requests.
   - Ensure every `TeachingStep` populates concise Chinese `title`/`explanation` and accurate `primary_cells` / `cause_cells`.

3. **Preserve Uniqueness & Seed Constraints**
   - `generator::generate_puzzle` must verify `solver.count_solutions_up_to(&givens, 2) == 1` for every removed clue.
   - Keep generated `seed` within `1..=(i64::MAX as u64)`.

4. **Verify & Sync `.so` Binaries**
   - Add targeted unit tests in `crates/sudoku-core/src/lib.rs` (e.g., for new techniques, `user_notes` progression, or topology constraints).
   - Run:
     ```bash
     cargo test --workspace && cargo check --workspace
     ```
   - Rebuild `.so` libraries with `./tools/scripts/build_rust_android.sh` before testing in Android.
