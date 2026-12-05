package com.tasks3d.app

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tasks3d.app.data.AppLanguage
import com.tasks3d.app.ui.TasksScreen
import com.tasks3d.app.ui.TasksViewModel
import com.tasks3d.app.ui.theme.Tasks3DTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: TasksViewModel = viewModel()
            val state by viewModel.uiState.collectAsState()
            val baseContext = LocalContext.current

            val localizedContext = remember(state.language, baseContext) {
                createLocalizedContext(baseContext, state.language)
            }
            val layoutDirection = if (state.language == AppLanguage.ARABIC) {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalLayoutDirection provides layoutDirection
            ) {
                Tasks3DTheme(darkTheme = state.isDarkTheme) {
                    TasksScreen(viewModel = viewModel)
                }
            }
        }
    }

    private fun createLocalizedContext(context: Context, language: AppLanguage): Context {
        val locale = Locale(language.code)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }
}
