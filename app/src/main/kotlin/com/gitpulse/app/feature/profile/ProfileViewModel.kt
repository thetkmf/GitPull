package com.gitpulse.app.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gitpulse.app.core.ai.AiConfig
import com.gitpulse.app.data.model.AuthState
import com.gitpulse.app.data.model.DeviceCodeSession
import com.gitpulse.app.data.model.StarredRepo
import com.gitpulse.app.data.repository.AiSummaryRepository
import com.gitpulse.app.data.repository.AuthRepository
import com.gitpulse.app.data.repository.StarRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val authState: AuthState = AuthState.Checking,
    val starredRepos: List<StarredRepo> = emptyList(),
    val isRefreshingStarred: Boolean = false,
    val isLoadingMoreStarred: Boolean = false,
    val canLoadMoreStarred: Boolean = false,
    val deviceSession: DeviceCodeSession? = null,
    val isSubmittingAuth: Boolean = false,
    val authError: String? = null,
    val statusMessage: String? = null,
    val initialClientId: String = "",
    val initialClientSecret: String = "",
    val pendingWebAuthUrl: String? = null,
    val aiConfig: AiConfig = AiConfig(),
    val isTestingAi: Boolean = false
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val starRepository: StarRepository,
    private val aiSummaryRepository: AiSummaryRepository
) : ViewModel() {

    private val isRefreshingStarred = MutableStateFlow(false)
    private val isLoadingMoreStarred = MutableStateFlow(false)
    private val deviceSession = MutableStateFlow<DeviceCodeSession?>(null)
    private val isSubmittingAuth = MutableStateFlow(false)
    private val authError = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val initialClientId = MutableStateFlow(authRepository.defaultClientId)
    private val initialClientSecret = MutableStateFlow(authRepository.defaultClientSecret)
    private val pendingWebAuthUrl = MutableStateFlow<String?>(null)
    private val isTestingAi = MutableStateFlow(false)

    private var pollingJob: Job? = null

    private val oauthAuxFlow = combine(
        initialClientId,
        initialClientSecret,
        pendingWebAuthUrl,
        aiSummaryRepository.configFlow,
        isTestingAi
    ) { cid, csec, url, aiCfg, testing ->
        OAuthAndAiBundle(cid, csec, url, aiCfg, testing)
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        authRepository.authState,
        starRepository.starredRepos,
        isRefreshingStarred,
        isLoadingMoreStarred,
        deviceSession,
        isSubmittingAuth,
        authError,
        statusMessage,
        oauthAuxFlow
    ) { values ->
        val auth = values[0] as AuthState
        @Suppress("UNCHECKED_CAST")
        val starred = values[1] as List<StarredRepo>
        val aux = values[8] as OAuthAndAiBundle
        ProfileUiState(
            authState = auth,
            starredRepos = starred,
            isRefreshingStarred = values[2] as Boolean,
            isLoadingMoreStarred = values[3] as Boolean,
            canLoadMoreStarred = starRepository.canLoadMore,
            deviceSession = values[4] as DeviceCodeSession?,
            isSubmittingAuth = values[5] as Boolean,
            authError = values[6] as String?,
            statusMessage = values[7] as String?,
            initialClientId = aux.clientId,
            initialClientSecret = aux.clientSecret,
            pendingWebAuthUrl = aux.webAuthUrl,
            aiConfig = aux.aiConfig,
            isTestingAi = aux.isTestingAi
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState()
    )

    init {
        viewModelScope.launch {
            val savedId = authRepository.savedCustomClientId.first()
            if (savedId.isNotBlank()) initialClientId.value = savedId
            val savedSecret = authRepository.savedCustomClientSecret.first()
            if (savedSecret.isNotBlank()) initialClientSecret.value = savedSecret
        }
        viewModelScope.launch {
            authRepository.callbackMessage.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    statusMessage.value = msg
                    authRepository.consumeCallbackMessage()
                }
            }
        }
        viewModelScope.launch {
            authRepository.restoreSession()
            if (authRepository.authState.value is AuthState.LoggedIn) {
                refreshStarred()
            }
        }
    }

    fun startWebOAuth(clientId: String, clientSecret: String) {
        viewModelScope.launch {
            authError.value = null
            authRepository.buildWebOAuthAuthorizeUrl(clientId, clientSecret)
                .onSuccess { url ->
                    pendingWebAuthUrl.value = url
                }
                .onFailure { e ->
                    authError.value = e.localizedMessage ?: "无法发起浏览器授权"
                }
        }
    }

    fun consumeWebAuthUrl() {
        pendingWebAuthUrl.value = null
    }

    fun startDeviceFlow(clientId: String) {
        pollingJob?.cancel()
        viewModelScope.launch {
            isSubmittingAuth.value = true
            authError.value = null
            statusMessage.value = null
            authRepository.requestDeviceCode(clientId)
                .onSuccess { session ->
                    deviceSession.value = session
                    isSubmittingAuth.value = false
                    beginPolling(session)
                }
                .onFailure { e ->
                    isSubmittingAuth.value = false
                    authError.value = e.localizedMessage ?: "获取授权码失败"
                }
        }
    }

    private fun beginPolling(session: DeviceCodeSession) {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            authRepository.pollDeviceAuthorization(session)
                .onSuccess {
                    deviceSession.value = null
                    authError.value = null
                    statusMessage.value = "GitHub 登录成功"
                    refreshStarred()
                }
                .onFailure { e ->
                    deviceSession.value = null
                    authError.value = e.localizedMessage ?: "授权失败"
                }
        }
    }

    fun cancelDeviceFlow() {
        pollingJob?.cancel()
        deviceSession.value = null
        authError.value = null
    }

    fun loginWithPat(token: String) {
        pollingJob?.cancel()
        deviceSession.value = null
        viewModelScope.launch {
            isSubmittingAuth.value = true
            authError.value = null
            statusMessage.value = null
            authRepository.loginWithPersonalToken(token)
                .onSuccess {
                    statusMessage.value = "GitHub 登录成功"
                    refreshStarred()
                }
                .onFailure { e ->
                    authError.value = e.localizedMessage ?: "Token 登录失败"
                }
            isSubmittingAuth.value = false
        }
    }

    fun saveAiConfig(config: AiConfig) {
        viewModelScope.launch {
            aiSummaryRepository.saveConfig(config)
            statusMessage.value = if (config.isConfigured) {
                "大模型配置已加密保存（${config.model}）"
            } else {
                "已保存（填入 API Key 后即可启用 AI 翻译与总结）"
            }
        }
    }

    fun testAiConnection(config: AiConfig) {
        viewModelScope.launch {
            isTestingAi.value = true
            aiSummaryRepository.saveConfig(config)
            aiSummaryRepository.testConnection(config)
                .onSuccess { reply ->
                    statusMessage.value = "大模型连接成功：$reply"
                }
                .onFailure { e ->
                    statusMessage.value = "连接失败：${e.localizedMessage ?: "请检查 Base URL / Model / Key"}"
                }
            isTestingAi.value = false
        }
    }

    fun logout() {
        pollingJob?.cancel()
        viewModelScope.launch {
            authRepository.logout()
            starRepository.clear()
            deviceSession.value = null
            authError.value = null
            statusMessage.value = "已退出登录"
        }
    }

    fun refreshStarred() {
        viewModelScope.launch {
            isRefreshingStarred.value = true
            starRepository.refreshStarred()
                .onFailure { e ->
                    statusMessage.value = e.localizedMessage ?: "同步 Star 列表失败"
                }
            isRefreshingStarred.value = false
        }
    }

    fun loadMoreStarred() {
        if (isLoadingMoreStarred.value || !starRepository.canLoadMore) return
        viewModelScope.launch {
            isLoadingMoreStarred.value = true
            starRepository.loadMoreStarred()
                .onFailure { e ->
                    statusMessage.value = e.localizedMessage ?: "加载更多失败"
                }
            isLoadingMoreStarred.value = false
        }
    }

    fun unstar(repo: StarredRepo) {
        viewModelScope.launch {
            starRepository.toggleStar(repo.owner, repo.name)
                .onSuccess {
                    statusMessage.value = "已取消 Star ${repo.fullName}"
                }
                .onFailure { e ->
                    statusMessage.value = e.localizedMessage ?: "取消 Star 失败"
                }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    private data class OAuthAndAiBundle(
        val clientId: String,
        val clientSecret: String,
        val webAuthUrl: String?,
        val aiConfig: AiConfig,
        val isTestingAi: Boolean
    )
}
