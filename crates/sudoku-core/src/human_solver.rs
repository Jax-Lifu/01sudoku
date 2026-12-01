use crate::model::{
    digit_bit, format_digits_zh, mask_to_digits, CandidateElimination, TeachingAction, TeachingStep,
};
use crate::regions::Topology;
use crate::solver::compute_candidates;

#[derive(Debug, Clone, Copy)]
pub struct GradeResult {
    pub score: u32,
    pub max_level: u8,
    pub solved_by_logic: bool,
}

#[inline]
fn rc_label(idx: usize, size: usize) -> String {
    format!("第{}行第{}列（R{}C{}）", idx / size + 1, idx % size + 1, idx / size + 1, idx % size + 1)
}

#[inline]
fn short_rc(idx: usize, size: usize) -> String {
    format!("R{}C{}", idx / size + 1, idx % size + 1)
}

/// Finds the optimal (easiest logically valid) next teaching step for the current board.
/// Reuse eliminations recorded in the notes only after deriving them from the board.
pub fn find_optimal_teaching_step(
    topo: &Topology,
    values: &[u8],
    user_notes: &[u16],
    solution: &[u8],
) -> TeachingStep {
    let n = topo.size;

    // 1. Check if the user has any mistake compared to the unique solution.
    if solution.len() == n * n {
        for (idx, &v) in values.iter().enumerate() {
            if v != 0 && solution[idx] != 0 && v != solution[idx] {
                let r = idx / n;
                let c = idx % n;
                return TeachingStep {
                    technique_id: "fix_mistake".to_string(),
                    technique_name: "纠错提示".to_string(),
                    difficulty_level: 0,
                    title: format!("{} 填写有误", short_rc(idx, n)),
                    explanation: format!(
                        "{} 当前填入的 {} 与唯一解冲突（正确应为 {}），建议先修正该格再继续推理。",
                        rc_label(idx, n),
                        v,
                        solution[idx]
                    ),
                    primary_cells: vec![idx],
                    cause_cells: vec![],
                    scope_type: "none".to_string(),
                    scope_index: None,
                    action: TeachingAction::FixMistake {
                        cell_index: idx,
                        row: r,
                        col: c,
                        wrong_value: v,
                        correct_value: solution[idx],
                    },
                };
            }
        }
    }

    let mut cands = compute_candidates(topo, values);
    let conflicts: Vec<_> = (0..values.len()).filter(|&i| {
        if values[i] == 0 { cands[i] == 0 } else {
            topo.peers[i].iter().any(|&p| values[p] == values[i])
        }
    }).collect();
    if !conflicts.is_empty() {
        return TeachingStep {
            technique_id: "board_conflict".into(),
            technique_name: "盘面矛盾".into(),
            title: "请检查标出的格子".into(),
            explanation: "有重复数字，或空格已经没有合法候选。".into(),
            difficulty_level: 0, primary_cells: conflicts, cause_cells: vec![],
            scope_type: "none".into(), scope_index: None, action: TeachingAction::NoLogicalStep,
        };
    }

    if values.iter().all(|&v| v != 0) {
        return TeachingStep {
            technique_id: "already_solved".to_string(),
            technique_name: "已完成".to_string(),
            difficulty_level: 0,
            title: "盘面已全部完成".to_string(),
            explanation: "恭喜！当前数独已全部填满且逻辑正确。".to_string(),
            primary_cells: vec![],
            cause_cells: vec![],
            scope_type: "none".to_string(),
            scope_index: None,
            action: TeachingAction::AlreadySolved,
        };
    }

    // A manual pencil mark is not proof. Replay only deductions the player has
    // already recorded. A zero note mask represents an unannotated cell.
    while let Some(step) = find_next_step_with_candidates(topo, values, &cands) {
        let TeachingAction::EliminateCandidates { eliminations } = &step.action else {
            return step;
        };
        let recorded = eliminations.iter().all(|e| {
            let notes = user_notes.get(e.cell_index).copied().unwrap_or(0);
            (notes & cands[e.cell_index]) != 0
                && e.digits.iter().all(|&d| notes & digit_bit(d) == 0)
        });
        if !recorded { return step; }
        for e in eliminations {
            for &d in &e.digits {
                cands[e.cell_index] &= !digit_bit(d);
            }
        }
    }

    TeachingStep {
        technique_id: "no_step".to_string(),
        technique_name: "逻辑提示".to_string(),
        difficulty_level: 0,
        title: "暂时找不到下一步".to_string(),
        explanation: "已支持的技巧暂时无法推出下一步。你可以继续推理，或选择揭示一格。".to_string(),
        primary_cells: vec![],
        cause_cells: vec![],
        scope_type: "none".to_string(),
        scope_index: None,
        action: TeachingAction::NoLogicalStep,
    }
}

