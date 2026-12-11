package com.tasks3d.app.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.tasks3d.app.BuildConfig
import com.tasks3d.app.data.GeminiAssistantClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.speech.tts.Voice
import java.util.Locale
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.tasks3d.app.data.AppLanguage
import com.tasks3d.app.ui.theme.LocalStrings
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeminiAssistantSheet(
    viewModel: TasksViewModel,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val messages by viewModel.jimmyMessages.collectAsState()
    val isThinking by viewModel.isJimmyThinking.collectAsState()
    val listState = rememberLazyListState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var input by remember { mutableStateOf("") }

    var isLiveListening by remember { mutableStateOf(false) }
    var liveSpeechText by remember { mutableStateOf("") }
    var speechUpdateTick by remember { mutableLongStateOf(0L) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var speakReplies by remember { mutableStateOf(true) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        val hasGoogleTts = runCatching {
            context.packageManager.getPackageInfo("com.google.android.tts", 0)
            true
        }.getOrDefault(false)
        val listener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
            }
        }
        tts = if (hasGoogleTts) {
            TextToSpeech(context, listener, "com.google.android.tts")
        } else {
            TextToSpeech(context, listener)
        }
    }
    LaunchedEffect(ttsReady, language) {
        if (ttsReady) {
            tts?.let { configureBestTtsVoice(it, language) }
        }
    }

    val scope = rememberCoroutineScope()
    var audioJob by remember { mutableStateOf<Job?>(null) }
    var activeTrack by remember { mutableStateOf<AudioTrack?>(null) }

    fun stopAllSpeech() {
        audioJob?.cancel()
        audioJob = null
        runCatching { activeTrack?.stop(); activeTrack?.release() }
        activeTrack = null
        runCatching { tts?.stop() }
    }

    LaunchedEffect(Unit) { viewModel.initJimmyGreeting() }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
            val last = messages.last()
            if (speakReplies && !last.isUser && messages.size > 1 && !last.text.startsWith("⚠️")) {
                val spoken = cleanForSpeech(last.text.substringBefore("\n"))
                if (spoken.isNotBlank()) {
                    stopAllSpeech()
                    audioJob = scope.launch {
                        val pcm = GeminiAssistantClient.generateTtsAudio(spoken, language, BuildConfig.GEMINI_PROXY_URL)
                        if (pcm != null && speakReplies) {
                            withContext(Dispatchers.IO) {
                                playPcmAudio(pcm.first, pcm.second) { track -> activeTrack = track }
                            }
                        } else if (speakReplies) {
                            tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "jimmy_reply")
                        }
                    }
                }
            }
        }
    }

    fun submitLiveSpeech(raw: String) {
        val closingPhrases = listOf("تمام كده", "بس كده", "خلصت", "شكراً", "شكرا", "done", "that's it", "thank you")
        var cleaned = raw.trim()
        closingPhrases.forEach { phrase ->
            if (cleaned.endsWith(phrase, ignoreCase = true)) {
                cleaned = cleaned.removeSuffix(phrase).trim()
            }
        }
        isLiveListening = false
        liveSpeechText = ""
        runCatching { recognizer?.stopListening(); recognizer?.destroy() }
        recognizer = null
        if (cleaned.isNotBlank()) viewModel.askJimmy(cleaned)
    }

    // 2-second silence auto-submit when live voice has captured speech
    LaunchedEffect(isLiveListening, speechUpdateTick) {
        if (isLiveListening && liveSpeechText.isNotBlank()) {
            delay(2000L)
            if (isLiveListening && liveSpeechText.isNotBlank()) {
                submitLiveSpeech(liveSpeechText)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopAllSpeech(); runCatching { recognizer?.destroy(); tts?.shutdown() } }
    }

    val fallbackSpeechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) viewModel.askJimmy(spoken)
        }
    }

    fun startLiveVoice() {
        if (isLiveListening) {
            if (liveSpeechText.isNotBlank()) submitLiveSpeech(liveSpeechText)
            else {
                isLiveListening = false
                runCatching { recognizer?.cancel(); recognizer?.destroy() }
                recognizer = null
            }
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (language == AppLanguage.ARABIC) "ar-EG" else "en-US")
            }
            runCatching { fallbackSpeechLauncher.launch(intent) }.onFailure {
                Toast.makeText(context, "Speech recognition unavailable", Toast.LENGTH_SHORT).show()
            }
            return
        }
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr
        isLiveListening = true
        liveSpeechText = ""
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                if (liveSpeechText.isNotBlank()) submitLiveSpeech(liveSpeechText)
                else { isLiveListening = false; runCatching { sr.destroy() }; recognizer = null }
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) submitLiveSpeech(text)
                else { isLiveListening = false; runCatching { sr.destroy() }; recognizer = null }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    liveSpeechText = partial
                    speechUpdateTick = System.currentTimeMillis()
                    val closingPhrases = listOf("تمام كده", "بس كده", "خلصت", "done", "that's it")
                    if (closingPhrases.any { partial.trim().endsWith(it, ignoreCase = true) }) {
                        submitLiveSpeech(partial)
                    }
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (language == AppLanguage.ARABIC) "ar-EG" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
        }
        sr.startListening(intent)
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startLiveVoice()
    }

    fun launchMic() {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) startLiveVoice() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
                .heightIn(max = 560.dp)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.jimmyTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { speakReplies = !speakReplies; if (!speakReplies) stopAllSpeech() }) {
                        Icon(if (speakReplies) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff, null, tint = MaterialTheme.colorScheme.primary)
                    }
                    AssistChip(
                        onClick = { viewModel.postponeTodayToTomorrow() },
                    leadingIcon = { Icon(Icons.Rounded.Bedtime, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.lazyPostponeBtn) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages) { msg ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 290.dp)
                                .background(
                                    if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(18.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = msg.text,
                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (!msg.isUser && msg.taskId != null && msg.chips.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    msg.chips.forEach { chip ->
                                        ElevatedFilterChip(
                                            selected = false,
                                            onClick = {
                                                viewModel.applyJimmyChip(msg.taskId, chip)
                                                Toast.makeText(context, chip.label, Toast.LENGTH_SHORT).show()
                                            },
                                            label = { Text(chip.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isLiveListening) {
                Spacer(Modifier.height(8.dp))
                val inf = rememberInfiniteTransition(label = "live_voice")
                val c1 by inf.animateColor(Color(0xFF4285F4), Color(0xFF9B72CB), infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "c1")
                val c2 by inf.animateColor(Color(0xFFD96570), Color(0xFF34A853), infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "c2")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.dp, Brush.horizontalGradient(listOf(c1, c2))),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (language == AppLanguage.ARABIC) "جاري الاستماع... (قل «تمام كده» أو اسكت ثانيتين)" else "Listening... (say 'done' or pause 2s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            if (liveSpeechText.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(liveSpeechText, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        IconButton(onClick = { launchMic() }) {
                            Icon(Icons.Rounded.StopCircle, null, tint = Color(0xFFD96570))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(onClick = { launchMic() }) {
                    Icon(if (isLiveListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic, strings.voiceTaskHint, tint = if (isLiveListening) Color(0xFF4285F4) else MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(strings.jimmyPlaceholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    enabled = !isThinking && input.isNotBlank(),
                    onClick = { viewModel.askJimmy(input); input = "" }
                ) {
                    if (isThinking) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun configureBestTtsVoice(tts: TextToSpeech, language: AppLanguage) {
    val targetLocale = if (language == AppLanguage.ARABIC) Locale("ar", "EG") else Locale.US
    tts.setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    )
    tts.language = targetLocale
    tts.setSpeechRate(1.02f)
    tts.setPitch(1.0f)
    runCatching {
        val targetLang = targetLocale.language
        val candidates = tts.voices?.filter { v ->
            v.locale.language == targetLang &&
                !(v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) ?: false)
        }.orEmpty()
        val best: Voice? = candidates.maxWithOrNull(
            compareBy<Voice>(
                { if (it.name.contains("network", true) || it.name.contains("wavenet", true) || it.name.contains("neural", true) || it.name.contains("natural", true)) 3 else 0 },
                { it.quality },
                {
                    when {
                        language == AppLanguage.ARABIC && it.locale.country.equals("EG", true) -> 3
                        language == AppLanguage.ARABIC && it.locale.country.equals("XA", true) -> 2
                        it.locale.country.equals(targetLocale.country, true) -> 3
                        else -> 0
                    }
                }
            )
        )
        if (best != null) tts.voice = best
    }
}

private fun cleanForSpeech(raw: String): String {
    return raw
        .replace(Regex("[\\p{So}\\p{Cn}]+"), " ")
        .replace(Regex("[«»*]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun playPcmAudio(pcmData: ByteArray, sampleRate: Int, onTrackCreated: (AudioTrack?) -> Unit) {
    if (pcmData.isEmpty()) return
    val minBuf = AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT
    ).coerceAtLeast(4096)
    val track = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
        )
        .setBufferSizeInBytes(minBuf.coerceAtLeast(pcmData.size.coerceAtMost(minBuf * 4)))
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()
    onTrackCreated(track)
    runCatching {
        track.play()
        var offset = 0
        while (offset < pcmData.size) {
            val chunk = (pcmData.size - offset).coerceAtMost(minBuf)
            val written = track.write(pcmData, offset, chunk)
            if (written <= 0) break
            offset += written
        }
        track.stop()
    }
    runCatching { track.release() }
    onTrackCreated(null)
}
