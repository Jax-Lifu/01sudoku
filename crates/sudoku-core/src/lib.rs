pub mod engine;
pub mod generator;
mod graded_boards;
pub mod human_solver;
pub mod model;
pub mod regions;
pub mod solver;

#[cfg(test)]
mod integration_tests {
    use crate::engine;
    use crate::model::{BoardStateRequest, TeachingAction, MAX_SIZE, MIN_SIZE};
    use crate::regions::Topology;
    use crate::solver::BitmaskSolver;

    #[test]
    fn test_generate_and_verify_unique_for_all_sizes_and_difficulties() {
        for size in MIN_SIZE..=MAX_SIZE {
            for diff in 0..=4 {
                let seed = (size as u64) * 1000 + (diff as u64) + 42;
                let game = engine::new_game(size, diff, seed);
                assert_eq!(game.size, size);
                assert_eq!(game.givens.len(), size * size);
                assert_eq!(game.solution.len(), size * size);

                let topo = Topology::new(size, game.regions.clone());
                let grade = crate::human_solver::grade_puzzle(&topo, &game.givens);
                let expected_tier = (diff as usize + 1).min(engine::difficulty_counts()[size - MIN_SIZE]);
                assert!(
                    crate::generator::matches_tier(size, expected_tier - 1, &game.givens, &grade),
                    "size={} diff={} did not match tier {}",
                    size,
                    diff,
                    expected_tier - 1
                );
                assert_eq!(game.difficulty as usize + 1, expected_tier);
                assert_eq!(game.rating, grade.score);
                let solver = BitmaskSolver::new(&topo);
                assert_eq!(
                    solver.count_solutions_up_to(&game.givens, 2),
                    1,
                    "Puzzle for size={} diff={} must have strictly 1 unique solution",
                    size,
                    diff
                );

                // Verify teaching step works immediately on generated puzzle
                let req = BoardStateRequest {
                    size,
                    regions: game.regions.clone(),
                    values: game.values.clone(),
                    notes: game.notes.clone(),
                    solution: game.solution.clone(),
                };
                let step = engine::get_teaching_step(&req).expect("teaching step ok");
                assert!(!step.explanation.is_empty());
                match step.action {
                    TeachingAction::PlaceValue { .. }
                    | TeachingAction::EliminateCandidates { .. } => {}
                    other => panic!("Unexpected initial teaching action: {:?}", other),
                }

                // Verify check_board remaining counts sum to empty cells
                let check = engine::check_board(&req).expect("check ok");
                assert!(check.conflict_indices.is_empty());
                assert!(!check.is_solved);
                let empty_cells = game.values.iter().filter(|&&v| v == 0).count();
                let rem_sum: usize = check.remaining_counts.iter().map(|&c| c as usize).sum();
                assert_eq!(rem_sum, empty_cells);
            }
        }
    }

    #[test]
    fn test_validate_request_rejects_out_of_range_regions_and_values() {
        let mut regions = vec![0u8; 16];
        for i in 0..16 {
            regions[i] = ((i / 4) / 2 * 2 + (i % 4) / 2) as u8;
        }
        regions[0] = 4; // invalid for 4x4 (must be 0..4)
        let bad_region_req = BoardStateRequest {
            size: 4,
            regions: regions.clone(),
            values: vec![0u8; 16],
            notes: vec![],
            solution: vec![],
        };
        assert!(engine::check_board(&bad_region_req).is_err());

        regions[0] = 0;
        let mut values = vec![0u8; 16];
        values[3] = 5; // invalid digit for 4x4
        let bad_val_req = BoardStateRequest {
            size: 4,
            regions,
            values,
            notes: vec![],
            solution: vec![],
        };
        assert!(engine::check_board(&bad_val_req).is_err());
    }