/// Core technique ladder evaluated from easiest (Level 1) to hardest (Level 4).
pub fn find_next_step_with_candidates(
    topo: &Topology,
    values: &[u8],
    cands: &[u16],
) -> Option<TeachingStep> {
    // Level 1: Full House (某宫/行/列只剩最后一个空格)
    if let Some(s) = find_full_house(topo, values, cands) {
        return Some(s);
    }
    // Level 1: Naked Single (唯一余数法)
    if let Some(s) = find_naked_single(topo, values, cands) {
        return Some(s);
    }
    // Level 1-2: Hidden Single (宫内排除 -> 行排除 -> 列排除)
    if let Some(s) = find_hidden_single(topo, values, cands) {
        return Some(s);
    }
    // Level 3: Pointing Pair / Triple (宫内区块排除行/列)
    if let Some(s) = find_pointing(topo, cands) {
        return Some(s);
    }
    // Level 3: Box-Line Reduction (行/列区块排除宫内)
    if let Some(s) = find_box_line_reduction(topo, cands) {
        return Some(s);
    }
    // Level 3: Naked Pair (显性数对)
    if let Some(s) = find_naked_pair(topo, cands) {
        return Some(s);
    }
    // Level 4: Hidden Pair (隐性数对)
    if let Some(s) = find_hidden_pair(topo, cands) {
        return Some(s);
    }
    // Level 4: Naked Triple (显性三数组)
    if let Some(s) = find_naked_triple(topo, cands) {
        return Some(s);
    }
    // Level 4: X-Wing (矩形删减)
    if let Some(s) = find_x_wing(topo, cands) {
        return Some(s);
    }
    // Level 5: XY-Wing (双值链)
    if let Some(s) = find_xy_wing(topo, cands) {
        return Some(s);
    }

    None
}

fn find_full_house(topo: &Topology, values: &[u8], cands: &[u16]) -> Option<TeachingStep> {
    let n = topo.size;
    let houses: [(&str, &str, &Vec<Vec<usize>>); 3] = [
        ("box", "宫", &topo.boxes),
        ("row", "行", &topo.rows),
        ("col", "列", &topo.cols),
    ];

    for (scope_type, scope_zh, list) in houses {
        for (h_idx, cells) in list.iter().enumerate() {
            let mut empty_cell = None;
            let mut empty_count = 0usize;
            for &idx in cells {
                if values[idx] == 0 {
                    empty_count += 1;
                    empty_cell = Some(idx);
                }
            }
            if empty_count == 1 {
                let target = empty_cell?;
                if cands[target].count_ones() == 1 {
                    let val = (cands[target].trailing_zeros() as u8) + 1;
                    let cause: Vec<usize> = cells.iter().copied().filter(|&i| i != target).collect();
                    return Some(TeachingStep {
                        technique_id: "full_house".to_string(),
                        technique_name: format!("{}内唯余（Full House）", scope_zh),
                        difficulty_level: 1,
                        title: format!("第{}{}仅剩一格：{} 填 {}", h_idx + 1, scope_zh, short_rc(target, n), val),
                        explanation: format!(
                            "第{}{}其他 {} 个格子均已填满，唯独缺少数字 {}，因此 {} 必然填入 {}。",
                            h_idx + 1,
                            scope_zh,
                            n - 1,
                            val,
                            rc_label(target, n),
                            val
                        ),
                        primary_cells: vec![target],
                        cause_cells: cause,
                        scope_type: scope_type.to_string(),
                        scope_index: Some(h_idx),
                        action: TeachingAction::PlaceValue {
                            cell_index: target,
                            row: target / n,
                            col: target % n,
                            value: val,
                        },
                    });
                }
            }
        }
    }
    None
}

fn find_naked_single(topo: &Topology, values: &[u8], cands: &[u16]) -> Option<TeachingStep> {
    let n = topo.size;
    for idx in 0..n * n {
        if values[idx] == 0 && cands[idx].count_ones() == 1 {
            let val = (cands[idx].trailing_zeros() as u8) + 1;
            let cause = topo.peers[idx].iter().copied().filter(|&p| values[p] != 0).collect();
            return Some(TeachingStep {
                technique_id: "naked_single".to_string(),
                technique_name: "唯一余数法（Naked Single）".to_string(),
                difficulty_level: 1,
                title: format!("{} 唯一余数为 {}", short_rc(idx, n), val),
                explanation: format!(
                    "结合行、列、宫的限制及已推出的排除，{} 只剩候选数 {}。",
                    rc_label(idx, n),
                    val
                ),
                primary_cells: vec![idx],
                cause_cells: cause,
                scope_type: "none".to_string(),
                scope_index: None,
                action: TeachingAction::PlaceValue {
                    cell_index: idx,
                    row: idx / n,
                    col: idx % n,
                    value: val,
                },
            });
        }
    }
    None
}

