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
import com.tasks3d.app.ui.TaskDetailSheet
import com.tasks3d.app.ui.TasksViewModel
import com.tasks3d.app.ui.theme.ArStrings
import com.tasks3d.app.ui.theme.EnStrings
import com.tasks3d.app.ui.theme.LocalStrings
import com.tasks3d.app.ui.theme.Tasks3DTheme

class QuickAddTaskActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widgetListId = intent.getLongExtra("widget_list_id", -1L)
        setContent {
            val viewModel: TasksViewModel = viewModel()
            val state by viewModel.uiState.collectAsState()
            val layoutDirection = if (state.language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr
            val appStrings = if (state.language == AppLanguage.ARABIC) ArStrings else EnStrings
            val initialListId = if (widgetListId > 0L) widgetListId else state.selectedListId

            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDirection,
                LocalStrings provides appStrings
            ) {
                Tasks3DTheme(darkTheme = state.isDarkTheme) {
                    TaskDetailSheet(
                        taskWithSubtasks = null,
                        lists = state.lists,
                        currentListId = initialListId,
                        onDismiss = { finish() },
                        onSaveNew = { t, n, d, ht, s, p, rm, rr, rdm, asu, lid ->
                            viewModel.addTask(t, n, d, ht, s, p, rm, rr, rdm, asu, lid)
                        },
                        onUpdateExisting = { },
                        onAddSubtask = { _, _, _ -> },
                        onToggleSubtask = { },
                        onDeleteSubtask = { },
                        onDeleteTask = { }
                    )
                }
            }
        }
    }
}
