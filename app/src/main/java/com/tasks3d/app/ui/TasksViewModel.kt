package com.tasks3d.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tasks3d.app.R
import com.tasks3d.app.data.AppLanguage
import com.tasks3d.app.data.SortOption
import com.tasks3d.app.data.TaskEntity
import com.tasks3d.app.data.TaskListEntity
import com.tasks3d.app.data.TasksRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val STARRED_LIST_ID = -100L

data class TaskWithSubtasks(
    val task: TaskEntity,
    val subtasks: List<TaskEntity>
)

data class TasksUiState(
    val lists: List<TaskListEntity> = emptyList(),
    val selectedListId: Long = STARRED_LIST_ID,
    val activeTasks: List<TaskWithSubtasks> = emptyList(),
    val completedTasks: List<TaskEntity> = emptyList(),
    val isCompletedExpanded: Boolean = false,
    val sortOption: SortOption = SortOption.MY_ORDER,
    val isDarkTheme: Boolean = true,
    val language: AppLanguage = AppLanguage.ARABIC,
    val searchQuery: String = "",
    val totalParentTasks: Int = 0,
    val completedParentTasks: Int = 0
)

sealed interface SnackbarEvent {
    data class TaskCompleted(val task: TaskEntity) : SnackbarEvent
    data class TaskDeleted(val deletedBundle: List<TaskEntity>) : SnackbarEvent
    data class OverdueAlert(val taskNames: String) : SnackbarEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class TasksViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TasksRepository(application)

    private val _selectedListId = MutableStateFlow<Long>(0L)
    private val _isCompletedExpanded = MutableStateFlow(false)
    private val _sortOption = MutableStateFlow(repository.getSavedSortOption())
    private val _isDarkTheme = MutableStateFlow(repository.getSavedDarkTheme())
    private val _language = MutableStateFlow(repository.getSavedLanguage())
    private val _searchQuery = MutableStateFlow("")

    private val _snackbarEvents = MutableSharedFlow<SnackbarEvent>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val listsFlow = repository.observeLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val rawTasksFlow = _selectedListId.flatMapLatest { listId ->
        if (listId == STARRED_LIST_ID) {
            repository.observeStarredTasks()
        } else {
            repository.observeTasksForList(listId)
        }
    }

    val uiState: StateFlow<TasksUiState> = combine(
        listsFlow,
        _selectedListId,
        rawTasksFlow,
        _isCompletedExpanded,
        _sortOption,
        _isDarkTheme,
        _language,
        _searchQuery
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val lists = values[0] as List<TaskListEntity>
        val selectedId = values[1] as Long
        @Suppress("UNCHECKED_CAST")
        val allTasks = values[2] as List<TaskEntity>
        val completedExpanded = values[3] as Boolean
        val sort = values[4] as SortOption
        val dark = values[5] as Boolean
        val lang = values[6] as AppLanguage
        val query = (values[7] as String).trim()
        val now = System.currentTimeMillis()

        val effectiveListId = if (selectedId == 0L && lists.isNotEmpty()) {
            lists.first().id
        } else {
            selectedId
        }
        if (effectiveListId != selectedId && effectiveListId != 0L) {
            _selectedListId.value = effectiveListId
        }

        // Only count & show tasks whose visibleFromMillis <= now (hidden until 12:00 AM of scheduled day)
        val visibleTasks = allTasks.filter { it.visibleFromMillis <= now || it.isCompleted }

        val allParentsCount = visibleTasks.count { it.parentTaskId == null }
        val completedParentsCount = visibleTasks.count { it.parentTaskId == null && it.isCompleted }

        val activeParents = visibleTasks.filter { parent ->
            !parent.isCompleted && parent.parentTaskId == null && (
                query.isEmpty() ||
                    parent.title.contains(query, ignoreCase = true) ||
                    parent.notes.contains(query, ignoreCase = true) ||
                    visibleTasks.any { sub ->
                        sub.parentTaskId == parent.id && sub.title.contains(query, ignoreCase = true)
                    }
                )
        }

        val sortedParents = when (sort) {
            SortOption.MY_ORDER -> activeParents.sortedWith(
                compareBy<TaskEntity> { it.sortOrder }.thenByDescending { it.createdAt }
            )
            SortOption.DUE_DATE -> activeParents.sortedWith(
                compareBy<TaskEntity> { it.dueDateMillis ?: Long.MAX_VALUE }
                    .thenByDescending { it.createdAt }
            )
            SortOption.STARRED_FIRST -> activeParents.sortedWith(
                compareByDescending<TaskEntity> { it.isStarred }
                    .thenByDescending { it.createdAt }
            )
            SortOption.PRIORITY_HIGH -> activeParents.sortedWith(
                compareByDescending<TaskEntity> { it.priority }
                    .thenByDescending { it.createdAt }
            )
        }

        val activeWithSubtasks = sortedParents.map { parent ->
            val subs = visibleTasks.filter { it.parentTaskId == parent.id }
                .sortedWith(compareBy<TaskEntity> { it.isCompleted }.thenBy { it.createdAt })
            TaskWithSubtasks(parent, subs)
        }

        val completed = visibleTasks
            .filter {
                it.isCompleted && it.parentTaskId == null && (
                    query.isEmpty() || it.title.contains(query, ignoreCase = true)
                    )
            }
            .sortedByDescending { it.completedAt ?: it.createdAt }

        TasksUiState(
            lists = lists,
            selectedListId = effectiveListId,
            activeTasks = activeWithSubtasks,
            completedTasks = completed,
            isCompletedExpanded = completedExpanded,
            sortOption = sort,
            isDarkTheme = dark,
            language = lang,
            searchQuery = values[7] as String,
            totalParentTasks = allParentsCount,
            completedParentTasks = completedParentsCount
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        TasksUiState(
            isDarkTheme = _isDarkTheme.value,
            language = _language.value,
            sortOption = _sortOption.value
        )
    )

    init {
        viewModelScope.launch {
            val defaultName = getApplication<Application>().getString(R.string.default_list_name)
            val createdId = repository.ensureDefaultList(defaultName)
            if (createdId > 0L) {
                _selectedListId.value = createdId
            }
            val overdue = repository.getOverdueTasks()
            if (overdue.isNotEmpty()) {
                val names = overdue.take(3).joinToString("، ") { it.title }
                _snackbarEvents.emit(SnackbarEvent.OverdueAlert(names))
            }
        }
    }

    fun selectList(listId: Long) {
        _selectedListId.value = listId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleCompletedSection() {
        _isCompletedExpanded.value = !_isCompletedExpanded.value
    }

    fun toggleTheme() {
        val next = !_isDarkTheme.value
        _isDarkTheme.value = next
        repository.saveDarkTheme(next)
    }

    fun toggleLanguage() {
        val next = if (_language.value == AppLanguage.ARABIC) {
            AppLanguage.ENGLISH
        } else {
            AppLanguage.ARABIC
        }
        _language.value = next
        repository.saveLanguage(next)
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
        repository.saveSortOption(option)
    }

    fun swapTaskOrder(a: TaskEntity, b: TaskEntity) {
        viewModelScope.launch {
            _sortOption.value = SortOption.MY_ORDER
            repository.saveSortOption(SortOption.MY_ORDER)
            repository.swapTaskOrder(a, b)
        }
    }

    fun createList(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createList(name, listsFlow.value.size)
            _selectedListId.value = id
        }
    }

    fun renameList(list: TaskListEntity, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repository.renameList(list, newName)
        }
    }

