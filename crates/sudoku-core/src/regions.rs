use crate::model::{MAX_SIZE, MIN_SIZE};

/// Returns whether a given grid size uses Jigsaw (irregular) regions.
pub fn is_jigsaw_size(size: usize) -> bool {
    size == 5 || size == 7
}

/// Returns the region (宫) layout for grid sizes 4..=9.
/// - 4x4: 2x2 boxes
/// - 5x5: connected 5-cell jigsaw pentomino regions (multiple variants)
/// - 6x6: 2x3 boxes (2 rows x 3 cols)
/// - 7x7: connected 7-cell jigsaw heptomino regions (multiple variants)
/// - 8x8: 2x4 boxes (2 rows x 4 cols)
/// - 9x9: 3x3 boxes
pub fn regions_for_size(size: usize, variant: usize) -> Vec<u8> {
    assert!(
        (MIN_SIZE..=MAX_SIZE).contains(&size),
        "Unsupported grid size: {}",
        size
    );

    match size {
        4 => rectangular_regions(4, 2, 2),
        6 => rectangular_regions(6, 2, 3),
        8 => rectangular_regions(8, 2, 4),
        9 => rectangular_regions(9, 3, 3),
        5 => jigsaw_5x5(variant),
        7 => jigsaw_7x7(variant),
        _ => unreachable!(),
    }
}

fn rectangular_regions(size: usize, box_rows: usize, box_cols: usize) -> Vec<u8> {
    let boxes_per_row = size / box_cols;
    let mut regions = vec![0u8; size * size];
    for r in 0..size {
        for c in 0..size {
            let br = r / box_rows;
            let bc = c / box_cols;
            regions[r * size + c] = (br * boxes_per_row + bc) as u8;
        }
    }
    regions
}

/// Verified connected 5x5 Jigsaw templates (each region 0..4 has exactly 5 orthogonally connected cells).
fn jigsaw_5x5(variant: usize) -> Vec<u8> {
    const TEMPLATES: [[u8; 25]; 2] = [
        // Variant 0: Balanced symmetric-feel pentominoes
        [
            0, 0, 0, 1, 1,
            0, 0, 1, 1, 1,
            2, 2, 2, 3, 3,
            2, 4, 2, 3, 3,
            4, 4, 4, 4, 3,
        ],
        // Variant 1: Pinwheel pentominoes
        [
            0, 0, 0, 0, 1,
            2, 0, 1, 1, 1,
            2, 2, 2, 3, 1,
            2, 4, 3, 3, 3,
            4, 4, 4, 4, 3,
        ],
    ];
    TEMPLATES[variant % TEMPLATES.len()].to_vec()
}

/// Verified connected 7x7 Jigsaw templates (each region 0..6 has exactly 7 orthogonally connected cells).
fn jigsaw_7x7(variant: usize) -> Vec<u8> {
    const TEMPLATES: [[u8; 49]; 2] = [
        // Variant 0:
        // Count check:
        // 0: (0,0)(0,1)(0,2)(1,0)(1,1)(1,2)(2,0) = 7
        // 1: (0,3)(0,4)(0,5)(0,6)(1,3)(1,4)(1,5) = 7
        // 2: (1,6)(2,5)(2,6)(3,5)(3,6)(4,5)(4,6) = 7
        // 3: (2,1)(2,2)(2,3)(2,4)(3,2)(3,3)(3,4) = 7
        // 4: (3,0)(3,1)(4,0)(4,1)(5,0)(5,1)(6,0) = 7
        // 5: (4,2)(4,3)(4,4)(5,2)(5,3)(6,1)(6,2) = 7
        // 6: (5,4)(5,5)(5,6)(6,3)(6,4)(6,5)(6,6) = 7
        [
            0, 0, 0, 1, 1, 1, 1,
            0, 0, 0, 1, 1, 1, 2,
            0, 3, 3, 3, 3, 2, 2,
            4, 4, 3, 3, 3, 2, 2,
            4, 4, 5, 5, 5, 2, 2,
            4, 4, 5, 5, 6, 6, 6,
            4, 5, 5, 6, 6, 6, 6,
        ],
        // Variant 1 (mirrored & rotated diversity):
        // 0: (0,0)(0,1)(0,2)(0,3)(1,0)(1,1)(2,0) = 7
        // 1: (0,4)(0,5)(0,6)(1,4)(1,5)(1,6)(2,6) = 7
        // 2: (1,2)(1,3)(2,1)(2,2)(2,3)(3,1)(3,2) = 7
        // 3: (2,4)(2,5)(3,3)(3,4)(3,5)(3,6)(4,6) = 7
        // 4: (3,0)(4,0)(4,1)(5,0)(5,1)(6,0)(6,1) = 7
        // 5: (4,2)(4,3)(4,4)(4,5)(5,2)(5,3)(5,4) = 7
        // 6: (5,5)(5,6)(6,2)(6,3)(6,4)(6,5)(6,6) = 7
        [
            0, 0, 0, 0, 1, 1, 1,
            0, 0, 2, 2, 1, 1, 1,
            0, 2, 2, 2, 3, 3, 1,
            4, 2, 2, 3, 3, 3, 3,
            4, 4, 5, 5, 5, 5, 3,
            4, 4, 5, 5, 5, 6, 6,
            4, 4, 6, 6, 6, 6, 6,
        ],
    ];
    TEMPLATES[variant % TEMPLATES.len()].to_vec()
}

