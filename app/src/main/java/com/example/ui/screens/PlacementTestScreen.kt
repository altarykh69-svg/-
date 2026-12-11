package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.FeedbackHelper
import com.example.core.NetworkMonitor
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.model.CefrLevel
import com.example.data.model.ExerciseType
import com.example.data.remote.AiTutorRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun PlacementTestScreen(
    languageCode: String,
    feedbackHelper: FeedbackHelper,
    onCompleted: (CefrLevel, scorePercent: Int) -> Unit,
    onExit: () -> Unit,
) {
    BackHandler { onExit() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val networkMonitor = remember { NetworkMonitor(context) }
    val aiAudioRepo = remember { AiTutorRepository() }
    val language = LanguagesAndTasksData.languageByCode(languageCode)
    val questions = remember(languageCode) { CurriculumCatalog.getPlacementQuestions(languageCode) }

    var index by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var selected by remember(index) { mutableStateOf("") }
    var typed by remember(index) { mutableStateOf("") }
    var spoken by remember(index) { mutableStateOf("") }
    var spokenScore by remember(index) { mutableIntStateOf(-1) }
    var micError by remember(index) { mutableStateOf("") }
    var analyzingAudio by remember(index) { mutableStateOf(false) }
    var finishedLevel by remember { mutableStateOf<CefrLevel?>(null) }

    val isListening by feedbackHelper.isListening.collectAsStateWithLifecycle()
    val isRecording by feedbackHelper.isRecording.collectAsStateWithLifecycle()
    val recSeconds by feedbackHelper.recordingSeconds.collectAsStateWithLifecycle()
    val recLevel by feedbackHelper.recordingLevel.collectAsStateWithLifecycle()
    val current = questions.getOrNull(index)

    DisposableEffect(index) {
        onDispose {
            feedbackHelper.cancelAudioRecording()
            feedbackHelper.stopListening()
        }
    }

    fun startPlacementMic() {
        val q = current ?: return
        micError = ""
        if (networkMonitor.isCurrentlyOnline()) {
            feedbackHelper.startAudioRecording { micError = it }
        } else {
            feedbackHelper.startListening(
                localeTag = language.ttsLocaleTag,
                onResult = { t, c ->
                    spoken = t
                    spokenScore = CurriculumCatalog.evaluatePronunciation(q.targetText, t, c).scorePercent
                },
                onError = { micError = it },
            )
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startPlacementMic()
        else micError = "يرجى السماح بصلاحية الميكروفون أو تخطي السؤال."
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onExit) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "إغلاق")
                }
                Text("اختبار تحديد المستوى (${language.nameAr})", style = MaterialTheme.typography.titleLarge)
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val resultLevel = finishedLevel
            if (resultLevel != null) {
                val scorePercent = (correctCount * 100) / questions.size.coerceAtLeast(1)
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Filled.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.height(72.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("مستواك المحدد: ${resultLevel.titleAr} (${resultLevel.code})", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "أجبت عن $correctCount من ${questions.size} ($scorePercent%). تم إعداد خطتك الدراسية المناسبة لمستواك!",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = onExit,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text("ابدأ التعلم وفق خطتي", fontWeight = FontWeight.Bold)
                    }
                }
            } else if (current != null) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    LinearProgressIndicator(
                        progress = { (index + 1).toFloat() / questions.size.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    Text(current.promptAr, style = MaterialTheme.typography.headlineSmall)

                    if (current.readingPassage.isNotBlank()) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Text(current.readingPassage, modifier = Modifier.padding(14.dp))
                        }
                    }

                    if (current.type == ExerciseType.LISTEN_AND_CHOOSE || current.type == ExerciseType.SPEAK_PHRASE) {
                        Button(onClick = { feedbackHelper.speak(current.targetText, language.ttsLocaleTag, 0.9f) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("استمع للنص")
                        }
                    }

                    when (current.type) {
                        ExerciseType.WRITE_SENTENCE -> {
                            OutlinedTextField(
                                value = typed,
                                onValueChange = { typed = it },
                                label = { Text("اكتب الجملة") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        ExerciseType.SPEAK_PHRASE -> {
                            Text("الجملة المطلوبة: ${current.targetText}", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (isRecording) {
                                            val rec = feedbackHelper.stopAudioRecording()
                                            when {
                                                rec == null || rec.isTooShort -> {
                                                    micError = "التسجيل قصير جدًا، اضغط وتحدث ثم أوقف."
                                                }
                                                !rec.hasAudibleSignal -> {
                                                    micError = "لم يصل أي صوت من الميكروفون (شدة الصوت 0%). تأكد من تفعيل الميكروفون في المتصفح أو الجهاز، أو استخدم تخطي سؤال الميكروفون."
                                                }
                                                else -> {
                                                    analyzingAudio = true
                                                    micError = ""
                                                    scope.launch {
                                                        try {
                                                            val t = aiAudioRepo.transcribeSpeechAudio(
                                                                audioBytes = rec.bytes,
                                                                mimeType = rec.mimeType,
                                                                targetLanguageName = language.nativeName,
                                                                expectedHint = current.targetText,
                                                            )
                                                            spoken = t
                                                            spokenScore = CurriculumCatalog.evaluatePronunciation(current.targetText, t, 0.92f).scorePercent
                                                        } catch (e: CancellationException) {
                                                            throw e
                                                        } catch (e: Exception) {
                                                            micError = e.localizedMessage ?: "تعذر تحليل الصوت، حاول مجددًا."
                                                        } finally {
                                                            analyzingAudio = false
                                                        }
                                                    }
                                                }
                                            }
                                        } else if (isListening) {
                                            feedbackHelper.stopListening()
                                        } else {
                                            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                                PackageManager.PERMISSION_GRANTED
                                            if (ok) startPlacementMic()
                                            else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    enabled = !analyzingAudio,
                                    colors = if (isRecording) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    else ButtonDefaults.buttonColors(),
                                ) {
                                    Icon(if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        when {
                                            analyzingAudio -> "جارٍ التحليل..."
                                            isRecording -> "إيقاف وتقييم"
                                            isListening -> "إيقاف"
                                            else -> "تسجيل صوتي"
                                        }
                                    )
                                }
                                OutlinedButton(onClick = {
                                    // Skip optional speaking if mic unavailable
                                    val lvl = CurriculumCatalog.calculatePlacementLevel(correctCount, questions.size - 1)
                                    val pct = (correctCount * 100) / (questions.size - 1).coerceAtLeast(1)
                                    finishedLevel = lvl
                                    onCompleted(lvl, pct)
                                }) {
                                    Text("تخطي سؤال الميكروفون")
                                }
                            }
                            if (isRecording) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("0:%02d".format(recSeconds), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    LinearProgressIndicator(
                                        progress = { recLevel },
                                        modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            if (micError.isNotBlank()) {
                                Text(micError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (spoken.isNotBlank()) {
                                Text("نطقك: «$spoken» ($spokenScore%)")
                            }
                        }

                        else -> {
                            current.options.forEach { opt ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selected = opt },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected == opt) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surface
                                    ),
                                ) {
                                    Text(opt, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val isRight = when (current.type) {
                                ExerciseType.WRITE_SENTENCE -> CurriculumCatalog.checkAnswer(current, typed)
                                ExerciseType.SPEAK_PHRASE -> spokenScore >= 55
                                else -> CurriculumCatalog.checkAnswer(current, selected)
                            }
                            if (isRight) {
                                feedbackHelper.playCorrect()
                                correctCount++
                            } else {
                                feedbackHelper.playWrong()
                                feedbackHelper.vibrateError()
                            }
                            if (index + 1 < questions.size) {
                                index++
                            } else {
                                feedbackHelper.playCelebration()
                                val lvl = CurriculumCatalog.calculatePlacementLevel(correctCount, questions.size)
                                val pct = (correctCount * 100) / questions.size
                                finishedLevel = lvl
                                onCompleted(lvl, pct)
                            }
                        },
                        enabled = selected.isNotBlank() || typed.isNotBlank() || spoken.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("placement_next_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(if (index + 1 < questions.size) "السؤال التالي" else "عرض مستواي")
                    }
                    TextButton(
                        onClick = {
                            if (index + 1 < questions.size) index++ else {
                                val lvl = CurriculumCatalog.calculatePlacementLevel(correctCount, questions.size)
                                val pct = (correctCount * 100) / questions.size
                                finishedLevel = lvl
                                onCompleted(lvl, pct)
                            }
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("لا أعرف الإجابة (تخطي)")
                    }
                }
            }
        }
    }
}
