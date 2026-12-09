package com.tasks3d.app.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasks3d.app.alarm.FocusTimerService
import com.tasks3d.app.data.AppLanguage
import com.tasks3d.app.data.SortOption
import com.tasks3d.app.data.TaskEntity
import com.tasks3d.app.data.TaskListEntity
import com.tasks3d.app.ui.components.Animated3DCheckbox
import com.tasks3d.app.ui.components.Curved3DTaskShelf
import com.tasks3d.app.ui.components.Glass3DCard
import com.tasks3d.app.ui.components.Motion3DBackground
import com.tasks3d.app.ui.theme.LocalStrings
import com.tasks3d.app.ui.theme.PriorityAmber
import com.tasks3d.app.ui.theme.PriorityCrimson
import com.tasks3d.app.ui.theme.StarGold
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(viewModel: TasksViewModel, openAddOnStart: Boolean = false) {
    val state by viewModel.uiState.collectAsState()
    var bannerMessage by remember { mutableStateOf<String?>(null) }
    var bannerIsOverdue by remember { mutableStateOf(false) }
    var bannerUndoTask by remember { mutableStateOf<TaskEntity?>(null) }
    val haptic = LocalHapticFeedback.current
    val strings = LocalStrings.current
    val context = LocalContext.current

    var currentPage by remember { mutableStateOf("home") } // "home", "settings", "auth"
    var showCreateSheet by remember { mutableStateOf(openAddOnStart) }
    var showJimmySheet by remember { mutableStateOf(false) }
    var editingTaskId by remember { mutableStateOf<Long?>(null) }
    var showNewListDialog by remember { mutableStateOf(false) }
    var renamingList by remember { mutableStateOf<TaskListEntity?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var isCurvedShelfMode by remember { mutableStateOf(true) }
    var isListReorderMode by remember { mutableStateOf(false) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }
    var showCompletedSheet by remember { mutableStateOf(false) }
    var showFocusTimer by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showTrashDialog by remember { mutableStateOf(false) }
    var unlockedListIds by remember { mutableStateOf(setOf<Long>()) }

    if (currentPage == "settings") {
        SettingsScreen(viewModel = viewModel, state = state, onOpenAuth = { currentPage = "auth" }, onBack = { currentPage = "home" })
        return
    }
    if (currentPage == "auth") {
        AuthScreen(viewModel = viewModel, darkTheme = state.isDarkTheme, onBack = { currentPage = "settings" })
        return
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) viewModel.addTask(title = spoken)
        }
    }

    val unlockLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) unlockedListIds = unlockedListIds + state.selectedListId
    }

    LaunchedEffect(strings) {
        viewModel.snackbarEvents.collect { event ->
            when (event) {
                is SnackbarEvent.TaskCompleted -> { bannerMessage = strings.taskCompletedMsg; bannerIsOverdue = false; bannerUndoTask = event.task }
                is SnackbarEvent.TaskDeleted -> { bannerMessage = strings.taskDeletedMsg; bannerIsOverdue = false; bannerUndoTask = null }
                is SnackbarEvent.OverdueAlert -> { bannerMessage = event.message; bannerIsOverdue = true; bannerUndoTask = null }
                is SnackbarEvent.InfoMessage -> { bannerMessage = event.message; bannerIsOverdue = false; bannerUndoTask = null }
            }
        }
    }

    val editingBundle = remember(editingTaskId, state.activeTasks) { editingTaskId?.let { id -> state.activeTasks.firstOrNull { it.task.id == id } } }
    val currentList = state.lists.firstOrNull { it.id == state.selectedListId }
    val isCurrentListLocked = currentList?.isLocked == true && !unlockedListIds.contains(currentList.id)
    val iconTint = MaterialTheme.colorScheme.onBackground

    Box(modifier = Modifier.fillMaxSize()) {
        Motion3DBackground(darkTheme = state.isDarkTheme)

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {},
            topBar = {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.appName, style = MaterialTheme.typography.headlineSmall, color = iconTint)

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { isCurvedShelfMode = !isCurvedShelfMode; isListReorderMode = false }) { Icon(if (isCurvedShelfMode) Icons.Rounded.ViewList else Icons.Rounded.ViewCarousel, strings.toggleViewMode, tint = iconTint) }
                            IconButton(onClick = { showFocusTimer = true }) { Icon(Icons.Rounded.Timer, strings.focusTimerTitle, tint = iconTint) }
                            IconButton(onClick = { showSearchBar = !showSearchBar; if (!showSearchBar) viewModel.updateSearchQuery("") }) { Icon(if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search, null, tint = iconTint) }
                            IconButton(onClick = { viewModel.toggleTheme() }) { Icon(if (state.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, null, tint = iconTint) }
                            Box {
                                IconButton(onClick = { showSortMenu = true }) { Icon(Icons.Rounded.SwapVert, strings.sortBy, tint = iconTint) }
                                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                    SortMenuItem(strings.sortMyOrder, state.sortOption == SortOption.MY_ORDER) { viewModel.setSortOption(SortOption.MY_ORDER); showSortMenu = false }
                                    SortMenuItem(strings.sortDate, state.sortOption == SortOption.DUE_DATE) { viewModel.setSortOption(SortOption.DUE_DATE); showSortMenu = false }
                                    SortMenuItem(strings.sortStarred, state.sortOption == SortOption.STARRED_FIRST) { viewModel.setSortOption(SortOption.STARRED_FIRST); showSortMenu = false }
                                    SortMenuItem(strings.sortPriority, state.sortOption == SortOption.PRIORITY_HIGH) { viewModel.setSortOption(SortOption.PRIORITY_HIGH); showSortMenu = false }
                                }
                            }
                            Box {
                                IconButton(onClick = { showMoreMenu = true }) { Icon(Icons.Rounded.MoreVert, null, tint = iconTint) }
                                DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                    DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.Settings, null) }, text = { Text(strings.settingsTitle) }, onClick = { currentPage = "settings"; showMoreMenu = false })
                                    DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.PlaylistAddCheck, null) }, text = { Text(strings.templatesTitle) }, onClick = { showTemplatesDialog = true; showMoreMenu = false })
                                    DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.RestoreFromTrash, null) }, text = { Text(strings.trashTitle) }, onClick = { showTrashDialog = true; showMoreMenu = false })
                                    if (currentList != null) {
                                        HorizontalDivider()
                                        DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.DoneAll, null) }, text = { Text(strings.completeAllTasks) }, onClick = { viewModel.completeAllInCurrentList(); showMoreMenu = false })
                                        DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) }, text = { Text(strings.deleteAllTasks, color = MaterialTheme.colorScheme.error) }, onClick = { showDeleteAllConfirm = true; showMoreMenu = false })
                                        DropdownMenuItem(leadingIcon = { Icon(if (currentList.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, null) }, text = { Text(if (currentList.isLocked) strings.unlockList else strings.lockList) }, onClick = { viewModel.toggleListLock(currentList); showMoreMenu = false })
                                        DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.Edit, null) }, text = { Text(strings.rename) }, onClick = { renamingList = currentList; showMoreMenu = false })
                                        if (state.completedTasks.isNotEmpty()) DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) }, text = { Text(strings.deleteCompleted) }, onClick = { viewModel.deleteAllCompletedInCurrentList(); showMoreMenu = false })
                                        if (!currentList.isDefault) DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) }, text = { Text(strings.deleteList, color = MaterialTheme.colorScheme.error) }, onClick = { viewModel.deleteList(currentList); showMoreMenu = false })
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showSearchBar) {
                        OutlinedTextField(value = state.searchQuery, onValueChange = { viewModel.updateSearchQuery(it) }, placeholder = { Text(strings.searchHint) }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
                    }

                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ListTabChip("★", state.selectedListId == STARRED_LIST_ID) { viewModel.selectList(STARRED_LIST_ID) }
                        state.lists.forEach { list -> ListTabChip(list.name, state.selectedListId == list.id) { viewModel.selectList(list.id) } }
                        ListTabChip(strings.newList, false) { showNewListDialog = true }
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isCurrentListLocked) {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Glass3DCard(state.isDarkTheme, true, {}) {
                            Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
                                Spacer(Modifier.height(14.dp)); Text(strings.lockedListBanner, style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(14.dp))
                                Button(onClick = {
                                    @Suppress("DEPRECATION") val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                                    @Suppress("DEPRECATION") val authIntent = km.createConfirmDeviceCredentialIntent(currentList?.name, strings.lockedListBanner)
                                    if (authIntent != null) unlockLauncher.launch(authIntent) else unlockedListIds = unlockedListIds + (currentList?.id ?: 0L)
                                }) { Text(strings.unlockAction) }
                            }
                        }
                    }
                } else if (state.activeTasks.isEmpty() && state.completedTasks.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Glass3DCard(state.isDarkTheme, true, { showCreateSheet = true }) {
                            Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(if (state.selectedListId == STARRED_LIST_ID) Icons.Rounded.Star else Icons.Rounded.CheckCircleOutline, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
                                Spacer(Modifier.height(14.dp)); Text(if (state.selectedListId == STARRED_LIST_ID) strings.noStarredTitle else strings.noTasksTitle, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp)); Text(if (state.selectedListId == STARRED_LIST_ID) strings.noStarredSubtitle else strings.noTasksSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else if (isCurvedShelfMode) {
                    Column(Modifier.fillMaxSize()) {
                        if (state.totalParentTasks > 0) Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { ProgressBanner(state.completedParentTasks, state.totalParentTasks, state.isDarkTheme) }
                        if (state.activeTasks.isNotEmpty()) {
                            Curved3DTaskShelf(
                                tasks = state.activeTasks, darkTheme = state.isDarkTheme,
                                onToggleTask = { viewModel.toggleTaskCompleted(it) },
                                onToggleStar = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); viewModel.toggleTaskStarred(it) },
                                onToggleSubtask = { viewModel.toggleTaskCompleted(it) },
                                onOpenTask = { editingTaskId = it.task.id },
                                modifier = Modifier.weight(1f)
                            )
                        } else Spacer(Modifier.weight(1f))
                        if (state.completedTasks.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 78.dp), horizontalArrangement = Arrangement.Center) {
                                AssistChip(onClick = { showCompletedSheet = true }, leadingIcon = { Icon(Icons.Rounded.CheckCircleOutline, null, Modifier.size(16.dp)) }, label = { Text(strings.completedSection(state.completedTasks.size)) })
                            }
                        } else Spacer(Modifier.height(78.dp))
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        if (isListReorderMode) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(strings.reorderHint, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Button(onClick = { isListReorderMode = false }) { Text(strings.reorderDone) }
                            }
                        }
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (state.totalParentTasks > 0) item(key = "progress_banner") { ProgressBanner(state.completedParentTasks, state.totalParentTasks, state.isDarkTheme) }
                            itemsIndexed(state.activeTasks, key = { _, b -> b.task.id }) { idx, bundle ->
                                val dismissState = rememberSwipeToDismissBoxState(confirmValueChange = { value ->
                                    when (value) {
                                        SwipeToDismissBoxValue.StartToEnd -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); viewModel.toggleTaskCompleted(bundle.task); false }
                                        SwipeToDismissBoxValue.EndToStart -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); viewModel.deleteTask(bundle.task); true }
                                        SwipeToDismissBoxValue.Settled -> false
                                    }
                                })
                                SwipeToDismissBox(state = dismissState, backgroundContent = {
                                    val isComplete = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                                    val bg = when (dismissState.dismissDirection) { SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f); SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error.copy(alpha = 0.25f); SwipeToDismissBoxValue.Settled -> Color.Transparent }
                                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(bg).padding(horizontal = 24.dp), contentAlignment = if (isComplete) Alignment.CenterStart else Alignment.CenterEnd) {
                                        if (dismissState.dismissDirection != SwipeToDismissBoxValue.Settled) Icon(if (isComplete) Icons.Rounded.CheckCircleOutline else Icons.Rounded.DeleteOutline, null, tint = if (isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                    }
                                }) {
                                    TaskListCard(bundle, state.isDarkTheme, isListReorderMode, idx > 0, idx < state.activeTasks.lastIndex, { if (idx > 0) viewModel.swapTaskOrder(bundle.task, state.activeTasks[idx - 1].task) }, { if (idx < state.activeTasks.lastIndex) viewModel.swapTaskOrder(bundle.task, state.activeTasks[idx + 1].task) }, { viewModel.toggleTaskCompleted(bundle.task) }, { haptic.performHapticFeedback(HapticFeedbackType.LongPress); viewModel.toggleTaskStarred(bundle.task) }, { viewModel.toggleTaskCompleted(it) }, { haptic.performHapticFeedback(HapticFeedbackType.LongPress); isListReorderMode = true }, { if (!isListReorderMode) editingTaskId = bundle.task.id })
                                }
                            }
                            if (state.completedTasks.isNotEmpty()) {
                                item(key = "completed_header") {
                                    Spacer(Modifier.height(4.dp))
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { viewModel.toggleCompletedSection() }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(strings.completedSection(state.completedTasks.size), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Icon(if (state.isCompletedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (state.isCompletedExpanded) {
                                    itemsIndexed(state.completedTasks, key = { _, c -> "done_${c.id}" }) { _, completed ->
                                        Glass3DCard(state.isDarkTheme, onClick = { viewModel.toggleTaskCompleted(completed) }) {
                                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Animated3DCheckbox(true, { viewModel.toggleTaskCompleted(completed) }); Spacer(Modifier.width(8.dp))
                                                Text(completed.title, style = MaterialTheme.typography.bodyLarge, textDecoration = TextDecoration.LineThrough, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                                IconButton(onClick = { viewModel.deleteTask(completed) }) { Icon(Icons.Rounded.DeleteOutline, strings.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom-Left Floating Gemini ("Jimmy") Button + Bottom-Right Add & Voice Buttons
                if (!isCurrentListLocked) {
                    FloatingActionButton(
                        onClick = { showJimmySheet = true },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.align(Alignment.BottomStart).padding(18.dp).shadow(12.dp, CircleShape)
                    ) { Icon(Icons.Rounded.AutoAwesome, strings.jimmyTitle, modifier = Modifier.size(26.dp)) }

                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (state.language == AppLanguage.ARABIC) "ar-EG" else "en-US")
                                }
                                runCatching { voiceLauncher.launch(intent) }
                            },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary
                        ) { Icon(Icons.Rounded.Mic, strings.voiceTaskHint) }

                        FloatingActionButton(
                            onClick = { showCreateSheet = true },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.shadow(12.dp, CircleShape)
                        ) { Icon(Icons.Rounded.Add, strings.addTask, modifier = Modifier.size(28.dp)) }
                    }
                }
            }
        }

        LaunchedEffect(bannerMessage) {
            if (bannerMessage != null) {
                delay(if (bannerIsOverdue) 5500L else 3800L)
                bannerMessage = null
                bannerUndoTask = null
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = bannerMessage != null,
            enter = androidx.compose.animation.slideInVertically { -it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically { -it } + androidx.compose.animation.fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val accent = if (bannerIsOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (bannerIsOverdue) Icons.Rounded.WarningAmber else Icons.Rounded.AutoAwesome,
                        null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        bannerMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (bannerUndoTask != null) {
                        TextButton(onClick = { viewModel.undoCompletion(bannerUndoTask!!); bannerMessage = null; bannerUndoTask = null }) {
                            Text(strings.undo, color = accent, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = { bannerMessage = null; bannerUndoTask = null }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    if (showJimmySheet) {
        GeminiAssistantSheet(viewModel = viewModel, language = state.language, onDismiss = { showJimmySheet = false })
    }

    if (showCompletedSheet) {
        ModalBottomSheet(onDismissRequest = { showCompletedSheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text(strings.completedSection(state.completedTasks.size), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(10.dp))
                state.completedTasks.forEach { completed ->
                    Row(Modifier.fillMaxWidth().clickable { viewModel.toggleTaskCompleted(completed) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Animated3DCheckbox(true, { viewModel.toggleTaskCompleted(completed) }); Spacer(Modifier.width(8.dp))
                        Text(completed.title, style = MaterialTheme.typography.bodyLarge, textDecoration = TextDecoration.LineThrough, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.deleteTask(completed) }) { Icon(Icons.Rounded.DeleteOutline, strings.delete) }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showCreateSheet || editingBundle != null) {
        TaskDetailSheet(
            taskWithSubtasks = editingBundle, lists = state.lists, currentListId = state.selectedListId,
            onDismiss = { showCreateSheet = false; editingTaskId = null },
            onSaveNew = { t, n, d, ht, s, p, rm, rr, rdm, asu, lid -> viewModel.addTask(t, n, d, ht, s, p, rm, rr, rdm, asu, lid) },
            onUpdateExisting = { viewModel.updateTask(it) },
            onAddSubtask = { pid, lid, st -> viewModel.addTask(title = st, targetListId = lid, parentTaskId = pid) },
            onToggleSubtask = { viewModel.toggleTaskCompleted(it) },
            onDeleteSubtask = { viewModel.deleteTask(it) },
            onDeleteTask = { viewModel.deleteTask(it) }
        )
    }

    if (showNewListDialog) ListNameDialog(strings.createListTitle, "", { showNewListDialog = false }) { viewModel.createList(it); showNewListDialog = false }
    renamingList?.let { target -> ListNameDialog(strings.renameListTitle, target.name, { renamingList = null }) { viewModel.renameList(target, it); renamingList = null } }
    if (showFocusTimer) FocusTimerDialog { showFocusTimer = false }

    if (showTemplatesDialog) {
        AlertDialog(onDismissRequest = { showTemplatesDialog = false }, title = { Text(strings.templatesTitle) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.addTemplateTasks(if (state.language == AppLanguage.ARABIC) listOf("شرب كوب ماء", "مراجعة خطة اليوم", "رياضة 15 دقيقة") else listOf("Drink water", "Review today's plan", "15m workout")); showTemplatesDialog = false }, modifier = Modifier.fillMaxWidth()) { Text(strings.templateMorning) }
                OutlinedButton(onClick = { viewModel.addTemplateTasks(if (state.language == AppLanguage.ARABIC) listOf("خبز", "حليب", "فواكه وخضروات") else listOf("Bread", "Milk", "Fruits & Vegetables")); showTemplatesDialog = false }, modifier = Modifier.fillMaxWidth()) { Text(strings.templateShopping) }
                OutlinedButton(onClick = { viewModel.addTemplateTasks(if (state.language == AppLanguage.ARABIC) listOf("ترتيب المهام المنتهية", "تحديد أهداف الأسبوع", "تنظيم الملفات") else listOf("Clean up completed", "Set weekly goals", "Organize files")); showTemplatesDialog = false }, modifier = Modifier.fillMaxWidth()) { Text(strings.templateWeekly) }
            }
        }, confirmButton = { TextButton(onClick = { showTemplatesDialog = false }) { Text(strings.cancel) } })
    }

    if (showTrashDialog) {
        AlertDialog(onDismissRequest = { showTrashDialog = false }, title = { Text(strings.trashTitle) }, text = {
            if (state.trashTasks.isEmpty()) Text(strings.trashEmpty)
            else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.trashTasks.take(10).forEach { t ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(t.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.restoreFromTrash(t.id) }) { Text(strings.trashRestore) }
                    }
                }
            }
        }, dismissButton = { if (state.trashTasks.isNotEmpty()) TextButton(onClick = { viewModel.emptyTrash() }) { Text(strings.trashEmptyAll, color = MaterialTheme.colorScheme.error) } }, confirmButton = { TextButton(onClick = { showTrashDialog = false }) { Text(strings.ok) } })
    }

    if (showDeleteAllConfirm) {
        AlertDialog(onDismissRequest = { showDeleteAllConfirm = false }, title = { Text(strings.deleteAllConfirmTitle) }, text = { Text(strings.deleteAllConfirmBody) }, confirmButton = { TextButton(onClick = { viewModel.deleteAllInCurrentList(); showDeleteAllConfirm = false }) { Text(strings.delete, color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton(onClick = { showDeleteAllConfirm = false }) { Text(strings.cancel) } })
    }
}

@Composable
private fun FocusTimerDialog(onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val serviceState by FocusTimerService.state.collectAsState()
    var hours by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(25) }
    var seconds by remember { mutableIntStateOf(0) }
    var hourText by remember { mutableStateOf("00") }
    var minuteText by remember { mutableStateOf("25") }
    var secondText by remember { mutableStateOf("00") }
    val configuredSeconds = (hours * 3600 + minutes * 60 + seconds).coerceAtLeast(1)
    val displaySeconds = if (serviceState.isActive) serviceState.secondsLeft else (hours * 3600 + minutes * 60 + seconds)
    val isLocked = serviceState.isActive
    val isAr = strings.cancel == "إلغاء"

    fun applyHms(h: Int, m: Int, s: Int) {
        hours = h.coerceIn(0, 23)
        minutes = m.coerceIn(0, 59)
        seconds = s.coerceIn(0, 59)
        hourText = String.format(java.util.Locale.US, "%02d", hours)
        minuteText = String.format(java.util.Locale.US, "%02d", minutes)
        secondText = String.format(java.util.Locale.US, "%02d", seconds)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.focusTimerTitle) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    String.format(java.util.Locale.US, "%02d:%02d:%02d", displaySeconds / 3600, (displaySeconds % 3600) / 60, displaySeconds % 60),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hourText,
                        enabled = !isLocked,
                        label = { Text(if (isAr) "س" else "H") },
                        onValueChange = { v ->
                            val d = v.filter { it.isDigit() }.take(2)
                            hourText = d
                            hours = (d.toIntOrNull() ?: 0).coerceIn(0, 23)
                        },
                        singleLine = true,
                        modifier = Modifier.width(68.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        enabled = !isLocked,
                        label = { Text(if (isAr) "د" else "M") },
                        onValueChange = { v ->
                            val d = v.filter { it.isDigit() }.take(2)
                            minuteText = d
                            minutes = (d.toIntOrNull() ?: 0).coerceIn(0, 59)
                        },
                        singleLine = true,
                        modifier = Modifier.width(68.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = secondText,
                        enabled = !isLocked,
                        label = { Text(if (isAr) "ث" else "S") },
                        onValueChange = { v ->
                            val d = v.filter { it.isDigit() }.take(2)
                            secondText = d
                            seconds = (d.toIntOrNull() ?: 0).coerceIn(0, 59)
                        },
                        singleLine = true,
                        modifier = Modifier.width(68.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple(0, 5, 0) to "5m",
                        Triple(0, 15, 0) to "15m",
                        Triple(0, 25, 0) to "25m",
                        Triple(0, 45, 0) to "45m",
                        Triple(1, 0, 0) to "1h",
                        Triple(2, 0, 0) to "2h"
                    ).forEach { (hms, label) ->
                        FilterChip(
                            selected = hours == hms.first && minutes == hms.second && seconds == hms.third,
                            enabled = !isLocked,
                            onClick = { applyHms(hms.first, hms.second, hms.third) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        when {
                            !serviceState.isActive -> FocusTimerService.start(context, configuredSeconds)
                            serviceState.isRunning -> FocusTimerService.pause(context)
                            else -> FocusTimerService.resume(context)
                        }
                    }) {
                        Text(
                            when {
                                !serviceState.isActive -> strings.startFocus
                                serviceState.isRunning -> strings.pauseFocus
                                else -> if (strings.startFocus == "بدء") "كمل" else "Resume"
                            }
                        )
                    }
                    OutlinedButton(onClick = { FocusTimerService.cancel(context) }) {
                        Text(if (strings.cancel == "إلغاء") "إلغاء" else "Cancel")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.ok) } }
    )
}

@Composable
private fun SortMenuItem(text: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, trailingIcon = { if (selected) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary) }, onClick = onClick)
}

@Composable
private fun ProgressBanner(completed: Int, total: Int, darkTheme: Boolean) {
    val strings = LocalStrings.current; val ratio = if (total > 0) completed.toFloat() / total.toFloat() else 0f
    val animatedProgress by animateFloatAsState(ratio, tween(450), label = "progress_anim"); val percent = (ratio * 100).toInt()
    Glass3DCard(darkTheme, percent == 100, {}) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(strings.progressLabel(completed, total), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("$percent%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(7.dp))
            LinearProgressIndicator({ animatedProgress }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), StrokeCap.Round)
        }
    }
}

@Composable
private fun ListTabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(50), color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick)) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TaskListCard(
    bundle: TaskWithSubtasks, darkTheme: Boolean, isReordering: Boolean, canMoveUp: Boolean, canMoveDown: Boolean,
    onMoveUp: () -> Unit, onMoveDown: () -> Unit, onToggleTask: () -> Unit, onToggleStar: () -> Unit,
    onToggleSubtask: (TaskEntity) -> Unit, onLongPress: () -> Unit, onClick: () -> Unit
) {
    val strings = LocalStrings.current; val task = bundle.task
    val isOverdue = task.dueDateMillis != null && task.dueDateMillis + 3L * 60 * 60 * 1000 < System.currentTimeMillis()
    val cardText = MaterialTheme.colorScheme.onSurface; val cardMuted = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(modifier = Modifier.fillMaxWidth().shadow(if (darkTheme) 8.dp else 6.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).combinedClickable(onClick = onClick, onLongClick = onLongPress), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, contentColor = cardText) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Animated3DCheckbox(task.isCompleted, onToggleTask); Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (task.priority > 0) { Box(Modifier.size(8.dp).clip(CircleShape).background(if (task.priority == 2) PriorityCrimson else PriorityAmber)); Spacer(Modifier.width(6.dp)) }
                        Text(task.title, style = MaterialTheme.typography.bodyLarge, color = if (isOverdue) MaterialTheme.colorScheme.error else cardText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (isOverdue) {
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp))
                            Text(strings.overdueBanner, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (task.notes.isNotBlank()) { Spacer(Modifier.height(3.dp)); Text(task.notes, style = MaterialTheme.typography.bodyMedium, color = cardMuted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    if (task.dueDateMillis != null || task.reminderMode > 0 || task.repeatRule > 0) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (task.dueDateMillis != null) {
                                Surface(shape = RoundedCornerShape(10.dp), color = if (isOverdue) MaterialTheme.colorScheme.error.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                                    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Schedule, null, tint = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp)); Text(formatDueDate(task.dueDateMillis, task.hasTime), style = MaterialTheme.typography.labelMedium, color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            if (task.reminderMode > 0) Icon(if (task.reminderMode == 2) Icons.Rounded.Alarm else Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            if (task.repeatRule > 0) Icon(Icons.Rounded.Repeat, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                        }
                    }
                }
                if (isReordering) Row { IconButton(enabled = canMoveUp, onClick = onMoveUp) { Icon(Icons.Rounded.ArrowUpward, null) }; IconButton(enabled = canMoveDown, onClick = onMoveDown) { Icon(Icons.Rounded.ArrowDownward, null) } }
                else IconButton(onClick = onToggleStar) { Icon(if (task.isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder, null, tint = if (task.isStarred) StarGold else cardMuted) }
            }
            if (bundle.subtasks.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                bundle.subtasks.forEach { sub ->
                    Row(Modifier.fillMaxWidth().padding(start = 28.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Animated3DCheckbox(sub.isCompleted, { onToggleSubtask(sub) }, size = 18.dp); Spacer(Modifier.width(6.dp))
                        Text(sub.title, style = MaterialTheme.typography.bodyMedium, textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None, color = if (sub.isCompleted) cardMuted else cardText)
                    }
                }
            }
        }
    }
}

@Composable
private fun ListNameDialog(title: String, initialName: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val strings = LocalStrings.current; var name by remember { mutableStateOf(initialName) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { OutlinedTextField(value = name, onValueChange = { name = it }, placeholder = { Text(strings.listNameHint) }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name) }) { Text(strings.save) } }, dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } })
}
