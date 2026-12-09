package com.tasks3d.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tasks3d.app.BuildConfig
import com.tasks3d.app.R
import com.tasks3d.app.data.*
import com.tasks3d.app.ui.theme.HumorEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

const val STARRED_LIST_ID = -100L
data class TaskWithSubtasks(val task: TaskEntity, val subtasks: List<TaskEntity>)
data class JimmyActionChip(val label: String, val type: String, val value: Int)
data class ChatMessage(val isUser: Boolean, val text: String, val taskId: Long? = null, val chips: List<JimmyActionChip> = emptyList())

data class TasksUiState(
    val lists: List<TaskListEntity> = emptyList(),
    val selectedListId: Long = STARRED_LIST_ID,
    val activeTasks: List<TaskWithSubtasks> = emptyList(),
    val completedTasks: List<TaskEntity> = emptyList(),
    val trashTasks: List<TaskEntity> = emptyList(),
    val isCompletedExpanded: Boolean = false,
    val sortOption: SortOption = SortOption.MY_ORDER,
    val isDarkTheme: Boolean = true,
    val language: AppLanguage = AppLanguage.ARABIC,
    val searchQuery: String = "",
    val totalParentTasks: Int = 0,
    val completedParentTasks: Int = 0,
    val streakDays: Int = 0,
    val totalCompletedAllTime: Int = 0,
    val sassyMode: Boolean = true,
    val userName: String = "",
    val geminiProxyUrl: String = "",
    val authUser: AuthUserInfo = AuthUserInfo(),
    val isCurvedShelfMode: Boolean = true
)

sealed interface SnackbarEvent {
    data class TaskCompleted(val task: TaskEntity) : SnackbarEvent
    data class TaskDeleted(val task: TaskEntity) : SnackbarEvent
    data class OverdueAlert(val message: String) : SnackbarEvent
    data class InfoMessage(val message: String) : SnackbarEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class TasksViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TasksRepository(application)

    private val _selectedListId = MutableStateFlow(0L)
    private val _isCompletedExpanded = MutableStateFlow(false)
    private val _sortOption = MutableStateFlow(repository.getSavedSortOption())
    private val _isDarkTheme = MutableStateFlow(repository.getSavedDarkTheme())
    private val _language = MutableStateFlow(repository.getSavedLanguage())
    private val _searchQuery = MutableStateFlow("")
    private val _sassyMode = MutableStateFlow(repository.getSassyMode())
    private val _userName = MutableStateFlow(repository.getUserName())
    private val _proxyUrl = MutableStateFlow(repository.getGeminiProxyUrl())
    private val _authUser = MutableStateFlow(repository.authHelper.currentUser())
    private val _isCurvedShelfMode = MutableStateFlow(repository.getSavedCurvedShelfMode())

    private val _jimmyMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val jimmyMessages: StateFlow<List<ChatMessage>> = _jimmyMessages.asStateFlow()

    private val _isJimmyThinking = MutableStateFlow(false)
    val isJimmyThinking: StateFlow<Boolean> = _isJimmyThinking.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<SnackbarEvent>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val listsFlow = repository.observeLists().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val trashFlow = repository.observeTrashTasks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val rawTasksFlow = _selectedListId.flatMapLatest { listId ->
        if (listId == STARRED_LIST_ID) repository.observeStarredTasks() else repository.observeTasksForList(listId)
    }

