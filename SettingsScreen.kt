package com.tasks3d.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tasks3d.app.data.AppLanguage
import com.tasks3d.app.ui.components.Motion3DBackground
import com.tasks3d.app.ui.theme.LocalStrings
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: TasksViewModel,
    state: TasksUiState,
    onOpenAuth: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.exportBackupJson()
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } }
                Toast.makeText(context, strings.backupDoneMsg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return@runCatching
                viewModel.importBackupJson(json) { count -> Toast.makeText(context, strings.restoreDoneMsg(count), Toast.LENGTH_SHORT).show() }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Motion3DBackground(darkTheme = state.isDarkTheme)
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text(strings.settingsTitle, fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Account Card
                SettingsSectionCard {
                    Text(strings.accountTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    if (state.authUser.isSignedIn) {
                        Text("${strings.signedInAs}: ${state.userName.ifBlank { state.authUser.name.ifBlank { state.authUser.email } }}", style = MaterialTheme.typography.bodyLarge)
                        if (state.authUser.email.isNotBlank()) Text(state.authUser.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { viewModel.signOut() }) { Text(strings.signOut) }
                    } else {
                        Button(onClick = onOpenAuth, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.AccountCircle, null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.guestMode)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    var nameInput by remember(state.userName) { mutableStateOf(state.userName) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text(strings.nameOptionalHint) },
                            leadingIcon = { Icon(Icons.Rounded.Person, null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = nameInput.isNotBlank() && nameInput.trim() != state.userName,
                            onClick = {
                                viewModel.updateDisplayName(nameInput)
                                Toast.makeText(context, strings.save, Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text(strings.save)
                        }
                    }
                }

                // Language & Theme
                SettingsSectionCard {
                    Text(strings.chooseLanguage, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = state.language == AppLanguage.ARABIC, onClick = { viewModel.setLanguage(AppLanguage.ARABIC) }, label = { Text("العربية") })
                        FilterChip(selected = state.language == AppLanguage.ENGLISH, onClick = { viewModel.setLanguage(AppLanguage.ENGLISH) }, label = { Text("English") })
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.themeLabel, style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = state.isDarkTheme, onCheckedChange = { viewModel.toggleTheme() })
                    }
                }

                // Sassy Humor Mode + Gemini Proxy URL
                SettingsSectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.sassyModeLabel, style = MaterialTheme.typography.bodyLarge)
                            Text(strings.sassyModeDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = state.sassyMode, onCheckedChange = { viewModel.setSassyMode(it) })
                    }

                }

                // Stats & Backup
                SettingsSectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BarChart, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.statsTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(strings.streakLabel(state.streakDays), style = MaterialTheme.typography.bodyMedium)
                    Text(strings.totalDoneLabel(state.totalCompletedAllTime), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { exportLauncher.launch("tasks3d_backup.json") }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
                            Text(strings.backupExport, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.weight(1f)) {
                            Text(strings.backupImport, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // About & Copyright
                SettingsSectionCard {
                    Text(strings.appName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(strings.aboutDesc, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    Text(strings.versionLabel, style = MaterialTheme.typography.labelMedium)
                    Text(strings.copyrightLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

