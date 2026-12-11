package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ActivityLog
import com.example.data.model.AdminCustomContent
import com.example.data.model.AppNotification
import com.example.data.model.ContentReport
import com.example.data.model.ConversationSession
import com.example.data.model.DailyTaskProgress
import com.example.data.model.FriendConnection
import com.example.data.model.LeaderboardEntry
import com.example.data.model.LessonProgress
import com.example.data.model.UserAchievement
import com.example.data.model.UserProfile
import com.example.data.model.UserVocabulary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "item" }

    private fun <T> Flow<T>.handleListenerErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        photoUrl: String?,
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val today = todayDateKey()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifBlank { "متعلم جديد" }.take(60)
                val safePhoto = photoUrl?.take(500)?.takeIf { it.isNotBlank() }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "nativeLanguageCode" to "ar",
                    "activeTargetLanguageCode" to "en",
                    "enrolledLanguages" to listOf("en"),
                    "cefrLevel" to "A1",
                    "placementCompleted" to false,
                    "xp" to 0L,
                    "hearts" to 5L,
                    "streakDays" to 1L,
                    "streakFreezeCount" to 1L,
                    "lastActiveDate" to today,
                    "lessonsCompletedCount" to 0L,
                    "wordsLearnedCount" to 0L,
                    "leaderboardOptIn" to true,
                    "league" to "Bronze",
                    "notificationsEnabled" to true,
                    "reminderHour" to 19L,
                    "reminderMinute" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
                syncLeaderboardEntry(
                    uid = uid,
                    displayName = safeName,
                    photoUrl = safePhoto,
                    targetLanguageCode = "en",
                    cefrLevel = "A1",
                    xp = 0L,
                    dailyXp = 0L,
                    weeklyXp = 0L,
                    streakDays = 1L,
                    league = "Bronze",
                    visible = true,
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(uid: String, fields: Map<String, Any?>): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val safeUpdates = fields
                .filterKeys { it != "userId" && it != "createdAt" && it != "id" }
                .filterValues { it != null }
                .toMutableMap()
            safeUpdates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("users").document(uid).update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncLeaderboardEntry(
        uid: String,
        displayName: String,
        photoUrl: String?,
        targetLanguageCode: String,
        cefrLevel: String,
        xp: Long,
        dailyXp: Long,
        weeklyXp: Long,
        streakDays: Long,
        league: String,
        visible: Boolean,
    ): Result<Unit> {
        val path = "leaderboard/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("leaderboard").document(uid)
            val existing = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "متعلم" }.take(60)
            val safePhoto = photoUrl?.take(500)?.takeIf { it.isNotBlank() }
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "targetLanguageCode" to targetLanguageCode,
                    "cefrLevel" to cefrLevel,
                    "xp" to xp.coerceAtLeast(0L),
                    "dailyXp" to dailyXp.coerceAtLeast(0L),
                    "weeklyXp" to weeklyXp.coerceAtLeast(0L),
                    "streakDays" to streakDays.coerceAtLeast(0L),
                    "league" to league,
                    "visible" to visible,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "targetLanguageCode" to targetLanguageCode,
                    "cefrLevel" to cefrLevel,
                    "xp" to xp.coerceAtLeast(0L),
                    "dailyXp" to dailyXp.coerceAtLeast(0L),
                    "weeklyXp" to weeklyXp.coerceAtLeast(0L),
                    "streakDays" to streakDays.coerceAtLeast(0L),
                    "league" to league,
                    "visible" to visible,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeLeaderboard(uid: String): Flow<List<LeaderboardEntry>> = flow {
        requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("visible", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.xp }
                }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeLessonProgress(uid: String): Flow<List<LessonProgress>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/lessonProgress"
        emitAll(
            db.collection("users").document(uid).collection("lessonProgress")
                .snapshots()
                .map { snap -> snap.toObjects(LessonProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun saveLessonProgress(
        uid: String,
        languageCode: String,
        unitId: String,
        lessonId: String,
        scorePercent: Int,
        xpEarned: Int,
        completed: Boolean,
    ): Result<Unit> {
        val docId = sanitizeId("${languageCode}_$lessonId")
        val path = "users/$uid/lessonProgress/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("users").document(uid).collection("lessonProgress").document(docId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "languageCode" to languageCode,
                        "unitId" to unitId,
                        "lessonId" to lessonId,
                        "scorePercent" to scorePercent.coerceIn(0, 100).toLong(),
                        "xpEarned" to xpEarned.coerceIn(0, 1000).toLong(),
                        "completed" to completed,
                        "attempts" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val prevAttempts = snap.getLong("attempts") ?: 1L
                val prevBest = snap.getLong("scorePercent") ?: 0L
                val prevCompleted = snap.getBoolean("completed") ?: false
                docRef.update(
                    mapOf(
                        "scorePercent" to maxOf(prevBest, scorePercent.coerceIn(0, 100).toLong()),
                        "xpEarned" to xpEarned.coerceIn(0, 1000).toLong(),
                        "completed" to (prevCompleted || completed),
                        "attempts" to (prevAttempts + 1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeVocabulary(uid: String): Flow<List<UserVocabulary>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/vocabulary"
        emitAll(
            db.collection("users").document(uid).collection("vocabulary")
                .snapshots()
                .map { snap -> snap.toObjects(UserVocabulary::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun upsertVocabulary(uid: String, item: UserVocabulary): Result<Unit> {
        val docId = sanitizeId(item.id.ifBlank { "${item.languageCode}_${item.term}" })
        val path = "users/$uid/vocabulary/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("users").document(uid).collection("vocabulary").document(docId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "languageCode" to item.languageCode,
                        "term" to item.term.take(120).ifBlank { "word" },
                        "translation" to item.translation.take(200).ifBlank { "-" },
                        "phonetic" to item.phonetic.take(120),
                        "exampleSentence" to item.exampleSentence.take(400),
                        "topic" to item.topic.take(60),
                        "difficulty" to item.difficulty,
                        "favorite" to item.favorite,
                        "srsIntervalDays" to item.srsIntervalDays.coerceIn(0L, 3650L),
                        "srsEaseFactor" to item.srsEaseFactor.coerceIn(1.3, 5.0),
                        "nextReviewEpochDay" to item.nextReviewEpochDay.coerceAtLeast(0L),
                        "reviewCount" to item.reviewCount.coerceAtLeast(0L),
                        "learnedDate" to item.learnedDate.ifBlank { todayDateKey() },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "favorite" to item.favorite,
                        "srsIntervalDays" to item.srsIntervalDays.coerceIn(0L, 3650L),
                        "srsEaseFactor" to item.srsEaseFactor.coerceIn(1.3, 5.0),
                        "nextReviewEpochDay" to item.nextReviewEpochDay.coerceAtLeast(0L),
                        "reviewCount" to item.reviewCount.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeDailyTasks(uid: String): Flow<List<DailyTaskProgress>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/dailyTasks"
        emitAll(
            db.collection("users").document(uid).collection("dailyTasks")
                .snapshots()
                .map { snap -> snap.toObjects(DailyTaskProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun incrementDailyTask(uid: String, taskId: String, dateKey: String, delta: Long, target: Long, claimed: Boolean? = null): Result<Unit> {
        val docId = sanitizeId("${dateKey}_$taskId")
        val path = "users/$uid/dailyTasks/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("users").document(uid).collection("dailyTasks").document(docId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "taskId" to taskId,
                        "dateKey" to dateKey,
                        "progress" to delta.coerceAtLeast(0L),
                        "target" to target.coerceAtLeast(1L),
                        "claimed" to (claimed ?: false),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val current = snap.getLong("progress") ?: 0L
                val existingClaimed = snap.getBoolean("claimed") ?: false
                docRef.update(
                    mapOf(
                        "progress" to (current + delta).coerceAtLeast(0L),
                        "claimed" to (claimed ?: existingClaimed),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeActivityLogs(uid: String): Flow<List<ActivityLog>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/activityLogs"
        emitAll(
            db.collection("users").document(uid).collection("activityLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap -> snap.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun addActivityLog(
        uid: String,
        type: String,
        languageCode: String,
        title: String,
        detail: String,
        score: Int,
        xpEarned: Int,
    ): Result<Unit> {
        val docId = sanitizeId("log_${System.currentTimeMillis()}_${(100..999).random()}")
        val path = "users/$uid/activityLogs/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("users").document(uid).collection("activityLogs").document(docId).set(
                mapOf(
                    "userId" to uid,
                    "type" to type.take(40),
                    "languageCode" to languageCode,
                    "title" to title.take(120).ifBlank { "نشاط" },
                    "detail" to detail.take(500),
                    "score" to score.coerceIn(0, 100).toLong(),
                    "xpEarned" to xpEarned.coerceIn(0, 2000).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeConversations(uid: String): Flow<List<ConversationSession>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConversationSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun saveConversation(uid: String, session: ConversationSession): Result<String> {
        val docId = sanitizeId(session.id.ifBlank { "conv_${System.currentTimeMillis()}" })
        val path = "users/$uid/conversations/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("users").document(uid).collection("conversations").document(docId)
            val snap = docRef.get().await()
            val boundedMsgs = session.messages.takeLast(100)
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "languageCode" to session.languageCode,
                        "persona" to session.persona.take(60),
                        "topic" to session.topic.take(100),
                        "level" to session.level,
                        "summary" to session.summary.take(400),
                        "messages" to boundedMsgs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "summary" to session.summary.take(400),
                        "messages" to boundedMsgs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeFriends(uid: String): Flow<List<FriendConnection>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/friends"
        emitAll(
            db.collection("users").document(uid).collection("friends")
                .snapshots()
                .map { snap -> snap.toObjects(FriendConnection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun addFriend(uid: String, friendUid: String, friendName: String, friendLanguage: String, friendXp: Long, friendStreak: Long): Result<Unit> {
        val docId = sanitizeId(friendUid)
        val path = "users/$uid/friends/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("users").document(uid).collection("friends").document(docId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "friendUid" to docId,
                        "friendName" to friendName.take(60).ifBlank { "صديق" },
                        "friendLanguage" to friendLanguage,
                        "friendXp" to friendXp.coerceAtLeast(0L),
                        "friendStreak" to friendStreak.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAchievements(uid: String): Flow<List<UserAchievement>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/achievements"
        emitAll(
            db.collection("users").document(uid).collection("achievements")
                .snapshots()
                .map { snap -> snap.toObjects(UserAchievement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun unlockAchievement(uid: String, badgeId: String, title: String, xpReward: Long): Result<Boolean> {
        val docId = sanitizeId(badgeId)
        val path = "users/$uid/achievements/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("users").document(uid).collection("achievements").document(docId)
            val snap = docRef.get().await()
            if (snap.exists()) return Result.success(false)
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "badgeId" to docId,
                    "title" to title.take(100),
                    "xpReward" to xpReward.coerceAtLeast(0L),
                    "unlockedDate" to todayDateKey(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap -> snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun addNotification(uid: String, title: String, body: String, category: String): Result<Unit> {
        val docId = sanitizeId("n_${System.currentTimeMillis()}_${(10..99).random()}")
        val path = "users/$uid/notifications/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("users").document(uid).collection("notifications").document(docId).set(
                mapOf(
                    "userId" to uid,
                    "title" to title.take(100),
                    "body" to body.take(300),
                    "category" to category.take(40),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(uid: String, notifId: String): Result<Unit> {
        val docId = sanitizeId(notifId)
        val path = "users/$uid/notifications/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("users").document(uid).collection("notifications").document(docId)
                .update(mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observePublishedCustomContent(uid: String): Flow<List<AdminCustomContent>> = flow {
        requireUserId()
        val path = "customContent"
        emitAll(
            db.collection("customContent")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap -> snap.toObjects(AdminCustomContent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun upsertAdminCustomContent(uid: String, content: AdminCustomContent): Result<Unit> {
        val docId = sanitizeId(content.id.ifBlank { "cc_${System.currentTimeMillis()}" })
        val path = "customContent/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("customContent").document(docId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "authorId" to uid,
                        "contentType" to content.contentType,
                        "languageCode" to content.languageCode,
                        "title" to content.title.take(120).ifBlank { "درس مخصص" },
                        "body" to content.body.take(2000).ifBlank { "-" },
                        "translation" to content.translation.take(500),
                        "level" to content.level,
                        "published" to content.published,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "contentType" to content.contentType,
                        "languageCode" to content.languageCode,
                        "title" to content.title.take(120).ifBlank { "درس مخصص" },
                        "body" to content.body.take(2000).ifBlank { "-" },
                        "translation" to content.translation.take(500),
                        "level" to content.level,
                        "published" to content.published,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserReports(uid: String, isAdminUser: Boolean): Flow<List<ContentReport>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "reports"
        val query = if (isAdminUser) {
            db.collection("reports")
        } else {
            db.collection("reports").whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap -> snap.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenerErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun submitReport(uid: String, targetId: String, reason: String): Result<Unit> {
        val docId = sanitizeId("rep_${System.currentTimeMillis()}")
        val path = "reports/$docId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("reports").document(docId).set(
                mapOf(
                    "userId" to uid,
                    "targetId" to targetId.take(120).ifBlank { "general" },
                    "reason" to reason.take(500).ifBlank { "ملاحظة حول المحتوى" },
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveReport(reportId: String): Result<Unit> {
        val docId = sanitizeId(reportId)
        val path = "reports/$docId"
        return try {
            requireUserId()
            db.collection("reports").document(docId)
                .update(mapOf("status" to "resolved", "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
