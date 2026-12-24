package com.gitpulse.app.data.repository

import com.gitpulse.app.core.network.GitHubApiService
import com.gitpulse.app.core.network.GitHubRepoDto
import com.gitpulse.app.data.model.RepoDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class RepoDetailBundle(
    val detail: RepoDetail,
    val readmeHtml: String?
)

@Singleton
class RepoDetailRepository @Inject constructor(
    private val apiService: GitHubApiService
) {
    suspend fun fetchRepoDetailAndReadme(
        owner: String,
        repo: String
    ): Result<RepoDetailBundle> = runCatching {
        coroutineScope {
            val detailDeferred = async(Dispatchers.IO) {
                apiService.getRepositoryDetail(owner, repo).toDetailModel()
            }
            val readmeDeferred = async(Dispatchers.IO) {
                runCatching {
                    val response = apiService.getRepositoryReadmeHtml(owner, repo)
                    if (response.isSuccessful) {
                        response.body()?.string()
                    } else {
                        null
                    }
                }.getOrNull()
            }
            RepoDetailBundle(
                detail = detailDeferred.await(),
                readmeHtml = readmeDeferred.await()
            )
        }
    }

    private fun GitHubRepoDto.toDetailModel(): RepoDetail = RepoDetail(
        fullName = fullName,
        owner = owner.login,
        name = name,
        avatarUrl = owner.avatarUrl,
        description = description.orEmpty(),
        language = language,
        totalStars = stargazersCount,
        forks = forksCount,
        openIssues = openIssuesCount,
        watchers = subscribersCount,
        defaultBranch = defaultBranch.ifBlank { "main" },
        license = license?.spdxId?.takeIf { it.isNotBlank() && it != "NOASSERTION" }
            ?: license?.name,
        topics = topics,
        homepage = homepage?.takeIf { it.isNotBlank() },
        htmlUrl = htmlUrl,
        cloneUrl = cloneUrl ?: "https://github.com/$fullName.git",
        updatedAt = updatedAt?.take(10)
    )
}
