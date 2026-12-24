package com.gitpulse.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AiSummaryDao {
    @Query("SELECT * FROM ai_summaries")
    fun observeAll(): Flow<List<AiSummaryEntity>>

    @Query("SELECT * FROM ai_summaries WHERE fullName = :fullName LIMIT 1")
    suspend fun getByFullName(fullName: String): AiSummaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AiSummaryEntity)

    @Query("DELETE FROM ai_summaries")
    suspend fun clearAll()
}
