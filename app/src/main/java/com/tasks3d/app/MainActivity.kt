package com.tasks3d.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tasks3d.app.data.AppLanguage
import com.tasks3d.app.ui.TasksScreen
import com.tasks3d.app.ui.TasksViewModel
import com.tasks3d.app.ui.theme.ArStrings
import com.tasks3d.app.ui.theme.EnStrings
import com.tasks3d.app.ui.theme.LocalStrings
import com.tasks3d.app.ui.theme.Tasks3DTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: TasksViewModel = viewModel()
            val state by viewModel.uiState.collectAsState()

            val layoutDirection = if (state.language == AppLanguage.ARABIC) {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            }
            val appStrings = if (state.language == AppLanguage.ARABIC) ArStrings else EnStrings

            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDirection,
                LocalStrings provides appStrings
            ) {
                Tasks3DTheme(darkTheme = state.isDarkTheme) {
                    TasksScreen(viewModel = viewModel)
                }
            }
        }
    }
}
