package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.NetworkMonitor
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.local.AppPreferences
import com.example.data.local.OfflineDao
import com.example.data.local.OfflineLessonEntity
import com.example.data.local.OfflineProgressEntity
import com.example.data.local.OfflineVocabEntity
import com.example.data.local.PreferencesManager
import com.example.data.model.ActivityLog
import com.example.data.model.AdminCustomContent
import com.example.data.model.AppNotification
import com.example.data.model.CefrLevel
import com.example.data.model.ContentReport
import com.example.data.model.ConversationSession
import com.example.data.model.DailyTaskProgress
import com.example.data.model.FriendConnection
import com.example.data.model.LeaderboardEntry
import com.example.data.model.Lesson
import com.example.data.model.LessonProgress
import com.example.data.local.ThemePreference
import com.example.data.model.UnitCourse
import com.example.data.model.UserAchievement
import com.example.data.model.UserProfile
import com.example.data.model.UserVocabulary
import com.example.data.remote.FirestoreRepository
import com.example.notifications.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

class MainViewModel(
    private val currentUserId: String,
    private val firestoreRepo: FirestoreRepository,
    private val offlineDao: OfflineDao,
    private val prefsManager: PreferencesManager,
    private val networkMonitor: NetworkMonitor,
    private val appContext: Context,
) : ViewModel() {

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val preferences: StateFlow<AppPreferences> = prefsManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppPreferences())

    val downloadedUnits: StateFlow<List<OfflineLessonEntity>> = offlineDao.observeDownloadedUnits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val offlineProgress: StateFlow<List<OfflineProgressEntity>> = offlineDao.observeOfflineProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val profileState: StateFlow<DataUiState<UserProfile?>> =
        firestoreRepo.observeUserProfile(currentUserId)
            .toUiStateFlow("profile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val lessonProgressState: StateFlow<DataUiState<List<LessonProgress>>> =
        firestoreRepo.observeLessonProgress(currentUserId)
            .toUiStateFlow("lessonProgress")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val vocabularyState: StateFlow<DataUiState<List<UserVocabulary>>> =
        firestoreRepo.observeVocabulary(currentUserId)
            .toUiStateFlow("vocabulary")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val dailyTasksState: StateFlow<DataUiState<List<DailyTaskProgress>>> =
        firestoreRepo.observeDailyTasks(currentUserId)
            .toUiStateFlow("dailyTasks")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val activityLogsState: StateFlow<DataUiState<List<ActivityLog>>> =
        firestoreRepo.observeActivityLogs(currentUserId)
            .toUiStateFlow("activityLogs")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val conversationsState: StateFlow<DataUiState<List<ConversationSession>>> =
        firestoreRepo.observeConversations(currentUserId)
            .toUiStateFlow("conversations")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val friendsState: StateFlow<DataUiState<List<FriendConnection>>> =
        firestoreRepo.observeFriends(currentUserId)
            .toUiStateFlow("friends")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val achievementsState: StateFlow<DataUiState<List<UserAchievement>>> =
        firestoreRepo.observeAchievements(currentUserId)
            .toUiStateFlow("achievements")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val notificationsState: StateFlow<DataUiState<List<AppNotification>>> =
        firestoreRepo.observeNotifications(currentUserId)
            .toUiStateFlow("notifications")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val leaderboardState: StateFlow<DataUiState<List<LeaderboardEntry>>> =
        firestoreRepo.observeLeaderboard(currentUserId)
            .toUiStateFlow("leaderboard")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val customContentState: StateFlow<DataUiState<List<AdminCustomContent>>> =
        firestoreRepo.observePublishedCustomContent(currentUserId)
            .toUiStateFlow("customContent")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val isCurrentUserAdmin: Boolean
        get() {
            val user = Firebase.auth.currentUser
            return user?.isEmailVerified == true && user.email == "altarykh69@gmail.com"
        }

    val reportsState: StateFlow<DataUiState<List<ContentReport>>> =
        firestoreRepo.observeUserReports(currentUserId, isCurrentUserAdmin)
            .toUiStateFlow("reports")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            firestoreRepo.ensureUserProfile(
                uid = currentUserId,
                displayName = user?.displayName ?: "متعلم",
                photoUrl = user?.photoUrl?.toString(),
            )
            seedInitialVocabularyIfNeeded("en")
        }

        // Auto-sync pending offline progress whenever network comes back online
        viewModelScope.launch {
            isOnline.collectLatest { online ->
                if (online) {
                    syncPendingOfflineProgress()
                }
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(tagSuffix: String): Flow<DataUiState<T>> =
        map<T, DataUiState<T>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("MainVM_$tagSuffix", "Stream error", rootError)
                emit(DataUiState.Error(rootError.localizedMessage ?: "تعذر تحميل البيانات"))
            }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun setThemePreference(pref: ThemePreference) {
        viewModelScope.launch { prefsManager.setThemePreference(pref) }
    }

    fun setUiRtlArabic(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setUiRtlArabic(enabled) }
    }

    fun setOfflineModeOnly(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setOfflineModeOnly(enabled) }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setSoundEffectsEnabled(enabled) }
    }

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentEpochDay(): Long = System.currentTimeMillis() / 86_400_000L

    fun currentProfile(): UserProfile? =
        (profileState.value as? DataUiState.Success)?.data

    fun switchTargetLanguage(languageCode: String) {
        val profile = currentProfile() ?: return
        viewModelScope.launch {
            val updatedList = (profile.enrolledLanguages + languageCode).distinct().take(15)
            firestoreRepo.updateUserProfile(
                currentUserId,
                mapOf(
                    "activeTargetLanguageCode" to languageCode,
                    "enrolledLanguages" to updatedList,
                )
            )
            syncLeaderboard(profile.copy(activeTargetLanguageCode = languageCode), addXp = 0)
            seedInitialVocabularyIfNeeded(languageCode)
            if (updatedList.size >= 3) {
                awardAchievement("polyglot_3", "متعدد اللغات", 50)
            }
            _statusBanner.value = "تم التبديل إلى ${LanguagesAndTasksData.languageByCode(languageCode).nameAr}"
        }
    }

    fun setNativeLanguage(languageCode: String) {
        viewModelScope.launch {
            firestoreRepo.updateUserProfile(currentUserId, mapOf("nativeLanguageCode" to languageCode))
        }
    }

    fun updateDisplayName(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed.length > 60) return
        val profile = currentProfile() ?: return
        viewModelScope.launch {
            firestoreRepo.updateUserProfile(currentUserId, mapOf("displayName" to trimmed))
            syncLeaderboard(profile.copy(displayName = trimmed), addXp = 0)
        }
    }

    fun applyPlacementTestResult(level: CefrLevel, scorePercent: Int) {
        val profile = currentProfile() ?: return
        val xpBonus = 40
        viewModelScope.launch {
            firestoreRepo.updateUserProfile(
                currentUserId,
                mapOf(
                    "cefrLevel" to level.code,
                    "placementCompleted" to true,
                    "xp" to (profile.xp + xpBonus),
                )
            )
            syncLeaderboard(profile.copy(cefrLevel = level.code), addXp = xpBonus)
            firestoreRepo.addActivityLog(
                uid = currentUserId,
                type = "test",
                languageCode = profile.activeTargetLanguageCode,
                title = "اختبار تحديد المستوى (${level.code})",
                detail = "المستوى المحدد: ${level.titleAr} — خطتك التعليمية جاهزة",
                score = scorePercent,
                xpEarned = xpBonus,
            )
            firestoreRepo.addNotification(
                uid = currentUserId,
                title = "تم تحديد مستواك: ${level.titleAr} (${level.code})",
                body = "أنشأنا خطة دراسية مناسبة لمستواك، وحصلت على +$xpBonus XP!",
                category = "achievement",
            )
            _statusBanner.value = "تم تحديد مستواك: ${level.titleAr} (${level.code}) +$xpBonus XP"
        }
    }

    fun loseHeart() {
        val profile = currentProfile() ?: return
        if (profile.hearts <= 0L) return
        viewModelScope.launch {
            firestoreRepo.updateUserProfile(
                currentUserId,
                mapOf("hearts" to (profile.hearts - 1L).coerceAtLeast(0L))
            )
        }
    }

    fun restoreHeartsFree(reason: String = "مراجعة مجانية") {
        val profile = currentProfile() ?: return
        viewModelScope.launch {
            val newHearts = (profile.hearts + 2L).coerceAtMost(5L)
            firestoreRepo.updateUserProfile(currentUserId, mapOf("hearts" to newHearts))
            firestoreRepo.addActivityLog(
                uid = currentUserId,
                type = "lesson",
                languageCode = profile.activeTargetLanguageCode,
                title = "استعادة القلوب مجانًا",
                detail = reason,
                score = 100,
                xpEarned = 10,
            )
            _statusBanner.value = "تمت استعادة القلوب مجانًا! عدد القلوب الآن: $newHearts ❤️"
        }
    }

    fun completeLesson(lesson: Lesson, scorePercent: Int, mistakes: List<String>) {
        val profile = currentProfile() ?: return
        val today = todayKey()
        val xpEarned = if (scorePercent >= 50) lesson.xpReward else 10
        val newXp = profile.xp + xpEarned
        val newLeague = leagueForXp(newXp)
        val newLessonsCount = profile.lessonsCompletedCount + 1L
        val streakUpdated = when {
            profile.lastActiveDate == today -> profile.streakDays
            profile.lastActiveDate.isNotBlank() -> profile.streakDays + 1L
            else -> 1L
        }

        viewModelScope.launch {
            // Always persist locally first for offline durability
            val progressKey = "${lesson.languageCode}_${lesson.id}"
            offlineDao.upsertOfflineProgress(
                OfflineProgressEntity(
                    progressKey = progressKey,
                    languageCode = lesson.languageCode,
                    unitId = lesson.unitId,
                    lessonId = lesson.id,
                    scorePercent = scorePercent,
                    xpEarned = xpEarned,
                    syncedToCloud = isOnline.value,
                )
            )

            if (isOnline.value && !preferences.value.offlineModeOnly) {
                firestoreRepo.saveLessonProgress(
                    uid = currentUserId,
                    languageCode = lesson.languageCode,
                    unitId = lesson.unitId,
                    lessonId = lesson.id,
                    scorePercent = scorePercent,
                    xpEarned = xpEarned,
                    completed = scorePercent >= 50,
                )
                firestoreRepo.updateUserProfile(
                    currentUserId,
                    mapOf(
                        "xp" to newXp,
                        "streakDays" to streakUpdated,
                        "lastActiveDate" to today,
                        "lessonsCompletedCount" to newLessonsCount,
                        "league" to newLeague,
                    )
                )
                syncLeaderboard(
                    profile.copy(xp = newXp, streakDays = streakUpdated, league = newLeague),
                    addXp = xpEarned,
                )
                firestoreRepo.incrementDailyTask(currentUserId, "task_lessons_3", today, 1L, 3L)
                firestoreRepo.incrementDailyTask(currentUserId, "task_xp_100", today, xpEarned.toLong(), 100L)
                firestoreRepo.incrementDailyTask(currentUserId, "weekly_champion", "week_${today.take(7)}", 1L, 10L)

                firestoreRepo.addActivityLog(
                    uid = currentUserId,
                    type = if (lesson.isUnitTest) "test" else "lesson",
                    languageCode = lesson.languageCode,
                    title = lesson.titleAr,
                    detail = if (mistakes.isEmpty()) "إتمام بدون أخطاء" else "نقاط للمراجعة: ${mistakes.take(2).joinToString("، ")}",
                    score = scorePercent,
                    xpEarned = xpEarned,
                )

                if (mistakes.isNotEmpty()) {
                    firestoreRepo.addActivityLog(
                        uid = currentUserId,
                        type = "mistake",
                        languageCode = lesson.languageCode,
                        title = "نقطة تحتاج مراجعة",
                        detail = mistakes.first().take(300),
                        score = scorePercent,
                        xpEarned = 0,
                    )
                }

                if (lesson.isUnitTest && scorePercent >= 60) {
                    firestoreRepo.addActivityLog(
                        uid = currentUserId,
                        type = "certificate",
                        languageCode = lesson.languageCode,
                        title = "شهادة إتمام مستوى ${lesson.level.code} — ${LanguagesAndTasksData.languageByCode(lesson.languageCode).nameAr}",
                        detail = "شهادة إتمام داخل التطبيق بدرجة $scorePercent% (ليست شهادة أكاديمية معتمدة خارجيًا)",
                        score = scorePercent,
                        xpEarned = 30,
                    )
                }

                if (newLessonsCount >= 1L) awardAchievement("first_step", "الخطوة الأولى", 25)
                if (streakUpdated >= 3L) awardAchievement("streak_3", "شعلة 3 أيام", 40)
                if (streakUpdated >= 7L) awardAchievement("streak_7", "أسبوع متواصل", 80)
                if (newXp >= 500L) awardAchievement("xp_500", "جامع المعرفة", 60)
                if (newLeague != profile.league) {
                    firestoreRepo.addNotification(
                        uid = currentUserId,
                        title = "ترقية في الدوري! 🏆",
                        body = "ارتقيت إلى ${LanguagesAndTasksData.leagueTitleAr(newLeague)}!",
                        category = "league",
                    )
                    if (profile.notificationsEnabled) {
                        NotificationHelper.showLocalNotification(
                            appContext,
                            "ترقية في الدوري! 🏆",
                            "مبروك! وصلت إلى ${LanguagesAndTasksData.leagueTitleAr(newLeague)}"
                        )
                    }
                }
            }
            _statusBanner.value = "أحسنت! +$xpEarned XP (${scorePercent}%)"
        }
    }

    fun recordPracticeActivity(
        type: String,
        title: String,
        detail: String,
        score: Int,
        xpEarned: Int,
        taskIdToIncrement: String? = null,
    ) {
        val profile = currentProfile() ?: return
        val today = todayKey()
        val newXp = profile.xp + xpEarned
        viewModelScope.launch {
            firestoreRepo.updateUserProfile(
                currentUserId,
                mapOf(
                    "xp" to newXp,
                    "league" to leagueForXp(newXp),
                    "lastActiveDate" to today,
                )
            )
            syncLeaderboard(profile.copy(xp = newXp, league = leagueForXp(newXp)), addXp = xpEarned)
            firestoreRepo.addActivityLog(
                uid = currentUserId,
                type = type,
                languageCode = profile.activeTargetLanguageCode,
                title = title,
                detail = detail,
                score = score,
                xpEarned = xpEarned,
            )
            firestoreRepo.incrementDailyTask(currentUserId, "task_xp_100", today, xpEarned.toLong(), 100L)
            if (taskIdToIncrement != null) {
                val target = LanguagesAndTasksData.dailyTasks.firstOrNull { it.id == taskIdToIncrement }?.target?.toLong() ?: 1L
                firestoreRepo.incrementDailyTask(currentUserId, taskIdToIncrement, today, 1L, target)
            }
            if (type == "speaking" && score >= 80) awardAchievement("voice_pro", "متحدث واثق", 55)
            if (type == "story") awardAchievement("story_reader", "قارئ القصص", 45)
            _statusBanner.value = "$title — +$xpEarned XP!"
        }
    }

    fun claimDailyTaskReward(taskId: String, dateKey: String, xpReward: Int) {
        val profile = currentProfile() ?: return
        viewModelScope.launch {
            val target = LanguagesAndTasksData.dailyTasks.firstOrNull { it.id == taskId }?.target?.toLong() ?: 1L
            firestoreRepo.incrementDailyTask(currentUserId, taskId, dateKey, 0L, target, claimed = true)
            val newXp = profile.xp + xpReward
            val newFreeze = (profile.streakFreezeCount + 1L).coerceAtMost(10L)
            firestoreRepo.updateUserProfile(
                currentUserId,
                mapOf("xp" to newXp, "streakFreezeCount" to newFreeze)
            )
            syncLeaderboard(profile.copy(xp = newXp), addXp = xpReward)
            _statusBanner.value = "تم استلام المكافأة: +$xpReward XP وحماية سلسلة مجانية! 🛡️"
        }
    }

    fun addOrToggleFavoriteVocab(vocab: UserVocabulary) {
        viewModelScope.launch {
            firestoreRepo.upsertVocabulary(currentUserId, vocab.copy(favorite = !vocab.favorite))
        }
    }

    fun addCustomVocabulary(term: String, translation: String, example: String, topic: String) {
        val profile = currentProfile() ?: return
        if (term.isBlank() || translation.isBlank()) return
        val today = todayKey()
        val epochDay = currentEpochDay()
        viewModelScope.launch {
            val item = UserVocabulary(
                id = "${profile.activeTargetLanguageCode}_${term.trim().lowercase().take(40)}",
                userId = currentUserId,
                languageCode = profile.activeTargetLanguageCode,
                term = term.trim(),
                translation = translation.trim(),
                phonetic = "",
                exampleSentence = example.trim(),
                topic = topic.ifBlank { "شخصي" },
                difficulty = profile.cefrLevel,
                favorite = true,
                srsIntervalDays = 1L,
                srsEaseFactor = 2.5,
                nextReviewEpochDay = epochDay,
                reviewCount = 0L,
                learnedDate = today,
            )
            firestoreRepo.upsertVocabulary(currentUserId, item)
            firestoreRepo.updateUserProfile(
                currentUserId,
                mapOf("wordsLearnedCount" to (profile.wordsLearnedCount + 1L))
            )
            firestoreRepo.incrementDailyTask(currentUserId, "task_words_10", today, 1L, 10L)
            _statusBanner.value = "تمت إضافة «${item.term}» إلى قاموسك الشخصي"
        }
    }

    fun reviewVocabularySrs(word: UserVocabulary, rememberedWell: Boolean) {
        val todayEpoch = currentEpochDay()
        val today = todayKey()
        val newReviewCount = word.reviewCount + 1L
        val newEase = if (rememberedWell) (word.srsEaseFactor + 0.1).coerceAtMost(3.5)
        else (word.srsEaseFactor - 0.25).coerceAtLeast(1.3)
        val nextInterval = when {
            !rememberedWell -> 1L
            word.srsIntervalDays <= 1L -> 3L
            else -> (word.srsIntervalDays * newEase).toLong().coerceIn(2L, 180L)
        }
        val updated = word.copy(
            srsIntervalDays = nextInterval,
            srsEaseFactor = newEase,
            nextReviewEpochDay = todayEpoch + nextInterval,
            reviewCount = newReviewCount,
        )
        viewModelScope.launch {
            firestoreRepo.upsertVocabulary(currentUserId, updated)
            firestoreRepo.incrementDailyTask(currentUserId, "task_review_srs", today, 1L, 3L)
            recordPracticeActivity(
                type = "vocab",
                title = "مراجعة كلمة: ${word.term}",
                detail = if (rememberedWell) "تذكر ممتاز — المراجعة بعد $nextInterval يوم" else "إعادة جدولة للغد",
                score = if (rememberedWell) 100 else 60,
                xpEarned = 8,
            )
        }
    }

    fun downloadUnitForOffline(unit: UnitCourse) {
        viewModelScope.launch {
            offlineDao.saveDownloadedUnit(
                OfflineLessonEntity(
                    unitId = unit.id,
                    languageCode = unit.languageCode,
                    titleAr = "${unit.sectionNameAr} - ${unit.titleAr}",
                )
            )
            val seeds = CurriculumCatalog.getVocabSeeds(unit.languageCode).map {
                OfflineVocabEntity(
                    wordId = it.id,
                    languageCode = it.languageCode,
                    term = it.term,
                    translation = it.translationAr,
                    phonetic = it.phonetic,
                    exampleSentence = it.exampleSentence,
                    topic = it.topicAr,
                    difficulty = it.difficulty.code,
                    nextReviewEpochDay = currentEpochDay(),
                )
            }
            offlineDao.cacheVocab(seeds)
            _statusBanner.value = "تم تنزيل «${unit.titleAr}» للعمل دون إنترنت 📥"
        }
    }

    fun removeOfflineUnit(unitId: String) {
        viewModelScope.launch {
            offlineDao.removeDownloadedUnit(unitId)
        }
    }

    private suspend fun syncPendingOfflineProgress() {
        val pending = offlineDao.getUnsyncedProgress()
        if (pending.isEmpty()) return
        for (item in pending) {
            val res = firestoreRepo.saveLessonProgress(
                uid = currentUserId,
                languageCode = item.languageCode,
                unitId = item.unitId,
                lessonId = item.lessonId,
                scorePercent = item.scorePercent,
                xpEarned = item.xpEarned,
                completed = item.scorePercent >= 50,
            )
            if (res.isSuccess) {
                offlineDao.markProgressSynced(item.progressKey)
            }
        }
        _statusBanner.value = "تمت مزامنة ${pending.size} تقدم محفوظ محليًا مع السحابة ☁️"
    }

    fun toggleLeaderboardOptIn(optIn: Boolean) {
        val profile = currentProfile() ?: return
        viewModelScope.launch {
            firestoreRepo.updateUserProfile(currentUserId, mapOf("leaderboardOptIn" to optIn))
            syncLeaderboard(profile.copy(leaderboardOptIn = optIn), addXp = 0)
        }
    }

    fun addFriend(name: String, languageCode: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val cleanUid = "friend_${name.trim().lowercase().replace(Regex("[^a-z0-9]"), "")}_${(100..999).random()}"
            firestoreRepo.addFriend(
                uid = currentUserId,
                friendUid = cleanUid,
                friendName = name.trim(),
                friendLanguage = languageCode,
                friendXp = 120L,
                friendStreak = 3L,
            )
            _statusBanner.value = "تمت إضافة ${name.trim()} إلى قائمة أصدقائك"
        }
    }

    fun updateNotificationSettings(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            firestoreRepo.updateUserProfile(
                currentUserId,
                mapOf(
                    "notificationsEnabled" to enabled,
                    "reminderHour" to hour.toLong(),
                    "reminderMinute" to minute.toLong(),
                )
            )
            NotificationHelper.scheduleDailyReminder(appContext, hour, minute, enabled)
            if (enabled) {
                NotificationHelper.showLocalNotification(
                    appContext,
                    "تم تفعيل تذكيرات التعلم 🔔",
                    "سنذكّرك يوميًا الساعة %02d:%02d للحفاظ على سلسلتك!".format(hour, minute),
                )
            }
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch { firestoreRepo.markNotificationRead(currentUserId, notifId) }
    }

    fun saveConversationSession(session: ConversationSession) {
        viewModelScope.launch {
            firestoreRepo.saveConversation(currentUserId, session)
        }
    }

    fun submitContentReport(targetId: String, reason: String) {
        if (reason.isBlank()) return
        viewModelScope.launch {
            firestoreRepo.submitReport(currentUserId, targetId, reason)
            _statusBanner.value = "تم إرسال البلاغ بنجاح للمراجعة"
        }
    }

    fun publishAdminContent(
        contentType: String,
        languageCode: String,
        title: String,
        body: String,
        translation: String,
        level: String,
    ) {
        viewModelScope.launch {
            val res = firestoreRepo.upsertAdminCustomContent(
                currentUserId,
                AdminCustomContent(
                    authorId = currentUserId,
                    contentType = contentType,
                    languageCode = languageCode,
                    title = title,
                    body = body,
                    translation = translation,
                    level = level,
                    published = true,
                )
            )
            if (res.isSuccess) {
                _statusBanner.value = "تم نشر المحتوى التعليمي في قاعدة البيانات ✅"
            } else {
                _statusBanner.value = "تعذر النشر: صلاحية الإدارة مطلوبة"
            }
        }
    }

    fun resolveAdminReport(reportId: String) {
        viewModelScope.launch {
            firestoreRepo.resolveReport(reportId)
        }
    }

    fun sendAdminNotification(title: String, body: String) {
        viewModelScope.launch {
            firestoreRepo.addNotification(currentUserId, title, body, "admin")
            if (currentProfile()?.notificationsEnabled == true) {
                NotificationHelper.showLocalNotification(appContext, title, body)
            }
        }
    }

    private suspend fun seedInitialVocabularyIfNeeded(languageCode: String) {
        val seeds = CurriculumCatalog.getVocabSeeds(languageCode)
        val today = todayKey()
        val epochDay = currentEpochDay()
        seeds.take(4).forEach { seed ->
            firestoreRepo.upsertVocabulary(
                currentUserId,
                UserVocabulary(
                    id = seed.id,
                    userId = currentUserId,
                    languageCode = seed.languageCode,
                    term = seed.term,
                    translation = seed.translationAr,
                    phonetic = seed.phonetic,
                    exampleSentence = seed.exampleSentence,
                    topic = seed.topicAr,
                    difficulty = seed.difficulty.code,
                    favorite = false,
                    srsIntervalDays = 1L,
                    srsEaseFactor = 2.5,
                    nextReviewEpochDay = epochDay,
                    reviewCount = 0L,
                    learnedDate = today,
                )
            )
        }
    }

    private suspend fun syncLeaderboard(profile: UserProfile, addXp: Int) {
        firestoreRepo.syncLeaderboardEntry(
            uid = currentUserId,
            displayName = profile.displayName,
            photoUrl = profile.photoUrl,
            targetLanguageCode = profile.activeTargetLanguageCode,
            cefrLevel = profile.cefrLevel,
            xp = profile.xp,
            dailyXp = addXp.toLong(),
            weeklyXp = profile.xp.coerceAtLeast(addXp.toLong()),
            streakDays = profile.streakDays,
            league = profile.league,
            visible = profile.leaderboardOptIn,
        )
    }

    private suspend fun awardAchievement(badgeId: String, title: String, xpReward: Long) {
        val unlocked = firestoreRepo.unlockAchievement(currentUserId, badgeId, title, xpReward).getOrNull() == true
        if (unlocked) {
            firestoreRepo.addNotification(
                uid = currentUserId,
                title = "إنجاز جديد: $title 🏅",
                body = "حصلت على شارة «$title» ومكافأة +$xpReward XP!",
                category = "achievement",
            )
            if (currentProfile()?.notificationsEnabled == true) {
                NotificationHelper.showLocalNotification(
                    appContext,
                    "إنجاز جديد: $title 🏅",
                    "تهانينا! حصلت على +$xpReward XP مجانًا",
                )
            }
        }
    }

    private fun leagueForXp(xp: Long): String = when {
        xp >= 1500L -> "Emerald"
        xp >= 900L -> "Sapphire"
        xp >= 500L -> "Gold"
        xp >= 200L -> "Silver"
        else -> "Bronze"
    }
}
