package com.gitpulse.app.data.repository

import com.gitpulse.app.BuildConfig
import com.gitpulse.app.core.auth.AuthTokenStore
import com.gitpulse.app.core.network.GitHubApiService
import com.gitpulse.app.core.network.GitHubAuthService
import com.gitpulse.app.core.network.GitHubUserDto
import com.gitpulse.app.data.model.AuthState
import com.gitpulse.app.data.model.DeviceCodeSession
import com.gitpulse.app.data.model.GitHubUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val tokenStore: AuthTokenStore,
    private val authService: GitHubAuthService,
    private val apiService: GitHubApiService
) {
    private val _authState = MutableStateFlow<AuthState>(AuthState.Checking)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    val savedCustomClientId: Flow<String> = tokenStore.customClientIdFlow

    val defaultClientId: String
        get() = BuildConfig.GITHUB_OAUTH_CLIENT_ID

    suspend fun restoreSession() {
        val token = tokenStore.loadToken()
        if (token.isNullOrBlank()) {
            _authState.value = AuthState.LoggedOut
            return
        }
        runCatching {
            apiService.getAuthenticatedUser().toModel()
        }.onSuccess { user ->
            _authState.value = AuthState.LoggedIn(user)
        }.onFailure {
            _authState.value = AuthState.LoggedOut
        }
    }

    suspend fun loginWithPersonalToken(token: String): Result<GitHubUser> = runCatching {
        val clean = token.trim()
        require(clean.isNotBlank()) { "请输入有效的 GitHub Personal Access Token" }
        tokenStore.saveToken(clean)
        try {
            val user = apiService.getAuthenticatedUser().toModel()
            _authState.value = AuthState.LoggedIn(user)
            user
        } catch (e: Exception) {
            tokenStore.clearToken()
            _authState.value = AuthState.LoggedOut
            throw IOException("Token 验证失败，请检查 Token 是否有效或网络连接", e)
        }
    }

    suspend fun requestDeviceCode(clientIdInput: String): Result<DeviceCodeSession> = runCatching {
        val clientId = clientIdInput.trim().ifBlank { defaultClientId }
        require(clientId.isNotBlank()) {
            "请先填入 GitHub OAuth App 的 Client ID（或使用下方 PAT 令牌直接登录）"
        }
        if (clientId != defaultClientId) {
            tokenStore.saveCustomClientId(clientId)
        }
        val resp = authService.requestDeviceCode(clientId = clientId)
        DeviceCodeSession(
            clientId = clientId,
            deviceCode = resp.deviceCode,
            userCode = resp.userCode,
            verificationUri = resp.verificationUri,
            intervalSeconds = resp.interval.coerceAtLeast(5),
            expiresAtMillis = System.currentTimeMillis() + resp.expiresIn * 1000L
        )
    }

    suspend fun pollDeviceAuthorization(session: DeviceCodeSession): Result<GitHubUser> = runCatching {
        var intervalSec = session.intervalSeconds
        while (System.currentTimeMillis() < session.expiresAtMillis) {
            delay(intervalSec * 1000L)
            val resp = authService.pollAccessToken(
                clientId = session.clientId,
                deviceCode = session.deviceCode
            )
            if (!resp.accessToken.isNullOrBlank()) {
                return@runCatching loginWithPersonalToken(resp.accessToken).getOrThrow()
            }
            when (resp.error) {
                "authorization_pending" -> continue
                "slow_down" -> {
                    intervalSec = (resp.interval ?: (intervalSec + 5)).coerceAtLeast(intervalSec + 5)
                }
                "expired_token" -> throw IOException("授权码已过期，请重新获取")
                "access_denied" -> throw IOException("你取消了 GitHub 授权")
                else -> throw IOException(resp.errorDescription ?: resp.error ?: "授权失败")
            }
        }
        throw IOException("授权超时，请重新发起登录")
    }

    suspend fun logout() {
        tokenStore.clearToken()
        _authState.value = AuthState.LoggedOut
    }

    private fun GitHubUserDto.toModel(): GitHubUser = GitHubUser(
        login = login,
        name = name?.takeIf { it.isNotBlank() } ?: login,
        avatarUrl = avatarUrl,
        bio = bio.orEmpty(),
        followers = followers,
        following = following,
        publicRepos = publicRepos,
        htmlUrl = htmlUrl
    )
}
