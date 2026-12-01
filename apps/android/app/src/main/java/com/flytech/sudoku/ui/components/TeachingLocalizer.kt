package com.flytech.sudoku.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.flytech.sudoku.R
import com.flytech.sudoku.model.TeachingAction
import com.flytech.sudoku.model.TeachingStep

data class LocalizedTeachingText(
    val techniqueName: String,
    val title: String,
    val explanation: String
)

private fun shortRc(index: Int, size: Int): String {
    if (size <= 0 || index < 0) return ""
    return "R${index / size + 1}C${index % size + 1}"
}

private fun extractBraceDigits(title: String): List<Int> {
    val block = Regex("\\{([^}]+)\\}").find(title)?.groupValues?.getOrNull(1) ?: return emptyList()
    return Regex("\\d+").findAll(block).mapNotNull { it.value.toIntOrNull() }.toList()
}

@Composable
private fun scopeLabel(scopeType: String): String = when (scopeType) {
    "row" -> stringResource(R.string.teach_scope_row)
    "col" -> stringResource(R.string.teach_scope_col)
    else -> stringResource(R.string.teach_scope_box)
}

@Composable
fun localizeTeachingStep(
    step: TeachingStep,
    gridSize: Int,
    regions: List<Int>
): LocalizedTeachingText {
    val n = gridSize.coerceAtLeast(1)
    val scopeIndexOneBased = (step.scopeIndex ?: 0) + 1
    val scopeStr = scopeLabel(step.scopeType)

    return when (step.techniqueId) {
        "fix_mistake" -> {
            val action = step.action as? TeachingAction.FixMistake
            if (action != null) {
                val cell = shortRc(action.cellIndex, n)
                LocalizedTeachingText(
                    techniqueName = stringResource(R.string.teach_tech_fix_mistake),
                    title = stringResource(R.string.teach_title_fix_mistake, cell),
                    explanation = stringResource(
                        R.string.teach_expl_fix_mistake,
                        cell,
                        action.wrongValue,
                        action.correctValue
                    )
                )
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        "already_solved" -> LocalizedTeachingText(
            techniqueName = stringResource(R.string.teach_tech_already_solved),
            title = stringResource(R.string.teach_title_already_solved),
            explanation = stringResource(R.string.teach_expl_already_solved)
        )
        "no_step" -> LocalizedTeachingText(
            techniqueName = stringResource(R.string.teach_tech_no_step),
            title = stringResource(R.string.teach_title_no_step),
            explanation = stringResource(R.string.teach_expl_no_step)
        )
        "board_conflict" -> LocalizedTeachingText(
            techniqueName = stringResource(R.string.teach_tech_board_conflict),
            title = stringResource(R.string.teach_title_board_conflict),
            explanation = stringResource(R.string.teach_expl_board_conflict)
        )
        "full_house" -> {
            val action = step.action as? TeachingAction.PlaceValue
            if (action != null) {
                val cell = shortRc(action.cellIndex, n)
                LocalizedTeachingText(
                    techniqueName = stringResource(R.string.teach_tech_full_house, scopeStr),
                    title = stringResource(
                        R.string.teach_title_full_house,
                        scopeIndexOneBased,
                        scopeStr,
                        cell,
                        action.value
                    ),
                    explanation = stringResource(
                        R.string.teach_expl_full_house,
                        scopeIndexOneBased,
                        scopeStr,
                        n - 1,
                        action.value,
                        cell
                    )
                )
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        "naked_single" -> {
            val action = step.action as? TeachingAction.PlaceValue
            if (action != null) {
                val cell = shortRc(action.cellIndex, n)
                LocalizedTeachingText(
                    techniqueName = stringResource(R.string.teach_tech_naked_single),
                    title = stringResource(R.string.teach_title_naked_single, cell, action.value),
                    explanation = stringResource(R.string.teach_expl_naked_single, cell, action.value)
                )
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        "hidden_single_box", "hidden_single_row", "hidden_single_col" -> {
            val action = step.action as? TeachingAction.PlaceValue
            if (action != null) {
                val cell = shortRc(action.cellIndex, n)
                LocalizedTeachingText(
                    techniqueName = stringResource(R.string.teach_tech_hidden_single, scopeStr),
                    title = stringResource(
                        R.string.teach_title_hidden_single,
                        scopeIndexOneBased,
                        scopeStr,
                        action.value,
                        cell
                    ),
                    explanation = stringResource(
                        R.string.teach_expl_hidden_single,
                        scopeIndexOneBased,
                        scopeStr,
                        action.value,
                        cell
                    )
                )
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        "pointing_row", "pointing_col" -> {
            val elims = (step.action as? TeachingAction.EliminateCandidates)?.eliminations.orEmpty()
            val d = elims.firstOrNull()?.digits?.firstOrNull()
            val boxOneBased = step.causeCells.firstOrNull()?.let { regions.getOrNull(it)?.plus(1) }
            if (d != null && boxOneBased != null) {
                LocalizedTeachingText(
                    techniqueName = stringResource(R.string.teach_tech_pointing, scopeStr),
                    title = stringResource(
                        R.string.teach_title_pointing,
                        boxOneBased,
                        d,
                        scopeIndexOneBased,
                        scopeStr
                    ),
                    explanation = stringResource(
                        R.string.teach_expl_pointing,
                        boxOneBased,
                        d,
                        scopeIndexOneBased,
                        scopeStr
                    )
                )
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        "box_line_row", "box_line_col" -> {
            val elims = (step.action as? TeachingAction.EliminateCandidates)?.eliminations.orEmpty()
            val d = elims.firstOrNull()?.digits?.firstOrNull()
            val isRow = step.techniqueId.endsWith("row")
            val lineScopeStr = scopeLabel(if (isRow) "row" else "col")
            val lineOneBased = step.causeCells.firstOrNull()?.let { idx ->
                if (isRow) idx / n + 1 else idx % n + 1
            }
            val boxOneBased = step.scopeIndex?.plus(1)
            if (d != null && lineOneBased != null && boxOneBased != null) {
                LocalizedTeachingText(
                    techniqueName = stringResource(R.string.teach_tech_box_line),
                    title = stringResource(
                        R.string.teach_title_box_line,
                        lineOneBased,
                        lineScopeStr,
                        d,
                        boxOneBased
                    ),
                    explanation = stringResource(
                        R.string.teach_expl_box_line,
                        lineOneBased,
                        lineScopeStr,
                        d,
                        boxOneBased
                    )
                )
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        "naked_pair", "hidden_pair" -> {
            val elims = (step.action as? TeachingAction.EliminateCandidates)?.eliminations.orEmpty()
            val parsed = extractBraceDigits(step.title)
            val pairDigits = if (parsed.isNotEmpty()) {
                parsed
            } else {
                elims.flatMap { it.digits }.distinct().sorted()
            }
            val c1 = step.causeCells.getOrNull(0)?.let { shortRc(it, n) }
            val c2 = step.causeCells.getOrNull(1)?.let { shortRc(it, n) }
            if (pairDigits.isNotEmpty() && c1 != null && c2 != null) {
                val digitsText = pairDigits.joinToString(", ")
                if (step.techniqueId == "naked_pair") {
                    LocalizedTeachingText(
                        techniqueName = stringResource(R.string.teach_tech_naked_pair),
                        title = stringResource(
                            R.string.teach_title_naked_pair,
                            scopeIndexOneBased,
                            scopeStr,
                            digitsText
                        ),
                        explanation = stringResource(
                            R.string.teach_expl_naked_pair,
                            scopeIndexOneBased,
                            scopeStr,
                            c1,
                            c2,
                            digitsText
                        )
                    )
                } else {
                    LocalizedTeachingText(
                        techniqueName = stringResource(R.string.teach_tech_hidden_pair),
                        title = stringResource(
                            R.string.teach_title_hidden_pair,
                            scopeIndexOneBased,
                            scopeStr,
                            digitsText
                        ),
                        explanation = stringResource(
                            R.string.teach_expl_hidden_pair,
                            scopeIndexOneBased,
                            scopeStr,
                            c1,
                            c2,
                            digitsText
                        )
                    )
                }
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        "naked_triple" -> {
            val elims = (step.action as? TeachingAction.EliminateCandidates)?.eliminations.orEmpty()
            val parsed = extractBraceDigits(step.title)
            val tripleDigits = if (parsed.isNotEmpty()) {
                parsed
            } else {
                elims.flatMap { it.digits }.distinct().sorted()
            }
            val c1 = step.causeCells.getOrNull(0)?.let { shortRc(it, n) }
            val c2 = step.causeCells.getOrNull(1)?.let { shortRc(it, n) }
            val c3 = step.causeCells.getOrNull(2)?.let { shortRc(it, n) }
            if (tripleDigits.isNotEmpty() && c1 != null && c2 != null && c3 != null) {
                val digitsText = tripleDigits.joinToString(", ")
                LocalizedTeachingText(
                    techniqueName = stringResource(R.string.teach_tech_naked_triple),
                    title = stringResource(
                        R.string.teach_title_naked_triple,
                        scopeIndexOneBased,
                        scopeStr,
                        digitsText
                    ),
                    explanation = stringResource(
                        R.string.teach_expl_naked_triple,
                        scopeIndexOneBased,
                        scopeStr,
                        c1,
                        c2,
                        c3,
                        digitsText
                    )
                )
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        "x_wing_row" -> {
            val elims = (step.action as? TeachingAction.EliminateCandidates)?.eliminations.orEmpty()
            val d = elims.firstOrNull()?.digits?.firstOrNull()
            val corners = step.causeCells
            if (d != null && corners.size >= 4) {
                val r1 = corners[0] / n + 1
                val r2 = corners[2] / n + 1
                val c1 = corners[0] % n + 1
                val c2 = corners[1] % n + 1
                LocalizedTeachingText(
                    techniqueName = stringResource(R.string.teach_tech_x_wing),
                    title = stringResource(R.string.teach_title_x_wing, d, r1, r2),
                    explanation = stringResource(R.string.teach_expl_x_wing, d, r1, r2, c1, c2)
                )
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        "x_wing_col" -> {
            val elims = (step.action as? TeachingAction.EliminateCandidates)?.eliminations.orEmpty()
            val d = elims.firstOrNull()?.digits?.firstOrNull()
            val corners = step.causeCells
            if (d != null && corners.size >= 4) {
                val c1 = corners[0] % n + 1
                val c2 = corners[2] % n + 1
                val r1 = corners[0] / n + 1
                val r2 = corners[1] / n + 1
                LocalizedTeachingText(
                    techniqueName = stringResource(R.string.teach_tech_x_wing),
                    title = stringResource(R.string.teach_title_x_wing_col, d, c1, c2),
                    explanation = stringResource(R.string.teach_expl_x_wing_col, d, c1, c2, r1, r2)
                )
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        "xy_wing" -> {
            val elims = (step.action as? TeachingAction.EliminateCandidates)?.eliminations.orEmpty()
            val z = elims.firstOrNull()?.digits?.firstOrNull()
            if (z != null && step.causeCells.size >= 3) {
                val pivot = shortRc(step.causeCells[0], n)
                val w1 = shortRc(step.causeCells[1], n)
                val w2 = shortRc(step.causeCells[2], n)
                LocalizedTeachingText(
                    techniqueName = stringResource(R.string.teach_tech_xy_wing),
                    title = stringResource(R.string.teach_title_xy_wing, pivot, z),
                    explanation = stringResource(R.string.teach_expl_xy_wing, pivot, w1, w2, z)
                )
            } else {
                LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
            }
        }
        else -> LocalizedTeachingText(step.techniqueName, step.title, step.explanation)
    }
}