fn find_hidden_single(topo: &Topology, values: &[u8], cands: &[u16]) -> Option<TeachingStep> {
    let n = topo.size;
    let houses: [(&str, &str, u8, &Vec<Vec<usize>>); 3] = [
        ("box", "宫", 1, &topo.boxes),
        ("row", "行", 2, &topo.rows),
        ("col", "列", 2, &topo.cols),
    ];

    for (scope_type, scope_zh, level, list) in houses {
        for (h_idx, cells) in list.iter().enumerate() {
            for d in 1..=(n as u8) {
                let bit = digit_bit(d);
                let mut found: Option<usize> = None;
                let mut count = 0usize;
                for &idx in cells {
                    if values[idx] == d {
                        count = 99;
                        break;
                    }
                    if values[idx] == 0 && (cands[idx] & bit) != 0 {
                        count += 1;
                        found = Some(idx);
                    }
                }
                if count == 1 {
                    let target = found?;
                    // Collect peer cells containing `d` that eliminated `d` from other empty cells in this house
                    let mut cause = Vec::new();
                    for &other in cells {
                        if other != target && values[other] == 0 {
                            for &p in &topo.peers[other] {
                                if values[p] == d && !cause.contains(&p) {
                                    cause.push(p);
                                }
                            }
                        }
                    }
                    return Some(TeachingStep {
                        technique_id: format!("hidden_single_{}", scope_type),
                        technique_name: format!("{}内排除法（Hidden Single）", scope_zh),
                        difficulty_level: level,
                        title: format!("第{}{}数字 {} 唯一定位：{}", h_idx + 1, scope_zh, d, short_rc(target, n)),
                        explanation: format!(
                            "在第{}{}中，受其他同行/同列/同宫已有数字 {} 的排除影响，数字 {} 只能填入 {}。",
                            h_idx + 1,
                            scope_zh,
                            d,
                            d,
                            rc_label(target, n)
                        ),
                        primary_cells: vec![target],
                        cause_cells: cause,
                        scope_type: scope_type.to_string(),
                        scope_index: Some(h_idx),
                        action: TeachingAction::PlaceValue {
                            cell_index: target,
                            row: target / n,
                            col: target % n,
                            value: d,
                        },
                    });
                }
            }
        }
    }
    None
}

fn find_pointing(topo: &Topology, cands: &[u16]) -> Option<TeachingStep> {
    let n = topo.size;
    for (b_idx, box_cells) in topo.boxes.iter().enumerate() {
        for d in 1..=(n as u8) {
            let bit = digit_bit(d);
            let locs: Vec<usize> = box_cells
                .iter()
                .copied()
                .filter(|&i| (cands[i] & bit) != 0)
                .collect();
            if locs.len() < 2 {
                continue;
            }
            // Check if all locs lie in the same row
            let first_r = locs[0] / n;
            if locs.iter().all(|&i| i / n == first_r) {
                let elims: Vec<CandidateElimination> = topo.rows[first_r]
                    .iter()
                    .copied()
                    .filter(|&i| topo.regions[i] as usize != b_idx && (cands[i] & bit) != 0)
                    .map(|i| CandidateElimination {
                        cell_index: i,
                        digits: vec![d],
                    })
                    .collect();
                if !elims.is_empty() {
                    let primary = elims.iter().map(|e| e.cell_index).collect();
                    return Some(TeachingStep {
                        technique_id: "pointing_row".to_string(),
                        technique_name: "区块排除法（Pointing）".to_string(),
                        difficulty_level: 3,
                        title: format!("第{}宫数字 {} 锁定在第{}行", b_idx + 1, d, first_r + 1),
                        explanation: format!(
                            "第{}宫中数字 {} 的所有候选位置都落在第{}行，因此第{}行中不属于第{}宫的其余格子不能再填 {}，可删除候选数 {}。",
                            b_idx + 1, d, first_r + 1, first_r + 1, b_idx + 1, d, d
                        ),
                        primary_cells: primary,
                        cause_cells: locs,
                        scope_type: "row".to_string(),
                        scope_index: Some(first_r),
                        action: TeachingAction::EliminateCandidates { eliminations: elims },
                    });
                }
            }
            // Check if all locs lie in the same col
            let first_c = locs[0] % n;
            if locs.iter().all(|&i| i % n == first_c) {
                let elims: Vec<CandidateElimination> = topo.cols[first_c]
                    .iter()
                    .copied()
                    .filter(|&i| topo.regions[i] as usize != b_idx && (cands[i] & bit) != 0)
                    .map(|i| CandidateElimination {
                        cell_index: i,
                        digits: vec![d],
                    })
                    .collect();
                if !elims.is_empty() {
                    let primary = elims.iter().map(|e| e.cell_index).collect();
                    return Some(TeachingStep {
                        technique_id: "pointing_col".to_string(),
                        technique_name: "区块排除法（Pointing）".to_string(),
                        difficulty_level: 3,
                        title: format!("第{}宫数字 {} 锁定在第{}列", b_idx + 1, d, first_c + 1),
                        explanation: format!(
                            "第{}宫中数字 {} 的所有候选位置都落在第{}列，因此第{}列中不属于第{}宫的其余格子不能再填 {}，可删除候选数 {}。",
                            b_idx + 1, d, first_c + 1, first_c + 1, b_idx + 1, d, d
                        ),
                        primary_cells: primary,
                        cause_cells: locs,
                        scope_type: "col".to_string(),
                        scope_index: Some(first_c),
                        action: TeachingAction::EliminateCandidates { eliminations: elims },
                    });
                }
            }
        }
    }
    None
}

