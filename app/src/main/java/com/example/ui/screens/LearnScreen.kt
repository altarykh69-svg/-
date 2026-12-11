package com.example.ui.screens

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.local.OfflineLessonEntity
import com.example.data.model.AdminCustomContent
import com.example.data.model.CefrLevel
import com.example.data.model.Lesson
import com.example.data.model.LessonProgress
import com.example.data.model.UnitCourse
import com.example.data.model.UserProfile
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.EmeraldSecondary

@Composable
fun LearnScreen(
    profile: UserProfile,
    lessonProgress: List<LessonProgress>,
    downloadedUnits: List<OfflineLessonEntity>,
    customContent: List<AdminCustomContent>,
    onStartLesson: (Lesson) -> Unit,
    onOpenPlacementTest: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onDownloadUnit: (UnitCourse) -> Unit,
    onRemoveOfflineUnit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val units = CurriculumCatalog.getUnitsForLanguage(profile.activeTargetLanguageCode)
    val completedLessonIds = lessonProgress
        .filter { it.languageCode == profile.activeTargetLanguageCode && it.completed }
        .map { it.lessonId }
        .toSet()
    val downloadedIds = downloadedUnits.map { it.unitId }.toSet()
    val userCefrOrder = CefrLevel.fromCode(profile.cefrLevel).order
    val activeLang = LanguagesAndTasksData.languageByCode(profile.activeTargetLanguageCode)
    val langCustomLessons = customContent.filter { it.languageCode == profile.activeTargetLanguageCode }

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
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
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
                            Column {
                                Text(
                                    "${activeLang.flagEmoji} مسار تعلّم ${activeLang.nameAr}",
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                Text(
                                    "مستواك الحالي: ${profile.cefrLevel} • جميع الوحدات مجانية 100%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(onClick = onOpenLanguagePicker) {
                                Text("تغيير اللغة")
                            }
                        }
                        Button(
                            onClick = onOpenPlacementTest,
                            modifier = Modifier.fillMaxWidth().testTag("learn_placement_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Quiz, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (profile.placementCompleted) "إعادة اختبار تحديد المستوى والاختبار الشامل" else "ابدأ اختبار تحديد المستوى الآن")
                        }
                    }
                }
            }

            itemsIndexed(units, key = { _, u -> u.id }) { unitIdx, unit ->
                val prevUnit = if (unitIdx > 0) units[unitIdx - 1] else null
                val prevUnitTestCompleted = prevUnit?.lessons?.lastOrNull()?.id in completedLessonIds
                val unlockedByPlacement = unit.level.order <= userCefrOrder
                val isUnitUnlocked = unitIdx == 0 || prevUnitTestCompleted || unlockedByPlacement
                val isDownloaded = unit.id in downloadedIds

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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${unit.sectionNameAr} • ${unit.level.code}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(unit.titleAr, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    unit.descriptionAr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (isDownloaded) onRemoveOfflineUnit(unit.id)
                                    else onDownloadUnit(unit)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isDownloaded) Icons.Filled.DownloadDone else Icons.Filled.DownloadForOffline,
                                    contentDescription = if (isDownloaded) "محمّل للعمل دون إنترنت" else "تنزيل للعمل دون إنترنت",
                                    tint = if (isDownloaded) EmeraldSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Winding learning nodes path
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            unit.lessons.forEachIndexed { lessonIdx, lesson ->
                                val completed = lesson.id in completedLessonIds
                                val prevLessonDone = lessonIdx == 0 || unit.lessons[lessonIdx - 1].id in completedLessonIds
                                val lessonUnlocked = isUnitUnlocked && (prevLessonDone || unlockedByPlacement)
                                val horizontalOffset = when (lessonIdx % 4) {
                                    0 -> 0.dp
                                    1 -> 26.dp
                                    2 -> 0.dp
                                    else -> (-26).dp
                                }

                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .offset(x = horizontalOffset)
                                            .fillMaxWidth(0.88f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable(enabled = lessonUnlocked) { onStartLesson(lesson) }
                                            .testTag("lesson_node_${lesson.id}"),
                                        shape = RoundedCornerShape(18.dp),
                                        color = when {
                                            completed -> EmeraldSecondary.copy(alpha = 0.14f)
                                            lessonUnlocked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            completed -> EmeraldSecondary
                                                            lessonUnlocked && lesson.isUnitTest -> AmberTertiary
                                                            lessonUnlocked -> MaterialTheme.colorScheme.primary
                                                            else -> MaterialTheme.colorScheme.outline
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = when {
                                                        completed -> Icons.Filled.Check
                                                        !lessonUnlocked -> Icons.Filled.Lock
                                                        lesson.isUnitTest -> Icons.Filled.School
                                                        else -> Icons.Filled.PlayArrow
                                                    },
                                                    contentDescription = lesson.titleAr,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                )
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    lesson.titleAr,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    if (!lessonUnlocked) "أكمل الدرس السابق لفتح المرحلة"
                                                    else "${lesson.subtitleAr} • +${lesson.xpReward} XP",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (langCustomLessons.isNotEmpty()) {
                item {
                    Text("دروس إضافية من لوحة الإدارة", style = MaterialTheme.typography.titleLarge)
                }
                itemsIndexed(langCustomLessons, key = { _, c -> c.id }) { _, item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${item.title} (${item.level})", style = MaterialTheme.typography.titleMedium)
                            Text(item.body, style = MaterialTheme.typography.bodyMedium)
                            if (item.translation.isNotBlank()) {
                                Text(item.translation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