/// Precomputed peer indices and house (row/col/region) lookup tables for fast solving & teaching.
#[derive(Debug, Clone)]
pub struct Topology {
    pub size: usize,
    pub regions: Vec<u8>,
    pub rows: Vec<Vec<usize>>,
    pub cols: Vec<Vec<usize>>,
    pub boxes: Vec<Vec<usize>>,
    pub peers: Vec<Vec<usize>>,
}

impl Topology {
    pub fn new(size: usize, regions: Vec<u8>) -> Self {
        let total = size * size;
        assert_eq!(regions.len(), total, "regions length must equal size * size");

        let mut rows = vec![Vec::with_capacity(size); size];
        let mut cols = vec![Vec::with_capacity(size); size];
        let mut boxes = vec![Vec::with_capacity(size); size];

        for idx in 0..total {
            let r = idx / size;
            let c = idx % size;
            let b = regions[idx] as usize;
            rows[r].push(idx);
            cols[c].push(idx);
            boxes[b].push(idx);
        }

        let mut peers = vec![Vec::new(); total];
        for idx in 0..total {
            let r = idx / size;
            let c = idx % size;
            let b = regions[idx] as usize;
            let mut set = vec![false; total];
            for &p in &rows[r] {
                set[p] = true;
            }
            for &p in &cols[c] {
                set[p] = true;
            }
            for &p in &boxes[b] {
                set[p] = true;
            }
            set[idx] = false;
            peers[idx] = set
                .into_iter()
                .enumerate()
                .filter_map(|(i, v)| if v { Some(i) } else { None })
                .collect();
        }

        Self {
            size,
            regions,
            rows,
            cols,
            boxes,
            peers,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::VecDeque;

    fn assert_valid_regions(size: usize, regions: &[u8]) {
        assert_eq!(regions.len(), size * size);
        for reg in 0..size {
            let cells: Vec<usize> = regions
                .iter()
                .enumerate()
                .filter_map(|(i, &r)| if r as usize == reg { Some(i) } else { None })
                .collect();
            assert_eq!(
                cells.len(),
                size,
                "size {} region {} has {} cells",
                size,
                reg,
                cells.len()
            );
            // Check orthogonal connectivity via BFS
            let mut visited = vec![false; size * size];
            let mut q = VecDeque::new();
            q.push_back(cells[0]);
            visited[cells[0]] = true;
            let mut count = 0;
            while let Some(cur) = q.pop_front() {
                count += 1;
                let r = cur / size;
                let c = cur % size;
                let neighbors = [
                    (r.wrapping_sub(1), c),
                    (r + 1, c),
                    (r, c.wrapping_sub(1)),
                    (r, c + 1),
                ];
                for (nr, nc) in neighbors {
                    if nr < size && nc < size {
                        let ni = nr * size + nc;
                        if !visited[ni] && regions[ni] as usize == reg {
                            visited[ni] = true;
                            q.push_back(ni);
                        }
                    }
                }
            }
            assert_eq!(
                count, size,
                "size {} region {} is not orthogonally connected",
                size, reg
            );
        }
    }

    #[test]
    fn test_all_sizes_and_jigsaw_templates() {
        for size in MIN_SIZE..=MAX_SIZE {
            for variant in 0..2 {
                let regions = regions_for_size(size, variant);
                assert_valid_regions(size, &regions);
            }
        }
    }
}
