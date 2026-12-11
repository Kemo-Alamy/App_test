package com.tasks3d.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

class CrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = intent.getStringExtra(EXTRA_TRACE) ?: runCatching { File(filesDir, "last_crash.txt").readText() }.getOrNull() ?: "Unknown error"
        setContent {
            MaterialTheme {
                Column(modifier = Modifier.fillMaxSize().background(Color(0xFF121316)).statusBarsPadding().padding(16.dp)) {
                    Text("Crash Report / تقرير الخطأ", color = Color(0xFFEF4444), fontSize = 20.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = {
                            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("CrashLog", trace))
                            Toast.makeText(this@CrashActivity, "Copied!", Toast.LENGTH_SHORT).show()
                        }) { Text("نسخ الخطأ / Copy") }
                        OutlinedButton(onClick = {
                            startActivity(Intent(this@CrashActivity, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK) })
                            finish()
                        }) { Text("إعادة التشغيل / Restart", color = Color.White) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(trace, color = Color(0xFFE5E7EB), fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()))
                }
            }
        }
    }
    companion object { const val EXTRA_TRACE = "extra_trace" }
}
