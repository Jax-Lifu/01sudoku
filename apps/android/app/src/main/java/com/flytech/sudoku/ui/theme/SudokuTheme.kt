package com.flytech.sudoku.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.flytech.sudoku.model.AppThemeMode

/**
 * Semantic palette for the Sudoku board, including 3 distinct colors for Row / Col / Box assist.
 */
@Immutable
data class SudokuBoardColors(
    val boardBackground: Color,
    val cellDefault: Color,
    val cellAlt: Color,
    val cellAlt2: Color,
    val gridThinLine: Color,
    val regionBorderLine: Color,
    val givenText: Color,
    val userText: Color,
    val noteText: Color,
    val selectedCellFill: Color,
    val selectedCellBorder: Color,
    val sameDigitFill: Color,
    // Soft peer assist & 3-color Row / Column / Box assist
    val softAssistFill: Color,
    val assistOverlapFill: Color,
    val blockedCellFill: Color,
    val rowAssistFill: Color,
    val rowAssistAccent: Color,
    val colAssistFill: Color,
    val colAssistAccent: Color,
    val boxAssistFill: Color,
    val boxAssistAccent: Color,
    // Error & Teaching overlays
    val conflictFill: Color,
    val conflictText: Color,
    val teachPrimaryFill: Color,
    val teachPrimaryBorder: Color,
    val teachCauseFill: Color,
    val teachCauseBorder: Color,
    val teachElimNoteText: Color,
    // Placement & completion visual feedback
    val correctEffectColor: Color,
    val unitCompleteColor: Color
)

private val LightBoardColors = SudokuBoardColors(
    boardBackground = Color(0xFFFFFFFF),
    cellDefault = Color(0xFFFFFFFF),
    cellAlt = Color(0xFFF2F5FA),
    cellAlt2 = Color(0xFFE9EFF6),
    gridThinLine = Color(0xFFD5DCE6),
    regionBorderLine = Color(0xFF1E293B),
    givenText = Color(0xFF0F172A),
    userText = Color(0xFF2563EB),
    noteText = Color(0xFF64748B),
    selectedCellFill = Color(0xFFC7D2FE),
    selectedCellBorder = Color(0xFF4338CA),
    sameDigitFill = Color(0xFFE0E7FF),
    // Soft uniform assist & restrained low-saturation 3-color tints
    softAssistFill = Color(0xFFE3ECFA),
    assistOverlapFill = Color(0xFFDAE5F5),
    blockedCellFill = Color(0xFFD6DCE5),
    rowAssistFill = Color(0xFFDFEEFF),
    rowAssistAccent = Color(0xFF3B82F6),
    colAssistFill = Color(0xFFDDF5E9),
    colAssistAccent = Color(0xFF10B981),
    boxAssistFill = Color(0xFFFEF1D0),
    boxAssistAccent = Color(0xFFF59E0B),
    conflictFill = Color(0xFFFEE2E2),
    conflictText = Color(0xFFDC2626),
    teachPrimaryFill = Color(0xFFA7F3D0),
    teachPrimaryBorder = Color(0xFF059669),
    teachCauseFill = Color(0xFFDDD6FE),
    teachCauseBorder = Color(0xFF7C3AED),
    teachElimNoteText = Color(0xFFDC2626),
    correctEffectColor = Color(0xFF10B981),
    unitCompleteColor = Color(0xFFF59E0B)
)

private val PaperBoardColors = SudokuBoardColors(
    boardBackground = Color(0xFFFDF8EE),
    cellDefault = Color(0xFFFDF8EE),
    cellAlt = Color(0xFFF3EAD6),
    cellAlt2 = Color(0xFFEBDDC3),
    gridThinLine = Color(0xFFD9CEBC),
    regionBorderLine = Color(0xFF3E3427),
    givenText = Color(0xFF2C241B),
    userText = Color(0xFF1D4ED8),
    noteText = Color(0xFF7A6D5C),
    selectedCellFill = Color(0xFFD5DCF9),
    selectedCellBorder = Color(0xFF3730A3),
    sameDigitFill = Color(0xFFE5E2F5),
    softAssistFill = Color(0xFFE7DEC9),
    assistOverlapFill = Color(0xFFDFD5BE),
    blockedCellFill = Color(0xFFD8CEBC),
    rowAssistFill = Color(0xFFDDEAF6),
    rowAssistAccent = Color(0xFF3B82F6),
    colAssistFill = Color(0xFFDCEDE0),
    colAssistAccent = Color(0xFF059669),
    boxAssistFill = Color(0xFFF7E8C3),
    boxAssistAccent = Color(0xFFD97706),
    conflictFill = Color(0xFFFAD4D4),
    conflictText = Color(0xFFB91C1C),
    teachPrimaryFill = Color(0xFFB7EBD3),
    teachPrimaryBorder = Color(0xFF047857),
    teachCauseFill = Color(0xFFE0D4F7),
    teachCauseBorder = Color(0xFF6D28D9),
    teachElimNoteText = Color(0xFFB91C1C),
    correctEffectColor = Color(0xFF059669),
    unitCompleteColor = Color(0xFFD97706)
)

