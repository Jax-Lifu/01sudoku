# crates/sudoku-core Rules

## Pure Crate Isolation
- `crates/sudoku-core` must remain platform-agnostic (`rlib` only). Do **not** add `jni`, Android, or `serde_json` dependencies here.
- `cargo test --workspace` and `cargo check --workspace` (covering unit tests and integration tests under `crates/sudoku-core/tests/`) must compile with **0 warnings**.

## Validation & Safety
- `engine::validate_request` must validate `size in 4..=9`, `regions.len() == size * size`, `values.len() == size * size`, every `regions[i] < size`, and every `values[i] <= size` before constructing `Topology::new`.

## Solver, Teaching & Generator Invariants
- `find_optimal_teaching_step` must intersect computed candidates with `user_notes` (when non-zero and consistent with `solution`) so candidate-elimination teaching steps advance instead of repeating.
- In Free-Edit mode, regular teaching hints must rely only on information derivable from the current board without peeking at `solution`; only an explicit Cell Reveal reads `solution`, and Full-House Cascade (`One-Tap Finish`) never peeks at `solution`.
- `generate_puzzle` must guarantee `count_solutions_up_to(&givens, 2) == 1` and clamp `seed` into `1..=(i64::MAX as u64)` for Kotlin `Long` compatibility.
- `graded_boards.rs` holds verified fallback puzzles used when bounded random generation misses the target difficulty tier.
- Keep `regions.rs` templates orthogonally connected and verified by `regions::tests::test_all_sizes_and_jigsaw_templates`.
