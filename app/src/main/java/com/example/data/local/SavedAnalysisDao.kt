package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedAnalysisDao {
    @Query("SELECT * FROM saved_analyses ORDER BY analyzedAtMillis DESC")
    fun observeAllByRecent(): Flow<List<SavedAnalysisEntity>>

    @Query("SELECT * FROM saved_analyses WHERE videoId = :videoId LIMIT 1")
    suspend fun getById(videoId: String): SavedAnalysisEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedAnalysisEntity)

    @Query("DELETE FROM saved_analyses WHERE videoId = :videoId")
    suspend fun deleteById(videoId: String)
}
