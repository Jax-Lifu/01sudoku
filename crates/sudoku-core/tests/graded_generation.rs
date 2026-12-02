use sudoku_core::engine;
use sudoku_core::model::{digit_bit, BoardStateRequest, TeachingAction, MAX_SIZE, MIN_SIZE};
use sudoku_core::regions::Topology;
use sudoku_core::solver::BitmaskSolver;

#[test]
#[ignore = "960 generated games; run with cargo test --release -p sudoku-core --test graded_generation -- --ignored"]
fn replay_all_sizes_and_tiers_without_reading_the_solution() {
    let counts = engine::difficulty_counts();
    for size in MIN_SIZE..=MAX_SIZE {
        for requested in 0..5 {
            for seed in 1..=32 {
                let game = engine::new_game(size, requested, seed);
                let expected_level = (requested as usize + 1).min(counts[size - MIN_SIZE]);
                assert_eq!(game.difficulty as usize + 1, expected_level);
                let topology = Topology::new(size, game.regions.clone());
                assert_eq!(
                    BitmaskSolver::new(&topology).count_solutions_up_to(&game.givens, 2),
                    1
                );
                let grade = sudoku_core::human_solver::grade_puzzle(&topology, &game.givens);
                assert!(
                    sudoku_core::generator::matches_tier(size, expected_level - 1, &game.givens, &grade),
                    "matches_tier failed: {size}, {requested}, {seed}"
                );
                let mut board = BoardStateRequest {
                    size,
                    regions: game.regions,
                    values: game.values,
                    notes: game.notes,
                    solution: vec![],
                };
                let mut highest = 0;
                // Every actionable hint must place a digit or remove a candidate.
                for _ in 0..=size * size * (size + 1) {
                    let step = engine::get_teaching_step(&board).unwrap();
                    highest = highest.max(step.difficulty_level);
                    match step.action {
                        TeachingAction::PlaceValue {
                            cell_index, value, ..
                        } => {
                            assert_eq!(value, game.solution[cell_index]);
                            board.values[cell_index] = value;
                            let legal = engine::auto_candidates(&board).unwrap().candidates;
                            for (note, mask) in board.notes.iter_mut().zip(legal) {
                                *note &= mask;
                            }
                        }
                        TeachingAction::EliminateCandidates { eliminations } => {
                            let legal = engine::auto_candidates(&board).unwrap().candidates;
                            let previous = board.notes.clone();
                            for target in eliminations {
                                let i = target.cell_index;
                                let mut remaining = legal[i];
                                for digit in target.digits {
                                    remaining &= !digit_bit(digit);
                                }
                                board.notes[i] &= remaining;
                                if board.notes[i] == 0 {
                                    board.notes[i] = remaining;
                                }
                            }
                            assert_ne!(
                                board.notes, previous,
                                "repeated elimination: {size}, {requested}, {seed}"
                            );
                        }
                        TeachingAction::AlreadySolved => break,
                        other => {
                            panic!("unexpected hint for {size}, {requested}, {seed}: {other:?}")
                        }
                    }
                }
                assert_eq!(
                    board.values, game.solution,
                    "unfinished: {size}, {requested}, {seed}"
                );
                assert!(highest >= 1, "no hints used: {size}, {requested}, {seed}");
                if size != 4 && size != 6 {
                    assert_eq!(
                        highest as usize, expected_level,
                        "tier: {size}, {requested}, {seed}"
                    );
                }
            }
        }
    }
}

#[test]
fn sunday_masters_vary_the_clue_layout() {
    use std::collections::HashMap;
    // 52 consecutive Sundays from 2025-12-07 through 2026-11-29.
    let month_lengths = [31, 31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30];
    let mut day = 7;
    let mut layouts = HashMap::new();
    for (i, days) in month_lengths.into_iter().enumerate() {
        let month_key = if i == 0 { 202512 } else { 202600 + i as u64 };
        while day <= days {
            let seed = (month_key * 100 + day) * 100 + 94;
            let game = engine::new_game(9, 4, seed);
            let topo = Topology::new(9, game.regions.clone());
            let grade = sudoku_core::human_solver::grade_puzzle(&topo, &game.givens);
            assert!(grade.solved_by_logic && grade.max_level == 5);
            assert_eq!(
                BitmaskSolver::new(&topo).count_solutions_up_to(&game.givens, 2),
                1
            );
            let layout: Vec<_> = game.givens.iter().map(|&d| d != 0).collect();
            *layouts.entry(layout).or_insert(0) += 1;
            day += 7;
        }
        day -= days;
    }
    assert_eq!(layouts.values().sum::<usize>(), 52);
    assert!(
        layouts.len() >= 45,
        "only {} distinct Sunday layouts",
        layouts.len()
    );
    assert!(layouts.values().all(|&count| count <= 3));
}
