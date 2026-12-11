package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.FeedbackHelper
import com.example.core.NetworkMonitor
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.model.ActivityLog
import com.example.data.model.CefrLevel
import com.example.data.model.ConversationSession
import com.example.data.model.UserProfile
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.VioletAi
import com.example.ui.viewmodel.AiChatUiState
import com.example.ui.viewmodel.AiQuizState
import com.example.ui.viewmodel.AiViewModel
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiSmartTutorScreen(
    profile: UserProfile,
    activityLogs: List<ActivityLog>,
    aiViewModel: AiViewModel,
    feedbackHelper: FeedbackHelper,
    onQuizCompleted: (score: Int, xp: Int) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val messages by aiViewModel.tutorMessages.collectAsStateWithLifecycle()
    val chatState by aiViewModel.tutorChatState.collectAsStateWithLifecycle()
    val quizState by aiViewModel.quizState.collectAsStateWithLifecycle()

    val targetLang = LanguagesAndTasksData.languageByCode(profile.activeTargetLanguageCode)
    val nativeLang = LanguagesAndTasksData.languageByCode(profile.nativeLanguageCode)
    val recentMistakes = remember(activityLogs) {
        activityLogs.filter { it.type == "mistake" }.map { it.detail }.take(5)
    }

    var input by remember { mutableStateOf("") }
    var quizIndex by remember { mutableIntStateOf(0) }
    var quizCorrect by remember { mutableIntStateOf(0) }
    var selectedQuizOpt by remember { mutableStateOf("") }
    var quizAnswered by remember { mutableStateOf(false) }

    val quickPrompts = listOf(
        "اشرح لي قاعدة الأزمنة ببساطة في ${targetLang.nameAr}",
        "صحّح هذه الجملة مع ذكر السبب: I goes to school yesterday",
        "ما الفرق بين الكلمات المتشابهة الشائعة في ${targetLang.nameAr}؟",
        "اقترح 5 كلمات أساسية جديدة لمستواي ${profile.cefrLevel}",
        "حلّل نقاط ضعفي الأخيرة واقترح خطة مراجعة",
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("المساعد الذكي «نور»") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ai_tutor_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            quizIndex = 0
                            quizCorrect = 0
                            selectedQuizOpt = ""
                            quizAnswered = false
                            aiViewModel.generateCustomQuiz(
                                targetLanguageName = targetLang.nativeName,
                                cefrLevel = CefrLevel.fromCode(profile.cefrLevel),
                                focusTopic = "مراجعة شاملة ومواضع التحسين",
                                recentMistakes = recentMistakes,
                            )
                        },
                        modifier = Modifier.testTag("generate_ai_quiz_button"),
                    ) {
                        Icon(Icons.Filled.Quiz, contentDescription = "إنشاء تمرين بالذكاء الاصطناعي")
                    }
                },
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize(),
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(quickPrompts) { prompt ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                aiViewModel.sendTutorMessage(
                                    userText = prompt,
                                    targetLanguageNameAr = targetLang.nameAr,
                                    nativeLanguageNameAr = nativeLang.nameAr,
                                    cefrLevel = profile.cefrLevel,
                                    recentMistakes = recentMistakes,
                                )
                            },
                            label = { Text(prompt.take(30) + if (prompt.length > 30) "..." else "") },
                        )
                    }
                }

                // Custom AI Quiz panel when active
                when (val qs = quizState) {
                    is AiQuizState.Loading -> {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                Text("جارٍ تصميم تمرين مخصص لمستواك ونقاط ضعفك...")
                            }
                        }
                    }

                    is AiQuizState.Error -> {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(qs.message, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                                OutlinedButton(onClick = { aiViewModel.resetQuiz() }) { Text("إغلاق") }
                            }
                        }
                    }

                    is AiQuizState.Ready -> {
                        val exercises = qs.payload.exercises
                        val currentEx = exercises.getOrNull(quizIndex)
                        if (currentEx != null) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("${qs.payload.topicTitle} (${quizIndex + 1}/${exercises.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        OutlinedButton(onClick = { aiViewModel.resetQuiz() }) { Text("إنهاء") }
                                    }
                                    Text(currentEx.promptAr, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    if (currentEx.targetText.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(currentEx.targetText, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                            IconButton(onClick = { feedbackHelper.speak(currentEx.targetText, targetLang.ttsLocaleTag) }) {
                                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "نطق")
                                            }
                                        }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        currentEx.options.forEach { opt ->
                                            FilterChip(
                                                selected = selectedQuizOpt == opt,
                                                onClick = {
                                                    if (!quizAnswered) {
                                                        selectedQuizOpt = opt
                                                        quizAnswered = true
                                                        if (opt == currentEx.correctAnswer) {
                                                            feedbackHelper.playCorrect()
                                                            quizCorrect++
                                                        } else {
                                                            feedbackHelper.playWrong()
                                                            feedbackHelper.vibrateError()
                                                        }
                                                    }
                                                },
                                                label = { Text(opt) },
                                            )
                                        }
                                    }
                                    if (quizAnswered) {
                                        val isRight = selectedQuizOpt == currentEx.correctAnswer
                                        Text(
                                            text = (if (isRight) "صحيح ✅: " else "الإجابة الصحيحة هي «${currentEx.correctAnswer}» — ") + currentEx.explanationAr,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isRight) EmeraldSecondary else MaterialTheme.colorScheme.error,
                                        )
                                        Button(
                                            onClick = {
                                                if (quizIndex + 1 < exercises.size) {
                                                    quizIndex++
                                                    selectedQuizOpt = ""
                                                    quizAnswered = false
                                                } else {
                                                    feedbackHelper.playCelebration()
                                                    val pct = ((quizCorrect.toFloat() / exercises.size.coerceAtLeast(1)) * 100).toInt()
                                                    onQuizCompleted(pct, 30)
                                                    aiViewModel.resetQuiz()
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(if (quizIndex + 1 < exercises.size) "السؤال التالي" else "إنهاء التمرين (+30 XP)")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AiQuizState.Idle -> Unit
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(messages) { msg ->
                        val isUser = msg.role == "user"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                        ) {
                            Surface(
                                color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier.widthIn(max = 560.dp),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = if (isUser) "أنت" else "نور • المساعد الذكي",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else VioletAi,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    when (val cs = chatState) {
                        is AiChatUiState.Loading -> {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text("نور يفكر في الإجابة...")
                                }
                            }
                        }
                        is AiChatUiState.Streaming -> {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    tonalElevation = 2.dp,
                                ) {
                                    Text(cs.partialText, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                        is AiChatUiState.Error -> {
                            item {
                                Text(cs.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        AiChatUiState.Idle -> Unit
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f).testTag("ai_tutor_input"),
                        placeholder = { Text("اسأل نور عن قاعدة أو جملة...") },
                        shape = RoundedCornerShape(18.dp),
                        maxLines = 3,
                    )
                    IconButton(
                        onClick = {
                            if (input.isNotBlank()) {
                                val text = input
                                input = ""
                                aiViewModel.sendTutorMessage(
                                    userText = text,
                                    targetLanguageNameAr = targetLang.nameAr,
                                    nativeLanguageNameAr = nativeLang.nameAr,
                                    cefrLevel = profile.cefrLevel,
                                    recentMistakes = recentMistakes,
                                )
                            }
                        },
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .testTag("ai_tutor_send"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceConversationScreen(
    profile: UserProfile,
    savedSessions: List<ConversationSession>,
    aiViewModel: AiViewModel,
    feedbackHelper: FeedbackHelper,
    onSaveSession: (ConversationSession) -> Unit,
    onRecordVoiceXp: (fluency: Int) -> Unit,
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
    val targetLang = LanguagesAndTasksData.languageByCode(profile.activeTargetLanguageCode)
    val voiceMessages by aiViewModel.voiceMessages.collectAsStateWithLifecycle()
    val voiceState by aiViewModel.voiceState.collectAsStateWithLifecycle()
    val isListening by feedbackHelper.isListening.collectAsStateWithLifecycle()
    val isRecording by feedbackHelper.isRecording.collectAsStateWithLifecycle()
    val recSeconds by feedbackHelper.recordingSeconds.collectAsStateWithLifecycle()
    val recLevel by feedbackHelper.recordingLevel.collectAsStateWithLifecycle()

    val personas = listOf("معلم لغة صبور", "موظف مقهى ودود", "موظف استقبال فندق", "زميل عمل")
    val topics = listOf("طلب القهوة والطعام", "المطار والسفر", "التعارف اليومي", "التسوق", "مقابلة عمل")

    var selectedPersona by remember { mutableStateOf(personas.first()) }
    var selectedTopic by remember { mutableStateOf(topics.first()) }
    var selectedLevel by remember { mutableStateOf(profile.cefrLevel) }
    var sessionId by remember { mutableStateOf("conv_${UUID.randomUUID().toString().take(8)}") }
    var micStatus by remember { mutableStateOf("") }
    var manualSpeechFallback by remember { mutableStateOf("") }
    var showSavedSessions by remember { mutableStateOf(false) }

    fun persistReply(feedback: com.example.data.remote.VoiceTurnFeedback, serializedMessages: List<Map<String, String>>) {
        feedbackHelper.speak(feedback.replyTargetLanguage, targetLang.ttsLocaleTag)
        onSaveSession(
            ConversationSession(
                id = sessionId,
                userId = profile.userId,
                languageCode = profile.activeTargetLanguageCode,
                persona = selectedPersona,
                topic = selectedTopic,
                level = selectedLevel,
                summary = "${serializedMessages.size} رسائل • آخر طلاقة ${feedback.fluencyScore}%",
                messages = serializedMessages.take(100),
            )
        )
        onRecordVoiceXp(feedback.fluencyScore)
    }

    fun sendUserUtterance(text: String) {
        aiViewModel.sendVoiceConversationTurn(
            targetLanguageName = targetLang.nativeName,
            persona = selectedPersona,
            topic = selectedTopic,
            cefrLevel = selectedLevel,
            userSpeech = text,
        ) { feedback, serializedMessages ->
            persistReply(feedback, serializedMessages)
        }
    }

    fun startVoiceCapture() {
        micStatus = ""
        if (networkMonitor.isCurrentlyOnline()) {
            val started = feedbackHelper.startAudioRecording { err ->
                micStatus = err
            }
            if (started) {
                micStatus = "جارٍ التسجيل... تحدّث ثم اضغط إيقاف وإرسال"
            }
        } else {
            micStatus = "وضع دون اتصال: تحدّث الآن..."
            feedbackHelper.startListening(
                localeTag = targetLang.ttsLocaleTag,
                onPartial = { micStatus = it },
                onResult = { t, _ ->
                    micStatus = ""
                    sendUserUtterance(t)
                },
                onError = { micStatus = it },
            )
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            micStatus = "يرجى السماح بصلاحية الميكروفون للتحدث صوتيًا، أو استخدم الكتابة أدناه."
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("محادثة صوتية بالذكاء الاصطناعي") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("voice_chat_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(onClick = { showSavedSessions = !showSavedSessions }) {
                        Icon(Icons.Filled.History, contentDescription = "المحادثات المحفوظة")
                    }
                    IconButton(onClick = {
                        sessionId = "conv_${UUID.randomUUID().toString().take(8)}"
                        aiViewModel.clearVoiceConversation()
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "محادثة جديدة")
                    }
                },
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            ) {
                if (showSavedSessions && savedSessions.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("استئناف محادثة محفوظة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            savedSessions.take(4).forEach { sess ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            sessionId = sess.id
                                            selectedPersona = sess.persona
                                            selectedTopic = sess.topic
                                            selectedLevel = sess.level
                                            aiViewModel.loadSavedVoiceSession(sess)
                                            showSavedSessions = false
                                        }
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("${sess.topic} (${sess.persona})", style = MaterialTheme.typography.bodyMedium)
                                    Text(sess.level, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                // Persona / Topic / Level selector chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(personas) { p ->
                        FilterChip(selected = selectedPersona == p, onClick = { selectedPersona = p }, label = { Text(p) })
                    }
                }
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(topics) { t ->
                        FilterChip(selected = selectedTopic == t, onClick = { selectedTopic = t }, label = { Text(t) })
                    }
                }
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CefrLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = selectedLevel == lvl.code,
                            onClick = { selectedLevel = lvl.code },
                            label = { Text(lvl.code) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (voiceMessages.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("ابدأ المحادثة بـ ${targetLang.nameAr}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("اضغط زر الميكروفون وتحدّث حول «$selectedTopic» مع «$selectedPersona» بمستوى $selectedLevel. ستحصل على رد صوتي، ترجمة فورية، وتصحيح لطيف للأخطاء.")
                                }
                            }
                        }
                    }
                    items(voiceMessages) { msg ->
                        val isUser = msg.role == "user"
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.surface
                            ),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(if (isUser) "أنت" else selectedPersona, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    if (!isUser) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (msg.fluencyScore != null) {
                                                Surface(color = EmeraldSecondary.copy(alpha = 0.15f), shape = RoundedCornerShape(10.dp)) {
                                                    Text("طلاقة ${msg.fluencyScore}%", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = EmeraldSecondary)
                                                }
                                            }
                                            IconButton(onClick = { feedbackHelper.speak(msg.text, targetLang.ttsLocaleTag) }) {
                                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "إعادة الاستماع")
                                            }
                                        }
                                    }
                                }
                                Text(msg.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (msg.translationAr.isNotBlank()) {
                                    Text("الترجمة: ${msg.translationAr}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (msg.correctionNoteAr.isNotBlank()) {
                                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(10.dp)) {
                                        Text("ملاحظة المعلم: ${msg.correctionNoteAr}", modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                    if (voiceState is AiChatUiState.Loading) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("المدرس يحضّر الرد الصوتي والتقييم...")
                            }
                        }
                    }
                    if (voiceState is AiChatUiState.Error) {
                        item { Text((voiceState as AiChatUiState.Error).message, color = MaterialTheme.colorScheme.error) }
                    }
                }

                if (isRecording) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("0:%02d".format(recSeconds), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(
                            progress = { recLevel },
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (micStatus.isNotBlank()) {
                    Text(micStatus, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 4.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            when {
                                isRecording -> {
                                    val rec = feedbackHelper.stopAudioRecording()
                                    micStatus = ""
                                    when {
                                        rec == null || rec.isTooShort -> {
                                            micStatus = "التسجيل قصير جدًا، اضغط وتحدث بجملة واضحة ثانية واحدة على الأقل ثم اضغط إيقاف."
                                        }
                                        !rec.hasAudibleSignal -> {
                                            micStatus = "لم يصل أي صوت من الميكروفون (شدة الصوت 0%). تأكد من تفعيل الميكروفون في المتصفح أو الجهاز، أو اكتب جملتك أدناه."
                                        }
                                        else -> {
                                            aiViewModel.sendVoiceConversationAudio(
                                                audioBytes = rec.bytes,
                                                mimeType = rec.mimeType,
                                                targetLanguageName = targetLang.nativeName,
                                                persona = selectedPersona,
                                                topic = selectedTopic,
                                                cefrLevel = selectedLevel,
                                            ) { feedback, serializedMessages ->
                                                persistReply(feedback, serializedMessages)
                                            }
                                        }
                                    }
                                }
                                isListening -> feedbackHelper.stopListening()
                                else -> {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startVoiceCapture() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = if (isRecording) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        else ButtonDefaults.buttonColors(),
                        enabled = voiceState !is AiChatUiState.Loading,
                        modifier = Modifier.height(52.dp).testTag("voice_mic_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                isRecording -> "إيقاف وإرسال"
                                isListening -> "إيقاف"
                                else -> "تحدّث"
                            }
                        )
                    }

                    OutlinedTextField(
                        value = manualSpeechFallback,
                        onValueChange = { manualSpeechFallback = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("أو اكتب جملتك...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                    )

                    IconButton(
                        onClick = {
                            if (manualSpeechFallback.isNotBlank()) {
                                val txt = manualSpeechFallback
                                manualSpeechFallback = ""
                                sendUserUtterance(txt)
                            }
                        },
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = MaterialTheme.colorScheme.onSecondary)
                    }
                }
            }
        }
    }
}
