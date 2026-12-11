package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "offline_lessons")
data class OfflineLessonEntity(
    @PrimaryKey val unitId: String,
    val languageCode: String,
    val titleAr: String,
    val downloadedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "offline_progress")
data class OfflineProgressEntity(
    @PrimaryKey val progressKey: String,
    val languageCode: String,
    val unitId: String,
    val lessonId: String,
    val scorePercent: Int,
    val xpEarned: Int,
    val syncedToCloud: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "offline_vocab_cache")
data class OfflineVocabEntity(
    @PrimaryKey val wordId: String,
    val languageCode: String,
    val term: String,
    val translation: String,
    val phonetic: String,
    val exampleSentence: String,
    val topic: String,
    val difficulty: String,
    val nextReviewEpochDay: Long,
)
