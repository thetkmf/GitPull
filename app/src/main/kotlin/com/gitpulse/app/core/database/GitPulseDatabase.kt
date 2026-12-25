package com.gitpulse.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrendingRepoEntity::class,
        ReadRepoEntity::class,
        AiSummaryEntity::class,
        RepoDetailEntity::class,
        StarSnapshotEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class GitPulseDatabase : RoomDatabase() {
    abstract fun trendingDao(): TrendingDao
    abstract fun readRepoDao(): ReadRepoDao
    abstract fun aiSummaryDao(): AiSummaryDao
    abstract fun repoDetailDao(): RepoDetailDao
    abstract fun starSnapshotDao(): StarSnapshotDao

    companion object {
        /** 3 → 4：新增仓库详情缓存与每日 Star 快照表，保留已有 AI 汇总等数据 */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `repo_details` (
                        `fullName` TEXT NOT NULL,
                        `owner` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `avatarUrl` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `language` TEXT,
                        `totalStars` INTEGER NOT NULL,
                        `forks` INTEGER NOT NULL,
                        `openIssues` INTEGER NOT NULL,
                        `watchers` INTEGER NOT NULL,
                        `defaultBranch` TEXT NOT NULL,
                        `license` TEXT,
                        `topics` TEXT NOT NULL,
                        `homepage` TEXT,
                        `htmlUrl` TEXT NOT NULL,
                        `cloneUrl` TEXT NOT NULL,
                        `updatedAt` TEXT,
                        `readmeHtml` TEXT,
                        `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`fullName`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `star_snapshots` (
                        `fullName` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `stars` INTEGER NOT NULL,
                        PRIMARY KEY(`fullName`, `date`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
