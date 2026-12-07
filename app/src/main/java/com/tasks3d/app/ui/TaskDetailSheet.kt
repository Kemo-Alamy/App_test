package com.tasks3d.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.tasks3d.app.data.TaskEntity
import com.tasks3d.app.data.TaskListEntity
import com.tasks3d.app.ui.components.Animated3DCheckbox
import com.tasks3d.app.ui.theme.LocalStrings
import com.tasks3d.app.ui.theme.StarGold
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailSheet(
    taskWithSubtasks: TaskWithSubtasks?,
    lists: List<TaskListEntity>,
    currentListId: Long,
    onDismiss: () -> Unit,
    onSaveNew: (
        title: String,
        notes: String,
        dueMillis: Long?,
        hasTime: Boolean,
        isStarred: Boolean,
        priority: Int,
        reminderMode: Int,
        repeatRule: Int,
        repeatDaysMask: Int,
        alarmSoundUri: String,
        listId: Long
    ) -> Unit,
    onUpdateExisting: (TaskEntity) -> Unit,
    onAddSubtask: (parentId: Long, listId: Long, title: String) -> Unit,
    onToggleSubtask: (TaskEntity) -> Unit,
    onDeleteSubtask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit
) {
    val existing = taskWithSubtasks?.task
    val isEditing = existing != null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val strings = LocalStrings.current

    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: "") }
    var dueMillis by remember(existing?.id) { mutableStateOf(existing?.dueDateMillis) }
    var hasTime by remember(existing?.id) { mutableStateOf(existing?.hasTime ?: false) }
    var isStarred by remember(existing?.id) {
        mutableStateOf(existing?.isStarred ?: (currentListId == STARRED_LIST_ID))
    }
    var priority by remember(existing?.id) { mutableIntStateOf(existing?.priority ?: 0) }
    var reminderMode by remember(existing?.id) { mutableIntStateOf(existing?.reminderMode ?: 0) }
    var repeatRule by remember(existing?.id) { mutableIntStateOf(existing?.repeatRule ?: 0) }
    var repeatDaysMask by remember(existing?.id) { mutableIntStateOf(existing?.repeatDaysMask ?: 0) }
    var alarmSoundUri by remember(existing?.id) { mutableStateOf(existing?.alarmSoundUri ?: "default_alarm") }
    var selectedListId by remember(existing?.id) {
        mutableStateOf(
            existing?.listId ?: lists.firstOrNull { it.id == currentListId }?.id
            ?: lists.firstOrNull()?.id ?: 1L
        )
    }

    var newSubtaskText by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showListMenu by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            alarmSoundUri = uri.toString()
        }
    }

    fun ensureNotificationPermissionAndSet(mode: Int) {
        if (mode > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (mode > 0 && dueMillis == null) {
            dueMillis = defaultNextHourMillis()
            hasTime = true
        }
        reminderMode = mode
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showListMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DriveFileMove,
                            contentDescription = strings.moveToList
                        )
                    }
                    Text(
                        text = lists.firstOrNull { it.id == selectedListId }?.name
                            ?: strings.defaultListName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { showListMenu = true }
                    )
                    DropdownMenu(
                        expanded = showListMenu,
                        onDismissRequest = { showListMenu = false }
                    ) {
                        lists.forEach { list ->
                            DropdownMenuItem(
                                text = { Text(list.name) },
                                onClick = {
                                    selectedListId = list.id
                                    showListMenu = false
                                }
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { isStarred = !isStarred }) {
                        Icon(
                            imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = null,
                            tint = if (isStarred) StarGold else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (existing != null) {
                        IconButton(onClick = {
                            onDeleteTask(existing)
                            onDismiss()
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = strings.delete,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text(strings.taskTitleHint) },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                placeholder = { Text(strings.taskNotesHint) },
                leadingIcon = { Icon(Icons.Rounded.Notes, contentDescription = null) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = {
                        dueMillis = presetDateMillis(0)
                        hasTime = false
                    },
                    label = { Text(strings.today) }
                )
                AssistChip(
                    onClick = {
                        dueMillis = presetDateMillis(1)
                        hasTime = false
                    },
                    label = { Text(strings.tomorrow) }
                )
                AssistChip(
                    onClick = {
                        dueMillis = presetDateMillis(7)
                        hasTime = false
                    },
                    label = { Text(strings.nextWeek) }
                )
                AssistChip(
                    onClick = { showDatePicker = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            if (dueMillis != null) {
                                formatDueDate(dueMillis!!, hasTime)
                            } else {
                                strings.addDateTime
                            }
                        )
                    }
                )
                if (dueMillis != null) {
                    AssistChip(
                        onClick = { showTimePicker = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(formatTime12h(dueMillis!!)) }
                    )
                    IconButton(onClick = {
                        dueMillis = null
                        hasTime = false
                        reminderMode = 0
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.clearDate,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.reminderLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilterChip(
                    selected = reminderMode == 0,
                    onClick = { ensureNotificationPermissionAndSet(0) },
                    label = { Text(strings.reminderOff) }
                )
                FilterChip(
                    selected = reminderMode == 1,
                    onClick = { ensureNotificationPermissionAndSet(1) },
                    leadingIcon = {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(strings.reminderNotification) }
                )
                FilterChip(
                    selected = reminderMode == 2,
                    onClick = { ensureNotificationPermissionAndSet(2) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(strings.reminderAlarm) }
                )
            }

            if (reminderMode == 2) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    FilterChip(
                        selected = alarmSoundUri == "default_alarm" || alarmSoundUri.isEmpty(),
                        onClick = { alarmSoundUri = "default_alarm" },
                        label = { Text(strings.soundDefaultAlarm) }
                    )
                    FilterChip(
                        selected = alarmSoundUri == "ringtone",
                        onClick = { alarmSoundUri = "ringtone" },
                        label = { Text(strings.soundRingtone) }
                    )
                    FilterChip(
                        selected = alarmSoundUri == "notification",
                        onClick = { alarmSoundUri = "notification" },
                        label = { Text(strings.soundNotification) }
                    )
                    val isCustom = alarmSoundUri.startsWith("content://")
                    AssistChip(
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                        leadingIcon = {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(if (isCustom) strings.soundCustomSelected else strings.soundPickFromPhone)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilterChip(
                    selected = repeatRule == 0,
                    onClick = { repeatRule = 0 },
                    label = { Text(strings.repeatNone) }
                )
                FilterChip(
                    selected = repeatRule == 1,
                    onClick = { repeatRule = 1 },
                    label = { Text(strings.repeatDaily) }
                )
                FilterChip(
                    selected = repeatRule == 2,
                    onClick = { repeatRule = 2 },
                    label = { Text(strings.repeatWeekly) }
                )
                FilterChip(
                    selected = repeatRule == 3,
                    onClick = { repeatRule = 3 },
                    label = { Text(strings.repeatMonthly) }
                )
                FilterChip(
                    selected = repeatRule == 4,
                    onClick = { repeatRule = 4 },
                    label = { Text(strings.repeatCustomDays) }
                )
            }

            if (repeatRule == 4) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    strings.dayNamesShort.forEachIndexed { dayIdx, dayLabel ->
                        val bit = 1 shl dayIdx
                        val selected = (repeatDaysMask and bit) != 0
                        FilterChip(
                            selected = selected,
                            onClick = {
                                repeatDaysMask = if (selected) {
                                    repeatDaysMask and bit.inv()
                                } else {
                                    repeatDaysMask or bit
                                }
                            },
                            label = { Text(dayLabel) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.priorityLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilterChip(
                    selected = priority == 0,
                    onClick = { priority = 0 },
                    label = { Text(strings.priorityNormal) }
                )
                FilterChip(
                    selected = priority == 1,
                    onClick = { priority = 1 },
                    label = { Text(strings.priorityMedium) }
                )
                FilterChip(
                    selected = priority == 2,
                    onClick = { priority = 2 },
                    label = { Text(strings.priorityHigh) }
                )
            }

            if (existing != null) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = strings.addSubtask,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))

                taskWithSubtasks.subtasks.forEach { sub ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Animated3DCheckbox(
                            checked = sub.isCompleted,
                            onCheckedChange = { onToggleSubtask(sub) },
                            size = 20.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = sub.title,
                            style = MaterialTheme.typography.bodyMedium,
                            textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteSubtask(sub) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.delete,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newSubtaskText,
                        onValueChange = { newSubtaskText = it },
                        placeholder = { Text(strings.subtaskHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (newSubtaskText.isNotBlank()) {
                                onAddSubtask(existing.id, selectedListId, newSubtaskText)
                                newSubtaskText = ""
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = strings.addSubtask
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(strings.cancel)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        if (isEditing && existing != null) {
                            onUpdateExisting(
                                existing.copy(
                                    title = title.trim(),
                                    notes = notes.trim(),
                                    dueDateMillis = dueMillis,
                                    hasTime = hasTime,
                                    isStarred = isStarred,
                                    priority = priority,
                                    reminderMode = reminderMode,
                                    repeatRule = repeatRule,
                                    repeatDaysMask = repeatDaysMask,
                                    alarmSoundUri = alarmSoundUri,
                                    listId = selectedListId
                                )
                            )
                        } else {
                            onSaveNew(
                                title,
                                notes,
                                dueMillis,
                                hasTime,
                                isStarred,
                                priority,
                                reminderMode,
                                repeatRule,
                                repeatDaysMask,
                                alarmSoundUri,
                                selectedListId
                            )
                        }
                        onDismiss()
                    }
                ) {
                    Text(strings.save)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = dueMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { picked ->
                        val cal = Calendar.getInstance().apply { timeInMillis = picked }
                        if (hasTime && dueMillis != null) {
                            val oldCal = Calendar.getInstance().apply { timeInMillis = dueMillis!! }
                            cal.set(Calendar.HOUR_OF_DAY, oldCal.get(Calendar.HOUR_OF_DAY))
                            cal.set(Calendar.MINUTE, oldCal.get(Calendar.MINUTE))
                        } else {
                            cal.set(Calendar.HOUR_OF_DAY, 9)
                            cal.set(Calendar.MINUTE, 0)
                        }
                        dueMillis = cal.timeInMillis
                    }
                    showDatePicker = false
                }) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(strings.cancel)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker && dueMillis != null) {
        val currentCal = Calendar.getInstance().apply { timeInMillis = dueMillis!! }
        val timePickerState = rememberTimePickerState(
            initialHour = if (hasTime) currentCal.get(Calendar.HOUR_OF_DAY) else 9,
            initialMinute = if (hasTime) currentCal.get(Calendar.MINUTE) else 0,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = dueMillis!!
                        set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                        set(Calendar.MINUTE, timePickerState.minute)
                        set(Calendar.SECOND, 0)
                    }
                    dueMillis = cal.timeInMillis
                    hasTime = true
                    showTimePicker = false
                }) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(strings.cancel)
                }
            },
            text = {
                TimePicker(state = timePickerState)
            }
        )
    }
}

private fun defaultNextHourMillis(): Long {
    return Calendar.getInstance().apply {
        add(Calendar.HOUR_OF_DAY, 1)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
    }.timeInMillis
}

private fun presetDateMillis(daysAhead: Int): Long {
    return Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, daysAhead)
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
    }.timeInMillis
}

fun formatTime12h(millis: Long): String {
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
}

fun formatDueDate(millis: Long, hasTime: Boolean): String {
    val pattern = if (hasTime) "EEE, d MMM • h:mm a" else "EEE, d MMM"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
}
