package com.flytech.sudoku.ui.components

import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.flytech.sudoku.R
import com.flytech.sudoku.model.AppLanguage
import com.flytech.sudoku.model.AppThemeMode
import com.flytech.sudoku.model.DifficultyLevel
import com.flytech.sudoku.model.GameMode
import com.flytech.sudoku.model.GameStats
import com.flytech.sudoku.model.HighlightMode
import com.flytech.sudoku.model.SudokuRules
import com.flytech.sudoku.model.VoicePersona
import com.flytech.sudoku.ui.WithAppLocale
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdaptiveModalSheet(
    onDismiss: () -> Unit,
    content: @Composable (isLandscape: Boolean, isCompactHeight: Boolean, maxContentHeight: Dp) -> Unit
) {
    val config = LocalConfiguration.current
    val isLandscape = config.screenWidthDp > config.screenHeightDp * 1.12f

    if (isLandscape) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                dialogWindow?.let { w ->
                    WindowCompat.setDecorFitsSystemWindows(w, false)
                    w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
                    w.setLayout(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.MATCH_PARENT
                    )
                    w.setGravity(Gravity.CENTER)
                    w.attributes = w.attributes.apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            fitInsetsTypes = 0
                            layoutInDisplayCutoutMode =
                                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            layoutInDisplayCutoutMode =
                                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        }
                    }
                }
            }
            WithAppLocale {
                val layoutDir = LocalLayoutDirection.current
                val safeInsets = WindowInsets.safeDrawing.asPaddingValues()
                val symmetricH = maxOf(
                    safeInsets.calculateStartPadding(layoutDir),
                    safeInsets.calculateEndPadding(layoutDir)
                ) + 16.dp
                val symmetricV = maxOf(
                    safeInsets.calculateTopPadding(),
                    safeInsets.calculateBottomPadding()
                ) + 8.dp
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = symmetricH, vertical = symmetricV),
                    contentAlignment = Alignment.Center
                ) {
                    val isCompactHeight = maxHeight < 420.dp
                    val padH = if (isCompactHeight) 16.dp else 20.dp
                    val padV = if (isCompactHeight) 10.dp else 16.dp
                    val dialogWidth = maxWidth.coerceAtMost(760.dp)
                    val innerMaxHeight = (maxHeight - padV * 2).coerceAtLeast(220.dp)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onDismiss
                            )
                    )

                    Surface(
                        modifier = Modifier
                            .width(dialogWidth)
                            .heightIn(max = maxHeight)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            ),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        shadowElevation = 12.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = padH, vertical = padV)
                        ) {
                            content(true, isCompactHeight, innerMaxHeight)
                        }
                    }
                }
            }
        }
    } else {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            WithAppLocale {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp)
                ) {
                    content(false, false, Dp.Unspecified)
                }
            }
        }
    }
}

enum class PlayHubTab {
    FREE_PLAY,
    DAILY
}

