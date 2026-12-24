package com.gitpulse.app.data.repository

import com.gitpulse.app.core.ai.AiConfig
import com.gitpulse.app.core.ai.AiConfigStore
import com.gitpulse.app.core.ai.OpenAiCompatClient
import com.gitpulse.app.core.database.AiSummaryDao
import com.gitpulse.app.core.database.AiSummaryEntity
import com.gitpulse.app.core.network.GitHubApiService
import com.gitpulse.app.data.model.TrendingRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import javax.inject.Inject
import javax.inject.Singleton

data class AiRepoSummary(
    val fullName: String,
    val translatedDescription: String,
    val summaryPoints: String,
    val modelName: String
)

@Singleton
class AiSummaryRepository @Inject constructor(
    private val aiConfigStore: AiConfigStore,
    private val llmClient: OpenAiCompatClient,
    private val aiSummaryDao: AiSummaryDao,
    private val gitHubApiService: GitHubApiService
) {
    val configFlow: Flow<AiConfig> = aiConfigStore.configFlow

    val summariesMapFlow: Flow<Map<String, AiRepoSummary>> = aiSummaryDao.observeAll().map { list ->
        list.associate { entity ->
            entity.fullName.lowercase() to entity.toModel()
        }
    }

    suspend fun saveConfig(config: AiConfig) = aiConfigStore.saveConfig(config)

    suspend fun testConnection(config: AiConfig): Result<String> = runCatching {
        llmClient.complete(
            config = config,
            systemPrompt = "你是一个助手，请用不超过 10 个字回复“连接成功”。",
            userPrompt = "ping"
        )
    }

    suspend fun summarizeTrendingRepo(
        repo: TrendingRepo,
        forceRefresh: Boolean = false
    ): Result<AiRepoSummary> = runCatching {
        val key = repo.fullName.lowercase()
        if (!forceRefresh) {
            aiSummaryDao.getByFullName(key)?.let { return@runCatching it.toModel() }
        }
        val config = aiConfigStore.getConfig()
        require(config.isConfigured) { "请先在「我的」页面配置大模型 API Key" }

        // Optionally enrich with README snippet for a much more informative summary
        val readmeSnippet = withContext(Dispatchers.IO) {
            runCatching {
                val resp = gitHubApiService.getRepositoryReadmeHtml(repo.owner, repo.name)
                if (resp.isSuccessful) {
                    val html = resp.body()?.string().orEmpty()
                    Jsoup.parse(html).text().take(2000)
                } else {
                    ""
                }
            }.getOrDefault("")
        }

        val result = generateAndCache(
            fullName = repo.fullName,
            language = repo.language,
            description = repo.description,
            readmeText = readmeSnippet,
            config = config
        )
        result
    }

    suspend fun summarizeDetailReadme(
        owner: String,
        repo: String,
        language: String?,
        description: String,
        readmeHtml: String?,
        forceRefresh: Boolean = false
    ): Result<AiRepoSummary> = runCatching {
        val fullName = "$owner/$repo"
        val key = fullName.lowercase()
        if (!forceRefresh) {
            aiSummaryDao.getByFullName(key)?.let { return@runCatching it.toModel() }
        }
        val config = aiConfigStore.getConfig()
        require(config.isConfigured) { "请先在「我的」页面配置大模型 API Key" }

        val plainReadme = readmeHtml?.let { Jsoup.parse(it).text().take(3500) }.orEmpty()
        generateAndCache(
            fullName = fullName,
            language = language,
            description = description,
            readmeText = plainReadme,
            config = config
        )
    }

    private suspend fun generateAndCache(
        fullName: String,
        language: String?,
        description: String,
        readmeText: String,
        config: AiConfig
    ): AiRepoSummary {
        val systemPrompt = """
            你是一位资深的开源技术编辑，擅长把英文 GitHub 开源项目快速提炼成简洁、准确、通俗易懂的中文介绍。
            请严格按以下两段格式输出（不要输出 Markdown 标题符号或多余客套话）：
            【中文简介】一句话精准翻译并概括该项目是做什么的（35字以内）。
            【核心看点】
            • 核心功能：...
            • 技术亮点：...
            • 适用人群：...
        """.trimIndent()

        val userPrompt = buildString {
            appendLine("项目名称：$fullName")
            if (!language.isNullOrBlank()) appendLine("主要语言：$language")
            if (description.isNotBlank()) appendLine("原始简介：$description")
            if (readmeText.isNotBlank()) {
                appendLine("README 节选：")
                appendLine(readmeText)
            }
        }

        val raw = llmClient.complete(config, systemPrompt, userPrompt)
        val (translated, points) = parseAiOutput(raw)

        val entity = AiSummaryEntity(
            fullName = fullName.lowercase(),
            translatedDescription = translated,
            summaryPoints = points,
            modelName = config.model,
            updatedAt = System.currentTimeMillis()
        )
        aiSummaryDao.upsert(entity)
        return entity.toModel()
    }

    private fun parseAiOutput(raw: String): Pair<String, String> {
        val cleaned = raw.trim()
        val introMarker = "【中文简介】"
        val pointsMarker = "【核心看点】"
        return if (cleaned.contains(introMarker) && cleaned.contains(pointsMarker)) {
            val intro = cleaned.substringAfter(introMarker).substringBefore(pointsMarker).trim()
            val points = cleaned.substringAfter(pointsMarker).trim()
            intro to points
        } else {
            val lines = cleaned.lines().filter { it.isNotBlank() }
            val first = lines.firstOrNull().orEmpty()
            val rest = lines.drop(1).joinToString("\n").ifBlank { cleaned }
            first to rest
        }
    }

    private fun AiSummaryEntity.toModel(): AiRepoSummary = AiRepoSummary(
        fullName = fullName,
        translatedDescription = translatedDescription,
        summaryPoints = summaryPoints,
        modelName = modelName
    )
}
