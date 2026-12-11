package com.tasks3d.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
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
            val context = LocalContext.current
            val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (!granted) {
                    Toast.makeText(context, "يرجى تفعيل الإشعارات من الإعدادات ليصلك التنبيه", Toast.LENGTH_LONG).show()
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        })
                    }
                }
            }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            val viewModel: TasksViewModel = viewModel()
            val state by viewModel.uiState.collectAsState()
            val layoutDirection = if (state.language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr
            val appStrings = if (state.language == AppLanguage.ARABIC) ArStrings else EnStrings

            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDirection,
                LocalStrings provides appStrings
            ) {
                Tasks3DTheme(darkTheme = state.isDarkTheme) {
                    TasksScreen(viewModel = viewModel, openAddOnStart = intent.getBooleanExtra("open_add_task", false))
                }
            }
        }
    }
}
