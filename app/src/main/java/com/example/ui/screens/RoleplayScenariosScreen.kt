package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.FeedbackHelper
import com.example.core.NetworkMonitor
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.curriculum.RoleplayCatalog
import com.example.data.curriculum.RoleplayScenario
import com.example.data.model.UserProfile
import com.example.data.remote.RoleplayEvaluationReport
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.VioletAi
import com.example.ui.viewmodel.AiViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoleplayScenariosScreen(
    profile: UserProfile,
    aiViewModel: AiViewModel,
    feedbackHelper: FeedbackHelper,
    onRoleplayCompleted: (scenarioTitle: String, overallScore: Int, xpReward: Int) -> Unit,
    onSavePhraseToVocabulary: (term: String, translationAr: String, topic: String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val networkMonitor = remember { NetworkMonitor(context) }
    val targetLang = LanguagesAndTasksData.languageByCode(profile.activeTargetLanguageCode)
    val state by aiViewModel.roleplayState.collectAsStateWithLifecycle()

    val isRecording by feedbackHelper.isRecording.collectAsStateWithLifecycle()
    val isListening by feedbackHelper.isListening.collectAsStateWithLifecycle()
    val recSeconds by feedbackHelper.recordingSeconds.collectAsStateWithLifecycle()
    val recLevel by feedbackHelper.recordingLevel.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            feedbackHelper.cancelAudioRecording()
            feedbackHelper.stopListening()
        }
    }

    BackHandler {
        if (state.scenario != null) {
            feedbackHelper.cancelAudioRecording()
            feedbackHelper.stopListening()
            aiViewModel.exitRoleplay()
        } else {
            onBack()
        }
    }

    var selectedFilter by remember { mutableStateOf("الكل") }
    var showCustomDialog by remember { mutableStateOf(false) }

    val activeScenario = state.scenario
    val report = state.report

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when {
                            report != null -> "تقرير أداء المحاكاة"
                            activeScenario != null -> "${activeScenario.emoji} ${activeScenario.titleAr}"
                            else -> "محاكاة مواقف الحياة الواقعية"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (activeScenario != null) {
                                feedbackHelper.cancelAudioRecording()
                                feedbackHelper.stopListening()
                                aiViewModel.exitRoleplay()
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("roleplay_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (activeScenario != null && report == null) {
                        val userTurns = state.messages.count { it.role == "user" }
                        if (userTurns >= 1) {
                            TextButton(
                                onClick = {
                                    aiViewModel.finishAndEvaluateRoleplay(
                                        targetLanguageName = targetLang.nativeName,
                                        cefrLevel = profile.cefrLevel,
                                    ) { scen, evalReport ->
                                        feedbackHelper.playCelebration()
                                        onRoleplayCompleted(scen.titleAr, evalReport.overallScore, scen.xpReward)
                                    }
                                },
                                enabled = !state.isBusy && !state.isEvaluating,
                                modifier = Modifier.testTag("roleplay_finish_top_button"),
                            ) {
                                Text("تقييم", fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(
                            onClick = {
                                feedbackHelper.cancelAudioRecording()
                                aiViewModel.startRoleplay(
                                    scenario = activeScenario,
                                    targetLanguageName = targetLang.nativeName,
                                    cefrLevel = profile.cefrLevel,
                                ) { openingLine ->
                                    feedbackHelper.speak(openingLine, targetLang.ttsLocaleTag)
                                }
                            },
                            modifier = Modifier.testTag("roleplay_restart_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "إعادة الموقف")
                        }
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
            when {
                activeScenario == null -> {
                    RoleplayCatalogView(
                        languageNameAr = targetLang.nameAr,
                        flagEmoji = targetLang.flagEmoji,
                        selectedFilter = selectedFilter,
                        onSelectFilter = { selectedFilter = it },
                        onOpenCustomDialog = { showCustomDialog = true },
                        onStartScenario = { scenario ->
                            feedbackHelper.playSelect()
                            aiViewModel.startRoleplay(
                                scenario = scenario,
                                targetLanguageName = targetLang.nativeName,
                                cefrLevel = profile.cefrLevel,
                            ) { openingLine ->
                                feedbackHelper.speak(openingLine, targetLang.ttsLocaleTag)
                            }
                        },
                    )
                }

                report != null -> {
                    RoleplayReportView(
                        scenario = activeScenario,
                        report = report,
                        ttsLocaleTag = targetLang.ttsLocaleTag,
                        feedbackHelper = feedbackHelper,
                        onSavePhrase = { phrase, meaning ->
                            feedbackHelper.playReward()
                            onSavePhraseToVocabulary(phrase, meaning, activeScenario.titleAr)
                        },
                        onRetryScenario = {
                            feedbackHelper.playSelect()
                            aiViewModel.startRoleplay(
                                scenario = activeScenario,
                                targetLanguageName = targetLang.nativeName,
                                cefrLevel = profile.cefrLevel,
                            ) { openingLine ->
                                feedbackHelper.speak(openingLine, targetLang.ttsLocaleTag)
                            }
                        },
                        onChooseAnother = { aiViewModel.exitRoleplay() },
                    )
                }

                else -> {
                    RoleplayMissionView(
                        scenario = activeScenario,
                        profile = profile,
                        targetLanguageName = targetLang.nativeName,
                        ttsLocaleTag = targetLang.ttsLocaleTag,
                        networkMonitor = networkMonitor,
                        aiViewModel = aiViewModel,
                        feedbackHelper = feedbackHelper,
                        isRecording = isRecording,
                        isListening = isListening,
                        recSeconds = recSeconds,
                        recLevel = recLevel,
                        onRoleplayCompleted = onRoleplayCompleted,
                    )
                }
            }
        }
    }

    if (showCustomDialog) {
        var customTitle by remember { mutableStateOf("") }
        var customPartner by remember { mutableStateOf("") }
        var customLevel by remember { mutableStateOf(profile.cefrLevel) }
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("تصميم موقف حياتي مخصص") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("الموقف (مثال: استئجار سيارة)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("roleplay_custom_title"),
                    )
                    OutlinedTextField(
                        value = customPartner,
                        onValueChange = { customPartner = it },
                        label = { Text("دور الطرف الآخر (مثال: موظف التأجير)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("roleplay_custom_partner"),
                    )
                    Text("المستوى:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("A1", "A2", "B1", "B2", "C1").forEach { lvl ->
                            FilterChip(
                                selected = customLevel == lvl,
                                onClick = { customLevel = lvl },
                                label = { Text(lvl) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val custom = RoleplayCatalog.createCustomScenario(
                            titleAr = customTitle,
                            partnerRoleAr = customPartner,
                            cefrLevel = customLevel,
                        )
                        showCustomDialog = false
                        feedbackHelper.playSelect()
                        aiViewModel.startRoleplay(
                            scenario = custom,
                            targetLanguageName = targetLang.nativeName,
                            cefrLevel = customLevel,
                        ) { openingLine ->
                            feedbackHelper.speak(openingLine, targetLang.ttsLocaleTag)
                        }
                    },
                    modifier = Modifier.testTag("roleplay_custom_start"),
                ) {
                    Text("ابدأ المحاكاة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("إلغاء") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoleplayCatalogView(
    languageNameAr: String,
    flagEmoji: String,
    selectedFilter: String,
    onSelectFilter: (String) -> Unit,
    onOpenCustomDialog: () -> Unit,
    onStartScenario: (RoleplayScenario) -> Unit,
) {
    val filters = listOf("الكل", "A1", "A2", "B1", "B2")
    val visibleScenarios = remember(selectedFilter) {
        if (selectedFilter == "الكل") RoleplayCatalog.scenarios
        else RoleplayCatalog.scenarios.filter { it.cefrLevel == selectedFilter }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 840.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                                )
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "تدرّب على مواقف حقيقية باللغة $languageNameAr $flagEmoji",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "أنجز 3 أهداف عملية في كل مشهد بالصوت أو الكتابة، واحصل على تقييم مفصّل لقواعدك ومفرداتك وطلاقتك مجانًا.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = onOpenCustomDialog,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("roleplay_custom_button"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("صمّم موقفًا مخصصًا من اختيارك")
                        }
                    }
                }
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                filters.forEach { lvl ->
                    FilterChip(
                        selected = selectedFilter == lvl,
                        onClick = { onSelectFilter(lvl) },
                        label = { Text(if (lvl == "الكل") "كل المستويات" else "مستوى $lvl") },
                    )
                }
            }
        }

        items(visibleScenarios, key = { it.id }) { scenario ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onStartScenario(scenario) }
                    .testTag("roleplay_card_${scenario.id}"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(52.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(scenario.emoji, fontSize = 26.sp)
                                }
                            }
                            Column {
                                Text(scenario.titleAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "الدور المقابل: ${scenario.partnerRoleAr}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    scenario.cefrLevel,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                "+${scenario.xpReward} XP",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberTertiary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Text(scenario.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("أهداف المهمة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            scenario.objectives.forEachIndexed { i, obj ->
                                Text("${i + 1}. ${obj.titleAr}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Button(
                        onClick = { onStartScenario(scenario) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_${scenario.id}"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ابدأ المحاكاة الآن", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleplayMissionView(
    scenario: RoleplayScenario,
    profile: UserProfile,
    targetLanguageName: String,
    ttsLocaleTag: String,
    networkMonitor: NetworkMonitor,
    aiViewModel: AiViewModel,
    feedbackHelper: FeedbackHelper,
    isRecording: Boolean,
    isListening: Boolean,
    recSeconds: Int,
    recLevel: Float,
    onRoleplayCompleted: (scenarioTitle: String, overallScore: Int, xpReward: Int) -> Unit,
) {
    val context = LocalContext.current
    val state by aiViewModel.roleplayState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var objectivesExpanded by remember { mutableStateOf(true) }
    var textInput by remember { mutableStateOf("") }
    var micStatus by remember { mutableStateOf("") }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size - 1)
        }
    }

    fun handleTurnOutcome(partnerLine: String, newlyDone: Int) {
        if (newlyDone > 0) feedbackHelper.playReward()
        feedbackHelper.speak(partnerLine, ttsLocaleTag)
    }

    fun sendUserText(txt: String) {
        aiViewModel.sendRoleplayText(
            userText = txt,
            targetLanguageName = targetLanguageName,
            cefrLevel = profile.cefrLevel,
        ) { reply, newlyDone ->
            handleTurnOutcome(reply, newlyDone)
        }
    }

    fun beginCapture() {
        micStatus = ""
        if (networkMonitor.isCurrentlyOnline()) {
            val started = feedbackHelper.startAudioRecording { err -> micStatus = err }
            if (started) {
                micStatus = "جارٍ التسجيل... تحدّث الآن ثم اضغط إيقاف وإرسال"
            }
        } else {
            micStatus = "وضع دون اتصال: تحدّث الآن..."
            feedbackHelper.startListening(
                localeTag = ttsLocaleTag,
                onPartial = { micStatus = it },
                onResult = { transcript, _ ->
                    micStatus = ""
                    sendUserText(transcript)
                },
                onError = { micStatus = it },
            )
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) beginCapture()
        else micStatus = "يرجى السماح بصلاحية الميكروفون للتحدث صوتيًا، أو استخدم التلميحات أو الكتابة أدناه."
    }

    Column(
        modifier = Modifier
            .widthIn(max = 840.dp)
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        // 1. Live Mission Objectives Checklist
        val doneCount = state.completedObjectiveIndices.size
        val totalObj = scenario.objectives.size.coerceAtLeast(1)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (doneCount >= totalObj) EmeraldSecondary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surface,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { objectivesExpanded = !objectivesExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "أهداف الموقف ($doneCount / $totalObj)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (doneCount >= totalObj) EmeraldSecondary else MaterialTheme.colorScheme.primary,
                        )
                        Text(scenario.settingAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(
                        if (objectivesExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "عرض الأهداف",
                    )
                }

                LinearProgressIndicator(
                    progress = { (doneCount.toFloat() / totalObj).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (doneCount >= totalObj) EmeraldSecondary else MaterialTheme.colorScheme.primary,
                )

                AnimatedVisibility(visible = objectivesExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                        scenario.objectives.forEachIndexed { idx, obj ->
                            val isDone = idx in state.completedObjectiveIndices
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isDone) EmeraldSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = obj.titleAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isDone) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isDone) EmeraldSecondary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // 2. Conversation Timeline
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(state.messages) { msg ->
                val isUser = msg.role == "user"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
                        else MaterialTheme.colorScheme.surface,
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isUser) "أنت" else "${scenario.emoji} ${scenario.partnerRoleAr}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isUser) MaterialTheme.colorScheme.primary else VioletAi,
                                fontWeight = FontWeight.Bold,
                            )
                            if (!isUser) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { feedbackHelper.speak(msg.text, ttsLocaleTag, speed = 0.72f) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.Filled.SlowMotionVideo, contentDescription = "نطق بطيء", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { feedbackHelper.speak(msg.text, ttsLocaleTag, speed = 1.0f) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "استماع", modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                        Text(msg.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (msg.translationAr.isNotBlank()) {
                            Text(
                                text = "الترجمة: ${msg.translationAr}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (msg.correctionNoteAr.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = "ملاحظة المدرب: ${msg.correctionNoteAr}",
                                    modifier = Modifier.padding(8.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }

            if (state.isBusy || state.isEvaluating) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 4.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            if (state.isEvaluating) "جارٍ تحليل محادثتك وإعداد تقرير الأداء..."
                            else "${scenario.partnerRoleAr} يجهّز الرد..."
                        )
                    }
                }
            }

            val err = state.errorMessage
            if (!err.isNullOrBlank()) {
                item {
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // 3. Finish & Evaluate Banner when objectives completed or naturally done
        if (state.sceneFinished && !state.isEvaluating) {
            Button(
                onClick = {
                    aiViewModel.finishAndEvaluateRoleplay(
                        targetLanguageName = targetLanguageName,
                        cefrLevel = profile.cefrLevel,
                    ) { scen, evalReport ->
                        feedbackHelper.playCelebration()
                        onRoleplayCompleted(scen.titleAr, evalReport.overallScore, scen.xpReward)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSecondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .height(48.dp)
                    .testTag("roleplay_finish_banner_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Filled.Assessment, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("أتممت الموقف! اعرض تقرير الأداء (+${scenario.xpReward} XP)", fontWeight = FontWeight.Bold)
            }
        }

        // 4. Suggested Reply Hints
        if (state.suggestedReplies.isNotEmpty() && !state.isBusy && !state.isEvaluating) {
            Text(
                text = "اقتراحات سريعة (اضغط للإرسال أو الاستماع):",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(state.suggestedReplies) { suggestion ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.clickable {
                            feedbackHelper.playSelect()
                            sendUserText(suggestion)
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(suggestion, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            IconButton(
                                onClick = { feedbackHelper.speak(suggestion, ttsLocaleTag) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "استماع للاقتراح", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // 5. Recording Meter & Mic / Text Controls
        if (isRecording) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "0:%02d".format(recSeconds),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                )
                LinearProgressIndicator(
                    progress = { recLevel },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        if (micStatus.isNotBlank()) {
            Text(micStatus, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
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
                                    micStatus = "لم يصل أي صوت من الميكروفون (شدة الصوت 0%). تأكد من الميكروفون أو اكتب ردك."
                                }
                                else -> {
                                    aiViewModel.sendRoleplayAudio(
                                        audioBytes = rec.bytes,
                                        mimeType = rec.mimeType,
                                        targetLanguageName = targetLanguageName,
                                        cefrLevel = profile.cefrLevel,
                                    ) { reply, newlyDone ->
                                        handleTurnOutcome(reply, newlyDone)
                                    }
                                }
                            }
                        }
                        isListening -> feedbackHelper.stopListening()
                        else -> {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) beginCapture() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                colors = if (isRecording) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.buttonColors(),
                enabled = !state.isBusy && !state.isEvaluating,
                modifier = Modifier
                    .height(52.dp)
                    .testTag("roleplay_mic_button"),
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
                value = textInput,
                onValueChange = { textInput = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("roleplay_text_input"),
                placeholder = { Text("أو اكتب ردك...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )

            IconButton(
                onClick = {
                    if (textInput.isNotBlank() && !state.isBusy && !state.isEvaluating) {
                        val txt = textInput
                        textInput = ""
                        sendUserText(txt)
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary)
                    .testTag("roleplay_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = MaterialTheme.colorScheme.onSecondary)
            }
        }
    }
}

@Composable
private fun RoleplayReportView(
    scenario: RoleplayScenario,
    report: RoleplayEvaluationReport,
    ttsLocaleTag: String,
    feedbackHelper: FeedbackHelper,
    onSavePhrase: (phraseTarget: String, meaningAr: String) -> Unit,
    onRetryScenario: () -> Unit,
    onChooseAnother: () -> Unit,
) {
    val savedIndices = remember { mutableStateListOf<Int>() }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 840.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(scenario.emoji, fontSize = 42.sp)
                    Text("أحسنت! أنهيت موقف «${scenario.titleAr}»", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(color = EmeraldSecondary.copy(alpha = 0.18f), shape = RoundedCornerShape(14.dp)) {
                            Text(
                                "التقييم العام: ${report.overallScore}%",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(color = AmberTertiary.copy(alpha = 0.2f), shape = RoundedCornerShape(14.dp)) {
                            Text(
                                "+${scenario.xpReward} XP",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberTertiary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Text(report.summaryAr, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تفصيل المهارات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    SkillScoreBar("المفردات وملاءمة الموقف", report.vocabularyScore)
                    SkillScoreBar("دقة القواعد والتركيب", report.grammarScore)
                    SkillScoreBar("الطلاقة واللباقة", report.fluencyScore)
                }
            }
        }

        if (report.strengthsAr.isNotEmpty() || report.improvementsAr.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (report.strengthsAr.isNotEmpty()) {
                            Text("نقاط القوة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldSecondary)
                            report.strengthsAr.forEach { s ->
                                Text("• $s", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (report.improvementsAr.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text("نصائح للتطوير", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            report.improvementsAr.forEach { tip ->
                                Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        if (report.keyPhrases.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("عبارات ذهبية من هذا الموقف", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        report.keyPhrases.forEachIndexed { idx, phrase ->
                            val isSaved = idx in savedIndices
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    IconButton(
                                        onClick = { feedbackHelper.speak(phrase.phraseTarget, ttsLocaleTag) },
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "نطق العبارة")
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(phrase.phraseTarget, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                                        Text(phrase.meaningAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (!isSaved) {
                                                savedIndices.add(idx)
                                                onSavePhrase(phrase.phraseTarget, phrase.meaningAr)
                                            }
                                        },
                                        enabled = !isSaved,
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(
                                            if (isSaved) Icons.Filled.Check else Icons.Filled.BookmarkAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isSaved) "محفوظة" else "احفظ")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onRetryScenario,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("إعادة الموقف")
                }
                Button(
                    onClick = onChooseAnother,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("موقف آخر")
                }
            }
        }
    }
}

@Composable
private fun SkillScoreBar(label: String, score: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("$score%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
    }
}
