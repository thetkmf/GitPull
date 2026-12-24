package com.gitpulse.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadRepoDao {
    @Query("SELECT fullName FROM read_repos")
    fun observeReadFullNames(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markAsRead(entity: ReadRepoEntity)

    @Query("DELETE FROM read_repos")
    suspend fun clearAll()
}
