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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FeedbackHelper
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.model.GameKind
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.EmeraldSecondary
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamesScreen(
    languageCode: String,
    feedbackHelper: FeedbackHelper,
    onGameWon: (GameKind, score: Int) -> Unit,
    onBack: () -> Unit,
) {
    var activeGame by remember { mutableStateOf<GameKind?>(null) }
    BackHandler {
        if (activeGame != null) activeGame = null else onBack()
    }

    val lang = LanguagesAndTasksData.languageByCode(languageCode)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(activeGame?.titleAr ?: "الألعاب التعليمية (${lang.nameAr})") },
                navigationIcon = {
                    IconButton(
                        onClick = { if (activeGame != null) activeGame = null else onBack() },
                        modifier = Modifier.testTag("games_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            val current = activeGame
            if (current == null) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Text(
                            "10 ألعاب تفاعلية لتقوية المفردات والسرعة والاستماع — مجانًا بالكامل!",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(GameKind.entries, key = { it.id }) { game ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activeGame = game }
                                .testTag("game_card_${game.id}"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(14.dp)) {
                                        Icon(Icons.Filled.Games, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(10.dp))
                                    }
                                    Column {
                                        Text(game.titleAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(game.subtitleAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Surface(color = AmberTertiary.copy(alpha = 0.16f), shape = RoundedCornerShape(12.dp)) {
                                    Text("+${game.xpReward} XP", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLarge, color = AmberTertiary)
                                }
                            }
                        }
                    }
                }
            } else {
                MiniGameArena(
                    game = current,
                    languageCode = languageCode,
                    feedbackHelper = feedbackHelper,
                    onFinished = { score ->
                        onGameWon(current, score)
                        activeGame = null
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiniGameArena(
    game: GameKind,
    languageCode: String,
    feedbackHelper: FeedbackHelper,
    onFinished: (score: Int) -> Unit,
) {
    val lang = LanguagesAndTasksData.languageByCode(languageCode)
    val bundle = LanguagesAndTasksData.bundles[languageCode] ?: LanguagesAndTasksData.bundles["en"]!!
    val phrases = bundle.phrases

    Column(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (game) {
            GameKind.MEMORY_MATCH, GameKind.PAIR_MATCH -> {
                val subset = remember(languageCode) { phrases.take(4) }
                val leftItems = remember(subset) { subset.map { it.term } }
                val rightItems = remember(subset) { subset.map { it.translationAr }.shuffled() }
                var selectedLeft by remember { mutableStateOf<String?>(null) }
                val matched = remember { mutableStateListOf<String>() }

                Text("طابق كل كلمة بالمعنى الصحيح (${matched.size}/${subset.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        leftItems.forEach { term ->
                            val isDone = term in matched
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable(enabled = !isDone) { selectedLeft = term },
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        isDone -> EmeraldSecondary.copy(alpha = 0.25f)
                                        selectedLeft == term -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                ),
                            ) { Text(term, modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold) }
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rightItems.forEach { ar ->
                            val pairTerm = subset.firstOrNull { it.translationAr == ar }?.term
                            val isDone = pairTerm != null && pairTerm in matched
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable(enabled = !isDone) {
                                    if (pairTerm != null && selectedLeft == pairTerm) {
                                        feedbackHelper.playCorrect()
                                        matched.add(pairTerm)
                                        selectedLeft = null
                                    } else {
                                        feedbackHelper.playWrong()
                                        feedbackHelper.vibrateError()
                                        selectedLeft = null
                                    }
                                },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isDone) EmeraldSecondary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
                                ),
                            ) { Text(ar, modifier = Modifier.padding(14.dp)) }
                        }
                    }
                }
                if (matched.size == subset.size) {
                    LaunchedEffect(matched.size) { feedbackHelper.playCelebration() }
                    Button(onClick = { onFinished(100) }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("أحسنت! احصد +${game.xpReward} XP")
                    }
                }
            }

            GameKind.SENTENCE_ORDER -> {
                var idx by remember { mutableIntStateOf(0) }
                val phrase = phrases[idx % phrases.size]
                val shuffledWords = remember(idx) { phrase.sentenceTarget.split(" ").filter { it.isNotBlank() }.shuffled() }
                val picked = remember(idx) { mutableStateListOf<String>() }
                val isCorrect = picked.joinToString(" ") == phrase.sentenceTarget

                Text("رتّب الجملة: ${phrase.sentenceAr}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(
                        text = if (picked.isEmpty()) "اضغط الكلمات بالترتيب..." else picked.joinToString(" "),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    shuffledWords.forEach { w ->
                        FilterChip(
                            selected = w in picked,
                            onClick = {
                                feedbackHelper.playSelect()
                                if (w in picked) picked.remove(w) else picked.add(w)
                            },
                            label = { Text(w) },
                        )
                    }
                }
                if (isCorrect) {
                    LaunchedEffect(idx, isCorrect) { feedbackHelper.playCorrect() }
                    Text("ترتيب صحيح! ✅", color = EmeraldSecondary, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = {
                            if (idx < 2) idx++ else {
                                feedbackHelper.playCelebration()
                                onFinished(100)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) { Text(if (idx < 2) "الجملة التالية" else "إنهاء اللعبة (+${game.xpReward} XP)") }
                }
            }

            GameKind.GUESS_WORD -> {
                var idx by remember { mutableIntStateOf(0) }
                val phrase = phrases[idx % phrases.size]
                val cleanWord = phrase.blankAnswer
                val hint = cleanWord.mapIndexed { i, c -> if (i == 0 || i == cleanWord.lastIndex) c else '_' }.joinToString(" ")
                var guess by remember(idx) { mutableStateOf("") }
                var solved by remember(idx) { mutableStateOf(false) }

                Text("خمّن الكلمة التي تعني: «${phrase.translationAr}»", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("التلميح: $hint (${cleanWord.length} حروف)", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = guess,
                    onValueChange = { guess = it },
                    label = { Text("اكتب الكلمة كاملة") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Button(
                    onClick = {
                        if (guess.trim().equals(cleanWord, ignoreCase = true)) {
                            feedbackHelper.playCorrect()
                            solved = true
                        } else {
                            feedbackHelper.playWrong()
                            feedbackHelper.vibrateError()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("تحقق") }
                if (solved) {
                    Text("إجابة صحيحة: $cleanWord ✅", color = EmeraldSecondary)
                    Button(
                        onClick = {
                            if (idx < 2) idx++ else {
                                feedbackHelper.playCelebration()
                                onFinished(95)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (idx < 2) "الكلمة التالية" else "استلام +${game.xpReward} XP")
                    }
                }
            }

            else -> {
                // Covers WORD_CHALLENGE, TRANSLATION_RACE, PICK_ICON, LISTENING_CHALLENGE, SPEED_BLITZ, FILL_SENTENCE
                val roundTotal = if (game == GameKind.SPEED_BLITZ) 6 else 4
                var round by remember { mutableIntStateOf(0) }
                var score by remember { mutableIntStateOf(0) }
                var secondsLeft by remember(game) { mutableIntStateOf(45) }
                var chosen by remember(round) { mutableStateOf("") }

                if (game == GameKind.TRANSLATION_RACE || game == GameKind.SPEED_BLITZ) {
                    LaunchedEffect(game, round) {
                        while (secondsLeft > 0 && round < roundTotal) {
                            delay(1000L)
                            secondsLeft--
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text("الوقت المتبقي: $secondsLeft ثانية", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary)
                    }
                }

                val phrase = phrases[round % phrases.size]
                val promptTitle: String
                val options: List<String>
                val answer: String

                when (game) {
                    GameKind.PICK_ICON -> {
                        promptTitle = "اختر الرمز المعبر عن: ${phrase.term}"
                        options = phrases.take(4).map { it.iconHint }.distinct()
                        answer = phrase.iconHint
                    }
                    GameKind.FILL_SENTENCE -> {
                        promptTitle = "أكمل الجملة: ${phrase.blankSentence}"
                        options = (listOf(phrase.blankAnswer) + phrase.wrongChoicesTarget).distinct().shuffled()
                        answer = phrase.blankAnswer
                    }
                    GameKind.LISTENING_CHALLENGE -> {
                        promptTitle = "استمع جيدًا واختر المعنى الصحيح:"
                        options = (listOf(phrase.translationAr) + phrase.wrongChoicesAr).distinct().shuffled()
                        answer = phrase.translationAr
                    }
                    else -> {
                        promptTitle = "اختر الترجمة الأسرع لـ: ${phrase.term}"
                        options = (listOf(phrase.translationAr) + phrase.wrongChoicesAr).distinct().shuffled()
                        answer = phrase.translationAr
                    }
                }

                Text("الجولة ${round + 1} من $roundTotal • النقاط: $score", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(promptTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

                if (game == GameKind.LISTENING_CHALLENGE) {
                    OutlinedButton(onClick = { feedbackHelper.speak(phrase.term, lang.ttsLocaleTag) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("استماع")
                    }
                }

                options.forEach { opt ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = chosen.isBlank()) {
                            chosen = opt
                            if (opt == answer) {
                                feedbackHelper.playCorrect()
                                score++
                            } else {
                                feedbackHelper.playWrong()
                                feedbackHelper.vibrateError()
                            }
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                chosen.isBlank() -> MaterialTheme.colorScheme.surface
                                opt == answer -> EmeraldSecondary.copy(alpha = 0.22f)
                                opt == chosen -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surface
                            }
                        ),
                    ) { Text(opt, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium) }
                }

                if (chosen.isNotBlank()) {
                    Button(
                        onClick = {
                            if (round + 1 < roundTotal && secondsLeft > 0) {
                                round++
                            } else {
                                feedbackHelper.playCelebration()
                                onFinished(((score.toFloat() / roundTotal) * 100).toInt().coerceAtLeast(60))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text(if (round + 1 < roundTotal && secondsLeft > 0) "التالي" else "إنهاء وحصد +${game.xpReward} XP")
                    }
                }
            }
        }
    }
}
