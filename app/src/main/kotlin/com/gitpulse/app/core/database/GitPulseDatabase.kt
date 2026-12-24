package com.gitpulse.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [TrendingRepoEntity::class, ReadRepoEntity::class, AiSummaryEntity::class],
    version = 3,
    exportSchema = false
)
abstract class GitPulseDatabase : RoomDatabase() {
    abstract fun trendingDao(): TrendingDao
    abstract fun readRepoDao(): ReadRepoDao
    abstract fun aiSummaryDao(): AiSummaryDao
}
