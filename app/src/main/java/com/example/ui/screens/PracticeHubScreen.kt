package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FeedbackHelper
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.model.UserProfile
import com.example.data.model.UserVocabulary
import com.example.ui.theme.CoralHeart
import com.example.ui.theme.EmeraldSecondary

@Composable
fun PracticeHubScreen(
    profile: UserProfile,
    vocabCount: Int,
    onOpenAiTutor: () -> Unit,
    onOpenVoiceChat: () -> Unit,
    onOpenRoleplay: () -> Unit,
    onOpenVocabulary: () -> Unit,
    onOpenGrammar: () -> Unit,
    onOpenListening: () -> Unit,
    onOpenSpeakingCoach: () -> Unit,
    onOpenStories: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSkillTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeLang = LanguagesAndTasksData.languageByCode(profile.activeTargetLanguageCode)
    val tools = listOf(
        Triple("محاكاة مواقف الحياة الواقعية 🎭", "مقهى، مطار، فندق، طبيب، مقابلة عمل مع أهداف وتقييم أداء", Icons.Filled.TheaterComedy) to onOpenRoleplay,
        Triple("المساعد الذكي «نور»", "شرح قواعد وتصحيح وتمارين بالذكاء الاصطناعي", Icons.Filled.AutoAwesome) to onOpenAiTutor,
        Triple("محادثة صوتية حية", "حوار فوري بالمايكروفون مع تقييم الطلاقة", Icons.Filled.RecordVoiceOver) to onOpenVoiceChat,
        Triple("قاموسي والمراجعة المتباعدة", "$vocabCount كلمة محفوظة بتقنية SM-2", Icons.Filled.Book) to onOpenVocabulary,
        Triple("مختبر القواعد", "شروحات مبسطة وأمثلة واختبارات تفاعلية", Icons.Filled.Spellcheck) to onOpenGrammar,
        Triple("استوديو الاستماع", "نصوص صوتية بسرعات متعددة وترجمة", Icons.Filled.Headphones) to onOpenListening,
        Triple("مدرب النطق والكلام", "تحليل فوري لكل كلمة تنطقها", Icons.Filled.Mic) to onOpenSpeakingCoach,
        Triple("مكتبة القصص", "قصص قصيرة ممتعة حسب مستواك ${profile.cefrLevel}", Icons.AutoMirrored.Filled.MenuBook) to onOpenStories,
        Triple("الألعاب التعليمية (10 ألعاب)", "تحديات ذكية وسريعة لربح XP مجانًا", Icons.Filled.Games) to onOpenGames,
        Triple("اختبار المهارات الأربعة", "القراءة والكتابة والاستماع والمحادثة", Icons.Filled.School) to onOpenSkillTest,
    )

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("استوديو الممارسة الذكية (${activeLang.nameAr})", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "جميع أدوات الذكاء الاصطناعي والنطق والقصص والألعاب متاحة مجانًا 100%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(tools) { (info, action) ->
                val (title, subtitle, icon) = info
                PracticeToolCard(title = title, subtitle = subtitle, icon = icon, onClick = action)
            }
        }
    }
}

