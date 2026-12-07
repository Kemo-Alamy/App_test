package com.tasks3d.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(viewModel: TasksViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val strings = LocalStrings.current

    var showCreateSheet by remember { mutableStateOf(false) }
    var editingTaskId by remember { mutableStateOf<Long?>(null) }
    var showNewListDialog by remember { mutableStateOf(false) }
    var renamingList by remember { mutableStateOf<TaskListEntity?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var isCurvedShelfMode by remember { mutableStateOf(true) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(strings) {
        viewModel.snackbarEvents.collect { event ->
            when (event) {
                is SnackbarEvent.TaskCompleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = strings.taskCompletedMsg,
                        actionLabel = strings.undo,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoCompletion(event.task)
                    }
                }
                is SnackbarEvent.TaskDeleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = strings.taskDeletedMsg,
                        actionLabel = strings.undo,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoDeletion(event.deletedBundle)
                    }
                }
                is SnackbarEvent.OverdueAlert -> {
                    snackbarHostState.showSnackbar(
                        message = strings.overdueAlertMsg(event.taskNames),
                        duration = SnackbarDuration.Long
                    )
                }
            }
        }
    }

    val editingBundle = remember(editingTaskId, state.activeTasks) {
        editingTaskId?.let { id ->
            state.activeTasks.firstOrNull { it.task.id == id }
        }
    }

    val iconTint = MaterialTheme.colorScheme.onBackground

    Box(modifier = Modifier.fillMaxSize()) {
        Motion3DBackground(darkTheme = state.isDarkTheme)

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = iconTint
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { isCurvedShelfMode = !isCurvedShelfMode }) {
                                Icon(
                                    imageVector = if (isCurvedShelfMode) Icons.Rounded.ViewList else Icons.Rounded.ViewCarousel,
                                    contentDescription = strings.toggleViewMode,
                                    tint = iconTint
                                )
                            }

                            IconButton(onClick = {
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) viewModel.updateSearchQuery("")
                            }) {
                                Icon(
                                    imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = iconTint
                                )
                            }

                            TextButton(onClick = { viewModel.toggleLanguage() }) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(strings.languageLabel, color = MaterialTheme.colorScheme.primary)
                            }

                            IconButton(onClick = { viewModel.toggleTheme() }) {
                                Icon(
                                    imageVector = if (state.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = null,
                                    tint = iconTint
                                )
                            }

                            Box {
                                IconButton(onClick = { showSortMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = strings.sortBy,
                                        tint = iconTint
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    SortMenuItem(
                                        text = strings.sortMyOrder,
                                        selected = state.sortOption == SortOption.MY_ORDER,
                                        onClick = {
                                            viewModel.setSortOption(SortOption.MY_ORDER)
                                            showSortMenu = false
                                        }
                                    )
                                    SortMenuItem(
                                        text = strings.sortDate,
                                        selected = state.sortOption == SortOption.DUE_DATE,
                                        onClick = {
                                            viewModel.setSortOption(SortOption.DUE_DATE)
                                            showSortMenu = false
                                        }
                                    )
                                    SortMenuItem(
                                        text = strings.sortStarred,
                                        selected = state.sortOption == SortOption.STARRED_FIRST,
                                        onClick = {
                                            viewModel.setSortOption(SortOption.STARRED_FIRST)
                                            showSortMenu = false
                                        }
                                    )
                                    SortMenuItem(
                                        text = strings.sortPriority,
                                        selected = state.sortOption == SortOption.PRIORITY_HIGH,
                                        onClick = {
                                            viewModel.setSortOption(SortOption.PRIORITY_HIGH)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }

                            val currentList = state.lists.firstOrNull { it.id == state.selectedListId }
                            Box {
                                IconButton(onClick = { showMoreMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = null,
                                        tint = iconTint
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                        text = { Text(strings.settingsTitle) },
                                        onClick = {
                                            showSettingsDialog = true
                                            showMoreMenu = false
                                        }
                                    )
                                    if (currentList != null) {
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.DoneAll, contentDescription = null) },
                                            text = { Text(strings.completeAllTasks) },
                                            onClick = {
                                                viewModel.completeAllInCurrentList()
                                                showMoreMenu = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            text = {
                                                Text(
                                                    strings.deleteAllTasks,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                showDeleteAllConfirm = true
                                                showMoreMenu = false
                                            }
                                        )
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                            text = { Text(strings.rename) },
                                            onClick = {
                                                renamingList = currentList
                                                showMoreMenu = false
                                            }
                                        )
                                        if (state.completedTasks.isNotEmpty()) {
                                            DropdownMenuItem(
                                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                                text = { Text(strings.deleteCompleted) },
                                                onClick = {
                                                    viewModel.deleteAllCompletedInCurrentList()
                                                    showMoreMenu = false
                                                }
                                            )
                                        }
                                        if (!currentList.isDefault) {
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.DeleteOutline,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                text = {
                                                    Text(
                                                        strings.deleteList,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                onClick = {
                                                    viewModel.deleteList(currentList)
                                                    showMoreMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showSearchBar) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = { viewModel.updateSearchQuery(it) },
                            placeholder = { Text(strings.searchHint) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ListTabChip(
                            label = "★",
                            selected = state.selectedListId == STARRED_LIST_ID,
                            onClick = { viewModel.selectList(STARRED_LIST_ID) }
                        )

                        state.lists.forEach { list ->
                            ListTabChip(
                                label = list.name,
                                selected = state.selectedListId == list.id,
                                onClick = { viewModel.selectList(list.id) }
                            )
                        }

                        ListTabChip(
                            label = strings.newList,
                            selected = false,
                            onClick = { showNewListDialog = true }
                        )
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showCreateSheet = true },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.shadow(12.dp, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = strings.addTask,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        ) { innerPadding ->
            if (state.activeTasks.isEmpty() && state.completedTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Glass3DCard(
                        darkTheme = state.isDarkTheme,
                        isHighlighted = true,
                        onClick = { showCreateSheet = true }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = if (state.selectedListId == STARRED_LIST_ID) {
                                    Icons.Rounded.Star
                                } else {
                                    Icons.Rounded.CheckCircleOutline
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (state.selectedListId == STARRED_LIST_ID) {
                                    strings.noStarredTitle
                                } else {
                                    strings.noTasksTitle
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (state.selectedListId == STARRED_LIST_ID) {
                                    strings.noStarredSubtitle
                                } else {
                                    strings.noTasksSubtitle
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (isCurvedShelfMode && state.activeTasks.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (state.totalParentTasks > 0) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            ProgressBanner(
                                completed = state.completedParentTasks,
                                total = state.totalParentTasks,
                                darkTheme = state.isDarkTheme
                            )
                        }
                    }

                    Curved3DTaskShelf(
                        tasks = state.activeTasks,
                        darkTheme = state.isDarkTheme,
                        onToggleTask = { viewModel.toggleTaskCompleted(it) },
                        onToggleStar = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleTaskStarred(it)
                        },
                        onToggleSubtask = { viewModel.toggleTaskCompleted(it) },
                        onSwapOrder = { a, b -> viewModel.swapTaskOrder(a, b) },
                        onOpenTask = { editingTaskId = it.task.id },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.totalParentTasks > 0) {
                        item(key = "progress_banner") {
                            ProgressBanner(
                                completed = state.completedParentTasks,
                                total = state.totalParentTasks,
                                darkTheme = state.isDarkTheme
                            )
                        }
                    }

                    items(state.activeTasks, key = { it.task.id }) { bundle ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                when (value) {
                                    SwipeToDismissBoxValue.StartToEnd -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.toggleTaskCompleted(bundle.task)
                                        false
                                    }
                                    SwipeToDismissBoxValue.EndToStart -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.deleteTask(bundle.task)
                                        true
                                    }
                                    SwipeToDismissBoxValue.Settled -> false
                                }
                            }
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                val isCompleteSwipe = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                                val bgColor = when (dismissState.dismissDirection) {
                                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(bgColor)
                                        .padding(horizontal = 24.dp),
                                    contentAlignment = if (isCompleteSwipe) Alignment.CenterStart else Alignment.CenterEnd
                                ) {
                                    if (dismissState.dismissDirection != SwipeToDismissBoxValue.Settled) {
                                        Icon(
                                            imageVector = if (isCompleteSwipe) Icons.Rounded.CheckCircleOutline else Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = if (isCompleteSwipe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        ) {
                            TaskListCard(
                                bundle = bundle,
                                darkTheme = state.isDarkTheme,
                                onToggleTask = { viewModel.toggleTaskCompleted(bundle.task) },
                                onToggleStar = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.toggleTaskStarred(bundle.task)
                                },
                                onToggleSubtask = { viewModel.toggleTaskCompleted(it) },
                                onClick = { editingTaskId = bundle.task.id }
                            )
                        }
                    }

                    if (state.completedTasks.isNotEmpty()) {
                        item(key = "completed_header") {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { viewModel.toggleCompletedSection() }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.completedSection(state.completedTasks.size),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    imageVector = if (state.isCompletedExpanded) {
                                        Icons.Rounded.ExpandLess
                                    } else {
                                        Icons.Rounded.ExpandMore
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (state.isCompletedExpanded) {
                            items(state.completedTasks, key = { "done_${it.id}" }) { completed ->
                                AnimatedVisibility(
                                    visible = true,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically()
                                ) {
                                    Glass3DCard(
                                        darkTheme = state.isDarkTheme,
                                        onClick = { viewModel.toggleTaskCompleted(completed) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Animated3DCheckbox(
                                                checked = true,
                                                onCheckedChange = { viewModel.toggleTaskCompleted(completed) }
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = completed.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                textDecoration = TextDecoration.LineThrough,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = { viewModel.deleteTask(completed) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = strings.delete,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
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

    if (showCreateSheet || editingBundle != null) {
        TaskDetailSheet(
            taskWithSubtasks = editingBundle,
            lists = state.lists,
            currentListId = state.selectedListId,
            onDismiss = {
                showCreateSheet = false
                editingTaskId = null
            },
            onSaveNew = { title, notes, due, hasTime, starred, priority, reminderMode, repeatRule, repeatDaysMask, alarmSoundUri, listId ->
                viewModel.addTask(
                    title = title,
                    notes = notes,
                    dueDateMillis = due,
                    hasTime = hasTime,
                    isStarred = starred,
                    priority = priority,
                    reminderMode = reminderMode,
                    repeatRule = repeatRule,
                    repeatDaysMask = repeatDaysMask,
                    alarmSoundUri = alarmSoundUri,
                    targetListId = listId
                )
            },
            onUpdateExisting = { viewModel.updateTask(it) },
            onAddSubtask = { parentId, listId, subTitle ->
                viewModel.addTask(
                    title = subTitle,
                    targetListId = listId,
                    parentTaskId = parentId
                )
            },
            onToggleSubtask = { viewModel.toggleTaskCompleted(it) },
            onDeleteSubtask = { viewModel.deleteTask(it) },
            onDeleteTask = { viewModel.deleteTask(it) }
        )
    }

    if (showNewListDialog) {
        ListNameDialog(
            title = strings.createListTitle,
            initialName = "",
            onDismiss = { showNewListDialog = false },
            onConfirm = { name ->
                viewModel.createList(name)
                showNewListDialog = false
            }
        )
    }

    renamingList?.let { target ->
        ListNameDialog(
            title = strings.renameListTitle,
            initialName = target.name,
            onDismiss = { renamingList = null },
            onConfirm = { name ->
                viewModel.renameList(target, name)
                renamingList = null
            }
        )
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text(strings.settingsTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(text = strings.aboutDesc, style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider()
                    Text(text = strings.versionLabel, style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = strings.copyrightLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text(strings.ok)
                }
            }
        )
    }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            title = { Text(strings.deleteAllConfirmTitle) },
            text = { Text(strings.deleteAllConfirmBody) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAllInCurrentList()
                    showDeleteAllConfirm = false
                }) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun SortMenuItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(text) },
        trailingIcon = {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        onClick = onClick
    )
}

@Composable
private fun ProgressBanner(
    completed: Int,
    total: Int,
    darkTheme: Boolean
) {
    val strings = LocalStrings.current
    val ratio = if (total > 0) completed.toFloat() / total.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(durationMillis = 450),
        label = "progress_anim"
    )
    val percent = (ratio * 100).toInt()

    Glass3DCard(
        darkTheme = darkTheme,
        isHighlighted = percent == 100,
        onClick = {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.progressLabel(completed, total),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                strokeCap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun ListTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun TaskListCard(
    bundle: TaskWithSubtasks,
    darkTheme: Boolean,
    onToggleTask: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleSubtask: (TaskEntity) -> Unit,
    onClick: () -> Unit
) {
    val strings = LocalStrings.current
    val task = bundle.task
    val isOverdue = task.dueDateMillis != null && task.dueDateMillis < System.currentTimeMillis()
    val cardText = MaterialTheme.colorScheme.onSurface
    val cardMuted = MaterialTheme.colorScheme.onSurfaceVariant

    Glass3DCard(
        darkTheme = darkTheme,
        isHighlighted = task.isStarred || task.priority == 2 || isOverdue,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Animated3DCheckbox(
                    checked = task.isCompleted,
                    onCheckedChange = onToggleTask
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (task.priority > 0) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (task.priority == 2) PriorityCrimson else PriorityAmber
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isOverdue) MaterialTheme.colorScheme.error else cardText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isOverdue) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.overdueBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (task.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = task.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cardMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (task.dueDateMillis != null || task.reminderMode > 0 || task.repeatRule > 0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (task.dueDateMillis != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isOverdue) {
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = if (isOverdue) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = formatDueDate(task.dueDateMillis, task.hasTime),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isOverdue) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                }
                            }
                            if (task.reminderMode > 0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (task.reminderMode == 2) Icons.Rounded.Alarm else Icons.Rounded.NotificationsActive,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = if (task.reminderMode == 2) strings.alarmBadge else strings.notifBadge,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            if (task.repeatRule > 0) {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onToggleStar) {
                    Icon(
                        imageVector = if (task.isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = null,
                        tint = if (task.isStarred) StarGold else cardMuted
                    )
                }
            }

            if (bundle.subtasks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                bundle.subtasks.forEach { sub ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 28.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Animated3DCheckbox(
                            checked = sub.isCompleted,
                            onCheckedChange = { onToggleSubtask(sub) },
                            size = 18.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = sub.title,
                            style = MaterialTheme.typography.bodyMedium,
                            textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (sub.isCompleted) cardMuted else cardText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListNameDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val strings = LocalStrings.current
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text(strings.listNameHint) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name) }
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
