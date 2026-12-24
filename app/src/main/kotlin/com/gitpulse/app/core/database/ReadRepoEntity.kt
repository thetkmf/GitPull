package com.gitpulse.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "read_repos")
data class ReadRepoEntity(
    @PrimaryKey val fullName: String,
    val readAt: Long
)