    #[test]
    fn test_teaching_step_respects_narrowed_user_notes() {
        // 4x4 board with R1C1..R1C2 forming a naked pair {1,2} in row 0,
        // and R1C3/R1C4 having candidates {1,2,3,4}.
        // Regions for 4x4: 2x2 boxes
        let regions = vec![
            0, 0, 1, 1,
            0, 0, 1, 1,
            2, 2, 3, 3,
            2, 2, 3, 3,
        ];
        // Complete valid 4x4 solution:
        // 1 2 3 4
        // 3 4 1 2
        // 2 1 4 3
        // 4 3 2 1
        let solution = vec![
            1, 2, 3, 4,
            3, 4, 1, 2,
            2, 1, 4, 3,
            4, 3, 2, 1,
        ];
        // Leave row 0 empty, and fill row 1 col 0..1 with 3,4 so box 0 has 3,4;
        // row 0 cells 0,1 only allow {1,2}.
        // Set col 2 and col 3 values in rows 2/3 so no singles exist immediately,
        // and test that once notes eliminate 1,2 from cell 2, cell 2's candidates narrow to {3,4}.
        let values = vec![
            0, 0, 0, 0,
            3, 4, 0, 0,
            0, 0, 0, 0,
            0, 0, 0, 0,
        ];
        // Without notes, naked pair in row 0 (cells 0 & 1 = {1,2}) eliminates {1,2} from cells 2 & 3.
        let req_initial = BoardStateRequest {
            size: 4,
            regions: regions.clone(),
            values: values.clone(),
            notes: vec![0u16; 16],
            solution: solution.clone(),
        };
        let step1 = engine::get_teaching_step(&req_initial).expect("step1 ok");
        assert!(matches!(step1.action, TeachingAction::EliminateCandidates { .. }));

        // A player's single pencil mark is not sufficient evidence to place 3.
        let mut req = req_initial;
        req.notes[2] = 1 << 2;
        assert!(matches!(engine::get_teaching_step(&req).unwrap().action,
            TeachingAction::EliminateCandidates { .. }));
        let TeachingAction::EliminateCandidates { eliminations } = step1.action else { unreachable!() };
        let mut notes = engine::auto_candidates(&req).unwrap().candidates;
        for e in &eliminations {
            for &d in &e.digits { notes[e.cell_index] &= !crate::model::digit_bit(d); }
        }
        req.notes = notes;
        for solution in [Vec::new(), solution] {
            req.solution = solution;
            let next = engine::get_teaching_step(&req).unwrap();
            if let TeachingAction::EliminateCandidates { eliminations: next_elims } = next.action {
                assert!(next_elims.iter().any(|e| e.digits.iter().any(|&d|
                    req.notes[e.cell_index] & crate::model::digit_bit(d) != 0)));
            }
        }
    }

    #[test]
    fn no_logical_step_never_reveals_a_solution_or_accepts_an_invalid_full_board() {
        let mut req = BoardStateRequest {
            size: 4, regions: crate::regions::regions_for_size(4, 0),
            values: vec![0; 16], notes: vec![],
            solution: vec![1,2,3,4, 3,4,1,2, 2,1,4,3, 4,3,2,1],
        };
        assert_eq!(engine::get_teaching_step(&req).unwrap().technique_id, "no_step");
        req.values[0] = 2;
        assert_eq!(engine::get_teaching_step(&req).unwrap().technique_id, "fix_mistake");
        req.solution.clear();
        assert_eq!(engine::get_teaching_step(&req).unwrap().technique_id, "no_step");
        req.values.fill(1);
        assert_eq!(engine::get_teaching_step(&req).unwrap().technique_id, "board_conflict");
    }

    #[test]
    fn every_advertised_tier_has_a_unique_logically_solvable_fallback() {
        for size in MIN_SIZE..=MAX_SIZE {
            for variant in 0..2 {
                let topo = Topology::new(size, crate::regions::regions_for_size(size, variant));
                let boards = crate::graded_boards::for_layout(size, variant);
                assert_eq!(boards.len(), engine::difficulty_counts()[size - MIN_SIZE]);
                for (tier, pool) in boards.iter().enumerate() {
                    assert!(!pool.is_empty());
                    for digits in *pool {
                        let values: Vec<_> = digits.bytes().map(|d| d - b'0').collect();
                        assert_eq!(values.len(), size * size);
                        assert_eq!(BitmaskSolver::new(&topo).count_solutions_up_to(&values, 2), 1);
                        let grade = crate::human_solver::grade_puzzle(&topo, &values);
                        assert!(
                            crate::generator::matches_tier(size, tier, &values, &grade),
                            "fallback failed matches_tier for size={} variant={} tier={}",
                            size,
                            variant,
                            tier
                        );
                    }
                }
            }
        }
    }

    #[test]
    fn test_random_seeds_fit_signed_i64() {
        for i in 0..32 {
            let size = if i % 2 == 0 { 4 } else { 9 };
            let game = engine::new_game(size, 0, 0);
            assert!(
                game.seed >= 1 && game.seed <= i64::MAX as u64,
                "Generated seed {} out of signed 64-bit range",
                game.seed
            );
        }
    }

    #[test]
    fn all_even_sizes_and_9x9_offer_all_five_tiers_with_decreasing_clues() {
        assert_eq!(engine::difficulty_counts(), vec![5, 3, 5, 5, 5, 5]);
        for size in [4usize, 6usize] {
            let clue_counts: Vec<usize> = (0..5)
                .map(|diff| {
                    let game = engine::new_game(size, diff, 100 + diff as u64);
                    game.givens.iter().filter(|&&v| v != 0).count()
                })
                .collect();
            for pair in clue_counts.windows(2) {
                assert!(
                    pair[0] > pair[1],
                    "expected decreasing clues for size={size}: {clue_counts:?}"
                );
            }
        }
    }
}
