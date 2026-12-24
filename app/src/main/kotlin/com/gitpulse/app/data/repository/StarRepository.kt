package com.gitpulse.app.data.repository

import com.gitpulse.app.core.network.GitHubApiService
import com.gitpulse.app.core.network.GitHubRepoDto
import com.gitpulse.app.data.model.StarredRepo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StarRepository @Inject constructor(
    private val apiService: GitHubApiService
) {
    private val _starredRepos = MutableStateFlow<List<StarredRepo>>(emptyList())
    val starredRepos: StateFlow<List<StarredRepo>> = _starredRepos.asStateFlow()

    private val _starredFullNames = MutableStateFlow<Set<String>>(emptySet())
    val starredFullNames: StateFlow<Set<String>> = _starredFullNames.asStateFlow()

    private var currentPage = 1
    private var hasMorePages = true

    val canLoadMore: Boolean
        get() = hasMorePages

    suspend fun refreshStarred(): Result<Int> = runCatching {
        currentPage = 1
        val items = apiService.getStarredRepositories(page = 1, perPage = 30)
            .map { it.toStarredModel() }
        hasMorePages = items.size >= 30
        _starredRepos.value = items
        _starredFullNames.value = items.map { it.fullName.lowercase() }.toSet()
        items.size
    }

    suspend fun loadMoreStarred(): Result<Int> = runCatching {
        if (!hasMorePages) return@runCatching 0
        val nextPage = currentPage + 1
        val more = apiService.getStarredRepositories(page = nextPage, perPage = 30)
            .map { it.toStarredModel() }
        currentPage = nextPage
        hasMorePages = more.size >= 30
        _starredRepos.update { existing ->
            val seen = existing.map { it.fullName.lowercase() }.toHashSet()
            existing + more.filter { seen.add(it.fullName.lowercase()) }
        }
        _starredFullNames.update { it + more.map { r -> r.fullName.lowercase() } }
        more.size
    }

    suspend fun toggleStar(owner: String, repo: String): Result<Boolean> = runCatching {
        val key = "$owner/$repo".lowercase()
        val wasStarred = key in _starredFullNames.value
        val targetStarred = !wasStarred

        // Optimistic UI update
        _starredFullNames.update { set ->
            if (targetStarred) set + key else set - key
        }
        if (!targetStarred) {
            _starredRepos.update { list -> list.filterNot { it.fullName.equals("$owner/$repo", ignoreCase = true) } }
        }

        val response = if (targetStarred) {
            apiService.starRepository(owner, repo)
        } else {
            apiService.unstarRepository(owner, repo)
        }

        if (!response.isSuccessful) {
            // Rollback on failure
            _starredFullNames.update { set ->
                if (wasStarred) set + key else set - key
            }
            throw IOException("操作失败 (HTTP ${response.code()})，请确认 Token 具备 public_repo 权限")
        }
        targetStarred
    }

    fun clear() {
        currentPage = 1
        hasMorePages = true
        _starredRepos.value = emptyList()
        _starredFullNames.value = emptySet()
    }

    private fun GitHubRepoDto.toStarredModel(): StarredRepo = StarredRepo(
        fullName = fullName,
        owner = owner.login,
        name = name,
        description = description.orEmpty(),
        language = language,
        totalStars = stargazersCount,
        forks = forksCount,
        url = htmlUrl,
        avatarUrl = owner.avatarUrl
    )
}