    val uiState: StateFlow<TasksUiState> = combine(
        listsFlow, _selectedListId, rawTasksFlow, trashFlow, _isCompletedExpanded, _sortOption, _isDarkTheme, _language, _searchQuery, _sassyMode, _userName, _proxyUrl, _authUser, _isCurvedShelfMode
    ) { values ->
        @Suppress("UNCHECKED_CAST") val lists = values[0] as List<TaskListEntity>
        val selectedId = values[1] as Long
        @Suppress("UNCHECKED_CAST") val allTasks = values[2] as List<TaskEntity>
        @Suppress("UNCHECKED_CAST") val trash = values[3] as List<TaskEntity>
        val completedExpanded = values[4] as Boolean
        val sort = values[5] as SortOption
        val dark = values[6] as Boolean
        val lang = values[7] as AppLanguage
        val query = (values[8] as String).trim()
        val sassy = values[9] as Boolean
        val uName = values[10] as String
        val pUrl = values[11] as String
        val auth = values[12] as AuthUserInfo
        val curvedMode = values[13] as Boolean
        val now = System.currentTimeMillis()

        val effectiveListId = if (selectedId == 0L && lists.isNotEmpty()) lists.first().id else selectedId
        if (effectiveListId != selectedId && effectiveListId != 0L) _selectedListId.value = effectiveListId

        val visibleTasks = allTasks.filter { it.visibleFromMillis <= now || it.isCompleted }
        val allParentsCount = visibleTasks.count { it.parentTaskId == null }
        val completedParentsCount = visibleTasks.count { it.parentTaskId == null && it.isCompleted }

        val activeParents = visibleTasks.filter { parent ->
            !parent.isCompleted && parent.parentTaskId == null && (
                query.isEmpty() || parent.title.contains(query, true) || parent.notes.contains(query, true) ||
                    visibleTasks.any { sub -> sub.parentTaskId == parent.id && sub.title.contains(query, true) }
                )
        }

        val sortedParents = when (sort) {
            SortOption.MY_ORDER -> activeParents.sortedWith(compareBy<TaskEntity> { it.sortOrder }.thenByDescending { it.createdAt })
            SortOption.DUE_DATE -> activeParents.sortedWith(compareBy<TaskEntity> { it.dueDateMillis ?: Long.MAX_VALUE }.thenByDescending { it.createdAt })
            SortOption.STARRED_FIRST -> activeParents.sortedWith(compareByDescending<TaskEntity> { it.isStarred }.thenByDescending { it.createdAt })
            SortOption.PRIORITY_HIGH -> activeParents.sortedWith(compareByDescending<TaskEntity> { it.priority }.thenByDescending { it.createdAt })
        }

        val activeWithSubtasks = sortedParents.map { parent ->
            TaskWithSubtasks(parent, visibleTasks.filter { it.parentTaskId == parent.id }.sortedWith(compareBy<TaskEntity> { it.isCompleted }.thenBy { it.createdAt }))
        }
        val completed = visibleTasks.filter { it.isCompleted && it.parentTaskId == null && (query.isEmpty() || it.title.contains(query, true)) }.sortedByDescending { it.completedAt ?: it.createdAt }

        TasksUiState(
            lists = lists, selectedListId = effectiveListId, activeTasks = activeWithSubtasks, completedTasks = completed,
            trashTasks = trash, isCompletedExpanded = completedExpanded, sortOption = sort, isDarkTheme = dark,
            language = lang, searchQuery = values[8] as String, totalParentTasks = allParentsCount,
            completedParentTasks = completedParentsCount, streakDays = repository.getStreakDays(),
            totalCompletedAllTime = repository.getTotalCompletedAllTime(), sassyMode = sassy,
            userName = uName.ifBlank { auth.name }, geminiProxyUrl = pUrl, authUser = auth, isCurvedShelfMode = curvedMode
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TasksUiState(isDarkTheme = _isDarkTheme.value, language = _language.value, sortOption = _sortOption.value))

    init {
        viewModelScope.launch {
            repository.purgeOldTrash()
            val createdId = repository.ensureDefaultList(getApplication<Application>().getString(R.string.default_list_name))
            if (createdId > 0L) _selectedListId.value = createdId
            if (_authUser.value.isSignedIn) {
                startCloudSync()
            }
            val overdue = repository.getOverdueTasks()
            if (overdue.isNotEmpty()) {
                val names = overdue.take(2).joinToString("، ") { it.title }
                val activeName = _userName.value.ifBlank { _authUser.value.name }
                val msg = if (_sassyMode.value) {
                    GeminiAssistantClient.generateAiJoke("overdue", names, activeName, _language.value, BuildConfig.GEMINI_PROXY_URL)
                        ?: HumorEngine.sassyOverdue(names, activeName, _language.value)
                } else names
                _snackbarEvents.emit(SnackbarEvent.OverdueAlert(msg))
            }
        }
    }

    fun initJimmyGreeting() {
        if (_jimmyMessages.value.isEmpty()) {
            val activeName = _userName.value.ifBlank { _authUser.value.name }
            val lang = _language.value
            _jimmyMessages.value = listOf(ChatMessage(false, HumorEngine.greeting(activeName, lang)))
            viewModelScope.launch {
                val aiGreet = GeminiAssistantClient.generateAiJoke("greeting", "", activeName, lang, BuildConfig.GEMINI_PROXY_URL)
                if (!aiGreet.isNullOrBlank() && _jimmyMessages.value.size == 1 && !_jimmyMessages.value[0].isUser) {
                    _jimmyMessages.value = listOf(ChatMessage(false, aiGreet))
                }
            }
        }
    }

    fun askJimmy(text: String) {
        if (text.isBlank() || _isJimmyThinking.value) return
        _isJimmyThinking.value = true
        _jimmyMessages.value = _jimmyMessages.value + ChatMessage(true, text.trim())
        viewModelScope.launch {
            try {
                val lang = _language.value
                val activeName = _userName.value.ifBlank { _authUser.value.name }
                val historyPairs = _jimmyMessages.value.map { it.isUser to it.text }
                val activeContext = uiState.value.activeTasks.map { it.task.id to it.task.title }
                val result = GeminiAssistantClient.processCommand(text, BuildConfig.GEMINI_PROXY_URL, activeName, lang, historyPairs, activeContext)
                var createdTaskId: Long? = null
                val chips = mutableListOf<JimmyActionChip>()

                if (result.action == "update_task") {
                    val targetId = result.taskId ?: _jimmyMessages.value.lastOrNull { it.taskId != null }?.taskId
                    val existing = targetId?.let { repository.getTaskById(it) }
                    if (existing != null) {
                        val updated = existing.copy(
                            title = result.title.ifBlank { existing.title },
                            notes = result.notes.ifBlank { existing.notes },
                            dueDateMillis = result.dueDateMillis ?: existing.dueDateMillis,
                            hasTime = if (result.dueDateMillis != null) result.hasTime else existing.hasTime,
                            priority = if (result.priority > 0) result.priority else existing.priority,
                            reminderMode = if (result.reminderMode > 0) result.reminderMode else existing.reminderMode,
                            repeatRule = if (result.repeatRule > 0) result.repeatRule else existing.repeatRule
                        )
                        repository.updateTask(updated)
                        createdTaskId = existing.id
                    }
                } else if (result.action == "create_task" && result.title.isNotBlank()) {
                    val fallback = listsFlow.value.firstOrNull()?.id
                    val listId = when { _selectedListId.value > 0L -> _selectedListId.value; fallback != null -> fallback; else -> 1L }
                    val star = (_selectedListId.value == STARRED_LIST_ID)
                    val initialReminder = if (result.dueDateMillis != null && result.reminderMode == 0) 1 else result.reminderMode
                    createdTaskId = repository.addTask(
                        listId = listId, title = result.title, notes = result.notes,
                        dueDateMillis = result.dueDateMillis, hasTime = result.hasTime, isStarred = star,
                        priority = result.priority, reminderMode = initialReminder, repeatRule = result.repeatRule
                    )
                    if (result.dueDateMillis == null) {
                        if (lang == AppLanguage.ARABIC) {
                            chips += JimmyActionChip("⏱️ بعد ساعة", "time", 1)
                            chips += JimmyActionChip("🌆 النهارده 6 م", "time", 2)
                            chips += JimmyActionChip("☀️ بكرة 9 ص", "time", 3)
                        } else {
                            chips += JimmyActionChip("⏱️ In 1h", "time", 1)
                            chips += JimmyActionChip("🌆 Today 6 PM", "time", 2)
                            chips += JimmyActionChip("☀️ Tomorrow 9 AM", "time", 3)
                        }
                    } else if (result.hasTime) {
                        if (lang == AppLanguage.ARABIC) {
                            chips += JimmyActionChip("☀️ صباحاً", "ampm", 0)
                            chips += JimmyActionChip("🌙 مساءً", "ampm", 1)
                        } else {
                            chips += JimmyActionChip("☀️ AM", "ampm", 0)
                            chips += JimmyActionChip("🌙 PM", "ampm", 1)
                        }
                    }
                    if (result.repeatRule == 0) {
                        if (lang == AppLanguage.ARABIC) {
                            chips += JimmyActionChip("🚫 بدون تكرار", "repeat", 0)
                            chips += JimmyActionChip("🔁 يومياً", "repeat", 1)
                            chips += JimmyActionChip("📅 أسبوعياً", "repeat", 2)
                            chips += JimmyActionChip("🗓️ أيام محددة", "repeat", 4)
                        } else {
                            chips += JimmyActionChip("🚫 No repeat", "repeat", 0)
                            chips += JimmyActionChip("🔁 Daily", "repeat", 1)
                            chips += JimmyActionChip("📅 Weekly", "repeat", 2)
                            chips += JimmyActionChip("🗓️ Custom days", "repeat", 4)
                        }
                    }
                    if (lang == AppLanguage.ARABIC) {
                        chips += JimmyActionChip("🔔 إشعار", "reminder", 1)
                        chips += JimmyActionChip("⏰ منبه", "reminder", 2)
                        chips += JimmyActionChip("🔕 بدون", "reminder", 0)
                    } else {
                        chips += JimmyActionChip("🔔 Notify", "reminder", 1)
                        chips += JimmyActionChip("⏰ Alarm", "reminder", 2)
                        chips += JimmyActionChip("🔕 Silent", "reminder", 0)
                    }
                }

                val baseReply = result.reply.ifBlank { HumorEngine.clarifyJoke(activeName, lang) }
                val replyText = if (createdTaskId != null && chips.isNotEmpty()) {
                    val hint = if (lang == AppLanguage.ARABIC) "\nكمل التفاصيل (صباحاً/مساءً، التكرار، التنبيه) 👇" else "\nComplete details (AM/PM, repeat, reminder) below 👇"
                    baseReply + hint
                } else baseReply

                _jimmyMessages.value = _jimmyMessages.value + ChatMessage(false, replyText, createdTaskId, chips)
            } finally {
                _isJimmyThinking.value = false
            }
        }
    }

    fun applyJimmyChip(taskId: Long, chip: JimmyActionChip) {
        viewModelScope.launch {
            val task = repository.getTaskById(taskId) ?: return@launch
            val lang = _language.value
            val cal = java.util.Calendar.getInstance()
            val updated = when (chip.type) {
                "reminder" -> {
                    val ensuredDue = if (chip.value > 0 && task.dueDateMillis == null) {
                        cal.apply { add(java.util.Calendar.HOUR_OF_DAY, 1) }.timeInMillis
                    } else task.dueDateMillis
                    task.copy(
                        reminderMode = chip.value,
                        dueDateMillis = ensuredDue,
                        hasTime = task.hasTime || ensuredDue != null
                    )
                }
                "time" -> {
                    when (chip.value) {
                        1 -> cal.add(java.util.Calendar.HOUR_OF_DAY, 1)
                        2 -> { cal.set(java.util.Calendar.HOUR_OF_DAY, 18); cal.set(java.util.Calendar.MINUTE, 0); cal.set(java.util.Calendar.SECOND, 0); if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(java.util.Calendar.DAY_OF_YEAR, 1) }
                        else -> { cal.add(java.util.Calendar.DAY_OF_YEAR, 1); cal.set(java.util.Calendar.HOUR_OF_DAY, 9); cal.set(java.util.Calendar.MINUTE, 0); cal.set(java.util.Calendar.SECOND, 0) }
                    }
                    task.copy(dueDateMillis = cal.timeInMillis, hasTime = true, reminderMode = if (task.reminderMode == 0) 1 else task.reminderMode)
                }
                "ampm" -> {
                    cal.timeInMillis = task.dueDateMillis ?: System.currentTimeMillis()
                    val h12 = cal.get(java.util.Calendar.HOUR_OF_DAY) % 12
                    cal.set(java.util.Calendar.HOUR_OF_DAY, if (chip.value == 1) h12 + 12 else h12)
                    if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                    task.copy(dueDateMillis = cal.timeInMillis, hasTime = true)
                }
                "repeat" -> task.copy(repeatRule = chip.value)
                "weekday" -> {
                    val bit = 1 shl chip.value
                    val nextMask = task.repeatDaysMask xor bit
                    task.copy(repeatRule = 4, repeatDaysMask = nextMask)
                }
                else -> task
            }
            repository.updateTask(updated)
            val confirm = if (lang == AppLanguage.ARABIC) "تمام! ظبطت «${task.title}» على: ${chip.label} ✅" else "Done! Updated «${task.title}» to: ${chip.label} ✅"
            val extraDayChips = if (chip.type == "repeat" && chip.value == 4) {
                val names = if (lang == AppLanguage.ARABIC) listOf("أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت") else listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                names.mapIndexed { idx, label -> JimmyActionChip(label, "weekday", idx) }
            } else emptyList()
            _jimmyMessages.value = _jimmyMessages.value.map { msg ->
                if (msg.taskId == taskId) msg.copy(chips = if (chip.type == "weekday") msg.chips else msg.chips.filterNot { it.type == chip.type }) else msg
            } + ChatMessage(false, confirm, if (extraDayChips.isNotEmpty()) taskId else null, extraDayChips)
        }
    }

    fun postponeTodayToTomorrow() {
        viewModelScope.launch {
            val count = repository.postponeTodayTasksToTomorrow()
            val activeName = _userName.value.ifBlank { _authUser.value.name }
            val joke = HumorEngine.lazyPostponeJoke(count, activeName, _language.value)
            _jimmyMessages.value = _jimmyMessages.value + ChatMessage(false, joke)
            _snackbarEvents.emit(SnackbarEvent.InfoMessage(joke))
        }
    }

    fun selectList(listId: Long) { _selectedListId.value = listId }
    fun updateSearchQuery(query: String) { _searchQuery.value = query }
    fun toggleCompletedSection() { _isCompletedExpanded.value = !_isCompletedExpanded.value }
    fun toggleTheme() { val next = !_isDarkTheme.value; _isDarkTheme.value = next; repository.saveDarkTheme(next) }
    fun toggleCurvedShelfMode() { val next = !_isCurvedShelfMode.value; _isCurvedShelfMode.value = next; repository.saveCurvedShelfMode(next) }
    fun setLanguage(lang: AppLanguage) { _language.value = lang; repository.saveLanguage(lang) }
    fun setSortOption(option: SortOption) { _sortOption.value = option; repository.saveSortOption(option) }
    fun updateDisplayName(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        _userName.value = clean
        repository.saveUserName(clean)
        viewModelScope.launch { repository.authHelper.updateDisplayName(clean) }
    }

    fun setSassyMode(enabled: Boolean) { _sassyMode.value = enabled; repository.saveSassyMode(enabled) }
    fun saveGeminiProxyUrl(url: String) { _proxyUrl.value = url.trim(); repository.saveGeminiProxyUrl(url) }

    fun swapTaskOrder(a: TaskEntity, b: TaskEntity) {
        viewModelScope.launch { _sortOption.value = SortOption.MY_ORDER; repository.saveSortOption(SortOption.MY_ORDER); repository.swapTaskOrder(a, b) }
    }

    fun createList(name: String) { if (name.isNotBlank()) viewModelScope.launch { _selectedListId.value = repository.createList(name, listsFlow.value.size) } }
    fun renameList(list: TaskListEntity, newName: String) { if (newName.isNotBlank()) viewModelScope.launch { repository.renameList(list, newName) } }
    fun toggleListLock(list: TaskListEntity) { viewModelScope.launch { repository.toggleListLock(list) } }
    fun deleteList(list: TaskListEntity) {
        viewModelScope.launch { repository.deleteList(list); _selectedListId.value = listsFlow.value.firstOrNull { it.id != list.id }?.id ?: STARRED_LIST_ID }
    }

    fun addTask(
        title: String, notes: String = "", dueDateMillis: Long? = null, hasTime: Boolean = false,
        isStarred: Boolean = false, priority: Int = 0, reminderMode: Int = 0,
        repeatRule: Int = 0, repeatDaysMask: Int = 0, alarmSoundUri: String = "",
        targetListId: Long? = null, parentTaskId: Long? = null
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val fallback = listsFlow.value.firstOrNull()?.id ?: return@launch
            val listId = when { targetListId != null && targetListId > 0L -> targetListId; _selectedListId.value > 0L -> _selectedListId.value; else -> fallback }
            val star = isStarred || (_selectedListId.value == STARRED_LIST_ID && parentTaskId == null)
            repository.addTask(listId, title, notes, dueDateMillis, hasTime, star, priority, reminderMode, repeatRule, repeatDaysMask, alarmSoundUri, parentTaskId)
        }
    }

