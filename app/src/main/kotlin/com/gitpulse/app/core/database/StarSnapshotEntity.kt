package com.gitpulse.app.core.database

import androidx.room.Entity

/**
 * 每个仓库每天的一条 Star 总数快照。
 * [fullName] 统一存小写，[date] 为 ISO-8601（yyyy-MM-dd），便于按字符串范围查询。
 */
@Entity(
    tableName = "star_snapshots",
    primaryKeys = ["fullName", "date"]
)
data class StarSnapshotEntity(
    val fullName: String,
    val date: String,
    val stars: Int
)
