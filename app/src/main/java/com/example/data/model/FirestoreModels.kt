package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val nativeLanguageCode: String = "ar",
    val activeTargetLanguageCode: String = "en",
    val enrolledLanguages: List<String> = listOf("en"),
    val cefrLevel: String = "A1",
    val placementCompleted: Boolean = false,
    val xp: Long = 0L,
    val hearts: Long = 5L,
    val streakDays: Long = 1L,
    val streakFreezeCount: Long = 1L,
    val lastActiveDate: String = "",
    val lessonsCompletedCount: Long = 0L,
    val wordsLearnedCount: Long = 0L,
    val leaderboardOptIn: Boolean = true,
    val league: String = "Bronze",
    val notificationsEnabled: Boolean = true,
    val reminderHour: Long = 19L,
    val reminderMinute: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val targetLanguageCode: String = "en",
    val cefrLevel: String = "A1",
    val xp: Long = 0L,
    val dailyXp: Long = 0L,
    val weeklyXp: Long = 0L,
    val streakDays: Long = 0L,
    val league: String = "Bronze",
    val visible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LessonProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val languageCode: String = "en",
    val unitId: String = "",
    val lessonId: String = "",
    val scorePercent: Long = 0L,
    val xpEarned: Long = 0L,
    val completed: Boolean = false,
    val attempts: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserVocabulary(
    @DocumentId val id: String = "",
    val userId: String = "",
    val languageCode: String = "en",
    val term: String = "",
    val translation: String = "",
    val phonetic: String = "",
    val exampleSentence: String = "",
    val topic: String = "",
    val difficulty: String = "A1",
    val favorite: Boolean = false,
    val srsIntervalDays: Long = 1L,
    val srsEaseFactor: Double = 2.5,
    val nextReviewEpochDay: Long = 0L,
    val reviewCount: Long = 0L,
    val learnedDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DailyTaskProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val taskId: String = "",
    val dateKey: String = "",
    val progress: Long = 0L,
    val target: Long = 1L,
    val claimed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "",
    val languageCode: String = "en",
    val title: String = "",
    val detail: String = "",
    val score: Long = 0L,
    val xpEarned: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ConversationSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val languageCode: String = "en",
    val persona: String = "",
    val topic: String = "",
    val level: String = "A1",
    val summary: String = "",
    val messages: List<Map<String, String>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FriendConnection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val friendUid: String = "",
    val friendName: String = "",
    val friendLanguage: String = "en",
    val friendXp: Long = 0L,
    val friendStreak: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserAchievement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val badgeId: String = "",
    val title: String = "",
    val xpReward: Long = 0L,
    val unlockedDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "general",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminCustomContent(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val contentType: String = "lesson",
    val languageCode: String = "en",
    val title: String = "",
    val body: String = "",
    val translation: String = "",
    val level: String = "A1",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetId: String = "",
    val reason: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
