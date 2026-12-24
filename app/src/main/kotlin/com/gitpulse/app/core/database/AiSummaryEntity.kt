package com.gitpulse.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ai_summaries")
data class AiSummaryEntity(
    @PrimaryKey val fullName: String,
    val translatedDescription: String,
    val summaryPoints: String,
    val modelName: String,
    val updatedAt: Long
)
