package com.gitpulse.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TrendingDao {
    @Query(
        """
        SELECT * FROM trending_repos
        WHERE since = :since AND languageSlug = :languageSlug
        ORDER BY rank ASC
        """
    )
    fun observeTrending(since: String, languageSlug: String): Flow<List<TrendingRepoEntity>>

    @Query("DELETE FROM trending_repos WHERE since = :since AND languageSlug = :languageSlug")
    suspend fun deleteByFilter(since: String, languageSlug: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(repos: List<TrendingRepoEntity>)

    @Transaction
    suspend fun replaceTrending(
        since: String,
        languageSlug: String,
        repos: List<TrendingRepoEntity>
    ) {
        deleteByFilter(since, languageSlug)
        insertAll(repos)
    }
}
