package com.flytech.sudoku.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

data class AppLocaleOverride(
    val context: Context,
    val configuration: Configuration
)

val LocalAppLocaleOverride = compositionLocalOf<AppLocaleOverride?> { null }

@Composable
fun WithAppLocale(content: @Composable () -> Unit) {
    val override = LocalAppLocaleOverride.current
    if (override != null) {
        CompositionLocalProvider(
            LocalContext provides override.context,
            LocalConfiguration provides override.configuration,
            content = content
        )
    } else {
        content()
    }
}