fn find_box_line_reduction(topo: &Topology, cands: &[u16]) -> Option<TeachingStep> {
    let n = topo.size;
    let lines: [(&str, &str, &Vec<Vec<usize>>); 2] = [
        ("row", "行", &topo.rows),
        ("col", "列", &topo.cols),
    ];
    for (scope_type, scope_zh, list) in lines {
        for (l_idx, line_cells) in list.iter().enumerate() {
            for d in 1..=(n as u8) {
                let bit = digit_bit(d);
                let locs: Vec<usize> = line_cells
                    .iter()
                    .copied()
                    .filter(|&i| (cands[i] & bit) != 0)
                    .collect();
                if locs.len() < 2 {
                    continue;
                }
                let b_idx = topo.regions[locs[0]] as usize;
                if locs.iter().all(|&i| topo.regions[i] as usize == b_idx) {
                    let elims: Vec<CandidateElimination> = topo.boxes[b_idx]
                        .iter()
                        .copied()
                        .filter(|&i| !locs.contains(&i) && (cands[i] & bit) != 0)
                        .map(|i| CandidateElimination {
                            cell_index: i,
                            digits: vec![d],
                        })
                        .collect();
                    if !elims.is_empty() {
                        let primary = elims.iter().map(|e| e.cell_index).collect();
                        return Some(TeachingStep {
                            technique_id: format!("box_line_{}", scope_type),
                            technique_name: "行列区块删减（Box-Line）".to_string(),
                            difficulty_level: 3,
                            title: format!("第{}{}数字 {} 全部落在第{}宫", l_idx + 1, scope_zh, d, b_idx + 1),
                            explanation: format!(
                                "第{}{}中数字 {} 的候选格全部位于第{}宫内，因此第{}宫中该{}以外的格子可安全删除候选数 {}。",
                                l_idx + 1, scope_zh, d, b_idx + 1, b_idx + 1, scope_zh, d
                            ),
                            primary_cells: primary,
                            cause_cells: locs,
                            scope_type: "box".to_string(),
                            scope_index: Some(b_idx),
                            action: TeachingAction::EliminateCandidates { eliminations: elims },
                        });
                    }
                }
            }
        }
    }
    None
}