    fun addTemplateTasks(titles: List<String>) {
        viewModelScope.launch {
            val fallback = listsFlow.value.firstOrNull()?.id ?: return@launch
            val listId = if (_selectedListId.value > 0L) _selectedListId.value else fallback
            titles.forEach { t -> repository.addTask(listId = listId, title = t) }
        }
    }

    fun updateTask(task: TaskEntity) { viewModelScope.launch { repository.updateTask(task) } }

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            val updated = repository.toggleTaskCompleted(task)
            if (updated.isCompleted && updated.parentTaskId == null) {
                val activeName = _userName.value.ifBlank { _authUser.value.name }
                if (_sassyMode.value && uiState.value.activeTasks.size <= 1) {
                    val aiDone = GeminiAssistantClient.generateAiJoke("all_completed", updated.title, activeName, _language.value, BuildConfig.GEMINI_PROXY_URL) ?: HumorEngine.allCompletedJoke(activeName, _language.value)
                    _snackbarEvents.emit(SnackbarEvent.InfoMessage(aiDone))
                } else {
                    _snackbarEvents.emit(SnackbarEvent.TaskCompleted(updated))
                }
            }
        }
    }

    fun toggleTaskStarred(task: TaskEntity) { viewModelScope.launch { repository.toggleTaskStarred(task) } }
    fun deleteTask(task: TaskEntity) { viewModelScope.launch { repository.softDeleteTask(task); _snackbarEvents.emit(SnackbarEvent.TaskDeleted(task)) } }
    fun undoCompletion(task: TaskEntity) { viewModelScope.launch { repository.updateTask(task.copy(isCompleted = false, completedAt = null)) } }
    fun restoreFromTrash(taskId: Long) { viewModelScope.launch { repository.restoreFromTrash(taskId) } }
    fun emptyTrash() { viewModelScope.launch { repository.emptyTrash() } }
    fun completeAllInCurrentList() { val id = _selectedListId.value; if (id > 0L) viewModelScope.launch { repository.completeAllInList(id) } }
    fun deleteAllInCurrentList() { val id = _selectedListId.value; if (id > 0L) viewModelScope.launch { repository.deleteAllInList(id) } }
    fun deleteAllCompletedInCurrentList() { val id = _selectedListId.value; if (id > 0L) viewModelScope.launch { repository.deleteCompletedInList(id) } }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()
    fun importBackupJson(json: String, onDone: (Int) -> Unit) { viewModelScope.launch { onDone(runCatching { repository.importBackupJson(json) }.getOrDefault(0)) } }

    private fun startCloudSync() {
        viewModelScope.launch {
            repository.pullAndMergeFromCloud()
            repository.syncToCloud()
            repository.authHelper.startRealtimeSync(
                onListsChanged = { lists ->
                    viewModelScope.launch { repository.mergeCloudLists(lists) }
                },
                onTasksChanged = { tasks ->
                    viewModelScope.launch { repository.mergeCloudTasks(tasks) }
                }
            )
        }
    }

    override fun onCleared() {
        repository.authHelper.stopRealtimeSync()
        super.onCleared()
    }

    fun signInWithEmail(email: String, pass: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.authHelper.signInWithEmail(email, pass)
            res.onSuccess {
                _authUser.value = it
                startCloudSync()
                onResult(null)
            }.onFailure { onResult(it.localizedMessage) }
        }
    }

    fun signUpWithEmail(name: String, email: String, pass: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            _userName.value = name.trim(); repository.saveUserName(name)
            val res = repository.authHelper.signUpWithEmail(name, email, pass)
            res.onSuccess {
                _authUser.value = it
                startCloudSync()
                onResult(null)
            }.onFailure { onResult(it.localizedMessage) }
        }
    }

    fun sendPasswordReset(email: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.authHelper.sendPasswordReset(email)
            res.onSuccess { onResult(null) }.onFailure { onResult(it.localizedMessage) }
        }
    }

    fun signInWithGoogleToken(idToken: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.authHelper.signInWithGoogleToken(idToken)
            res.onSuccess {
                _authUser.value = it
                if (_userName.value.isBlank() && it.name.isNotBlank()) {
                    _userName.value = it.name
                    repository.saveUserName(it.name)
                }
                startCloudSync()
                onResult(null)
            }.onFailure { onResult(it.localizedMessage) }
        }
    }

    fun signOut() {
        repository.authHelper.signOut()
        _authUser.value = repository.authHelper.currentUser()
    }
}
