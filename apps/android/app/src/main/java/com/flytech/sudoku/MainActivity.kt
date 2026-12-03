package com.flytech.sudoku

import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flytech.sudoku.model.AppLanguage
import com.flytech.sudoku.model.AppThemeMode
import com.flytech.sudoku.ui.AppLocaleOverride
import com.flytech.sudoku.ui.LocalAppLocaleOverride
import com.flytech.sudoku.ui.SudokuScreen
import com.flytech.sudoku.ui.theme.SudokuTheme
import com.flytech.sudoku.viewmodel.SudokuViewModel
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: SudokuViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(state.themeMode) {
                val barStyle = if (state.themeMode == AppThemeMode.DARK) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, vm) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> vm.onAppForegrounded()
                        Lifecycle.Event.ON_STOP -> if (!this@MainActivity.isChangingConfigurations) vm.onAppBackgrounded()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val (localizedContext, localizedConfig) = remember(state.language, baseContext, baseConfig) {
                val tag = state.language.tag
                if (tag == null || state.language == AppLanguage.SYSTEM) {
                    baseContext to baseConfig
                } else {
                    val locale = Locale.forLanguageTag(tag)
                    val config = Configuration(baseConfig).apply { setLocale(locale) }
                    baseContext.createConfigurationContext(config) to config
                }
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig,
                LocalAppLocaleOverride provides AppLocaleOverride(localizedContext, localizedConfig)
            ) {
                SudokuTheme(themeMode = state.themeMode) {
                    SudokuScreen(viewModel = vm)
                }
            }
        }
    }
}
