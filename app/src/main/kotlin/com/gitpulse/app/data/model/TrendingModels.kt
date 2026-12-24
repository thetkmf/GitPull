package com.gitpulse.app.data.model

enum class TrendingSince(val queryValue: String, val label: String) {
    DAILY("daily", "今日"),
    WEEKLY("weekly", "本周"),
    MONTHLY("monthly", "本月")
}

enum class TrendingLanguage(val slug: String, val displayName: String) {
    ALL("", "全部"),
    KOTLIN("kotlin", "Kotlin"),
    PYTHON("python", "Python"),
    TYPESCRIPT("typescript", "TypeScript"),
    RUST("rust", "Rust"),
    GO("go", "Go"),
    JAVA("java", "Java"),
    CPP("c++", "C++"),
    SWIFT("swift", "Swift")
}

data class TrendingRepo(
    val fullName: String,
    val owner: String,
    val name: String,
    val description: String,
    val language: String?,
    val languageColorHex: String?,
    val totalStars: Int,
    val forks: Int,
    val starsInPeriod: Int,
    val url: String,
    val avatarUrl: String,
    val rank: Int
)
