use rand::seq::SliceRandom;
use rand::{Rng, SeedableRng};
use rand_chacha::ChaCha8Rng;

use crate::human_solver::{grade_puzzle, GradeResult};
use crate::model::{Difficulty, GamePayload, MAX_SIZE, MIN_SIZE};
use crate::regions::{is_jigsaw_size, regions_for_size, Topology};
use crate::solver::BitmaskSolver;

fn target_clues(size: usize, tier: usize) -> usize {
    match size {
        4 => match tier {
            0 => 10,
            1 => 8,
            2 => 7,
            3 => 5,
            _ => 4,
        },
        6 => match tier {
            0 => 23,
            1 => 19,
            2 => 16,
            3 => 13,
            _ => 0,
        },
        _ => {
            if tier == 0 {
                (size * size * 2 + 1) / 3
            } else {
                0
            }
        }
    }
}

/// Checks whether a puzzle satisfies the difficulty criteria for `tier` (`0..5`) on a `size` grid.
pub fn matches_tier(size: usize, tier: usize, givens: &[u8], grade: &GradeResult) -> bool {
    if !grade.solved_by_logic {
        return false;
    }
    let clues = givens.iter().filter(|&&d| d != 0).count();
    match size {
        4 => match tier {
            0 => (10..=11).contains(&clues),
            1 => (8..=9).contains(&clues),
            2 => clues == 7,
            3 => (5..=6).contains(&clues),
            4 => clues == 4,
            _ => false,
        },
        6 => match tier {
            0 => grade.max_level == 1 && (22..=25).contains(&clues),
            1 => grade.max_level <= 2 && (18..=21).contains(&clues),
            2 => grade.max_level <= 3 && (15..=17).contains(&clues),
            3 => grade.max_level >= 2 && (12..=14).contains(&clues),
            4 => grade.max_level >= 2 && clues <= 11,
            _ => false,
        },
        _ => grade.max_level as usize == tier + 1,
    }
}

/// Harder tiers need sparse boards. Keep retries bounded for on-device generation.
fn dig(solver: &BitmaskSolver, rng: &mut ChaCha8Rng, clues: usize) -> (Vec<u8>, Vec<u8>) {
    let solution = solver.generate_full(rng).expect("solvable region template");
    let mut givens = solution.clone();
    let mut order: Vec<_> = (0..givens.len()).collect();
    order.shuffle(rng);
    let mut remaining = givens.len();
    for idx in order {
        if remaining <= clues {
            break;
        }
        givens[idx] = 0;
        if solver.count_solutions_up_to(&givens, 2) == 1 {
            remaining -= 1;
        } else {
            givens[idx] = solution[idx];
        }
    }
    (givens, solution)
}

// Shuffling rows within a band or columns within a stack preserves rectangular regions.
fn shuffled_units(size: usize, group_size: usize, rng: &mut ChaCha8Rng) -> Vec<usize> {
    let mut order: Vec<_> = (0..size).collect();
    for group in order.chunks_mut(group_size) {
        group.shuffle(rng);
    }
    order
}

pub fn generate_puzzle(size: usize, requested: Difficulty, seed: u64) -> GamePayload {
    let size = size.clamp(MIN_SIZE, MAX_SIZE);
    let seed = if seed == 0 {
        rand::thread_rng().gen_range(1..=(i64::MAX as u64))
    } else {
        (seed & (i64::MAX as u64)).max(1)
    };
    let mut rng = ChaCha8Rng::seed_from_u64(seed);
    let variant = (seed % 2) as usize;
    let regions = regions_for_size(size, variant);
    let topo = Topology::new(size, regions.clone());
    let solver = BitmaskSolver::new(&topo);
    let templates = crate::graded_boards::for_layout(size, variant);
    // Older callers may request a tier that this size no longer offers.
    let tier = (requested as usize).min(templates.len() - 1);
    let difficulty = Difficulty::from_i32(tier as i32);
    let clues = target_clues(size, tier);

    let (givens, solution, rating) = (0..12)
        .find_map(|_| {
            let (givens, solution) = dig(&solver, &mut rng, clues);
            let grade = grade_puzzle(&topo, &givens);
            matches_tier(size, tier, &givens, &grade).then_some((givens, solution, grade.score))
        })
        .unwrap_or_else(|| {
            let pool = templates[tier];
            let template = if pool.len() == 1 {
                pool[0]
            } else {
                pool.choose(&mut rng).unwrap()
            };
            let base: Vec<_> = template.bytes().map(|c| c - b'0').collect();
            let attempts = if pool.len() > 1 { 4 } else { 1 };
            let (givens, grade) = (0..attempts)
                .find_map(|_| {
                    let mut digits: Vec<_> = (0..=size as u8).collect();
                    digits[1..].shuffle(&mut rng);
                    let permuted: Vec<_> = if pool.len() > 1 && !is_jigsaw_size(size) {
                        let height = if size == 9 { 3 } else { 2 };
                        let rows = shuffled_units(size, height, &mut rng);
                        let cols = shuffled_units(size, size / height, &mut rng);
                        rows.iter()
                            .flat_map(|r| cols.iter().map(move |c| r * size + c))
                            .map(|i| digits[base[i] as usize])
                            .collect()
                    } else {
                        base.iter().map(|&d| digits[d as usize]).collect()
                    };
                    // Symmetry preserves uniqueness, but the order of teaching deductions can change.
                    let grade = grade_puzzle(&topo, &permuted);
                    matches_tier(size, tier, &permuted, &grade).then_some((permuted, grade))
                })
                .unwrap_or_else(|| {
                    let grade = grade_puzzle(&topo, &base);
                    (base, grade)
                });
            assert!(
                matches_tier(size, tier, &givens, &grade),
                "graded fallback must match its tier"
            );
            let solution = solver.solve(&givens).expect("solvable graded fallback");
            (givens, solution, grade.score)
        });

    GamePayload {
        size,
        difficulty,
        difficulty_label: difficulty.label_zh().to_string(),
        seed,
        is_jigsaw: is_jigsaw_size(size),
        regions,
        values: givens.clone(),
        givens,
        notes: vec![0; size * size],
        solution,
        rating,
    }
}
