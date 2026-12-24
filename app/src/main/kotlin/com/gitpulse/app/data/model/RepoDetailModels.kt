package com.gitpulse.app.data.model

data class RepoDetail(
    val fullName: String,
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
    val topics: List<String>,
    val homepage: String?,
    val htmlUrl: String,
    val cloneUrl: String,
    val updatedAt: String?
)

data class SearchRepoItem(
    val fullName: String,
    val owner: String,
    val name: String,
    val avatarUrl: String,
    val description: String,
    val language: String?,
    val totalStars: Int,
    val forks: Int,
    val topics: List<String>,
    val htmlUrl: String
)

enum class SearchSortOption(val apiValue: String?, val label: String) {
    BEST_MATCH(null, "最佳匹配"),
    STARS("stars", "Star 最多"),
    UPDATED("updated", "最近更新")
}
