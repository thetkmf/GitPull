package com.gitpulse.app.data.repository

import com.gitpulse.app.core.network.GitHubApiService
import com.gitpulse.app.data.model.SearchRepoItem
import com.gitpulse.app.data.model.SearchSortOption
import javax.inject.Inject
import javax.inject.Singleton

data class SearchPageResult(
    val totalCount: Int,
    val items: List<SearchRepoItem>,
    val hasMore: Boolean
)

@Singleton
class SearchRepository @Inject constructor(
    private val apiService: GitHubApiService
) {
    suspend fun searchRepositories(
        query: String,
        sort: SearchSortOption,
        page: Int,
        perPage: Int = 25
    ): Result<SearchPageResult> = runCatching {
        val clean = query.trim()
        if (clean.isBlank()) {
            return@runCatching SearchPageResult(0, emptyList(), false)
        }
        val response = apiService.searchRepositories(
            query = clean,
            sort = sort.apiValue,
            page = page,
            perPage = perPage
        )
        val items = response.items.map { dto ->
            SearchRepoItem(
                fullName = dto.fullName,
                owner = dto.owner.login,
                name = dto.name,
                avatarUrl = dto.owner.avatarUrl,
                description = dto.description.orEmpty(),
                language = dto.language,
                totalStars = dto.stargazersCount,
                forks = dto.forksCount,
                topics = dto.topics.take(4),
                htmlUrl = dto.htmlUrl
            )
        }
        SearchPageResult(
            totalCount = response.totalCount,
            items = items,
            hasMore = items.size >= perPage && page * perPage < response.totalCount.coerceAtMost(1000)
        )
    }
}
