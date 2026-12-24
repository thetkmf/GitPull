package com.gitpulse.app.data.model

data class GitHubUser(
    val login: String,
    val name: String,
    val avatarUrl: String,
    val bio: String,
    val followers: Int,
    val following: Int,
    val publicRepos: Int,
    val htmlUrl: String
)

data class StarredRepo(
    val fullName: String,
    val owner: String,
    val name: String,
    val description: String,
    val language: String?,
    val totalStars: Int,
    val forks: Int,
    val url: String,
    val avatarUrl: String
)

data class DeviceCodeSession(
    val clientId: String,
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val intervalSeconds: Int,
    val expiresAtMillis: Long
)

sealed interface AuthState {
    data object Checking : AuthState
    data object LoggedOut : AuthState
    data class LoggedIn(val user: GitHubUser) : AuthState
}
