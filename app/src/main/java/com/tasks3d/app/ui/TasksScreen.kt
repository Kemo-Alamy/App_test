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
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tasks3d.app.R
import com.tasks3d.app.data.SortOption
import com.tasks3d.app.data.TaskEntity
import com.tasks3d.app.data.TaskListEntity
import com.tasks3d.app.ui.components.Animated3DCheckbox
import com.tasks3d.app.ui.components.Curved3DTaskShelf
import com.tasks3d.app.ui.components.Floating3DCrystalBadge
import com.tasks3d.app.ui.components.Glass3DCard
import com.tasks3d.app.ui.components.Motion3DBackground
import com.tasks3d.app.ui.theme.PriorityAmber
import com.tasks3d.app.ui.theme.PriorityCrimson
import com.tasks3d.app.ui.theme.StarGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(viewModel: TasksViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var showCreateSheet by remember { mutableStateOf(false) }
    var editingTaskId by remember { mutableStateOf<Long?>(null) }
    var showNewListDialog by remember { mutableStateOf(false) }
    var renamingList by remember { mutableStateOf<TaskListEntity?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var isCurvedShelfMode by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            when (event) {
                is SnackbarEvent.TaskCompleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.task_completed_msg),
                        actionLabel = context.getString(R.string.undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoCompletion(event.task)
                    }
                }
                is SnackbarEvent.TaskDeleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.task_deleted_msg),
                        actionLabel = context.getString(R.string.undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoDeletion(event.deletedBundle)
                    }
                }
            }
        }
    }

    val editingBundle = remember(editingTaskId, state.activeTasks) {
        editingTaskId?.let { id ->
            state.activeTasks.firstOrNull { it.task.id == id }
        }
    }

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
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Floating3DCrystalBadge(
                                darkTheme = state.isDarkTheme,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { isCurvedShelfMode = !isCurvedShelfMode }) {
                                Icon(
                                    imageVector = if (isCurvedShelfMode) Icons.Rounded.ViewList else Icons.Rounded.ViewCarousel,
                                    contentDescription = stringResource(R.string.toggle_view_mode)
                                )
                            }

                            IconButton(onClick = {
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) viewModel.updateSearchQuery("")
                            }) {
                                Icon(
                                    imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = null
                                )
                            }

                            TextButton(onClick = { viewModel.toggleLanguage() }) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(stringResource(R.string.language_label))
                            }

                            IconButton(onClick = { viewModel.toggleTheme() }) {
                                Icon(
                                    imageVector = if (state.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = null
                                )
                            }

                            Box {
                                IconButton(onClick = { showSortMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = stringResource(R.string.sort_by)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.sort_my_order)) },
                                        onClick = {
                                            viewModel.setSortOption(SortOption.MY_ORDER)
                                            showSortMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.sort_date)) },
                                        onClick = {
                                            viewModel.setSortOption(SortOption.DUE_DATE)
                                            showSortMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.sort_starred)) },
                                        onClick = {
                                            viewModel.setSortOption(SortOption.STARRED_FIRST)
                                            showSortMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.sort_priority)) },
                                        onClick = {
                                            viewModel.setSortOption(SortOption.PRIORITY_HIGH)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }

                            val currentList = state.lists.firstOrNull { it.id == state.selectedListId }
                            if (currentList != null) {
                                Box {
                                    IconButton(onClick = { showMoreMenu = true }) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = null
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showMoreMenu,
                                        onDismissRequest = { showMoreMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Edit, contentDescription = null)
                                            },
                                            text = { Text(stringResource(R.string.rename)) },
                                            onClick = {
                                                renamingList = currentList
                                                showMoreMenu = false
                                            }
                                        )
                                        if (state.completedTasks.isNotEmpty()) {
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                                                },
                                                text = { Text(stringResource(R.string.delete_completed)) },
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
                                                        stringResource(R.string.delete_list),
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
                            placeholder = { Text(stringResource(R.string.search_hint)) },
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
                            label = stringResource(R.string.new_list),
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
                    modifier = Modifier.shadow(20.dp, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.add_task),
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
                            Floating3DCrystalBadge(
                                darkTheme = state.isDarkTheme,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(
                                    if (state.selectedListId == STARRED_LIST_ID) {
                                        R.string.no_starred_title
                                    } else {
                                        R.string.no_tasks_title
                                    }
                                ),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    if (state.selectedListId == STARRED_LIST_ID) {
                                        R.string.no_starred_subtitle
                                    } else {
                                        R.string.no_tasks_subtitle
                                    }
                                ),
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
                            Progress3DBanner(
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
                            Progress3DBanner(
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
                                        .clip(RoundedCornerShape(22.dp))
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
                            Task3DItemCard(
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
                                    text = stringResource(R.string.completed_section, state.completedTasks.size),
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
                                                    contentDescription = stringResource(R.string.delete),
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
            onSaveNew = { title, notes, due, hasTime, starred, priority, reminderMode, repeatRule, listId ->
                viewModel.addTask(
                    title = title,
                    notes = notes,
                    dueDateMillis = due,
                    hasTime = hasTime,
                    isStarred = starred,
                    priority = priority,
                    reminderMode = reminderMode,
                    repeatRule = repeatRule,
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
            title = stringResource(R.string.create_list_title),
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
            title = stringResource(R.string.rename_list_title),
            initialName = target.name,
            onDismiss = { renamingList = null },
            onConfirm = { name ->
                viewModel.renameList(target, name)
                renamingList = null
            }
        )
    }
}

@Composable
private fun Progress3DBanner(
    completed: Int,
    total: Int,
    darkTheme: Boolean
) {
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Floating3DCrystalBadge(
                darkTheme = darkTheme,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.progress_label, completed, total),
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
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun ListTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgBrush = if (selected) {
        Brush.horizontalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.secondary
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                MaterialTheme.colorScheme.surface.copy(alpha = 0.58f)
            )
        )
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgBrush)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun Task3DItemCard(
    bundle: TaskWithSubtasks,
    darkTheme: Boolean,
    onToggleTask: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleSubtask: (TaskEntity) -> Unit,
    onClick: () -> Unit
) {
    val task = bundle.task
    val isOverdue = task.dueDateMillis != null && task.dueDateMillis < System.currentTimeMillis()

    Glass3DCard(
        darkTheme = darkTheme,
        isHighlighted = task.isStarred || task.priority == 2,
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
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (task.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = task.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (task.reminderMode == 2) Icons.Rounded.Alarm else Icons.Rounded.NotificationsActive,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = stringResource(
                                                if (task.reminderMode == 2) R.string.alarm_badge else R.string.notif_badge
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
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
                        tint = if (task.isStarred) StarGold else MaterialTheme.colorScheme.onSurfaceVariant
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
                            color = if (sub.isCompleted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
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
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text(stringResource(R.string.list_name_hint)) },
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
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
