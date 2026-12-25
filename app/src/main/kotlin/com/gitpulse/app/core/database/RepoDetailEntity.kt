package com.gitpulse.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.gitpulse.app.data.model.RepoDetail

private const val TOPIC_SEPARATOR = "\n"

@Entity(tableName = "repo_details")
data class RepoDetailEntity(
    @PrimaryKey val fullName: String,
    val owner: String,
    val name: String,
    val avatarUrl: String,
    val description: String,
    val language: String?,
    val totalStars: Int,
    val forks: Int,
    val openIssues: Int,
    val watchers: Int,
    val defaultBranch: String,
    val license: String?,
    val topics: String,
    val homepage: String?,
    val htmlUrl: String,
    val cloneUrl: String,
    val updatedAt: String?,
    val readmeHtml: String?,
    val cachedAt: Long
) {
    fun toDetailModel(): RepoDetail = RepoDetail(
        fullName = "$owner/$name",
        owner = owner,
        name = name,
        avatarUrl = avatarUrl,
        description = description,
        language = language,
        totalStars = totalStars,
        forks = forks,
        openIssues = openIssues,
        watchers = watchers,
        defaultBranch = defaultBranch,
        license = license,
        topics = topics.split(TOPIC_SEPARATOR).filter { it.isNotBlank() },
        homepage = homepage,
        htmlUrl = htmlUrl,
        cloneUrl = cloneUrl,
        updatedAt = updatedAt
    )

    companion object {
        fun from(
            detail: RepoDetail,
            readmeHtml: String?,
            cachedAt: Long
        ): RepoDetailEntity = RepoDetailEntity(
            fullName = detail.fullName.lowercase(),
            owner = detail.owner,
            name = detail.name,
            avatarUrl = detail.avatarUrl,
            description = detail.description,
            language = detail.language,
            totalStars = detail.totalStars,
            forks = detail.forks,
            openIssues = detail.openIssues,
            watchers = detail.watchers,
            defaultBranch = detail.defaultBranch,
            license = detail.license,
            topics = detail.topics.filter { it.isNotBlank() }.joinToString(TOPIC_SEPARATOR),
            homepage = detail.homepage,
            htmlUrl = detail.htmlUrl,
            cloneUrl = detail.cloneUrl,
            updatedAt = detail.updatedAt,
            readmeHtml = readmeHtml,
            cachedAt = cachedAt
        )
    }
}
