package com.gitpulse.app.data.repository

import com.gitpulse.app.core.database.RepoDetailDao
import com.gitpulse.app.core.database.RepoDetailEntity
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
    private val apiService: GitHubApiService,
    private val repoDetailDao: RepoDetailDao,
    private val starHistoryRepository: StarHistoryRepository
) {
    /** 读取本地最后一次成功获取的详情与 README（没有缓存返回 null） */
    suspend fun getCached(owner: String, repo: String): RepoDetailBundle? {
        val key = "$owner/$repo".lowercase()
        val entity = runCatching { repoDetailDao.getByFullName(key) }.getOrNull() ?: return null
        return RepoDetailBundle(detail = entity.toDetailModel(), readmeHtml = entity.readmeHtml)
    }

    /**
     * 从网络刷新仓库详情与 README，成功后写入本地缓存。
     * README 请求失败时保留缓存中已有的 README，避免临时网络波动把已缓存的文档清空。
     */
    suspend fun fetchRepoDetailAndReadme(
        owner: String,
        repo: String
    ): Result<RepoDetailBundle> = runCatching {
        val fetched = coroutineScope {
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
        val key = "$owner/$repo".lowercase()
        val cached = runCatching { repoDetailDao.getByFullName(key) }.getOrNull()
        val merged = fetched.copy(readmeHtml = fetched.readmeHtml ?: cached?.readmeHtml)
        runCatching {
            repoDetailDao.upsert(
                RepoDetailEntity.from(
                    detail = merged.detail,
                    readmeHtml = merged.readmeHtml,
                    cachedAt = System.currentTimeMillis()
                )
            )
            repoDetailDao.trimToLatest(MAX_CACHED_DETAILS)
            starHistoryRepository.recordSnapshot(merged.detail.fullName, merged.detail.totalStars)
        }
        merged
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

    companion object {
        private const val MAX_CACHED_DETAILS = 60
    }
}
