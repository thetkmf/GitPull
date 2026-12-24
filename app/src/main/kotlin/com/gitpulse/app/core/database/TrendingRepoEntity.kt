package com.gitpulse.app.core.database

import androidx.room.Entity
import com.gitpulse.app.data.model.TrendingRepo

@Entity(
    tableName = "trending_repos",
    primaryKeys = ["since", "languageSlug", "fullName"]
)
data class TrendingRepoEntity(
    val since: String,
    val languageSlug: String,
    val fullName: String,
    val owner: String,
    val name: String,
    val description: String,
    val language: String?,
    val languageColorHex: String?,
    val totalStars: Int,
    val forks: Int,
    val starsInPeriod: Int,
    val url: String,
    val avatarUrl: String,
    val rank: Int,
    val updatedAt: Long
) {
    fun toModel(): TrendingRepo = TrendingRepo(
        fullName = fullName,
        owner = owner,
        name = name,
        description = description,
        language = language,
        languageColorHex = languageColorHex,
        totalStars = totalStars,
        forks = forks,
        starsInPeriod = starsInPeriod,
        url = url,
        avatarUrl = avatarUrl,
        rank = rank
    )
}