@Composable
fun PlayHubDialog(
    initialTab: PlayHubTab,
    currentSize: Int,
    currentDifficulty: DifficultyLevel,
    difficultyCounts: List<Int>,
    currentGameMode: GameMode,
    completedDates: Set<String>,
    onQuickNext: () -> Unit,
    onRestart: () -> Unit,
    onStartFreeGame: (size: Int, difficulty: DifficultyLevel, gameMode: GameMode) -> Unit,
    onStartDailyDate: (year: Int, month: Int, day: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }

    // Free Play state
    var selectedSize by rememberSaveable { mutableIntStateOf(currentSize) }
    var preferredDifficulty by rememberSaveable { mutableStateOf(currentDifficulty) }
    val difficulties = DifficultyLevel.entries.take(difficultyCounts.getOrElse(selectedSize - 4) { 0 })
    val selectedDiff = difficulties.getOrNull(preferredDifficulty.code) ?: difficulties.lastOrNull()
    var selectedGameMode by rememberSaveable { mutableStateOf(currentGameMode) }
    var showJigsawSizes by rememberSaveable { mutableStateOf(currentSize == 5 || currentSize == 7) }
    val visibleSizes = if (showJigsawSizes) listOf(4, 5, 6, 7, 8, 9) else listOf(4, 6, 8, 9)

    // Daily Challenge state
    val todayCal = remember { Calendar.getInstance() }
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH) + 1
    val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)

    var displayYear by rememberSaveable { mutableIntStateOf(todayYear) }
    var displayMonth by rememberSaveable { mutableIntStateOf(todayMonth) }
    var selectedYear by rememberSaveable { mutableIntStateOf(todayYear) }
    var selectedMonth by rememberSaveable { mutableIntStateOf(todayMonth) }
    var selectedDay by rememberSaveable { mutableIntStateOf(todayDay) }

    val daysInMonth = remember(displayYear, displayMonth) {
        Calendar.getInstance().apply { set(displayYear, displayMonth - 1, 1) }
            .getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val firstDayOffset = remember(displayYear, displayMonth) {
        val dow = Calendar.getInstance().apply { set(displayYear, displayMonth - 1, 1) }
            .get(Calendar.DAY_OF_WEEK)
        dow - Calendar.SUNDAY
    }
    val completedThisMonth = remember(displayYear, displayMonth, completedDates) {
        val prefix = "%04d-%02d-".format(displayYear, displayMonth)
        completedDates.count { it.startsWith(prefix) }
    }
    val canGoNextMonth = displayYear < todayYear || (displayYear == todayYear && displayMonth < todayMonth)
    val selectedDateKey = "%04d-%02d-%02d".format(selectedYear, selectedMonth, selectedDay)
    val isSelectedCompleted = selectedDateKey in completedDates
    val selectedDailyDiff = remember(selectedYear, selectedMonth, selectedDay) {
        SudokuRules.dailyDifficultyForDate(selectedYear, selectedMonth, selectedDay)
    }

    AdaptiveModalSheet(onDismiss = onDismiss) { isLandscape, isCompactHeight, maxContentHeight ->
        val actionHeight = if (isCompactHeight) 40.dp else 46.dp
        val pillHeight = if (isCompactHeight) 32.dp else 38.dp
        val sectionGap = if (isCompactHeight) 8.dp else 10.dp
        val headerAndTabsH = if (isCompactHeight) 82.dp else 94.dp
        val maxColsHeight = if (isLandscape && maxContentHeight != Dp.Unspecified) {
            (maxContentHeight - headerAndTabsH).coerceAtLeast(180.dp)
        } else {
            Dp.Unspecified
        }

        @Composable
        fun QuickActionsBlock() {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onQuickNext()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(if (isCompactHeight) 38.dp else 42.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_next_puzzle),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onRestart()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(if (isCompactHeight) 38.dp else 42.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_restart_puzzle),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = stringResource(
                        R.string.quick_next_desc,
                        currentSize,
                        stringResource(currentDifficulty.labelRes)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        @Composable
        fun ModeSelectorBlock() {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.new_game_mode_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GameMode.entries.forEach { mode ->
                        val selected = selectedGameMode == mode
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                }
                            ),
                            onClick = { selectedGameMode = mode }
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = 10.dp,
                                    vertical = if (isCompactHeight) 5.dp else 7.dp
                                ),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stringResource(mode.labelRes),
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(mode.descRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        @Composable
        fun SizeSelectorBlock() {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.new_game_size_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.new_game_include_jigsaw),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Switch(
                            checked = showJigsawSizes,
                            onCheckedChange = { enabled ->
                                showJigsawSizes = enabled
                                if (!enabled && (selectedSize == 5 || selectedSize == 7)) {
                                    selectedSize = 9
                                }
                            }
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    visibleSizes.chunked(4).forEach { rowSizes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowSizes.forEach { sz ->
                                val isJigsaw = sz == 5 || sz == 7
                                val label = if (isJigsaw) {
                                    stringResource(R.string.size_jigsaw_chip, sz)
                                } else {
                                    stringResource(R.string.size_regular_chip, sz)
                                }
                                OptionPill(
                                    label = label,
                                    selected = selectedSize == sz,
                                    onClick = { selectedSize = sz },
                                    modifier = Modifier.weight(1f),
                                    height = pillHeight
                                )
                            }
                            repeat(4 - rowSizes.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        @Composable
        fun DifficultyGridBlock() {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.new_game_diff_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                difficulties.chunked(2).forEach { rowDiffs ->
                    if (rowDiffs.size == 1) {
                        val diff = rowDiffs.first()
                        DifficultyCard(
                            diff = diff,
                            subtitleRes = diff.subtitleResForSize(selectedSize),
                            selected = selectedDiff == diff,
                            compact = true,
                            singleLineSubtitle = true,
                            onClick = { preferredDifficulty = diff },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowDiffs.forEach { diff ->
                                DifficultyCard(
                                    diff = diff,
                                    subtitleRes = diff.subtitleResForSize(selectedSize),
                                    selected = selectedDiff == diff,
                                    compact = true,
                                    singleLineSubtitle = true,
                                    onClick = { preferredDifficulty = diff },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        @Composable
        fun StartFreeButton() {
            Button(
                onClick = {
                    onStartFreeGame(selectedSize, selectedDiff ?: return@Button, selectedGameMode)
                    onDismiss()
                },
                enabled = selectedDiff != null,
                modifier = Modifier.fillMaxWidth().height(actionHeight),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.new_game_start),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        @Composable
        fun CalendarCard(modifier: Modifier = Modifier) {
            val totalCells = ((firstDayOffset + daysInMonth + 6) / 7) * 7
            val totalRows = (totalCells / 7).coerceAtLeast(5)
            val cardPadV = if (isCompactHeight) 8.dp else 12.dp
            val navHeight = if (isCompactHeight) 34.dp else 42.dp
            val rowGap = if (isCompactHeight) 3.dp else 4.dp
            val fixedChromeHeight = cardPadV * 2 + navHeight + 24.dp + rowGap * (totalRows - 1) + 8.dp
            val landscapeCellHeight = if (isLandscape && maxColsHeight != Dp.Unspecified) {
                ((maxColsHeight - fixedChromeHeight) / totalRows.toFloat()).coerceIn(24.dp, 46.dp)
            } else {
                Dp.Unspecified
            }

            Surface(
                modifier = modifier,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = cardPadV)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = navHeight),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            modifier = Modifier.size(navHeight),
                            onClick = {
                                if (displayMonth == 1) {
                                    displayYear -= 1
                                    displayMonth = 12
                                } else {
                                    displayMonth -= 1
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_prev_month)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.daily_month_header, displayYear, displayMonth),
                                style = (if (isCompactHeight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium)
                                    .copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.daily_month_progress, completedThisMonth, daysInMonth),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            modifier = Modifier.size(navHeight),
                            enabled = canGoNextMonth,
                            onClick = {
                                if (displayMonth == 12) {
                                    displayYear += 1
                                    displayMonth = 1
                                } else {
                                    displayMonth += 1
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_next_month)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 3.dp else 6.dp))

                    val weekdays = listOf(
                        stringResource(R.string.weekday_sun),
                        stringResource(R.string.weekday_mon),
                        stringResource(R.string.weekday_tue),
                        stringResource(R.string.weekday_wed),
                        stringResource(R.string.weekday_thu),
                        stringResource(R.string.weekday_fri),
                        stringResource(R.string.weekday_sat)
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekdays.forEach { wd ->
                            Text(
                                text = wd,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 3.dp else 6.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
                        for (rowStart in 0 until totalCells step 7) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (offset in 0 until 7) {
                                    val cellPos = rowStart + offset
                                    val day = cellPos - firstDayOffset + 1
                                    val cellSizing = if (landscapeCellHeight != Dp.Unspecified) {
                                        Modifier.weight(1f).height(landscapeCellHeight)
                                    } else {
                                        Modifier.weight(1f).aspectRatio(1f)
                                    }
                                    if (day !in 1..daysInMonth) {
                                        Spacer(modifier = cellSizing)
                                    } else {
                                        val isFuture = (displayYear > todayYear) ||
                                            (displayYear == todayYear && displayMonth > todayMonth) ||
                                            (displayYear == todayYear && displayMonth == todayMonth && day > todayDay)
                                        val dateKey = "%04d-%02d-%02d".format(displayYear, displayMonth, day)
                                        val isCompleted = dateKey in completedDates
                                        val isToday = displayYear == todayYear &&
                                            displayMonth == todayMonth &&
                                            day == todayDay
                                        val isSelected = displayYear == selectedYear &&
                                            displayMonth == selectedMonth &&
                                            day == selectedDay

                                        Surface(
                                            modifier = cellSizing.alpha(if (isFuture) 0.35f else 1f),
                                            shape = RoundedCornerShape(if (isCompactHeight) 8.dp else 10.dp),
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                isCompleted -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                                else -> Color.Transparent
                                            },
                                            border = when {
                                                isToday && !isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                                else -> null
                                            },
                                            enabled = !isFuture,
                                            onClick = {
                                                selectedYear = displayYear
                                                selectedMonth = displayMonth
                                                selectedDay = day
                                            }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(
                                                        text = day.toString(),
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontSize = if (landscapeCellHeight != Dp.Unspecified && landscapeCellHeight < 34.dp) 11.sp else 12.sp,
                                                            lineHeight = 14.sp,
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        fontWeight = if (isSelected || isToday || isCompleted) {
                                                            FontWeight.Bold
                                                        } else {
                                                            FontWeight.Normal
                                                        },
                                                        color = when {
                                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                                            isCompleted -> MaterialTheme.colorScheme.secondary
                                                            else -> MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                    if (isCompleted) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(if (isCompactHeight) 3.dp else 4.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (isSelected) {
                                                                        MaterialTheme.colorScheme.onPrimary
                                                                    } else {
                                                                        MaterialTheme.colorScheme.secondary
                                                                    }
                                                                )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        @Composable
        fun OfficialDailyInfoCard() {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedDateKey,
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isSelectedCompleted) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = stringResource(R.string.daily_completed_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(
                            R.string.daily_official_spec,
                            stringResource(selectedDailyDiff.labelRes)
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.daily_rule_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        @Composable
        fun StartDailyButton() {
            Button(
                onClick = {
                    onStartDailyDate(selectedYear, selectedMonth, selectedDay)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().height(actionHeight),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = buildString {
                        append(stringResource(R.string.daily_start_date, selectedDateKey))
                        if (isSelectedCompleted) {
                            append(" (${stringResource(R.string.daily_completed_badge)})")
                        }
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(sectionGap)
        ) {
            SheetHeader(
                title = stringResource(R.string.play_hub_title),
                onDismiss = onDismiss,
                compact = isCompactHeight
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(sectionGap)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OptionPill(
                        label = stringResource(R.string.play_hub_tab_free),
                        selected = activeTab == PlayHubTab.FREE_PLAY,
                        onClick = { activeTab = PlayHubTab.FREE_PLAY },
                        modifier = Modifier.weight(1f),
                        height = pillHeight
                    )
                    OptionPill(
                        label = stringResource(R.string.play_hub_tab_daily),
                        selected = activeTab == PlayHubTab.DAILY,
                        onClick = { activeTab = PlayHubTab.DAILY },
                        modifier = Modifier.weight(1f),
                        height = pillHeight
                    )
                }

                if (activeTab == PlayHubTab.FREE_PLAY) {
                    if (isLandscape) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 14.dp else 20.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(sectionGap)
                            ) {
                                QuickActionsBlock()
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                ModeSelectorBlock()
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                SizeSelectorBlock()
                            }
                            Column(
                                modifier = Modifier.weight(1.05f),
                                verticalArrangement = Arrangement.spacedBy(sectionGap)
                            ) {
                                DifficultyGridBlock()
                                StartFreeButton()
                            }
                        }
                    } else {
                        QuickActionsBlock()
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        ModeSelectorBlock()
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        SizeSelectorBlock()
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        DifficultyGridBlock()
                        StartFreeButton()
                    }
                } else {
                    if (isLandscape) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 14.dp else 20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CalendarCard(modifier = Modifier.weight(1.15f))
                            Column(
                                modifier = Modifier.weight(0.85f),
                                verticalArrangement = Arrangement.spacedBy(sectionGap)
                            ) {
                                OfficialDailyInfoCard()
                                StartDailyButton()
                            }
                        }
                    } else {
                        CalendarCard(modifier = Modifier.fillMaxWidth())
                        OfficialDailyInfoCard()
                        StartDailyButton()
                    }
                }
            }
        }
    }
}

@Composable
private fun DifficultyCard(
    diff: DifficultyLevel,
    subtitleRes: Int,
    selected: Boolean,
    compact: Boolean,
    singleLineSubtitle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            }
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 10.dp else 14.dp,
                    vertical = if (compact) 7.dp else 10.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(diff.labelRes),
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = stringResource(subtitleRes),
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                    maxLines = if (singleLineSubtitle) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            if (selected) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(if (compact) 16.dp else 20.dp)
                )
            }
        }
    }
}

@Composable
fun SettingsDialog(
    themeMode: AppThemeMode,
    language: AppLanguage,
    gameMode: GameMode,
    autoCheckMistakes: Boolean,
    oneTapFinishEnabled: Boolean,
    soundEnabled: Boolean,
    hapticEnabled: Boolean,
    voicePersona: VoicePersona,
    highlightMode: HighlightMode,
    engineVersion: String,
    onThemeChange: (AppThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onAutoCheckChange: (Boolean) -> Unit,
    onOneTapFinishChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit,
    onVoicePersonaChange: (VoicePersona) -> Unit,
    onHighlightModeChange: (HighlightMode) -> Unit,
    onDismiss: () -> Unit
) {
    AdaptiveModalSheet(onDismiss = onDismiss) { isLandscape, isCompactHeight, _ ->
        val pillHeight = if (isCompactHeight) 34.dp else 40.dp
        val gap = if (isCompactHeight) 8.dp else 12.dp

        @Composable
        fun PickerSectionsBlock() {
            Column(verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp)) {
                Text(
                    stringResource(R.string.settings_theme),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        OptionPill(
                            label = stringResource(mode.labelRes),
                            selected = themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            modifier = Modifier.weight(1f),
                            height = pillHeight
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Text(
                    stringResource(R.string.settings_language),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLanguage.entries.chunked(2).forEach { rowLangs ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowLangs.forEach { lang ->
                                OptionPill(
                                    label = stringResource(lang.labelRes),
                                    selected = language == lang,
                                    onClick = { onLanguageChange(lang) },
                                    modifier = Modifier.weight(1f),
                                    height = pillHeight
                                )
                            }
                            if (rowLangs.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Text(
                    stringResource(R.string.settings_assist_mode),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HighlightMode.entries.forEach { mode ->
                        OptionPill(
                            label = stringResource(mode.labelRes),
                            selected = highlightMode == mode,
                            onClick = { onHighlightModeChange(mode) },
                            modifier = Modifier.weight(1f),
                            height = pillHeight
                        )
                    }
                }
            }
        }

        @Composable
        fun SwitchesBlock() {
            val isChallenge = gameMode == GameMode.CHALLENGE
            Column(verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp)) {
                SettingsSwitchCard(
                    title = stringResource(R.string.settings_auto_check),
                    description = stringResource(R.string.settings_auto_check_desc),
                    checked = autoCheckMistakes || isChallenge,
                    enabled = !isChallenge,
                    compact = isCompactHeight,
                    onCheckedChange = onAutoCheckChange
                )

                SettingsSwitchCard(
                    title = stringResource(R.string.settings_one_tap_finish),
                    description = stringResource(R.string.settings_one_tap_finish_desc),
                    checked = oneTapFinishEnabled,
                    compact = isCompactHeight,
                    onCheckedChange = onOneTapFinishChange
                )

                SettingsSwitchCard(
                    title = stringResource(R.string.settings_sound_feedback),
                    description = stringResource(R.string.settings_sound_feedback_desc),
                    checked = soundEnabled,
                    compact = isCompactHeight,
                    onCheckedChange = onSoundChange
                )

                val isChineseUi = LocalConfiguration.current.locales[0].language.equals("zh", ignoreCase = true)
                if (isChineseUi) {
                    Column(
                        modifier = Modifier.alpha(if (soundEnabled) 1f else 0.55f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_voice_persona),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        VoicePersona.entries.chunked(2).forEach { rowPersonas ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowPersonas.forEach { persona ->
                                    OptionPill(
                                        label = stringResource(persona.labelRes),
                                        selected = voicePersona == persona,
                                        onClick = { onVoicePersonaChange(persona) },
                                        modifier = Modifier.weight(1f),
                                        height = pillHeight
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsSwitchCard(
                    title = stringResource(R.string.settings_haptic_feedback),
                    description = stringResource(R.string.settings_haptic_feedback_desc),
                    checked = hapticEnabled,
                    compact = isCompactHeight,
                    onCheckedChange = onHapticChange
                )

                Text(
                    text = stringResource(R.string.settings_engine_version, engineVersion),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            SheetHeader(
                title = stringResource(R.string.settings_title),
                onDismiss = onDismiss,
                compact = isCompactHeight
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 14.dp else 20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1f)) { PickerSectionsBlock() }
                        Box(modifier = Modifier.weight(1f)) { SwitchesBlock() }
                    }
                } else {
                    PickerSectionsBlock()
                    SwitchesBlock()
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchCard(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    compact: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = title,
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = description,
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (compact) 2 else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
fun StatsDialog(
    stats: GameStats,
    onDismiss: () -> Unit
) {
    AdaptiveModalSheet(onDismiss = onDismiss) { isLandscape, isCompactHeight, maxContentHeight ->
        val sortedBuckets = stats.buckets.entries.sortedBy { it.key }
        val maxListHeight = if (isLandscape && maxContentHeight != Dp.Unspecified) {
            (maxContentHeight - (if (isCompactHeight) 40.dp else 48.dp)).coerceAtLeast(140.dp)
        } else {
            Dp.Unspecified
        }

        @Composable
        fun SummaryCard(modifier: Modifier = Modifier) {
            Surface(
                modifier = modifier,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatBadge(
                            stringResource(R.string.stats_total_wins),
                            stringResource(R.string.stats_wins_unit, stats.totalWins)
                        )
                        StatBadge(stringResource(R.string.stats_current_streak), "${stats.currentStreak}")
                        StatBadge(stringResource(R.string.stats_best_streak), "${stats.bestStreak}")
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatBadge(stringResource(R.string.stats_challenge_wins), "${stats.challengeWins}")
                        StatBadge(
                            stringResource(R.string.stats_daily_days),
                            "${stats.completedDailyDates.size}"
                        )
                        StatBadge(stringResource(R.string.stats_perfect_wins), "${stats.perfectWins}")
                    }
                    Text(
                        text = "${stringResource(R.string.stats_total_hints)}: ${stats.totalHints}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }
        }

        @Composable
        fun BucketListBlock(modifier: Modifier = Modifier) {
            if (sortedBuckets.isEmpty()) {
                Text(
                    stringResource(R.string.stats_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(
                    modifier = modifier,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sortedBuckets.forEach { (key, bucket) ->
                        val parts = key.split("_")
                        val sizePart = parts.getOrNull(0) ?: key
                        val diffLabel = parts.getOrNull(1)?.toIntOrNull()?.let {
                            stringResource(DifficultyLevel.fromCode(it).labelRes)
                        } ?: ""
                        val bestStr = bucket.bestTimeSeconds?.let { formatDuration(it) } ?: "--"
                        val avgStr = if (bucket.wins > 0) {
                            formatDuration(bucket.totalTimeSeconds / bucket.wins)
                        } else {
                            "--"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("$sizePart · $diffLabel", fontWeight = FontWeight.SemiBold)
                                Text(
                                    stringResource(R.string.stats_bucket_row_avg, bucket.wins, bestStr, avgStr),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp)
        ) {
            SheetHeader(
                title = stringResource(R.string.stats_title),
                onDismiss = onDismiss,
                compact = isCompactHeight
            )

            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    SummaryCard(modifier = Modifier.weight(0.85f))
                    Box(
                        modifier = Modifier
                            .weight(1.15f)
                            .then(
                                if (maxListHeight != Dp.Unspecified) Modifier.heightIn(max = maxListHeight) else Modifier
                            )
                            .verticalScroll(rememberScrollState())
                    ) {
                        BucketListBlock(modifier = Modifier.fillMaxWidth())
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryCard(modifier = Modifier.fillMaxWidth())
                    BucketListBlock(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
fun VictoryDialog(
    size: Int,
    difficulty: DifficultyLevel,
    elapsedSeconds: Long,
    mistakes: Int,
    hintsUsed: Int,
    praiseText: String = "",
    onNextPuzzle: () -> Unit,
    onChangeMode: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            WithAppLocale {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Celebration,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        },
        title = {
            WithAppLocale {
                Text(
                    text = stringResource(R.string.victory_title),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        text = {
            WithAppLocale {
                val resolvedPraise = praiseText.ifBlank { stringResource(R.string.victory_praise_1) }
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = resolvedPraise,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        stringResource(
                            R.string.victory_summary,
                            size,
                            stringResource(difficulty.labelRes)
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.victory_time, formatDuration(elapsedSeconds)),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                    )
                    Text(
                        stringResource(R.string.victory_mistakes, mistakes),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                    )
                    Text(
                        stringResource(R.string.victory_hints, hintsUsed),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                    )
                }
            }
        },
        confirmButton = {
            WithAppLocale {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onChangeMode) {
                        Text(stringResource(R.string.action_change_mode))
                    }
                    Button(onClick = onNextPuzzle) {
                        Text(stringResource(R.string.action_next_puzzle))
                    }
                }
            }
        },
        dismissButton = {
            WithAppLocale {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.victory_view_board)) }
            }
        }
    )
}

@Composable
fun GameOverDialog(
    elapsedSeconds: Long,
    mistakes: Int,
    maxMistakes: Int,
    isDaily: Boolean,
    encourageText: String = "",
    onRestart: () -> Unit,
    onContinuePractice: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            WithAppLocale {
                Text(
                    text = stringResource(R.string.game_over_title),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        text = {
            WithAppLocale {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(stringResource(R.string.game_over_message))
                    if (encourageText.isNotBlank()) {
                        Text(
                            text = encourageText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (isDaily) {
                        Text(
                            text = stringResource(R.string.game_over_daily_forfeit_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.victory_time, formatDuration(elapsedSeconds)),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = "${stringResource(R.string.victory_mistakes, mistakes)} / $maxMistakes",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                    )
                }
            }
        },
        confirmButton = {
            WithAppLocale {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onContinuePractice) {
                        Text(stringResource(R.string.game_over_continue_practice))
                    }
                    Button(onClick = onRestart) {
                        Text(stringResource(R.string.action_restart_puzzle))
                    }
                }
            }
        },
        dismissButton = {
            WithAppLocale {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.victory_view_board)) }
            }
        }
    )
}

@Composable
private fun SheetHeader(
    title: String,
    onDismiss: () -> Unit,
    compact: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.common_close),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp
) {
    Surface(
        modifier = modifier.height(height),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            }
        ),
        onClick = onClick
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun formatDuration(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%02d:%02d".format(m, s)
}