@Composable
private fun PracticeToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("practice_tool_${title.hashCode()}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(50.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocabularyScreen(
    profile: UserProfile,
    vocabulary: List<UserVocabulary>,
    currentEpochDay: Long,
    feedbackHelper: FeedbackHelper,
    onToggleFavorite: (UserVocabulary) -> Unit,
    onAddWord: (term: String, translation: String, example: String, topic: String) -> Unit,
    onReviewSrs: (UserVocabulary, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val lang = LanguagesAndTasksData.languageByCode(profile.activeTargetLanguageCode)
    val langWords = vocabulary.filter { it.languageCode == profile.activeTargetLanguageCode }
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("الكل") }
    var showAddDialog by remember { mutableStateOf(false) }

    val dueWords = langWords.filter { it.nextReviewEpochDay <= currentEpochDay }
    val filtered = langWords.filter { w ->
        val matchesText = search.isBlank() || w.term.contains(search, true) || w.translation.contains(search, true) || w.topic.contains(search, true)
        val matchesMode = when (filterMode) {
            "المفضلة" -> w.favorite
            "مستحقة للمراجعة" -> w.nextReviewEpochDay <= currentEpochDay
            else -> true
        }
        matchesText && matchesMode
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("قاموسي الشخصي (${langWords.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }, modifier = Modifier.testTag("add_vocab_fab")) {
                Icon(Icons.Filled.Add, contentDescription = "إضافة كلمة")
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (dueWords.isNotEmpty()) {
                    val cardWord = dueWords.first()
                    item {
                        var reveal by remember(cardWord.id) { mutableStateOf(false) }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("بطاقة المراجعة المتباعدة (${dueWords.size} مستحقة)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(cardWord.term, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { feedbackHelper.speak(cardWord.term, lang.ttsLocaleTag) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "نطق الكلمة")
                                    }
                                }
                                if (!reveal) {
                                    OutlinedButton(onClick = { reveal = true }, modifier = Modifier.fillMaxWidth()) {
                                        Text("إظهار المعنى والمثال")
                                    }
                                } else {
                                    Text("المعنى: ${cardWord.translation}", style = MaterialTheme.typography.titleMedium, color = EmeraldSecondary)
                                    if (cardWord.exampleSentence.isNotBlank()) {
                                        Text("مثال: ${cardWord.exampleSentence}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { feedbackHelper.playSelect(); onReviewSrs(cardWord, false); reveal = false }, modifier = Modifier.weight(1f)) {
                                            Text("تحتاج مراجعة")
                                        }
                                        Button(onClick = { feedbackHelper.playCorrect(); onReviewSrs(cardWord, true); reveal = false }, modifier = Modifier.weight(1f)) {
                                            Text("تذكرتها جيدًا ✓")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("ابحث عن كلمة أو معنى أو موضوع...") },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("الكل", "المفضلة", "مستحقة للمراجعة").forEach { mode ->
                            FilterChip(selected = filterMode == mode, onClick = { filterMode = mode }, label = { Text(mode) })
                        }
                    }
                }

                items(filtered, key = { it.id }) { word ->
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
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${word.term} — ${word.translation}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (word.exampleSentence.isNotBlank()) {
                                    Text(word.exampleSentence, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${word.topic} • ${word.difficulty} • الفاصل ${word.srsIntervalDays} يوم", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Row {
                                IconButton(onClick = { feedbackHelper.speak(word.term, lang.ttsLocaleTag) }) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "نطق")
                                }
                                IconButton(onClick = { onToggleFavorite(word) }) {
                                    Icon(
                                        if (word.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = "تفضيل",
                                        tint = if (word.favorite) CoralHeart else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var newTerm by remember { mutableStateOf("") }
        var newTrans by remember { mutableStateOf("") }
        var newEx by remember { mutableStateOf("") }
        var newTopic by remember { mutableStateOf("شخصي") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("إضافة كلمة جديدة للقاموس") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newTerm, onValueChange = { newTerm = it }, label = { Text("الكلمة باللغة المستهدفة") })
                    OutlinedTextField(value = newTrans, onValueChange = { newTrans = it }, label = { Text("الترجمة بالعربية") })
                    OutlinedTextField(value = newEx, onValueChange = { newEx = it }, label = { Text("جملة مثال (اختياري)") })
                    OutlinedTextField(value = newTopic, onValueChange = { newTopic = it }, label = { Text("التصنيف") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newTerm.isNotBlank() && newTrans.isNotBlank()) {
                        feedbackHelper.playReward()
                        onAddWord(newTerm, newTrans, newEx, newTopic)
                        showAddDialog = false
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GrammarLabScreen(
    languageCode: String,
    feedbackHelper: FeedbackHelper,
    onCompletedLesson: (title: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val lang = LanguagesAndTasksData.languageByCode(languageCode)
    val lessons = remember(languageCode) { CurriculumCatalog.getGrammarLessons(languageCode) }
    var selectedLesson by remember { mutableStateOf(lessons.first()) }
    val answers = remember(selectedLesson.id) { mutableMapOf<String, String>() }
    var tick by remember(selectedLesson.id) { mutableStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("مختبر القواعد (${lang.nameAr})") },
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
                        items(lessons, key = { it.id }) { g ->
                            FilterChip(
                                selected = selectedLesson.id == g.id,
                                onClick = { selectedLesson = g },
                                label = { Text("${g.categoryAr} (${g.level.code})") },
                            )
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
                            Text(selectedLesson.titleAr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(selectedLesson.explanationAr, style = MaterialTheme.typography.bodyLarge)
                            Text("أمثلة عملية:", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            selectedLesson.examples.forEach { (target, ar) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(target, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                        Text(ar, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { feedbackHelper.speak(target, lang.ttsLocaleTag) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "نطق المثال")
                                    }
                                }
                            }
                        }
                    }
                }
                items(selectedLesson.quiz, key = { it.id }) { ex ->
                    val chosen = remember(tick, ex.id) { answers[ex.id].orEmpty() }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(ex.promptAr, style = MaterialTheme.typography.titleMedium)
                            Text(ex.targetText, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ex.options.forEach { opt ->
                                    FilterChip(
                                        selected = chosen == opt,
                                        onClick = {
                                            answers[ex.id] = opt
                                            tick++
                                            if (opt == ex.correctAnswer) feedbackHelper.playCorrect()
                                            else {
                                                feedbackHelper.playWrong()
                                                feedbackHelper.vibrateError()
                                            }
                                        },
                                        label = { Text(opt) },
                                    )
                                }
                            }
                            if (chosen.isNotBlank()) {
                                val ok = chosen == ex.correctAnswer
                                Text(
                                    text = (if (ok) "صحيح ✅: " else "التصحيح: ${ex.correctAnswer} — ") + ex.explanationAr,
                                    color = if (ok) EmeraldSecondary else MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
                item {
                    Button(
                        onClick = {
                            feedbackHelper.playCelebration()
                            onCompletedLesson(selectedLesson.titleAr)
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text("تثبيت القاعدة وحصد +20 XP")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ListeningStudioScreen(
    languageCode: String,
    feedbackHelper: FeedbackHelper,
    onCompletedTrack: (title: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val lang = LanguagesAndTasksData.languageByCode(languageCode)
    val tracks = remember(languageCode) { CurriculumCatalog.getListeningTracks(languageCode) }
    var currentTrack by remember { mutableStateOf(tracks.first()) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var showTranscript by remember(currentTrack.id) { mutableStateOf(false) }
    var showTranslation by remember(currentTrack.id) { mutableStateOf(false) }
    var chosenAnswer by remember(currentTrack.id) { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("استوديو الاستماع (${lang.nameAr})") },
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
                        items(tracks, key = { it.id }) { t ->
                            FilterChip(
                                selected = currentTrack.id == t.id,
                                onClick = { currentTrack = t },
                                label = { Text("${t.categoryAr} (${t.level.code})") },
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
                            Text(currentTrack.titleAr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { feedbackHelper.speak(currentTrack.spokenText, lang.ttsLocaleTag, speed) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("تشغيل / إعادة")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0.75f to "بطيء 0.75x", 1.0f to "طبيعي 1x", 1.25f to "سريع 1.25x").forEach { (spd, label) ->
                                    FilterChip(selected = speed == spd, onClick = { speed = spd }, label = { Text(label) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { showTranscript = !showTranscript }, modifier = Modifier.weight(1f)) {
                                    Text(if (showTranscript) "إخفاء النص" else "إظهار النص")
                                }
                                OutlinedButton(onClick = { showTranslation = !showTranslation }, modifier = Modifier.weight(1f)) {
                                    Text(if (showTranslation) "إخفاء الترجمة" else "عرض الترجمة")
                                }
                            }
                            if (showTranscript) {
                                Text(currentTrack.spokenText, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            if (showTranslation) {
                                Text(currentTrack.translationAr, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("كلمات جديدة من المقطع:", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                currentTrack.newWords.forEach { (w, tr) ->
                                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                                        Text("$w = $tr", modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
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
                            Text(currentTrack.question.promptAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            currentTrack.question.options.forEach { opt ->
                                FilterChip(
                                    selected = chosenAnswer == opt,
                                    onClick = {
                                        chosenAnswer = opt
                                        if (opt == currentTrack.question.correctAnswer) feedbackHelper.playCorrect()
                                        else {
                                            feedbackHelper.playWrong()
                                            feedbackHelper.vibrateError()
                                        }
                                    },
                                    label = { Text(opt) },
                                )
                            }
                            if (chosenAnswer.isNotBlank()) {
                                val ok = chosenAnswer == currentTrack.question.correctAnswer
                                Text(
                                    text = (if (ok) "أحسنت! إجابة دقيقة ✅ " else "الصحيح: ${currentTrack.question.correctAnswer} — ") + currentTrack.question.explanationAr,
                                    color = if (ok) EmeraldSecondary else MaterialTheme.colorScheme.error,
                                )
                                if (ok) {
                                    Button(
                                        onClick = {
                                            feedbackHelper.playCelebration()
                                            onCompletedTrack(currentTrack.titleAr)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("تسجيل إتمام الاستماع (+20 XP)")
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
