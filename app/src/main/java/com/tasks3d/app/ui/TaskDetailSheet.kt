package com.tasks3d.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.app.Activity
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailSheet(
    taskWithSubtasks: TaskWithSubtasks?, lists: List<TaskListEntity>, currentListId: Long, onDismiss: () -> Unit,
    onSaveNew: (String, String, Long?, Boolean, Boolean, Int, Int, Int, Int, String, Long) -> Unit,
    onUpdateExisting: (TaskEntity) -> Unit, onAddSubtask: (Long, Long, String) -> Unit,
    onToggleSubtask: (TaskEntity) -> Unit, onDeleteSubtask: (TaskEntity) -> Unit, onDeleteTask: (TaskEntity) -> Unit
) {
    val existing = taskWithSubtasks?.task; val isEditing = existing != null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current; val strings = LocalStrings.current

    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: "") }
    var dueMillis by remember(existing?.id) { mutableStateOf(existing?.dueDateMillis) }
    var hasTime by remember(existing?.id) { mutableStateOf(existing?.hasTime ?: false) }
    var isStarred by remember(existing?.id) { mutableStateOf(existing?.isStarred ?: (currentListId == STARRED_LIST_ID)) }
    var priority by remember(existing?.id) { mutableIntStateOf(existing?.priority ?: 0) }
    var reminderMode by remember(existing?.id) { mutableIntStateOf(existing?.reminderMode ?: 0) }
    var repeatRule by remember(existing?.id) { mutableIntStateOf(existing?.repeatRule ?: 0) }
    var repeatDaysMask by remember(existing?.id) { mutableIntStateOf(existing?.repeatDaysMask ?: 0) }
    var alarmSoundUri by remember(existing?.id) { mutableStateOf(existing?.alarmSoundUri ?: "default_alarm") }
    var selectedListId by remember(existing?.id) { mutableStateOf(existing?.listId ?: lists.firstOrNull { it.id == currentListId }?.id ?: lists.firstOrNull()?.id ?: 1L) }

    var newSubtaskText by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showListMenu by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }
    val audioPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri != null) alarmSoundUri = uri.toString()
        }
    }

    fun ensureNotificationPermissionAndSet(mode: Int) {
        if (mode > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (mode > 0 && dueMillis == null) { dueMillis = defaultNextHourMillis(); hasTime = true }
        if (mode == 1 && (alarmSoundUri.isEmpty() || alarmSoundUri == "default_alarm")) {
            alarmSoundUri = "notification"
        } else if (mode == 2 && (alarmSoundUri.isEmpty() || alarmSoundUri == "notification")) {
            alarmSoundUri = "default_alarm"
        }
        reminderMode = mode
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showListMenu = true }) { Icon(Icons.Rounded.DriveFileMove, strings.moveToList) }
                    Text(lists.firstOrNull { it.id == selectedListId }?.name ?: strings.defaultListName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { showListMenu = true })
                    DropdownMenu(expanded = showListMenu, onDismissRequest = { showListMenu = false }) {
                        lists.forEach { list -> DropdownMenuItem(text = { Text(list.name) }, onClick = { selectedListId = list.id; showListMenu = false }) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { isStarred = !isStarred }) { Icon(if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder, null, tint = if (isStarred) StarGold else MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (existing != null) IconButton(onClick = { onDeleteTask(existing); onDismiss() }) { Icon(Icons.Rounded.DeleteOutline, strings.delete, tint = MaterialTheme.colorScheme.error) }
                }
            }

            OutlinedTextField(value = title, onValueChange = { title = it }, placeholder = { Text(strings.taskTitleHint) }, maxLines = 3, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = notes, onValueChange = { notes = it }, placeholder = { Text(strings.taskNotesHint) }, leadingIcon = { Icon(Icons.Rounded.Notes, null) }, minLines = 2, maxLines = 4, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AssistChip(onClick = { dueMillis = presetDateMillis(0); hasTime = false }, label = { Text(strings.today) })
                AssistChip(onClick = { dueMillis = presetDateMillis(1); hasTime = false }, label = { Text(strings.tomorrow) })
                AssistChip(onClick = { dueMillis = presetDateMillis(7); hasTime = false }, label = { Text(strings.nextWeek) })
                AssistChip(onClick = { showDatePicker = true }, leadingIcon = { Icon(Icons.Rounded.CalendarToday, null, Modifier.size(16.dp)) }, label = { Text(if (dueMillis != null) formatDueDate(dueMillis!!, hasTime) else strings.addDateTime) })
                if (dueMillis != null) {
                    AssistChip(onClick = { showTimePicker = true }, leadingIcon = { Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp)) }, label = { Text(formatTime12h(dueMillis!!)) })
                    IconButton(onClick = { dueMillis = null; hasTime = false; reminderMode = 0 }) { Icon(Icons.Rounded.Close, strings.clearDate, Modifier.size(18.dp)) }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.reminderLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterChip(selected = reminderMode == 0, onClick = { ensureNotificationPermissionAndSet(0) }, label = { Text(strings.reminderOff) })
                FilterChip(selected = reminderMode == 1, onClick = { ensureNotificationPermissionAndSet(1) }, leadingIcon = { Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(16.dp)) }, label = { Text(strings.reminderNotification) })
                FilterChip(selected = reminderMode == 2, onClick = { ensureNotificationPermissionAndSet(2) }, leadingIcon = { Icon(Icons.Rounded.Alarm, null, Modifier.size(16.dp)) }, label = { Text(strings.reminderAlarm) })
            }

            if (reminderMode == 1 || reminderMode == 2) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.MusicNote, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    FilterChip(selected = alarmSoundUri == "default_alarm" || alarmSoundUri.isEmpty(), onClick = { alarmSoundUri = "default_alarm" }, label = { Text(strings.soundDefaultAlarm) })
                    FilterChip(selected = alarmSoundUri == "ringtone", onClick = { alarmSoundUri = "ringtone" }, label = { Text(strings.soundRingtone) })
                    FilterChip(selected = alarmSoundUri == "notification", onClick = { alarmSoundUri = "notification" }, label = { Text(strings.soundNotification) })
                    val isCustom = alarmSoundUri.startsWith("content://")
                    AssistChip(onClick = { audioPickerLauncher.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, strings.soundPickFromPhone)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            if (alarmSoundUri.startsWith("content://")) {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(alarmSoundUri))
                            }
                        }) }, leadingIcon = { Icon(Icons.Rounded.AudioFile, null, Modifier.size(16.dp)) }, label = { Text(if (isCustom) strings.soundCustomSelected else strings.soundPickFromPhone) })
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Repeat, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterChip(selected = repeatRule == 0, onClick = { repeatRule = 0 }, label = { Text(strings.repeatNone) })
                FilterChip(selected = repeatRule == 1, onClick = { repeatRule = 1 }, label = { Text(strings.repeatDaily) })
                FilterChip(selected = repeatRule == 2, onClick = { repeatRule = 2 }, label = { Text(strings.repeatWeekly) })
                FilterChip(selected = repeatRule == 3, onClick = { repeatRule = 3 }, label = { Text(strings.repeatMonthly) })
                FilterChip(selected = repeatRule == 4, onClick = { repeatRule = 4 }, label = { Text(strings.repeatCustomDays) })
            }

            if (repeatRule == 4) {
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    strings.dayNamesShort.forEachIndexed { dayIdx, dayLabel ->
                        val bit = 1 shl dayIdx; val selected = (repeatDaysMask and bit) != 0
                        FilterChip(selected = selected, onClick = { repeatDaysMask = if (selected) repeatDaysMask and bit.inv() else repeatDaysMask or bit }, label = { Text(dayLabel) })
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.priorityLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterChip(selected = priority == 0, onClick = { priority = 0 }, label = { Text(strings.priorityNormal) })
                FilterChip(selected = priority == 1, onClick = { priority = 1 }, label = { Text(strings.priorityMedium) })
                FilterChip(selected = priority == 2, onClick = { priority = 2 }, label = { Text(strings.priorityHigh) })
            }

            if (existing != null) {
                Spacer(Modifier.height(14.dp)); HorizontalDivider(); Spacer(Modifier.height(10.dp))
                Text(strings.addSubtask, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                taskWithSubtasks.subtasks.forEach { sub ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Animated3DCheckbox(sub.isCompleted, { onToggleSubtask(sub) }, size = 20.dp); Spacer(Modifier.width(6.dp))
                        Text(sub.title, style = MaterialTheme.typography.bodyMedium, textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onDeleteSubtask(sub) }) { Icon(Icons.Rounded.Close, strings.delete, Modifier.size(18.dp)) }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newSubtaskText, onValueChange = { newSubtaskText = it }, placeholder = { Text(strings.subtaskHint) }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { if (newSubtaskText.isNotBlank()) { onAddSubtask(existing.id, selectedListId, newSubtaskText); newSubtaskText = "" } }) { Icon(Icons.Rounded.Add, strings.addSubtask) }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(strings.cancel) }
                Spacer(Modifier.width(8.dp))
                Button(enabled = title.isNotBlank(), onClick = {
                    if (isEditing && existing != null) {
                        onUpdateExisting(existing.copy(title = title.trim(), notes = notes.trim(), dueDateMillis = dueMillis, hasTime = hasTime, isStarred = isStarred, priority = priority, reminderMode = reminderMode, repeatRule = repeatRule, repeatDaysMask = repeatDaysMask, alarmSoundUri = alarmSoundUri, listId = selectedListId))
                    } else {
                        onSaveNew(title, notes, dueMillis, hasTime, isStarred, priority, reminderMode, repeatRule, repeatDaysMask, alarmSoundUri, selectedListId)
                    }
                    onDismiss()
                }) { Text(strings.save) }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dueMillis ?: System.currentTimeMillis())
        DatePickerDialog(onDismissRequest = { showDatePicker = false }, confirmButton = {
            TextButton(onClick = {
                datePickerState.selectedDateMillis?.let { picked ->
                    val cal = Calendar.getInstance().apply { timeInMillis = picked }
                    if (hasTime && dueMillis != null) { val oldCal = Calendar.getInstance().apply { timeInMillis = dueMillis!! }; cal.set(Calendar.HOUR_OF_DAY, oldCal.get(Calendar.HOUR_OF_DAY)); cal.set(Calendar.MINUTE, oldCal.get(Calendar.MINUTE)) }
                    else { cal.set(Calendar.HOUR_OF_DAY, 9); cal.set(Calendar.MINUTE, 0) }
                    dueMillis = cal.timeInMillis
                }
                showDatePicker = false
            }) { Text(strings.save) }
        }, dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) } }) { DatePicker(state = datePickerState) }
    }

    if (showTimePicker && dueMillis != null) {
        val currentCal = Calendar.getInstance().apply { timeInMillis = dueMillis!! }
        val timePickerState = rememberTimePickerState(if (hasTime) currentCal.get(Calendar.HOUR_OF_DAY) else 9, if (hasTime) currentCal.get(Calendar.MINUTE) else 0, false)
        var useKeyboardInput by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.addDateTime, style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { useKeyboardInput = !useKeyboardInput }) {
                        Icon(if (useKeyboardInput) Icons.Rounded.Schedule else Icons.Rounded.Keyboard, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = dueMillis!!; set(Calendar.HOUR_OF_DAY, timePickerState.hour); set(Calendar.MINUTE, timePickerState.minute); set(Calendar.SECOND, 0) }
                    dueMillis = cal.timeInMillis; hasTime = true; showTimePicker = false
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text(strings.cancel) } },
            text = {
                if (useKeyboardInput) TimeInput(state = timePickerState)
                else TimePicker(state = timePickerState)
            }
        )
    }
}

private fun defaultNextHourMillis(): Long = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
private fun presetDateMillis(daysAhead: Int): Long = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysAhead); set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
fun formatTime12h(millis: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
fun formatDueDate(millis: Long, hasTime: Boolean): String = SimpleDateFormat(if (hasTime) "EEE, d MMM • h:mm a" else "EEE, d MMM", Locale.getDefault()).format(Date(millis))
