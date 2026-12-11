package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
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
import com.example.data.model.CefrLevel
import com.example.data.model.ExerciseType
import com.example.data.model.UserProfile
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.viewmodel.AiViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpeakingCoachScreen(
    languageCode: String,
    aiViewModel: AiViewModel,
    feedbackHelper: FeedbackHelper,
    onScoreSaved: (phrase: String, score: Int) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    DisposableEffect(Unit) {
        onDispose {
            feedbackHelper.cancelAudioRecording()
            feedbackHelper.stopListening()
        }
    }

    val context = LocalContext.current
    val networkMonitor = remember { NetworkMonitor(context) }
    val lang = LanguagesAndTasksData.languageByCode(languageCode)
    val seeds = remember(languageCode) { CurriculumCatalog.getVocabSeeds(languageCode) }
    var selectedPhrase by remember { mutableStateOf(seeds.first().exampleSentence) }
    var micStatus by remember { mutableStateOf("") }
    var manualTranscript by remember { mutableStateOf("") }

    val pronunciationResult by aiViewModel.pronunciationResult.collectAsStateWithLifecycle()
    val aiTip by aiViewModel.aiPronunciationTip.collectAsStateWithLifecycle()
    val busy by aiViewModel.pronunciationBusy.collectAsStateWithLifecycle()
    val isListening by feedbackHelper.isListening.collectAsStateWithLifecycle()
    val isRecording by feedbackHelper.isRecording.collectAsStateWithLifecycle()
    val recSeconds by feedbackHelper.recordingSeconds.collectAsStateWithLifecycle()
    val recLevel by feedbackHelper.recordingLevel.collectAsStateWithLifecycle()

    fun startCoachCapture() {
        micStatus = ""
        if (networkMonitor.isCurrentlyOnline()) {
            val ok = feedbackHelper.startAudioRecording { err -> micStatus = err }
            if (ok) {
                micStatus = "جارٍ التسجيل... انطق الجملة ثم اضغط إيقاف وتقييم"
            }
        } else {
            micStatus = "انطق الجملة الآن..."
            feedbackHelper.startListening(
                localeTag = lang.ttsLocaleTag,
                onPartial = { micStatus = it },
                onResult = { spoken, conf ->
                    micStatus = ""
                    aiViewModel.evaluateSpeaking(lang.nativeName, selectedPhrase, spoken, conf) { score ->
                        if (score >= 60) feedbackHelper.playCorrect() else feedbackHelper.playWrong()
                        onScoreSaved(selectedPhrase, score)
                    }
                },
                onError = { micStatus = it },
            )
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCoachCapture()
        } else {
            micStatus = "يرجى منح صلاحية الميكروفون للتدريب الصوتي."
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("مدرب النطق والكلام (${lang.nameAr})") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") }
                },
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(seeds, key = { it.id }) { s ->
                            FilterChip(
                                selected = selectedPhrase == s.exampleSentence,
                                onClick = { selectedPhrase = s.exampleSentence },
                                label = { Text(s.term) },
                            )
                        }
                    }
                }
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("الجملة المستهدفة للنطق:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(selectedPhrase, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { feedbackHelper.speak(selectedPhrase, lang.ttsLocaleTag, 1.0f) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("استمع (عادي)")
                                }
                                OutlinedButton(onClick = { feedbackHelper.speak(selectedPhrase, lang.ttsLocaleTag, 0.72f) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("استمع (بطيء)")
                                }
                            }
                            if (isRecording) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("0:%02d".format(recSeconds), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    LinearProgressIndicator(
                                        progress = { recLevel },
                                        modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    when {
                                        isRecording -> {
                                            val rec = feedbackHelper.stopAudioRecording()
                                            micStatus = ""
                                            when {
                                                rec == null || rec.isTooShort -> {
                                                    micStatus = "التسجيل قصير جدًا، اضغط للتسجيل وانطق الجملة ثم أوقف."
                                                }
                                                !rec.hasAudibleSignal -> {
                                                    micStatus = "لم يصل أي صوت من الميكروفون (شدة الصوت 0%). تأكد من تفعيل الميكروفون في المتصفح أو الجهاز، أو استخدم الاختبار الكتابي أدناه."
                                                }
                                                else -> {
                                                    aiViewModel.evaluateSpeakingAudio(
                                                        audioBytes = rec.bytes,
                                                        mimeType = rec.mimeType,
                                                        targetLanguageName = lang.nativeName,
                                                        expectedText = selectedPhrase,
                                                        onEvaluated = { score ->
                                                            if (score >= 60) feedbackHelper.playCorrect() else feedbackHelper.playWrong()
                                                            onScoreSaved(selectedPhrase, score)
                                                        },
                                                        onError = { err -> micStatus = err },
                                                    )
                                                }
                                            }
                                        }
                                        isListening -> feedbackHelper.stopListening()
                                        else -> {
                                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                            if (granted) startCoachCapture() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                enabled = !busy,
                                colors = if (isRecording) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                else ButtonDefaults.buttonColors(),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("speaking_coach_mic"),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    when {
                                        busy -> "جارٍ تحليل النطق..."
                                        isRecording -> "إيقاف وتقييم النطق"
                                        isListening -> "إيقاف التسجيل"
                                        else -> "ابدأ النطق بالميكروفون"
                                    }
                                )
                            }
                            if (micStatus.isNotBlank()) {
                                Text(micStatus, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = manualTranscript,
                                    onValueChange = { manualTranscript = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = { Text("اختبار كتابي للنص المنطوق...") },
                                    singleLine = true,
                                )
                                Button(onClick = {
                                    if (manualTranscript.isNotBlank()) {
                                        aiViewModel.evaluateSpeaking(lang.nativeName, selectedPhrase, manualTranscript, 0.9f) { score ->
                                            if (score >= 60) feedbackHelper.playCorrect() else feedbackHelper.playWrong()
                                            onScoreSaved(selectedPhrase, score)
                                        }
                                    }
                                }) { Text("تحليل") }
                            }
                        }
                    }
                }

                pronunciationResult?.let { res ->
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("تحليل دقة النطق", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("${res.scorePercent}%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = EmeraldSecondary)
                                }
                                LinearProgressIndicator(progress = { res.scorePercent / 100f }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
                                Text("ما سمعته الأداة: «${res.spokenTranscript}»", style = MaterialTheme.typography.bodyMedium)
                                Text("دقة الكلمات:", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    res.expectedWords.zip(res.matchedFlags).forEach { (word, matched) ->
                                        Surface(
                                            color = (if (matched) EmeraldSecondary else AmberTertiary).copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text(
                                                text = (if (matched) "✓ " else "⚠ ") + word,
                                                color = if (matched) EmeraldSecondary else AmberTertiary,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            )
                                        }
                                    }
                                }
                                Text(res.feedbackAr, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                if (busy) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text("تحليل الذكاء الاصطناعي لمخارج الحروف...")
                                    }
                                } else if (!aiTip.isNullOrBlank()) {
                                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp)) {
                                        Text("نصيحة المعلم الذكي:\n$aiTip", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoriesLibraryScreen(
    languageCode: String,
    feedbackHelper: FeedbackHelper,
    onCompletedStory: (title: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val lang = LanguagesAndTasksData.languageByCode(languageCode)
    val stories = remember(languageCode) { CurriculumCatalog.getStories(languageCode) }
    var currentStory by remember { mutableStateOf(stories.first()) }
    var showTranslations by remember(currentStory.id) { mutableStateOf(true) }
    var chosenAnswers by remember(currentStory.id) { mutableStateOf<Map<String, String>>(emptyMap()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("مكتبة القصص (${lang.nameAr})") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } },
                actions = {
                    IconButton(onClick = { showTranslations = !showTranslations }) {
                        Icon(Icons.Filled.Translate, contentDescription = "إظهار/إخفاء الترجمة")
                    }
                },
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(stories, key = { it.id }) { st ->
                            FilterChip(selected = currentStory.id == st.id, onClick = { currentStory = st }, label = { Text("${st.titleAr} (${st.level.code})") })
                        }
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column {
                            Image(
                                painter = painterResource(id = R.drawable.img_story_cafe_1797002410994),
                                contentDescription = currentStory.titleAr,
                                modifier = Modifier.fillMaxWidth().height(160.dp),
                                contentScale = ContentScale.Crop,
                            )
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(currentStory.titleAr, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(currentStory.titleTarget, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                Button(
                                    onClick = {
                                        val allText = currentStory.lines.joinToString(". ") { it.targetText }
                                        feedbackHelper.speak(allText, lang.ttsLocaleTag)
                                    },
                                    modifier = Modifier.padding(top = 6.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("استماع للقصة كاملة")
                                }
                            }
                        }
                    }
                }

                items(currentStory.lines) { line ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(line.speaker, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(line.targetText, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                if (showTranslations) {
                                    Text(line.translationAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { feedbackHelper.speak(line.targetText, lang.ttsLocaleTag) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "نطق السطر")
                            }
                        }
                    }
                }

                item {
                    Text("مفردات مهمة من القصة:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        currentStory.keyVocab.forEach { (term, ar) ->
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                                Text("$term = $ar", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                items(currentStory.questions, key = { it.id }) { q ->
                    val chosen = chosenAnswers[q.id].orEmpty()
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(q.promptAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            q.options.forEach { opt ->
                                FilterChip(
                                    selected = chosen == opt,
                                    onClick = {
                                        chosenAnswers = chosenAnswers + (q.id to opt)
                                        if (opt == q.correctAnswer) feedbackHelper.playCorrect()
                                        else {
                                            feedbackHelper.playWrong()
                                            feedbackHelper.vibrateError()
                                        }
                                    },
                                    label = { Text(opt) },
                                )
                            }
                            if (chosen.isNotBlank()) {
                                val ok = chosen == q.correctAnswer
                                Text((if (ok) "صحيح ✅ " else "الصحيح: ${q.correctAnswer} — ") + q.explanationAr, color = if (ok) EmeraldSecondary else MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            feedbackHelper.playCelebration()
                            onCompletedStory(currentStory.titleAr)
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text("إتمام القصة وحصد +25 XP")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComprehensiveSkillTestScreen(
    profile: UserProfile,
    feedbackHelper: FeedbackHelper,
    onCompleted: (scorePercent: Int, level: CefrLevel) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val lang = LanguagesAndTasksData.languageByCode(profile.activeTargetLanguageCode)
    val questions = remember(profile.activeTargetLanguageCode) {
        CurriculumCatalog.getPlacementQuestions(profile.activeTargetLanguageCode).filter {
            it.type != ExerciseType.SPEAK_PHRASE
        }
    }
    var idx by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var selected by remember(idx) { mutableStateOf("") }
    var typed by remember(idx) { mutableStateOf("") }
    var finalPercent by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("اختبار الكفاءة الشامل (${lang.nameAr})") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } },
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            val pctDone = finalPercent
            if (pctDone != null) {
                val level = CurriculumCatalog.calculatePlacementLevel(correct, questions.size)
                Column(
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_achievement_trophy_1797002411460),
                        contentDescription = "شهادة الإتمام",
                        modifier = Modifier.size(130.dp).clip(RoundedCornerShape(24.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("شهادة إتمام داخل التطبيق", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("${profile.displayName} — ${lang.nameAr} (${level.titleAr} ${level.code})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text("النتيجة النهائية: $pctDone%", style = MaterialTheme.typography.titleLarge, color = EmeraldSecondary)
                    Spacer(Modifier.height(8.dp))
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(14.dp)) {
                        Text(
                            "ملاحظة للشفافية: هذه شهادة إتمام تحفيزية داخل التطبيق ولا تمثل شهادة أكاديمية أو دولية معتمدة خارجيًا.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("العودة إلى التطبيق")
                    }
                }
            } else {
                val q = questions[idx]
                Column(
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LinearProgressIndicator(progress = { (idx + 1).toFloat() / questions.size }, modifier = Modifier.fillMaxWidth().height(8.dp))
                    Text("سؤال ${idx + 1} من ${questions.size} • ${q.type.labelAr}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(q.promptAr, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    if (q.readingPassage.isNotBlank()) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Text(q.readingPassage, modifier = Modifier.padding(14.dp))
                        }
                    }
                    if (q.targetText.isNotBlank() && q.type == ExerciseType.LISTEN_AND_CHOOSE) {
                        OutlinedButton(onClick = { feedbackHelper.speak(q.targetText, lang.ttsLocaleTag) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("استمع للمقطع")
                        }
                    }
                    if (q.options.isNotEmpty()) {
                        q.options.forEach { opt ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected == opt) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                ),
                                onClick = { selected = opt },
                            ) {
                                Text(opt, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = typed,
                            onValueChange = { typed = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("اكتب إجابتك باللغة ${lang.nameAr}") },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            val ans = if (q.options.isNotEmpty()) selected else typed
                            if (CurriculumCatalog.checkAnswer(q, ans)) {
                                feedbackHelper.playCorrect()
                                correct++
                            } else {
                                feedbackHelper.playWrong()
                                feedbackHelper.vibrateError()
                            }
                            if (idx + 1 < questions.size) {
                                idx++
                            } else {
                                feedbackHelper.playCelebration()
                                val pct = ((correct.toFloat() / questions.size.coerceAtLeast(1)) * 100).toInt()
                                val lvl = CurriculumCatalog.calculatePlacementLevel(correct, questions.size)
                                finalPercent = pct
                                onCompleted(pct, lvl)
                            }
                        },
                        enabled = (if (q.options.isNotEmpty()) selected.isNotBlank() else typed.isNotBlank()),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(if (idx + 1 < questions.size) "التالي" else "عرض النتيجة والشهادة")
                    }
                }
            }
        }
    }
}
