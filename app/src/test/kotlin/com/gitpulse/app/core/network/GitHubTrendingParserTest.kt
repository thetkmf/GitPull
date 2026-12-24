package com.gitpulse.app.core.network

import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test

class GitHubTrendingParserTest {

    @Test
    fun parseHtml_extractsRepoFieldsCorrectly() {
        val sampleHtml = """
            <html><body>
              <article class="Box-row">
                <h2><a href="/google/nowinandroid">google / nowinandroid</a></h2>
                <p>A fully functional Android app built entirely with Kotlin and Jetpack Compose</p>
                <span class="repo-language-color" style="background-color: #A97BFF"></span>
                <span itemprop="programmingLanguage">Kotlin</span>
                <a href="/google/nowinandroid/stargazers">18,450</a>
                <a href="/google/nowinandroid/forks">3,512</a>
                <span class="d-inline-block float-sm-right">215 stars today</span>
              </article>
            </body></html>
        """.trimIndent()

        val parser = GitHubTrendingParser(OkHttpClient())
        val repos = parser.parseHtml(sampleHtml)

        assertEquals(1, repos.size)
        val repo = repos.first()
        assertEquals("google/nowinandroid", repo.fullName)
        assertEquals("google", repo.owner)
        assertEquals("nowinandroid", repo.name)
        assertEquals("Kotlin", repo.language)
        assertEquals("#A97BFF", repo.languageColorHex)
        assertEquals(18450, repo.totalStars)
        assertEquals(3512, repo.forks)
        assertEquals(215, repo.starsInPeriod)
        assertEquals(1, repo.rank)
    }
}
