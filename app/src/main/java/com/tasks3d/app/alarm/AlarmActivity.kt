package com.tasks3d.app.alarm

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tasks3d.app.data.TasksRepository
import com.tasks3d.app.ui.theme.ArStrings
import com.tasks3d.app.ui.theme.EnStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val taskId = intent.getLongExtra(TaskReminderReceiver.EXTRA_TASK_ID, 0L)
        val title = intent.getStringExtra(TaskReminderReceiver.EXTRA_TITLE) ?: ""
        val notes = intent.getStringExtra(TaskReminderReceiver.EXTRA_NOTES).orEmpty()

        val repo = TasksRepository(this)
        val strings = if (repo.getSavedLanguage().code == "en") EnStrings else ArStrings

        setContent {
            MaterialTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF121316))
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = Color(0xFFD4A373),
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = strings.alarmTitleHeader,
                        color = Color(0xFF9CA3AF),
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = title.ifBlank { strings.appName },
                        color = Color(0xFFF3F4F6),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    if (notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = notes,
                            color = Color(0xFF9CA3AF),
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(modifier = Modifier.height(42.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                stopService(Intent(this@AlarmActivity, AlarmSoundService::class.java))
                                finish()
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = Color(0xFFF3F4F6))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(strings.stopAlarm, color = Color(0xFFF3F4F6))
                        }

                        Button(
                            onClick = {
                                stopService(Intent(this@AlarmActivity, AlarmSoundService::class.java))
                                if (taskId > 0L) {
                                    CoroutineScope(Dispatchers.IO).launch {
                                        repo.markTaskCompletedById(taskId)
                                    }
                                }
                                finish()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5E3C)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(strings.markComplete, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
