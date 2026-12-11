package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineDao {
    @Query("SELECT * FROM offline_lessons")
    fun observeDownloadedUnits(): Flow<List<OfflineLessonEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDownloadedUnit(unit: OfflineLessonEntity)

    @Query("DELETE FROM offline_lessons WHERE unitId = :unitId")
    suspend fun removeDownloadedUnit(unitId: String)

    @Query("SELECT * FROM offline_progress")
    fun observeOfflineProgress(): Flow<List<OfflineProgressEntity>>

    @Query("SELECT * FROM offline_progress WHERE syncedToCloud = 0")
    suspend fun getUnsyncedProgress(): List<OfflineProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfflineProgress(item: OfflineProgressEntity)

    @Query("UPDATE offline_progress SET syncedToCloud = 1 WHERE progressKey = :key")
    suspend fun markProgressSynced(key: String)

    @Query("SELECT * FROM offline_vocab_cache WHERE languageCode = :languageCode")
    fun observeCachedVocab(languageCode: String): Flow<List<OfflineVocabEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheVocab(items: List<OfflineVocabEntity>)
}
