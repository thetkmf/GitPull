package com.gitpulse.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [TrendingRepoEntity::class, ReadRepoEntity::class],
    version = 2,
    exportSchema = false
)
abstract class GitPulseDatabase : RoomDatabase() {
    abstract fun trendingDao(): TrendingDao
    abstract fun readRepoDao(): ReadRepoDao
}
