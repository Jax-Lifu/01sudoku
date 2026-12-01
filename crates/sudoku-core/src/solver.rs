use rand::seq::SliceRandom;
use rand::Rng;

use crate::model::{all_digits_mask, digit_bit};
use crate::regions::Topology;

/// Fast bitmask + MRV (Minimum Remaining Values) Sudoku solver supporting 4x4..=9x9 and Jigsaw regions.
pub struct BitmaskSolver<'a> {
    topo: &'a Topology,
    full_mask: u16,
}

impl<'a> BitmaskSolver<'a> {
    pub fn new(topo: &'a Topology) -> Self {
        Self {
            topo,
            full_mask: all_digits_mask(topo.size),
        }
    }

    /// Computes initial row/col/box used-digit bitmasks. Returns None if board already has a conflict.
    fn init_masks(&self, values: &[u8]) -> Option<(Vec<u16>, Vec<u16>, Vec<u16>)> {
        let n = self.topo.size;
        let mut row_mask = vec![0u16; n];
        let mut col_mask = vec![0u16; n];
        let mut box_mask = vec![0u16; n];

        for (idx, &v) in values.iter().enumerate() {
            if v == 0 {
                continue;
            }
            if v as usize > n {
                return None;
            }
            let bit = digit_bit(v);
            let r = idx / n;
            let c = idx % n;
            let b = self.topo.regions[idx] as usize;
            if (row_mask[r] & bit) != 0 || (col_mask[c] & bit) != 0 || (box_mask[b] & bit) != 0 {
                return None;
            }
            row_mask[r] |= bit;
            col_mask[c] |= bit;
            box_mask[b] |= bit;
        }
        Some((row_mask, col_mask, box_mask))
    }

    /// Finds a single valid solution deterministically, if one exists.
    pub fn solve(&self, values: &[u8]) -> Option<Vec<u8>> {
        let mut board = values.to_vec();
        let (mut rm, mut cm, mut bm) = self.init_masks(&board)?;
        if self.backtrack_deterministic(&mut board, &mut rm, &mut cm, &mut bm) {
            Some(board)
        } else {
            None
        }
    }

    /// Generates a randomized complete valid board from an empty (or partially filled) board.
    pub fn generate_full<R: Rng>(&self, rng: &mut R) -> Option<Vec<u8>> {
        let n = self.topo.size;
        let mut board = vec![0u8; n * n];
        let mut rm = vec![0u16; n];
        let mut cm = vec![0u16; n];
        let mut bm = vec![0u16; n];
        if self.backtrack_random(&mut board, &mut rm, &mut cm, &mut bm, rng) {
            Some(board)
        } else {
            None
        }
    }

    /// Counts solutions up to `limit` (typically `limit = 2` to verify uniqueness).
    pub fn count_solutions_up_to(&self, values: &[u8], limit: usize) -> usize {
        let mut board = values.to_vec();
        let Some((mut rm, mut cm, mut bm)) = self.init_masks(&board) else {
            return 0;
        };
        let mut count = 0usize;
        self.backtrack_count(&mut board, &mut rm, &mut cm, &mut bm, limit, &mut count);
        count
    }

    /// Selects the empty cell with the fewest legal candidates (MRV heuristic).
    /// Returns:
    /// - `Ok(None)` if board is completely filled
    /// - `Ok(Some((idx, cand_mask)))` for the best empty cell
    /// - `Err(())` if an empty cell has 0 candidates (dead end)
    #[inline]
    fn select_mrv_cell(
        &self,
        board: &[u8],
        rm: &[u16],
        cm: &[u16],
        bm: &[u16],
    ) -> Result<Option<(usize, u16)>, ()> {
        let n = self.topo.size;
        let mut best_idx: Option<usize> = None;
        let mut best_mask: u16 = 0;
        let mut best_count: u32 = u32::MAX;

        for (idx, &v) in board.iter().enumerate() {
            if v != 0 {
                continue;
            }
            let r = idx / n;
            let c = idx % n;
            let b = self.topo.regions[idx] as usize;
            let used = rm[r] | cm[c] | bm[b];
            let cand = self.full_mask & !used;
            let cnt = cand.count_ones();
            if cnt == 0 {
                return Err(());
            }
            if cnt < best_count {
                best_count = cnt;
                best_idx = Some(idx);
                best_mask = cand;
                if cnt == 1 {
                    break;
                }
            }
        }
        Ok(best_idx.map(|i| (i, best_mask)))
    }

