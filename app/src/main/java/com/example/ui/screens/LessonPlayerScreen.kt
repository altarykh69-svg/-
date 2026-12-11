package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.FeedbackHelper
import com.example.core.NetworkMonitor
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.model.Exercise
import com.example.data.model.ExerciseType
import com.example.data.model.Lesson
import com.example.data.remote.AiTutorRepository
import com.example.ui.theme.CoralHeart
import com.example.ui.theme.EmeraldSecondary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonPlayerScreen(
    lesson: Lesson,
    currentHearts: Long,
    feedbackHelper: FeedbackHelper,
    onLoseHeart: () -> Unit,
    onRestoreHeartsFree: () -> Unit,
    onLessonFinished: (scorePercent: Int, mistakes: List<String>) -> Unit,
    onReportIssue: (targetId: String, reason: String) -> Unit,
    onExit: () -> Unit,
) {
    BackHandler { onExit() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val networkMonitor = remember { NetworkMonitor(context) }
    val aiAudioRepo = remember { AiTutorRepository() }
    val language = LanguagesAndTasksData.languageByCode(lesson.languageCode)
    val exercises = lesson.exercises

    var currentIndex by remember(lesson.id) { mutableIntStateOf(0) }
    var correctCount by remember(lesson.id) { mutableIntStateOf(0) }
    val mistakes = remember(lesson.id) { mutableStateListOf<String>() }

    var selectedOption by remember(currentIndex) { mutableStateOf("") }
    var typedInput by remember(currentIndex) { mutableStateOf("") }
    val orderedWords = remember(currentIndex) { mutableStateListOf<String>() }
    var selectedLeftPair by remember(currentIndex) { mutableStateOf<String?>(null) }
    val matchedLefts = remember(currentIndex) { mutableStateListOf<String>() }
    var spokenTranscript by remember(currentIndex) { mutableStateOf("") }
    var speakingScore by remember(currentIndex) { mutableIntStateOf(-1) }
    var speechError by remember(currentIndex) { mutableStateOf<String?>(null) }
    var analyzingAudio by remember(currentIndex) { mutableStateOf(false) }

    val isListening by feedbackHelper.isListening.collectAsStateWithLifecycle()
    val isRecording by feedbackHelper.isRecording.collectAsStateWithLifecycle()
    val recSeconds by feedbackHelper.recordingSeconds.collectAsStateWithLifecycle()
    val recLevel by feedbackHelper.recordingLevel.collectAsStateWithLifecycle()

    DisposableEffect(currentIndex) {
        onDispose {
            feedbackHelper.cancelAudioRecording()
            feedbackHelper.stopListening()
        }
    }

    var checked by remember(currentIndex) { mutableStateOf(false) }
    var isAnswerCorrect by remember(currentIndex) { mutableStateOf(false) }
    var finished by remember(lesson.id) { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }

    val currentExercise: Exercise? = exercises.getOrNull(currentIndex)

    fun startExerciseVoiceCapture() {
        val ex = currentExercise ?: return
        speechError = null
        if (networkMonitor.isCurrentlyOnline()) {
            feedbackHelper.startAudioRecording { err -> speechError = err }
        } else {
            feedbackHelper.startListening(
                localeTag = language.ttsLocaleTag,
                onPartial = { spokenTranscript = it },
                onResult = { transcript, confidence ->
                    spokenTranscript = transcript
                    speakingScore = CurriculumCatalog.evaluatePronunciation(
                        ex.targetText,
                        transcript,
                        confidence,
                    ).scorePercent
                },
                onError = { err -> speechError = err },
            )
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startExerciseVoiceCapture()
        } else {
            speechError = "يرجى منح صلاحية الميكروفون للتدريب الصوتي، أو استخدم الإدخال النصي البديل."
        }
    }

    if (currentHearts <= 0L && !finished) {
        AlertDialog(
            onDismissRequest = onExit,
            title = { Text("نفدت القلوب مؤقتًا ❤️") },
            text = { Text("يمكنك استعادة قلوبك فورًا ومجانًا من خلال مراجعة سريعة أو العودة لاحقًا دون أي دفع!") },
            confirmButton = {
                Button(onClick = onRestoreHeartsFree) {
                    Text("استعد القلوب مجانًا")
                }
            },
            dismissButton = {
                TextButton(onClick = onExit) { Text("خروج") }
            },
        )
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("الإبلاغ عن ملاحظة في التمرين") },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it },
                    label = { Text("اكتب وصف الملاحظة") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onReportIssue(currentExercise?.id ?: lesson.id, reportReason)
                    reportReason = ""
                    showReportDialog = false
                }) { Text("إرسال") }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("إلغاء") }
            },
        )
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onExit) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "العودة")
                }
                LinearProgressIndicator(
                    progress = { if (exercises.isEmpty()) 1f else (currentIndex + if (finished) 1 else 0).toFloat() / exercises.size },
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Favorite, contentDescription = "القلوب", tint = CoralHeart, modifier = Modifier.size(20.dp))
                    Text("$currentHearts", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = { showReportDialog = true }) {
                    Icon(Icons.Filled.Flag, contentDescription = "إبلاغ")
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (finished || currentExercise == null) {
                val scorePercent = if (exercises.isEmpty()) 100 else (correctCount * 100) / exercises.size
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_achievement_trophy_1797002411460),
                        contentDescription = "إتمام الدرس",
                        modifier = Modifier.size(160.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("أتممت ${lesson.titleAr}!", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "الدقة: $scorePercent% • المكافأة: +${lesson.xpReward} XP",
                        style = MaterialTheme.typography.titleLarge,
                        color = EmeraldSecondary,
                    )
                    if (lesson.isUnitTest && scorePercent >= 60) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(
                                text = "تم إصدار شهادة إتمام داخل التطبيق لمستوى ${lesson.level.code}!",
                                modifier = Modifier.padding(12.dp),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = onExit,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text("العودة إلى المسار", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = currentExercise.type.labelAr,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }

                    Text(currentExercise.promptAr, style = MaterialTheme.typography.headlineSmall)

                    if (currentExercise.readingPassage.isNotBlank()) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Text(
                                text = currentExercise.readingPassage,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }

                    // Target display + TTS audio button
                    if (currentExercise.targetText.isNotBlank() && currentExercise.type != ExerciseType.DICTATION_WRITE) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentExercise.targetText,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (currentExercise.phonetic.isNotBlank()) {
                                        Text(
                                            text = currentExercise.phonetic,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        feedbackHelper.speak(currentExercise.targetText, language.ttsLocaleTag, 0.95f)
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "استمع للنطق",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    // Interactive Body by ExerciseType
                    when (currentExercise.type) {
                        ExerciseType.ORDER_WORDS -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth().height(72.dp),
                            ) {
                                Box(
                                    modifier = Modifier.padding(12.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        text = if (orderedWords.isEmpty()) "اضغط على الكلمات بالترتيب..." else orderedWords.joinToString(" "),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                currentExercise.options.forEach { word ->
                                    val used = word in orderedWords
                                    FilterChip(
                                        selected = used,
                                        enabled = !checked,
                                        onClick = {
                                            feedbackHelper.playSelect()
                                            if (used) orderedWords.remove(word) else orderedWords.add(word)
                                        },
                                        label = { Text(word) },
                                    )
                                }
                            }
                        }

                        ExerciseType.MATCH_PAIRS -> {
                            val pairs = currentExercise.pairs
                            val rightItems = remember(currentIndex) { pairs.map { it.right }.shuffled() }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pairs.forEach { pair ->
                                        val isMatched = pair.left in matchedLefts
                                        val isSelected = selectedLeftPair == pair.left
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !isMatched && !checked) { selectedLeftPair = pair.left },
                                            shape = RoundedCornerShape(14.dp),
                                            color = when {
                                                isMatched -> EmeraldSecondary.copy(alpha = 0.25f)
                                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.surface
                                            },
                                        ) {
                                            Text(pair.left, modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rightItems.forEach { rightText ->
                                        val matchedPair = pairs.firstOrNull { it.right == rightText && it.left in matchedLefts }
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = matchedPair == null && !checked) {
                                                    val leftSel = selectedLeftPair ?: return@clickable
                                                    val correct = pairs.any { it.left == leftSel && it.right == rightText }
                                                    if (correct) {
                                                        feedbackHelper.playCorrect()
                                                        matchedLefts.add(leftSel)
                                                        selectedLeftPair = null
                                                    } else {
                                                        feedbackHelper.playWrong()
                                                        feedbackHelper.vibrateError()
                                                        selectedLeftPair = null
                                                    }
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (matchedPair != null) EmeraldSecondary.copy(alpha = 0.25f)
                                            else MaterialTheme.colorScheme.surface,
                                        ) {
                                            Text(rightText, modifier = Modifier.padding(14.dp))
                                        }
                                    }
                                }
                            }
                        }

                        ExerciseType.DICTATION_WRITE, ExerciseType.WRITE_SENTENCE -> {
                            if (currentExercise.type == ExerciseType.DICTATION_WRITE) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { feedbackHelper.speak(currentExercise.targetText, language.ttsLocaleTag, 1.0f) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("تشغيل الصوت")
                                    }
                                    OutlinedButton(onClick = { feedbackHelper.speak(currentExercise.targetText, language.ttsLocaleTag, 0.7f) }) {
                                        Text("بطيء 0.7x")
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = typedInput,
                                onValueChange = { if (!checked) typedInput = it },
                                label = { Text("اكتب إجابتك هنا") },
                                modifier = Modifier.fillMaxWidth().testTag("lesson_text_input"),
                                shape = RoundedCornerShape(16.dp),
                            )
                        }

                        ExerciseType.SPEAK_PHRASE, ExerciseType.REPEAT_SENTENCE -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { feedbackHelper.speak(currentExercise.targetText, language.ttsLocaleTag, 0.85f) }) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("اسمع النموذج")
                                }
                                Button(
                                    onClick = {
                                        if (isRecording) {
                                            val rec = feedbackHelper.stopAudioRecording()
                                            when {
                                                rec == null || rec.isTooShort -> {
                                                    speechError = "التسجيل قصير جدًا، اضغط وتحدث ثم أوقف."
                                                }
                                                !rec.hasAudibleSignal -> {
                                                    speechError = "لم يصل أي صوت من الميكروفون (شدة الصوت 0%). تأكد من تفعيل الميكروفون في المتصفح أو الجهاز، أو اكتب الجملة أدناه."
                                                }
                                                else -> {
                                                    analyzingAudio = true
                                                    speechError = null
                                                    scope.launch {
                                                        try {
                                                            val transcript = aiAudioRepo.transcribeSpeechAudio(
                                                                audioBytes = rec.bytes,
                                                                mimeType = rec.mimeType,
                                                                targetLanguageName = language.nativeName,
                                                                expectedHint = currentExercise.targetText,
                                                            )
                                                            spokenTranscript = transcript
                                                            speakingScore = CurriculumCatalog.evaluatePronunciation(
                                                                currentExercise.targetText,
                                                                transcript,
                                                                0.92f,
                                                            ).scorePercent
                                                        } catch (e: CancellationException) {
                                                            throw e
                                                        } catch (e: Exception) {
                                                            speechError = e.localizedMessage ?: "تعذر تحليل الصوت، حاول مجددًا."
                                                        } finally {
                                                            analyzingAudio = false
                                                        }
                                                    }
                                                }
                                            }
                                        } else if (isListening) {
                                            feedbackHelper.stopListening()
                                        } else {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) startExerciseVoiceCapture()
                                            else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    enabled = !analyzingAudio,
                                    colors = if (isRecording) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    else ButtonDefaults.buttonColors(),
                                    modifier = Modifier.testTag("speak_mic_button"),
                                ) {
                                    Icon(if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = "تحدث")
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        when {
                                            analyzingAudio -> "جارٍ التحليل..."
                                            isRecording -> "إيقاف وتقييم"
                                            isListening -> "إيقاف"
                                            else -> "تحدّث الآن"
                                        }
                                    )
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
                            if (spokenTranscript.isNotBlank()) {
                                Text("ما سمعناه: «$spokenTranscript» (التطابق: $speakingScore%)", color = MaterialTheme.colorScheme.primary)
                            }
                            if (speechError != null) {
                                Text(speechError.orEmpty(), color = MaterialTheme.colorScheme.error)
                            }
                            OutlinedTextField(
                                value = typedInput,
                                onValueChange = { if (!checked) typedInput = it },
                                label = { Text("أو اكتب الجملة للتدريب بدون ميكروفون") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        else -> {
                            if (currentExercise.type == ExerciseType.LISTEN_AND_CHOOSE) {
                                Button(onClick = { feedbackHelper.speak(currentExercise.targetText, language.ttsLocaleTag, 0.95f) }) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("اضغط للاستماع")
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                currentExercise.options.forEach { option ->
                                    val isSelected = selectedOption == option
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !checked) { selectedOption = option }
                                            .testTag("option_${option.take(15)}"),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = when {
                                                checked && option == currentExercise.correctAnswer -> EmeraldSecondary.copy(alpha = 0.25f)
                                                checked && isSelected && !isAnswerCorrect -> CoralHeart.copy(alpha = 0.22f)
                                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.surface
                                            }
                                        ),
                                    ) {
                                        Text(
                                            text = option,
                                            style = if (currentExercise.type == ExerciseType.CHOOSE_IMAGE) MaterialTheme.typography.headlineMedium
                                            else MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Instant Feedback Banner
                    AnimatedVisibility(visible = checked) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isAnswerCorrect) EmeraldSecondary.copy(alpha = 0.16f)
                                else CoralHeart.copy(alpha = 0.16f)
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = if (isAnswerCorrect) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                    contentDescription = null,
                                    tint = if (isAnswerCorrect) EmeraldSecondary else CoralHeart,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (isAnswerCorrect) "إجابة رائعة!" else "الإجابة الصحيحة: ${currentExercise.correctAnswer}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(currentExercise.explanationAr, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    if (!checked) {
                        val canCheck = when (currentExercise.type) {
                            ExerciseType.ORDER_WORDS -> orderedWords.isNotEmpty()
                            ExerciseType.MATCH_PAIRS -> matchedLefts.size == currentExercise.pairs.size
                            ExerciseType.DICTATION_WRITE, ExerciseType.WRITE_SENTENCE -> typedInput.isNotBlank()
                            ExerciseType.SPEAK_PHRASE, ExerciseType.REPEAT_SENTENCE -> spokenTranscript.isNotBlank() || typedInput.isNotBlank()
                            else -> selectedOption.isNotBlank()
                        }
                        Button(
                            onClick = {
                                val correct = when (currentExercise.type) {
                                    ExerciseType.MATCH_PAIRS -> matchedLefts.size == currentExercise.pairs.size
                                    ExerciseType.ORDER_WORDS -> CurriculumCatalog.checkAnswer(currentExercise, orderedWords.joinToString(" "))
                                    ExerciseType.DICTATION_WRITE, ExerciseType.WRITE_SENTENCE -> CurriculumCatalog.checkAnswer(currentExercise, typedInput)
                                    ExerciseType.SPEAK_PHRASE, ExerciseType.REPEAT_SENTENCE ->
                                        speakingScore >= 55 || CurriculumCatalog.checkAnswer(currentExercise, typedInput)
                                    else -> CurriculumCatalog.checkAnswer(currentExercise, selectedOption)
                                }
                                isAnswerCorrect = correct
                                checked = true
                                if (correct) {
                                    feedbackHelper.playCorrect()
                                    correctCount++
                                } else {
                                    feedbackHelper.playWrong()
                                    feedbackHelper.vibrateError()
                                    onLoseHeart()
                                    mistakes.add("${currentExercise.promptAr} -> ${currentExercise.correctAnswer}")
                                }
                            },
                            enabled = canCheck,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("check_answer_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text("تحقق من الإجابة", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = {
                                if (currentIndex + 1 < exercises.size) {
                                    currentIndex++
                                } else {
                                    feedbackHelper.playCelebration()
                                    finished = true
                                    val finalScore = if (exercises.isEmpty()) 100 else (correctCount * 100) / exercises.size
                                    onLessonFinished(finalScore, mistakes.toList())
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("next_exercise_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAnswerCorrect) EmeraldSecondary else MaterialTheme.colorScheme.primary
                            ),
                        ) {
                            Text(if (currentIndex + 1 < exercises.size) "التالي" else "إنهاء الدرس", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
