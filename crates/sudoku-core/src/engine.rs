use crate::generator::generate_puzzle;
use crate::human_solver::find_optimal_teaching_step;
use crate::model::{
    AutoCandidatesResponse, BoardCheckResponse, BoardStateRequest, Difficulty, GamePayload,
    TeachingStep, MAX_SIZE, MIN_SIZE,
};
use crate::regions::Topology;
use crate::solver::{compute_candidates, BitmaskSolver};

/// Generates a new game payload for the requested grid size (4..=9), difficulty (0..=4), and optional seed.
pub fn new_game(size: usize, difficulty_code: i32, seed: u64) -> GamePayload {
    let difficulty = Difficulty::from_i32(difficulty_code);
    generate_puzzle(size, difficulty, seed)
}

/// The picker and generator share the calibrated tiers for each supported size.
pub fn difficulty_counts() -> Vec<usize> {
    (MIN_SIZE..=MAX_SIZE).map(|n| crate::graded_boards::for_layout(n, 0).len()).collect()
}

/// Checks conflicts (row/col/region duplicates), mistakes against solution, remaining digit counts, and solved status.
pub fn check_board(req: &BoardStateRequest) -> Result<BoardCheckResponse, String> {
    validate_request(req)?;
    let n = req.size;
    let total = n * n;
    let topo = Topology::new(n, req.regions.clone());

    let mut conflict_flags = vec![false; total];
    for idx in 0..total {
        let v = req.values[idx];
        if v == 0 {
            continue;
        }
        for &peer in &topo.peers[idx] {
            if req.values[peer] == v {
                conflict_flags[idx] = true;
                conflict_flags[peer] = true;
            }
        }
    }

    let conflict_indices: Vec<usize> = conflict_flags
        .iter()
        .enumerate()
        .filter_map(|(i, &flag)| if flag { Some(i) } else { None })
        .collect();

    let mut wrong_indices = Vec::new();
    if req.solution.len() == total {
        for idx in 0..total {
            if req.values[idx] != 0
                && req.solution[idx] != 0
                && req.values[idx] != req.solution[idx]
            {
                wrong_indices.push(idx);
            }
        }
    }

    let mut counts = vec![0usize; n];
    let mut filled = 0usize;
    for &v in &req.values {
        if v >= 1 && (v as usize) <= n {
            counts[(v - 1) as usize] += 1;
            filled += 1;
        }
    }

    let remaining_counts: Vec<u8> = counts
        .into_iter()
        .map(|c| n.saturating_sub(c) as u8)
        .collect();

    let is_solved = filled == total && conflict_indices.is_empty() && wrong_indices.is_empty();

    Ok(BoardCheckResponse {
        conflict_indices,
        wrong_indices,
        remaining_counts,
        is_solved,
    })
}

/// Computes legal candidate bitmasks for every empty cell on the board.
pub fn auto_candidates(req: &BoardStateRequest) -> Result<AutoCandidatesResponse, String> {
    validate_request(req)?;
    let topo = Topology::new(req.size, req.regions.clone());
    let candidates = compute_candidates(&topo, &req.values);
    Ok(AutoCandidatesResponse { candidates })
}

/// Returns the optimal next logical teaching step with Chinese explanation and highlight metadata.
pub fn get_teaching_step(req: &BoardStateRequest) -> Result<TeachingStep, String> {
    validate_request(req)?;
    let topo = Topology::new(req.size, req.regions.clone());
    Ok(find_optimal_teaching_step(&topo, &req.values, &req.notes, &req.solution))
}

/// Solves a given board state and returns the full solution vector.
pub fn solve_board(req: &BoardStateRequest) -> Result<Vec<u8>, String> {
    validate_request(req)?;
    let topo = Topology::new(req.size, req.regions.clone());
    let solver = BitmaskSolver::new(&topo);
    solver
        .solve(&req.values)
        .ok_or_else(|| "当前盘面无有效解".to_string())
}

fn validate_request(req: &BoardStateRequest) -> Result<(), String> {
    if !(MIN_SIZE..=MAX_SIZE).contains(&req.size) {
        return Err(format!("不支持的宫格大小: {} (仅支持 4-9)", req.size));
    }
    let total = req.size * req.size;
    if req.regions.len() != total {
        return Err(format!(
            "regions 长度({}) 与盘面大小({}) 不匹配",
            req.regions.len(),
            total
        ));
    }
    if req.values.len() != total {
        return Err(format!(
            "values 长度({}) 与盘面大小({}) 不匹配",
            req.values.len(),
            total
        ));
    }
    if let Some((idx, &reg)) = req
        .regions
        .iter()
        .enumerate()
        .find(|(_, &r)| (r as usize) >= req.size)
    {
        return Err(format!(
            "regions[{}] 的值({}) 超出宫格范围 (0..{})",
            idx,
            reg,
            req.size - 1
        ));
    }
    if let Some((idx, &val)) = req
        .values
        .iter()
        .enumerate()
        .find(|(_, &v)| (v as usize) > req.size)
    {
        return Err(format!(
            "values[{}] 的值({}) 超出合法数字范围 (0..{})",
            idx, val, req.size
        ));
    }
    Ok(())
}