fn find_naked_pair(topo: &Topology, cands: &[u16]) -> Option<TeachingStep> {
    let n = topo.size;
    let houses: [(&str, &str, &Vec<Vec<usize>>); 3] = [
        ("box", "宫", &topo.boxes),
        ("row", "行", &topo.rows),
        ("col", "列", &topo.cols),
    ];
    for (scope_type, scope_zh, list) in houses {
        for (h_idx, cells) in list.iter().enumerate() {
            let bivalue: Vec<usize> = cells
                .iter()
                .copied()
                .filter(|&i| cands[i].count_ones() == 2)
                .collect();
            for a in 0..bivalue.len() {
                for b in (a + 1)..bivalue.len() {
                    let i1 = bivalue[a];
                    let i2 = bivalue[b];
                    if cands[i1] == cands[i2] {
                        let pair_mask = cands[i1];
                        let digits = mask_to_digits(pair_mask, n);
                        let mut elims = Vec::new();
                        for &other in cells {
                            if other != i1 && other != i2 {
                                let overlap = cands[other] & pair_mask;
                                if overlap != 0 {
                                    elims.push(CandidateElimination {
                                        cell_index: other,
                                        digits: mask_to_digits(overlap, n),
                                    });
                                }
                            }
                        }
                        if !elims.is_empty() {
                            let primary = elims.iter().map(|e| e.cell_index).collect();
                            return Some(TeachingStep {
                                technique_id: "naked_pair".to_string(),
                                technique_name: "显性数对（Naked Pair）".to_string(),
                                difficulty_level: 3,
                                title: format!(
                                    "第{}{}发现数对 {{{}}}",
                                    h_idx + 1,
                                    scope_zh,
                                    format_digits_zh(&digits)
                                ),
                                explanation: format!(
                                    "在第{}{}中，{} 与 {} 都只剩候选数 {}，它们构成显性数对，必将占据这两个数字，因此同{}其他格子可删除候选数 {}。",
                                    h_idx + 1,
                                    scope_zh,
                                    short_rc(i1, n),
                                    short_rc(i2, n),
                                    format_digits_zh(&digits),
                                    scope_zh,
                                    format_digits_zh(&digits)
                                ),
                                primary_cells: primary,
                                cause_cells: vec![i1, i2],
                                scope_type: scope_type.to_string(),
                                scope_index: Some(h_idx),
                                action: TeachingAction::EliminateCandidates { eliminations: elims },
                            });
                        }
                    }
                }
            }
        }
    }
    None
}

fn find_hidden_pair(topo: &Topology, cands: &[u16]) -> Option<TeachingStep> {
    let n = topo.size;
    let houses: [(&str, &str, &Vec<Vec<usize>>); 3] = [
        ("box", "宫", &topo.boxes),
        ("row", "行", &topo.rows),
        ("col", "列", &topo.cols),
    ];
    for (scope_type, scope_zh, list) in houses {
        for (h_idx, cells) in list.iter().enumerate() {
            let mut digit_locs: Vec<(u8, Vec<usize>)> = Vec::new();
            for d in 1..=(n as u8) {
                let bit = digit_bit(d);
                let locs: Vec<usize> = cells
                    .iter()
                    .copied()
                    .filter(|&i| (cands[i] & bit) != 0)
                    .collect();
                if locs.len() == 2 {
                    digit_locs.push((d, locs));
                }
            }
            for a in 0..digit_locs.len() {
                for b in (a + 1)..digit_locs.len() {
                    if digit_locs[a].1 == digit_locs[b].1 {
                        let d1 = digit_locs[a].0;
                        let d2 = digit_locs[b].0;
                        let pair_mask = digit_bit(d1) | digit_bit(d2);
                        let i1 = digit_locs[a].1[0];
                        let i2 = digit_locs[a].1[1];
                        let mut elims = Vec::new();
                        for &target in &[i1, i2] {
                            let extra = cands[target] & !pair_mask;
                            if extra != 0 {
                                elims.push(CandidateElimination {
                                    cell_index: target,
                                    digits: mask_to_digits(extra, n),
                                });
                            }
                        }
                        if !elims.is_empty() {
                            let primary = elims.iter().map(|e| e.cell_index).collect();
                            return Some(TeachingStep {
                                technique_id: "hidden_pair".to_string(),
                                technique_name: "隐性数对（Hidden Pair）".to_string(),
                                difficulty_level: 4,
                                title: format!("第{}{}隐藏数对 {{{}、{}}}", h_idx + 1, scope_zh, d1, d2),
                                explanation: format!(
                                    "在第{}{}中，数字 {} 与 {} 仅能出现在 {} 和 {} 这两个格子里，因此这两格只能填 {} 或 {}，其余候选数可全部清除。",
                                    h_idx + 1, scope_zh, d1, d2, short_rc(i1, n), short_rc(i2, n), d1, d2
                                ),
                                primary_cells: primary,
                                cause_cells: vec![i1, i2],
                                scope_type: scope_type.to_string(),
                                scope_index: Some(h_idx),
                                action: TeachingAction::EliminateCandidates { eliminations: elims },
                            });
                        }
                    }
                }
            }
        }
    }
    None
}

