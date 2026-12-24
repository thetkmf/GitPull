package com.gitpulse.app.core.network

import com.gitpulse.app.data.model.TrendingLanguage
import com.gitpulse.app.data.model.TrendingRepo
import com.gitpulse.app.data.model.TrendingSince
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.IOException
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GitHubTrendingParser @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    suspend fun fetchTrending(
        since: TrendingSince,
        language: TrendingLanguage
    ): List<TrendingRepo> = withContext(Dispatchers.IO) {
        val langPath = if (language.slug.isBlank()) {
            ""
        } else {
            "/" + URLEncoder.encode(language.slug, Charsets.UTF_8.name())
        }
        val url = "https://github.com/trending$langPath?since=${since.queryValue}"
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()

        val html = okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("GitHub Trending HTTP ${response.code}")
            }
            response.body?.string().orEmpty()
        }

        parseHtml(html)
    }

    internal fun parseHtml(html: String): List<TrendingRepo> {
        val doc = Jsoup.parse(html)
        val rows = doc.select("article.Box-row")
        return rows.mapIndexedNotNull { index, row ->
            val repoHref = row.selectFirst("h2 a")?.attr("href")?.trim().orEmpty()
            val segments = repoHref.trim('/').split('/')
            if (segments.size < 2) return@mapIndexedNotNull null

            val owner = segments[0]
            val name = segments[1]
            val fullName = "$owner/$name"
            val description = row.selectFirst("p")?.text()?.trim().orEmpty()
            val language = row.selectFirst("span[itemprop=programmingLanguage]")?.text()?.trim()
            val colorStyle = row.selectFirst("span.repo-language-color")?.attr("style").orEmpty()
            val colorHex = Regex("#[0-9a-fA-F]{6}").find(colorStyle)?.value

            val starLinkText = row.selectFirst("a[href$=/stargazers]")?.text().orEmpty()
            val forkLinkText = row.selectFirst("a[href$=/forks]")?.text().orEmpty()
            val periodText = row.selectFirst("span.d-inline-block.float-sm-right")?.text()
                ?: row.select("span").lastOrNull { it.text().contains("stars", ignoreCase = true) }?.text().orEmpty()

            val avatarUrl = row.selectFirst("img.avatar")?.attr("src")?.takeIf { it.isNotBlank() }
                ?: "https://github.com/$owner.png?size=96"

            TrendingRepo(
                fullName = fullName,
                owner = owner,
                name = name,
                description = description,
                language = language,
                languageColorHex = colorHex,
                totalStars = parseCompactInt(starLinkText),
                forks = parseCompactInt(forkLinkText),
                starsInPeriod = parseCompactInt(periodText),
                url = "https://github.com/$fullName",
                avatarUrl = avatarUrl,
                rank = index + 1
            )
        }
    }

    private fun parseCompactInt(raw: String): Int {
        val cleaned = Regex("[0-9,]+").find(raw)?.value?.replace(",", "") ?: return 0
        return cleaned.toIntOrNull() ?: 0
    }
}