private val DarkBoardColors = SudokuBoardColors(
    boardBackground = Color(0xFF111827),
    cellDefault = Color(0xFF161E2E),
    cellAlt = Color(0xFF1E293B),
    cellAlt2 = Color(0xFF253247),
    gridThinLine = Color(0xFF2D3A4F),
    regionBorderLine = Color(0xFF94A3B8),
    givenText = Color(0xFFF8FAFC),
    userText = Color(0xFF60A5FA),
    noteText = Color(0xFF94A3B8),
    selectedCellFill = Color(0xFF312E81),
    selectedCellBorder = Color(0xFF818CF8),
    sameDigitFill = Color(0xFF283552),
    softAssistFill = Color(0xFF263650),
    assistOverlapFill = Color(0xFF2D3E5B),
    blockedCellFill = Color(0xFF0B101B),
    rowAssistFill = Color(0xFF19304D),
    rowAssistAccent = Color(0xFF60A5FA),
    colAssistFill = Color(0xFF14362C),
    colAssistAccent = Color(0xFF34D399),
    boxAssistFill = Color(0xFF3A2B14),
    boxAssistAccent = Color(0xFFFBBF24),
    conflictFill = Color(0xFF4C1D24),
    conflictText = Color(0xFFF87171),
    teachPrimaryFill = Color(0xFF14533C),
    teachPrimaryBorder = Color(0xFF34D399),
    teachCauseFill = Color(0xFF3B2466),
    teachCauseBorder = Color(0xFFA78BFA),
    teachElimNoteText = Color(0xFFF87171),
    correctEffectColor = Color(0xFF34D399),
    unitCompleteColor = Color(0xFFFBBF24)
)

val LocalSudokuColors = staticCompositionLocalOf { LightBoardColors }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF059669),
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = Color(0xFFD97706),
    background = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE8EEF5),
    onSurfaceVariant = Color(0xFF475569),
    outlineVariant = Color(0xFFCBD5E1)
)

private val PaperColorScheme = lightColorScheme(
    primary = Color(0xFF2F4E8A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE4F5),
    onPrimaryContainer = Color(0xFF1E2F54),
    secondary = Color(0xFF2F7D57),
    secondaryContainer = Color(0xFFE9DEC8),
    onSecondaryContainer = Color(0xFF2C241B),
    tertiary = Color(0xFFB45309),
    background = Color(0xFFF6EFE0),
    surface = Color(0xFFFDF8EE),
    onSurface = Color(0xFF2C241B),
    surfaceVariant = Color(0xFFEFE4CE),
    onSurfaceVariant = Color(0xFF5C4E3E),
    outlineVariant = Color(0xFFD4C6AD)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0B1120),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF34D399),
    secondaryContainer = Color(0xFF223047),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFFFBBF24),
    background = Color(0xFF0B1120),
    surface = Color(0xFF161E2E),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outlineVariant = Color(0xFF334155)
)

@Composable
fun SudokuTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.LIGHT -> LightColorScheme
        AppThemeMode.PAPER -> PaperColorScheme
        AppThemeMode.DARK -> DarkColorScheme
    }
    val boardColors = when (themeMode) {
        AppThemeMode.LIGHT -> LightBoardColors
        AppThemeMode.PAPER -> PaperBoardColors
        AppThemeMode.DARK -> DarkBoardColors
    }

    CompositionLocalProvider(LocalSudokuColors provides boardColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