fn find_naked_triple(topo: &Topology, cands: &[u16]) -> Option<TeachingStep> {
    let n = topo.size;
    let houses: [(&str, &str, &Vec<Vec<usize>>); 3] = [
        ("box", "宫", &topo.boxes),
        ("row", "行", &topo.rows),
        ("col", "列", &topo.cols),
    ];
    for (scope_type, scope_zh, list) in houses {
        for (h_idx, cells) in list.iter().enumerate() {
            let candidates: Vec<usize> = cells
                .iter()
                .copied()
                .filter(|&i| {
                    let cnt = cands[i].count_ones();
                    (2..=3).contains(&cnt)
                })
                .collect();
            if candidates.len() < 3 {
                continue;
            }
            for a in 0..candidates.len() {
                for b in (a + 1)..candidates.len() {
                    for c in (b + 1)..candidates.len() {
                        let i1 = candidates[a];
                        let i2 = candidates[b];
                        let i3 = candidates[c];
                        let union = cands[i1] | cands[i2] | cands[i3];
                        if union.count_ones() != 3 {
                            continue;
                        }
                        let mut elims = Vec::new();
                        for &other in cells {
                            if other != i1 && other != i2 && other != i3 {
                                let overlap = cands[other] & union;
                                if overlap != 0 {
                                    elims.push(CandidateElimination {
                                        cell_index: other,
                                        digits: mask_to_digits(overlap, n),
                                    });
                                }
                            }
                        }
                        if !elims.is_empty() {
                            let digits = mask_to_digits(union, n);
                            let primary = elims.iter().map(|e| e.cell_index).collect();
                            return Some(TeachingStep {
                                technique_id: "naked_triple".to_string(),
                                technique_name: "显性三数组（Naked Triple）".to_string(),
                                difficulty_level: 4,
                                title: format!(
                                    "第{}{}发现三数组 {{{}}}",
                                    h_idx + 1,
                                    scope_zh,
                                    format_digits_zh(&digits)
                                ),
                                explanation: format!(
                                    "在第{}{}中，{}、{} 与 {} 的候选数都落在 {{{}}} 内，构成显性三数组，因此同{}其他格子可删除候选数 {}。",
                                    h_idx + 1,
                                    scope_zh,
                                    short_rc(i1, n),
                                    short_rc(i2, n),
                                    short_rc(i3, n),
                                    format_digits_zh(&digits),
                                    scope_zh,
                                    format_digits_zh(&digits)
                                ),
                                primary_cells: primary,
                                cause_cells: vec![i1, i2, i3],
                                scope_type: scope_type.to_string(),
                                scope_index: Some(h_idx),
                                action: TeachingAction::EliminateCandidates { eliminations: elims },
                            });
                        }
                    }
                }
            }
        }
    }
    None
}

