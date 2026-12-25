package com.gitpulse.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StarSnapshotDao {
    @Query("SELECT * FROM star_snapshots WHERE date >= :fromDate ORDER BY fullName ASC, date ASC")
    fun observeFrom(fromDate: String): Flow<List<StarSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(snapshots: List<StarSnapshotEntity>)

    @Query("DELETE FROM star_snapshots WHERE date < :cutoffDate")
    suspend fun deleteOlderThan(cutoffDate: String)
}
