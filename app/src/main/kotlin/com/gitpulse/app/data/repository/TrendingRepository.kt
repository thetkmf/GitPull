package com.gitpulse.app.data.repository

import com.gitpulse.app.core.database.TrendingDao
import com.gitpulse.app.core.database.TrendingRepoEntity
import com.gitpulse.app.core.network.GitHubApiService
import com.gitpulse.app.core.network.GitHubTrendingParser
import com.gitpulse.app.data.model.TrendingLanguage
import com.gitpulse.app.data.model.TrendingRepo
import com.gitpulse.app.data.model.TrendingSince
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrendingRepository @Inject constructor(
    private val trendingDao: TrendingDao,
    private val trendingParser: GitHubTrendingParser,
    private val gitHubApiService: GitHubApiService,
    private val starHistoryRepository: StarHistoryRepository
) {
    fun observeTrending(
        since: TrendingSince,
        language: TrendingLanguage
    ): Flow<List<TrendingRepo>> =
        trendingDao.observeTrending(since.queryValue, language.slug)
            .map { entities -> entities.map { it.toModel() } }

    suspend fun refreshTrending(
        since: TrendingSince,
        language: TrendingLanguage
    ): Result<Int> = runCatching {
        val repos = runCatching {
            trendingParser.fetchTrending(since, language)
        }.getOrElse { emptyList() }.ifEmpty {
            fetchFallbackFromSearchApi(since, language)
        }

        val now = System.currentTimeMillis()
        val entities = repos.map { repo ->
            TrendingRepoEntity(
                since = since.queryValue,
                languageSlug = language.slug,
                fullName = repo.fullName,
                owner = repo.owner,
                name = repo.name,
                description = repo.description,
                language = repo.language,
                languageColorHex = repo.languageColorHex,
                totalStars = repo.totalStars,
                forks = repo.forks,
                starsInPeriod = repo.starsInPeriod,
                url = repo.url,
                avatarUrl = repo.avatarUrl,
                rank = repo.rank,
                updatedAt = now
            )
        }
        trendingDao.replaceTrending(since.queryValue, language.slug, entities)
        // 记录当天 Star 快照，积累几天后趋势图可展示真实历史
        starHistoryRepository.recordSnapshots(
            repos.map { repo -> repo.fullName to repo.totalStars }
        )
        entities.size
    }

    private suspend fun fetchFallbackFromSearchApi(
        since: TrendingSince,
        language: TrendingLanguage
    ): List<TrendingRepo> {
        val daysBack = when (since) {
            TrendingSince.DAILY -> 7L
            TrendingSince.WEEKLY -> 14L
            TrendingSince.MONTHLY -> 30L
        }
        val dateThreshold = LocalDate.now().minusDays(daysBack).toString()
        val langFilter = if (language.slug.isBlank()) "" else " language:${language.slug}"
        val query = "created:>$dateThreshold$langFilter"
        val response = gitHubApiService.searchRepositories(query = query)
        return response.items.mapIndexed { index, dto ->
            TrendingRepo(
                fullName = dto.fullName,
                owner = dto.owner.login,
                name = dto.name,
                description = dto.description.orEmpty(),
                language = dto.language,
                languageColorHex = null,
                totalStars = dto.stargazersCount,
                forks = dto.forksCount,
                starsInPeriod = 0,
                url = dto.htmlUrl,
                avatarUrl = dto.owner.avatarUrl,
                rank = index + 1
            )
        }
    }
}