fn find_x_wing(topo: &Topology, cands: &[u16]) -> Option<TeachingStep> {
    let n = topo.size;
    // Row-based X-Wing
    for d in 1..=(n as u8) {
        let bit = digit_bit(d);
        let mut row_pairs: Vec<(usize, usize, usize)> = Vec::new();
        for r in 0..n {
            let cols: Vec<usize> = (0..n).filter(|&c| (cands[r * n + c] & bit) != 0).collect();
            if cols.len() == 2 {
                row_pairs.push((r, cols[0], cols[1]));
            }
        }
        for i in 0..row_pairs.len() {
            for j in (i + 1)..row_pairs.len() {
                let (r1, c1, c2) = row_pairs[i];
                let (r2, c1b, c2b) = row_pairs[j];
                if c1 == c1b && c2 == c2b {
                    let mut elims = Vec::new();
                    for r in 0..n {
                        if r == r1 || r == r2 {
                            continue;
                        }
                        for &c in &[c1, c2] {
                            let idx = r * n + c;
                            if (cands[idx] & bit) != 0 {
                                elims.push(CandidateElimination {
                                    cell_index: idx,
                                    digits: vec![d],
                                });
                            }
                        }
                    }
                    if !elims.is_empty() {
                        let primary = elims.iter().map(|e| e.cell_index).collect();
                        let corners = vec![r1 * n + c1, r1 * n + c2, r2 * n + c1, r2 * n + c2];
                        return Some(TeachingStep {
                            technique_id: "x_wing_row".to_string(),
                            technique_name: "X-Wing 矩形删减".to_string(),
                            difficulty_level: 4,
                            title: format!("数字 {} 在第{}、{}行构成 X-Wing", d, r1 + 1, r2 + 1),
                            explanation: format!(
                                "数字 {} 在第{}行和第{}行都只出现在第{}列与第{}列，四个交叉点形成矩形锁定（X-Wing），因此这两列的其他格子均可删除候选数 {}。",
                                d, r1 + 1, r2 + 1, c1 + 1, c2 + 1, d
                            ),
                            primary_cells: primary,
                            cause_cells: corners,
                            scope_type: "pattern".to_string(),
                            scope_index: None,
                            action: TeachingAction::EliminateCandidates { eliminations: elims },
                        });
                    }
                }
            }
        }
    }

    // Column-based X-Wing
    for d in 1..=(n as u8) {
        let bit = digit_bit(d);
        let mut col_pairs: Vec<(usize, usize, usize)> = Vec::new();
        for c in 0..n {
            let rows: Vec<usize> = (0..n).filter(|&r| (cands[r * n + c] & bit) != 0).collect();
            if rows.len() == 2 {
                col_pairs.push((c, rows[0], rows[1]));
            }
        }
        for i in 0..col_pairs.len() {
            for j in (i + 1)..col_pairs.len() {
                let (c1, r1, r2) = col_pairs[i];
                let (c2, r1b, r2b) = col_pairs[j];
                if r1 == r1b && r2 == r2b {
                    let mut elims = Vec::new();
                    for c in 0..n {
                        if c == c1 || c == c2 {
                            continue;
                        }
                        for &r in &[r1, r2] {
                            let idx = r * n + c;
                            if (cands[idx] & bit) != 0 {
                                elims.push(CandidateElimination {
                                    cell_index: idx,
                                    digits: vec![d],
                                });
                            }
                        }
                    }
                    if !elims.is_empty() {
                        let primary = elims.iter().map(|e| e.cell_index).collect();
                        let corners = vec![r1 * n + c1, r2 * n + c1, r1 * n + c2, r2 * n + c2];
                        return Some(TeachingStep {
                            technique_id: "x_wing_col".to_string(),
                            technique_name: "X-Wing 矩形删减".to_string(),
                            difficulty_level: 4,
                            title: format!("数字 {} 在第{}、{}列构成 X-Wing", d, c1 + 1, c2 + 1),
                            explanation: format!(
                                "数字 {} 在第{}列和第{}列都只出现在第{}行与第{}行，四个交叉点形成矩形锁定（X-Wing），因此这两行的其他格子均可删除候选数 {}。",
                                d, c1 + 1, c2 + 1, r1 + 1, r2 + 1, d
                            ),
                            primary_cells: primary,
                            cause_cells: corners,
                            scope_type: "pattern".to_string(),
                            scope_index: None,
                            action: TeachingAction::EliminateCandidates { eliminations: elims },
                        });
                    }
                }
            }
        }
    }
    None
}

fn find_xy_wing(topo: &Topology, cands: &[u16]) -> Option<TeachingStep> {
    let n = topo.size;
    let bivalues: Vec<usize> = (0..n * n)
        .filter(|&i| cands[i].count_ones() == 2)
        .collect();

    for &pivot in &bivalues {
        let p_mask = cands[pivot];
        let p_digits = mask_to_digits(p_mask, n);
        let (x, y) = (p_digits[0], p_digits[1]);
        let bx = digit_bit(x);
        let by = digit_bit(y);

        let wing_peers: Vec<usize> = topo.peers[pivot]
            .iter()
            .copied()
            .filter(|&i| cands[i].count_ones() == 2)
            .collect();

        for a in 0..wing_peers.len() {
            let w1 = wing_peers[a];
            let m1 = cands[w1];
            if (m1 & bx) == 0 || (m1 & by) != 0 {
                continue;
            }
            let bz = m1 ^ bx;
            let z = (bz.trailing_zeros() as u8) + 1;

            for &w2 in &wing_peers {
                if w2 == w1 {
                    continue;
                }
                if cands[w2] != (by | bz) {
                    continue;
                }
                // Find common peers of w1 and w2 containing z
                let mut elims = Vec::new();
                for &p in &topo.peers[w1] {
                    if p != pivot && topo.peers[w2].contains(&p) && (cands[p] & bz) != 0 {
                        elims.push(CandidateElimination {
                            cell_index: p,
                            digits: vec![z],
                        });
                    }
                }
                if !elims.is_empty() {
                    let primary = elims.iter().map(|e| e.cell_index).collect();
                    return Some(TeachingStep {
                        technique_id: "xy_wing".to_string(),
                        technique_name: "XY-Wing 双值链".to_string(),
                        difficulty_level: 5,
                        title: format!("以 {} 为枢纽的 XY-Wing 删减 {}", short_rc(pivot, n), z),
                        explanation: format!(
                            "枢纽格 {}（候选 {}、{}）连接翼格 {}（{}、{}）与 {}（{}、{}）。无论枢纽格填 {} 还是 {}，两个翼格中必有一格为 {}，因此两翼共同看到的格子都可删除候选数 {}。",
                            short_rc(pivot, n), x, y,
                            short_rc(w1, n), x, z,
                            short_rc(w2, n), y, z,
                            x, y, z, z
                        ),
                        primary_cells: primary,
                        cause_cells: vec![pivot, w1, w2],
                        scope_type: "pattern".to_string(),
                        scope_index: None,
                        action: TeachingAction::EliminateCandidates { eliminations: elims },
                    });
                }
            }
        }
    }
    None
}

