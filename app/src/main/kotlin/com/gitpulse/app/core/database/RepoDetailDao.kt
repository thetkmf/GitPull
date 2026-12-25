package com.gitpulse.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface RepoDetailDao {
    @Query("SELECT * FROM repo_details WHERE fullName = :fullName LIMIT 1")
    suspend fun getByFullName(fullName: String): RepoDetailEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RepoDetailEntity)

    /** 仅保留最近 [limit] 个打开过的仓库详情，避免缓存无限增长 */
    @Query(
        """
        DELETE FROM repo_details
        WHERE fullName NOT IN (
            SELECT fullName FROM repo_details ORDER BY cachedAt DESC LIMIT :limit
        )
        """
    )
    suspend fun trimToLatest(limit: Int)
}