    fn backtrack_deterministic(
        &self,
        board: &mut [u8],
        rm: &mut [u16],
        cm: &mut [u16],
        bm: &mut [u16],
    ) -> bool {
        let cell = match self.select_mrv_cell(board, rm, cm, bm) {
            Ok(Some(c)) => c,
            Ok(None) => return true,
            Err(()) => return false,
        };
        let (idx, mut mask) = cell;
        let n = self.topo.size;
        let r = idx / n;
        let c = idx % n;
        let b = self.topo.regions[idx] as usize;

        while mask != 0 {
            let bit = mask & mask.wrapping_neg();
            mask ^= bit;
            let d = (bit.trailing_zeros() as u8) + 1;

            board[idx] = d;
            rm[r] |= bit;
            cm[c] |= bit;
            bm[b] |= bit;

            if self.backtrack_deterministic(board, rm, cm, bm) {
                return true;
            }

            board[idx] = 0;
            rm[r] ^= bit;
            cm[c] ^= bit;
            bm[b] ^= bit;
        }
        false
    }

    fn backtrack_random<R: Rng>(
        &self,
        board: &mut [u8],
        rm: &mut [u16],
        cm: &mut [u16],
        bm: &mut [u16],
        rng: &mut R,
    ) -> bool {
        let cell = match self.select_mrv_cell(board, rm, cm, bm) {
            Ok(Some(c)) => c,
            Ok(None) => return true,
            Err(()) => return false,
        };
        let (idx, mut mask) = cell;
        let n = self.topo.size;
        let r = idx / n;
        let c = idx % n;
        let b = self.topo.regions[idx] as usize;

        let mut digits = Vec::with_capacity(n);
        while mask != 0 {
            let bit = mask & mask.wrapping_neg();
            mask ^= bit;
            digits.push((bit.trailing_zeros() as u8) + 1);
        }
        digits.shuffle(rng);

        for d in digits {
            let bit = digit_bit(d);
            board[idx] = d;
            rm[r] |= bit;
            cm[c] |= bit;
            bm[b] |= bit;

            if self.backtrack_random(board, rm, cm, bm, rng) {
                return true;
            }

            board[idx] = 0;
            rm[r] ^= bit;
            cm[c] ^= bit;
            bm[b] ^= bit;
        }
        false
    }

    fn backtrack_count(
        &self,
        board: &mut [u8],
        rm: &mut [u16],
        cm: &mut [u16],
        bm: &mut [u16],
        limit: usize,
        count: &mut usize,
    ) {
        if *count >= limit {
            return;
        }
        let cell = match self.select_mrv_cell(board, rm, cm, bm) {
            Ok(Some(c)) => c,
            Ok(None) => {
                *count += 1;
                return;
            }
            Err(()) => return,
        };
        let (idx, mut mask) = cell;
        let n = self.topo.size;
        let r = idx / n;
        let c = idx % n;
        let b = self.topo.regions[idx] as usize;

        while mask != 0 {
            let bit = mask & mask.wrapping_neg();
            mask ^= bit;
            let d = (bit.trailing_zeros() as u8) + 1;

            board[idx] = d;
            rm[r] |= bit;
            cm[c] |= bit;
            bm[b] |= bit;

            self.backtrack_count(board, rm, cm, bm, limit, count);

            board[idx] = 0;
            rm[r] ^= bit;
            cm[c] ^= bit;
            bm[b] ^= bit;

            if *count >= limit {
                return;
            }
        }
    }
}

/// Computes legal candidate bitmasks for every cell on the board (0 for already-filled cells).
pub fn compute_candidates(topo: &Topology, values: &[u8]) -> Vec<u16> {
    let n = topo.size;
    let full = all_digits_mask(n);
    let mut cands = vec![0u16; n * n];
    for (idx, &v) in values.iter().enumerate() {
        if v != 0 {
            continue;
        }
        let mut used = 0u16;
        for &p in &topo.peers[idx] {
            if values[p] != 0 {
                used |= digit_bit(values[p]);
            }
        }
        cands[idx] = full & !used;
    }
    cands
}
