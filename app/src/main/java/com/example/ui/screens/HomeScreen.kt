package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.model.CefrLevel
import com.example.data.model.DailyTaskProgress
import com.example.data.model.Lesson
import com.example.data.model.LessonProgress
import com.example.data.model.UserAchievement
import com.example.data.model.UserProfile
import com.example.data.model.UserVocabulary
import com.example.ui.components.MascotGuideCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CoralHeart
import com.example.ui.theme.EmeraldSecondary

@Composable
fun HomeScreen(
    profile: UserProfile,
    lessonProgress: List<LessonProgress>,
    vocabulary: List<UserVocabulary>,
    dailyTasks: List<DailyTaskProgress>,
    achievements: List<UserAchievement>,
    todayKey: String,
    onContinueLesson: (Lesson) -> Unit,
    onOpenPlacementTest: () -> Unit,
    onOpenLearnMap: () -> Unit,
    onOpenAiTutor: () -> Unit,
    onOpenVoicePractice: () -> Unit,
    onOpenRoleplay: () -> Unit,
    onOpenVocabulary: () -> Unit,
    onRestoreHearts: () -> Unit,
    onClaimTask: (taskId: String, dateKey: String, xpReward: Int) -> Unit,
    onMascotSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeLang = LanguagesAndTasksData.languageByCode(profile.activeTargetLanguageCode)
    val units = CurriculumCatalog.getUnitsForLanguage(profile.activeTargetLanguageCode)
    val allLessons = units.flatMap { it.lessons }
    val completedIds = lessonProgress
        .filter { it.languageCode == profile.activeTargetLanguageCode && it.completed }
        .map { it.lessonId }
        .toSet()

    val nextLesson = allLessons.firstOrNull { it.id !in completedIds } ?: allLessons.first()
    val progressRatio = if (allLessons.isEmpty()) 0f else completedIds.size.toFloat() / allLessons.size.toFloat()
    val langVocabCount = vocabulary.count { it.languageCode == profile.activeTargetLanguageCode }
    val cefr = CefrLevel.fromCode(profile.cefrLevel)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. User Welcome & Overall Progress Header
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                UserAvatar(photoUrl = profile.photoUrl, displayName = profile.displayName, sizeDp = 52)
                                Column {
                                    Text(
                                        text = "أهلًا ${profile.displayName}!",
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Text(
                                        text = "${activeLang.flagEmoji} ${activeLang.nameAr} • ${cefr.titleAr} (${cefr.code})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = LanguagesAndTasksData.leagueTitleAr(profile.league),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("تقدم المسار التعليمي", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "${(progressRatio * 100).toInt()}% (${completedIds.size}/${allLessons.size} درس)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progressRatio.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        }

                        if (profile.hearts < 5L) {
                            OutlinedButton(
                                onClick = onRestoreHearts,
                                modifier = Modifier.fillMaxWidth().testTag("restore_hearts_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.Favorite, contentDescription = null, tint = CoralHeart, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("استعد قلوبك مجانًا بالمراجعة السريعة (${profile.hearts}/5)")
                            }
                        }
                    }
                }
            }

            // 2. Interactive Mascot "Noor"
            item {
                val mascotMsg = when {
                    !profile.placementCompleted -> "مرحبًا! لنكتشف مستواك أولًا باختبار ذكي سريع"
                    completedIds.isEmpty() -> "جاهز لدرسك الأول في ${activeLang.nameAr}؟ هيا نبدأ!"
                    else -> "أحسنت! سلسلتك ${profile.streakDays} يوم — واصل نحو الوحدة التالية"
                }
                MascotGuideCard(
                    message = mascotMsg,
                    subtitle = "اضغط لسماع تحية اليوم باللغة ${activeLang.nameAr}: «${activeLang.sampleGreeting}»",
                    onMascotTap = { onMascotSpeak(activeLang.sampleGreeting) },
                )
            }

            // 3. Continue Lesson + Hero Illustration
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                ) {
                    Column {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_learning_1797002411221),
                            contentDescription = "خريطة التعلم",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(145.dp),
                            contentScale = ContentScale.Crop,
                        )
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "الدرس التالي: ${nextLesson.titleAr}",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = "${nextLesson.subtitleAr} • +${nextLesson.xpReward} XP",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { onContinueLesson(nextLesson) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("continue_lesson_button"),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("متابعة الدرس", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onOpenLearnMap,
                                    modifier = Modifier.height(50.dp),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Text("الخريطة")
                                }
                            }
                            if (!profile.placementCompleted) {
                                Button(
                                    onClick = onOpenPlacementTest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("start_placement_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                ) {
                                    Icon(Icons.Filled.Quiz, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("ابدأ اختبار تحديد المستوى (A1 - C2)")
                                }
                            }
                        }
                    }
                }
            }

            // 4. Quick Learning Stats & Shortcuts
            item {
                Text("إحصائياتك والوصول السريع", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickStatCard(
                        title = "الكلمات المتعلمة",
                        value = "${maxOf(langVocabCount.toLong(), profile.wordsLearnedCount)}",
                        icon = { Icon(Icons.Filled.Book, contentDescription = null, tint = EmeraldSecondary) },
                        onClick = onOpenVocabulary,
                        modifier = Modifier.weight(1f),
                    )
                    QuickStatCard(
                        title = "الدروس المكتملة",
                        value = "${maxOf(completedIds.size.toLong(), profile.lessonsCompletedCount)}",
                        icon = { Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = onOpenLearnMap,
                        modifier = Modifier.weight(1f),
                    )
                    QuickStatCard(
                        title = "الإنجازات",
                        value = "${achievements.size}/${LanguagesAndTasksData.achievements.size}",
                        icon = { Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = AmberTertiary) },
                        onClick = onOpenLearnMap,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenAiTutor,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("المساعد الذكي")
                    }
                    OutlinedButton(
                        onClick = onOpenVoicePractice,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("محادثة صوتية")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenRoleplay,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("home_roleplay_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.TheaterComedy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("محاكاة مواقف الحياة الواقعية (مقهى، مطار، فندق، عمل)")
                }
            }

            // 5. Mini Unit Map Preview
            item {
                Text("الوحدات المتاحة الآن", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(units, key = { it.id }) { unit ->
                        val unitDoneCount = unit.lessons.count { it.id in completedIds }
                        Card(
                            modifier = Modifier
                                .width(200.dp)
                                .clickable(onClick = onOpenLearnMap),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(unit.level.code, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(unit.sectionNameAr, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                Text(unit.descriptionAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                LinearProgressIndicator(
                                    progress = { unitDoneCount.toFloat() / unit.lessons.size.coerceAtLeast(1) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                )
                            }
                        }
                    }
                }
            }

            // 6. Daily & Weekly Quests
            item {
                Text("المهام اليومية والتحديات (مكافآت مجانية)", style = MaterialTheme.typography.titleLarge)
            }
            items(LanguagesAndTasksData.dailyTasks.take(5), key = { it.id }) { taskDef ->
                val dateKey = if (taskDef.isWeekly) "week_${todayKey.take(7)}" else todayKey
                val progressRow = dailyTasks.firstOrNull { it.taskId == taskDef.id && it.dateKey == dateKey }
                val currentProg = (progressRow?.progress ?: 0L).toInt().coerceAtMost(taskDef.target)
                val claimed = progressRow?.claimed == true
                val ratio = currentProg.toFloat() / taskDef.target.toFloat()

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(taskDef.titleAr, style = MaterialTheme.typography.titleMedium)
                            Text("${taskDef.descriptionAr} ($currentProg/${taskDef.target})", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        if (claimed) {
                            Text("مكتملة ✅", style = MaterialTheme.typography.labelLarge, color = EmeraldSecondary)
                        } else if (currentProg >= taskDef.target) {
                            Button(
                                onClick = { onClaimTask(taskDef.id, dateKey, taskDef.xpReward) },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("+${taskDef.xpReward} XP")
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    "+${taskDef.xpReward} XP",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 7. Achievements preview
            item {
                Text("الإنجازات والشارات", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                val unlockedIds = achievements.map { it.badgeId }.toSet()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(LanguagesAndTasksData.achievements, key = { it.id }) { ach ->
                        val unlocked = ach.id in unlockedIds
                        Card(
                            modifier = Modifier.width(155.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (unlocked) MaterialTheme.colorScheme.tertiaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(ach.badgeIcon, style = MaterialTheme.typography.headlineMedium)
                                Text(ach.titleAr, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                Text(
                                    if (unlocked) "مفتوحة • +${ach.xpReward} XP" else ach.descriptionAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStatCard(
    title: String,
    value: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            icon()
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
