package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FeedbackHelper
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.model.Lesson

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestStudyScreen(
    feedbackHelper: FeedbackHelper,
    onRequestSignIn: () -> Unit,
) {
    var selectedLang by remember { mutableStateOf("en") }
    var activeLesson by remember { mutableStateOf<Lesson?>(null) }
    var showGames by remember { mutableStateOf(false) }
    var localXp by remember { mutableIntStateOf(0) }

    if (activeLesson != null) {
        LessonPlayerScreen(
            lesson = activeLesson!!,
            currentHearts = 5L,
            feedbackHelper = feedbackHelper,
            onLoseHeart = {},
            onRestoreHeartsFree = {},
            onLessonFinished = { score, _ ->
                if (score >= 50) localXp += activeLesson!!.xpReward
                activeLesson = null
            },
            onReportIssue = { _, _ -> },
            onExit = { activeLesson = null },
        )
        return
    }

    if (showGames) {
        GamesScreen(
            languageCode = selectedLang,
            feedbackHelper = feedbackHelper,
            onGameWon = { game, _ -> localXp += game.xpReward },
            onBack = { showGames = false },
        )
        return
    }

    BackHandler { onRequestSignIn() }

    val units = remember(selectedLang) { CurriculumCatalog.getUnitsForLanguage(selectedLang) }
    val activeLangObj = LanguagesAndTasksData.languageByCode(selectedLang)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الدراسة المحلية (${activeLangObj.nameAr}) • $localXp XP") },
                navigationIcon = {
                    IconButton(onClick = onRequestSignIn) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع لتسجيل الدخول")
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
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("معاينة محلية مجانية بالكامل", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("يمكنك تجربة الدروس والألعاب الأساسية الآن. لتفعيل المزامنة السحابية والمساعد الذكي والترتيب، سجّل الدخول بحساب Google.")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onRequestSignIn, modifier = Modifier.weight(1f).testTag("guest_signin_cta")) {
                                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("تسجيل الدخول")
                                }
                                OutlinedButton(onClick = { showGames = true }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.Games, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("الألعاب")
                                }
                            }
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LanguagesAndTasksData.supportedLanguages, key = { it.code }) { l ->
                            FilterChip(
                                selected = selectedLang == l.code,
                                onClick = { selectedLang = l.code },
                                label = { Text("${l.flagEmoji} ${l.nameAr}") },
                            )
                        }
                    }
                }

                items(units, key = { it.id }) { unit ->
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${unit.sectionNameAr} (${unit.level.code})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            unit.lessons.forEach { lesson ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { activeLesson = lesson }
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(lesson.titleAr, modifier = Modifier.weight(1f))
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "بدء الدرس", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