    fun deleteList(list: TaskListEntity) {
        viewModelScope.launch {
            repository.deleteList(list)
            val remaining = listsFlow.value.firstOrNull { it.id != list.id }
            _selectedListId.value = remaining?.id ?: STARRED_LIST_ID
        }
    }

    fun addTask(
        title: String,
        notes: String = "",
        dueDateMillis: Long? = null,
        hasTime: Boolean = false,
        isStarred: Boolean = false,
        priority: Int = 0,
        reminderMode: Int = 0,
        repeatRule: Int = 0,
        repeatDaysMask: Int = 0,
        alarmSoundUri: String = "",
        targetListId: Long? = null,
        parentTaskId: Long? = null
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val fallbackListId = listsFlow.value.firstOrNull()?.id ?: return@launch
            val listId = when {
                targetListId != null && targetListId > 0L -> targetListId
                _selectedListId.value > 0L -> _selectedListId.value
                else -> fallbackListId
            }
            val star = isStarred || (_selectedListId.value == STARRED_LIST_ID && parentTaskId == null)
            repository.addTask(
                listId = listId,
                title = title,
                notes = notes,
                dueDateMillis = dueDateMillis,
                hasTime = hasTime,
                isStarred = star,
                priority = priority,
                reminderMode = reminderMode,
                repeatRule = repeatRule,
                repeatDaysMask = repeatDaysMask,
                alarmSoundUri = alarmSoundUri,
                parentTaskId = parentTaskId
            )
        }
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.updateTask(task)
        }
    }

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            val updated = repository.toggleTaskCompleted(task)
            if (updated.isCompleted && updated.parentTaskId == null) {
                _snackbarEvents.emit(SnackbarEvent.TaskCompleted(updated))
            }
        }
    }

    fun toggleTaskStarred(task: TaskEntity) {
        viewModelScope.launch {
            repository.toggleTaskStarred(task)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            val bundle = repository.deleteTaskWithSubtasks(task)
            _snackbarEvents.emit(SnackbarEvent.TaskDeleted(bundle))
        }
    }

    fun undoCompletion(task: TaskEntity) {
        viewModelScope.launch {
            repository.updateTask(task.copy(isCompleted = false, completedAt = null))
        }
    }

    fun undoDeletion(bundle: List<TaskEntity>) {
        viewModelScope.launch {
            repository.restoreTasks(bundle)
        }
    }

    fun completeAllInCurrentList() {
        val id = _selectedListId.value
        if (id > 0L) {
            viewModelScope.launch { repository.completeAllInList(id) }
        }
    }

    fun deleteAllInCurrentList() {
        val id = _selectedListId.value
        if (id > 0L) {
            viewModelScope.launch { repository.deleteAllInList(id) }
        }
    }

    fun deleteAllCompletedInCurrentList() {
        val id = _selectedListId.value
        if (id > 0L) {
            viewModelScope.launch {
                repository.deleteCompletedInList(id)
            }
        }
    }
}
