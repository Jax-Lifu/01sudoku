use serde::{Deserialize, Serialize};

/// Supported grid sizes: 4x4 through 9x9.
pub const MIN_SIZE: usize = 4;
pub const MAX_SIZE: usize = 9;

/// Difficulty levels from 启蒙 (Enlightenment) to 大师 (Master).
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum Difficulty {
    /// 启蒙：高提示数，仅需唯一余数 / 宫内唯余
    Enlightenment = 0,
    /// 入门：唯一余数 + 宫/行/列排除法
    Beginner = 1,
    /// 进阶：区块排除（Pointing / Box-Line）+ 显性数对
    Intermediate = 2,
    /// 高手：隐性数对 + 显性三数组 + X-Wing
    Expert = 3,
    /// 大师：需要 XY-Wing 才能用已支持的技巧完成
    Master = 4,
}

impl Difficulty {
    pub fn from_i32(v: i32) -> Self {
        match v {
            0 => Difficulty::Enlightenment,
            1 => Difficulty::Beginner,
            2 => Difficulty::Intermediate,
            3 => Difficulty::Expert,
            _ => Difficulty::Master,
        }
    }

    pub fn label_zh(&self) -> &'static str {
        match self {
            Difficulty::Enlightenment => "启蒙",
            Difficulty::Beginner => "入门",
            Difficulty::Intermediate => "进阶",
            Difficulty::Expert => "高手",
            Difficulty::Master => "大师",
        }
    }
}

/// Complete game payload exchanged with Android via JNI JSON.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct GamePayload {
    pub size: usize,
    pub difficulty: Difficulty,
    pub difficulty_label: String,
    pub seed: u64,
    pub is_jigsaw: bool,
    /// Region (宫) ID for each cell (0..size), length = size * size.
    pub regions: Vec<u8>,
    /// Initial fixed clues (0 for empty, 1..=size for given).
    pub givens: Vec<u8>,
    /// Current board values (0 for empty, 1..=size for filled).
    pub values: Vec<u8>,
    /// User pencil notes as bitmasks (bit (d-1) set means digit d is noted).
    pub notes: Vec<u16>,
    /// Unique full solution (1..=size).
    pub solution: Vec<u8>,
    /// Estimated human difficulty score.
    pub rating: u32,
}

/// Request payload sent from Android for teaching, validation, or auto-notes.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BoardStateRequest {
    pub size: usize,
    pub regions: Vec<u8>,
    pub values: Vec<u8>,
    #[serde(default)]
    pub notes: Vec<u16>,
    #[serde(default)]
    pub solution: Vec<u8>,
}

/// Result of checking current board state.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BoardCheckResponse {
    /// Indices of cells that violate Sudoku rules (duplicate in row/col/region).
    pub conflict_indices: Vec<usize>,
    /// Indices of filled cells that do not match the known unique solution (if provided).
    pub wrong_indices: Vec<usize>,
    /// Remaining count needed for each digit 1..=size (length = size).
    pub remaining_counts: Vec<u8>,
    /// True if all cells are filled and valid.
    pub is_solved: bool,
}

/// Auto-computed candidate bitmasks for all cells.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AutoCandidatesResponse {
    /// Bitmask for each cell (0 for filled cells).
    pub candidates: Vec<u16>,
}

/// Candidate elimination target in a teaching step.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct CandidateElimination {
    pub cell_index: usize,
    pub digits: Vec<u8>,
}

/// Action recommended by the optimal teaching engine.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum TeachingAction {
    PlaceValue {
        cell_index: usize,
        row: usize,
        col: usize,
        value: u8,
    },
    EliminateCandidates {
        eliminations: Vec<CandidateElimination>,
    },
    AlreadySolved,
    NoLogicalStep,
    FixMistake {
        cell_index: usize,
        row: usize,
        col: usize,
        wrong_value: u8,
        correct_value: u8,
    },
}

/// Structured teaching step returned to Android Compose UI.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TeachingStep {
    pub technique_id: String,
    pub technique_name: String,
    pub difficulty_level: u8,
    pub title: String,
    pub explanation: String,
    /// Primary target cell indices (highlighted in green/gold).
    pub primary_cells: Vec<usize>,
    /// Supporting/cause cell indices (highlighted in blue/purple).
    pub cause_cells: Vec<usize>,
    /// Scope type: "box" | "row" | "col" | "pattern" | "none"
    pub scope_type: String,
    /// Optional index of the row/col/box involved.
    pub scope_index: Option<usize>,
    pub action: TeachingAction,
}

/// Generic error wrapper for JNI JSON responses.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ErrorResponse {
    pub error: String,
}

#[inline]
pub fn digit_bit(d: u8) -> u16 {
    if d == 0 {
        0
    } else {
        1u16 << (d - 1)
    }
}

#[inline]
pub fn all_digits_mask(size: usize) -> u16 {
    (1u16 << size) - 1
}

pub fn mask_to_digits(mask: u16, size: usize) -> Vec<u8> {
    let mut out = Vec::new();
    for d in 1..=(size as u8) {
        if (mask & digit_bit(d)) != 0 {
            out.push(d);
        }
    }
    out
}

pub fn format_digits_zh(digits: &[u8]) -> String {
    digits
        .iter()
        .map(|d| d.to_string())
        .collect::<Vec<_>>()
        .join("、")
}