/// Simulates human solving from start to finish to compute a difficulty rating.
pub fn grade_puzzle(topo: &Topology, givens: &[u8]) -> GradeResult {
    let mut values = givens.to_vec();
    let mut cands = compute_candidates(topo, &values);
    let mut score = 0u32;
    let mut max_level = 1u8;

    loop {
        if values.iter().all(|&v| v != 0) {
            return GradeResult {
                score,
                max_level,
                solved_by_logic: true,
            };
        }
        let Some(step) = find_next_step_with_candidates(topo, &values, &cands) else {
            // Requires Master-level forcing / guessing
            return GradeResult {
                score: score + 300,
                max_level: 5,
                solved_by_logic: false,
            };
        };

        max_level = max_level.max(step.difficulty_level);
        score += match step.difficulty_level {
            1 => 2,
            2 => 6,
            3 => 25,
            4 => 60,
            _ => 120,
        };

        match step.action {
            TeachingAction::PlaceValue {
                cell_index, value, ..
            } => {
                values[cell_index] = value;
                cands[cell_index] = 0;
                let bit = digit_bit(value);
                for &p in &topo.peers[cell_index] {
                    cands[p] &= !bit;
                }
            }
            TeachingAction::EliminateCandidates { eliminations } => {
                for e in eliminations {
                    for d in e.digits {
                        cands[e.cell_index] &= !digit_bit(d);
                    }
                }
            }
            _ => break,
        }
    }

    GradeResult {
        score,
        max_level,
        solved_by_logic: false,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::regions::regions_for_size;

    #[test]
    fn test_find_naked_triple_eliminates_house_peers() {
        let topo = Topology::new(9, regions_for_size(9, 0));
        let mut cands = vec![0u16; 81];
        // Row 0 cells (0, 1, 2) form a {1, 2, 3} Naked Triple
        cands[0] = digit_bit(1) | digit_bit(2);
        cands[1] = digit_bit(2) | digit_bit(3);
        cands[2] = digit_bit(1) | digit_bit(3);
        // Cell 5 in Row 0 contains 2 and 4 -> should eliminate 2
        cands[5] = digit_bit(2) | digit_bit(4) | digit_bit(5);

        let step = find_naked_triple(&topo, &cands).expect("should detect naked triple");
        assert_eq!(step.technique_id, "naked_triple");
        assert_eq!(step.cause_cells, vec![0, 1, 2]);
        assert_eq!(step.primary_cells, vec![5]);
        match step.action {
            TeachingAction::EliminateCandidates { eliminations } => {
                assert_eq!(eliminations.len(), 1);
                assert_eq!(eliminations[0].cell_index, 5);
                assert_eq!(eliminations[0].digits, vec![2]);
            }
            _ => panic!("expected EliminateCandidates"),
        }
    }

    #[test]
    fn test_find_x_wing_col_eliminates_row_peers() {
        let topo = Topology::new(9, regions_for_size(9, 0));
        let mut cands = vec![0u16; 81];
        let d4 = digit_bit(4);
        // Column 1 and Column 6 only have digit 4 in Rows 2 and 7
        cands[2 * 9 + 1] = d4 | digit_bit(1);
        cands[7 * 9 + 1] = d4 | digit_bit(2);
        cands[2 * 9 + 6] = d4 | digit_bit(3);
        cands[7 * 9 + 6] = d4 | digit_bit(5);
        // Other cell in Row 2 (col 4) also has digit 4 -> should be eliminated
        cands[2 * 9 + 4] = d4 | digit_bit(8);

        let step = find_x_wing(&topo, &cands).expect("should detect column x-wing");
        assert_eq!(step.technique_id, "x_wing_col");
        assert_eq!(step.primary_cells, vec![2 * 9 + 4]);
        assert_eq!(
            step.cause_cells,
            vec![2 * 9 + 1, 7 * 9 + 1, 2 * 9 + 6, 7 * 9 + 6]
        );
    }
}
