package com.gitpulse.app.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gitpulse.app.data.model.AuthState
import com.gitpulse.app.data.model.RepoDetail
import com.gitpulse.app.data.repository.AiRepoSummary
import com.gitpulse.app.data.repository.AiSummaryRepository
import com.gitpulse.app.data.repository.AuthRepository
import com.gitpulse.app.data.repository.ReadHistoryRepository
import com.gitpulse.app.data.repository.RepoDetailRepository
import com.gitpulse.app.data.repository.StarRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RepoDetailUiState(
    val owner: String = "",
    val repo: String = "",
    val detail: RepoDetail? = null,
    val readmeHtml: String? = null,
    val isStarred: Boolean = false,
    val aiConfigured: Boolean = false,
    val aiSummary: AiRepoSummary? = null,
    val isSummarizing: Boolean = false,
    val aiError: String? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val promptLogin: Boolean = false
)

@HiltViewModel
class RepoDetailViewModel @Inject constructor(
    private val detailRepository: RepoDetailRepository,
    private val authRepository: AuthRepository,
    private val starRepository: StarRepository,
    private val readHistoryRepository: ReadHistoryRepository,
    private val aiSummaryRepository: AiSummaryRepository
) : ViewModel() {

    private val currentTarget = MutableStateFlow<Pair<String, String>?>(null)
    private val detail = MutableStateFlow<RepoDetail?>(null)
    private val readmeHtml = MutableStateFlow<String?>(null)
    private val isLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val snackbarMessage = MutableStateFlow<String?>(null)
    private val promptLogin = MutableStateFlow(false)
    private val isSummarizing = MutableStateFlow(false)
    private val aiError = MutableStateFlow<String?>(null)
    private var fetchJob: Job? = null

    private val aiAuxFlow = combine(
        aiSummaryRepository.configFlow.map { it.isConfigured },
        aiSummaryRepository.summariesMapFlow,
        isSummarizing,
        aiError
    ) { cfg, map, loading, err ->
        DetailAiBundle(cfg, map, loading, err)
    }

    val uiState: StateFlow<RepoDetailUiState> = combine(
        currentTarget,
        detail,
        readmeHtml,
        starRepository.starredFullNames,
        aiAuxFlow,
        isLoading,
        errorMessage,
        snackbarMessage,
        promptLogin
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val target = values[0] as Pair<String, String>?
        val owner = target?.first.orEmpty()
        val repo = target?.second.orEmpty()
        @Suppress("UNCHECKED_CAST")
        val starredSet = values[3] as Set<String>
        val ai = values[4] as DetailAiBundle
        val fullKey = "$owner/$repo".lowercase()
        RepoDetailUiState(
            owner = owner,
            repo = repo,
            detail = values[1] as RepoDetail?,
            readmeHtml = values[2] as String?,
            isStarred = fullKey in starredSet,
            aiConfigured = ai.configured,
            aiSummary = ai.summaries[fullKey],
            isSummarizing = ai.isLoading,
            aiError = ai.error,
            isLoading = values[5] as Boolean,
            errorMessage = values[6] as String?,
            snackbarMessage = values[7] as String?,
            promptLogin = values[8] as Boolean
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RepoDetailUiState()
    )

    fun load(owner: String, repo: String) {
        val target = owner to repo
        viewModelScope.launch {
            readHistoryRepository.markAsRead(owner, repo)
        }
        if (currentTarget.value == target && (detail.value != null || fetchJob?.isActive == true)) return
        currentTarget.value = target
        fetch(owner, repo)
    }

    fun retry() {
        val (owner, repo) = currentTarget.value ?: return
        fetch(owner, repo)
    }

    /**
     * 缓存优先：先展示本地最近一次成功获取的详情/README，再在后台联网刷新并覆盖。
     * 没有缓存时等价于原来的整页加载；联网失败但有缓存时保留缓存内容并提示。
     */
    private fun fetch(owner: String, repo: String) {
        fetchJob?.cancel()
        val target = owner to repo
        fetchJob = viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null
            val cached = detailRepository.getCached(owner, repo)
            if (!isActive) return@launch
            if (cached != null) {
                detail.value = cached.detail
                readmeHtml.value = cached.readmeHtml
            } else {
                detail.value = null
                readmeHtml.value = null
            }
            detailRepository.fetchRepoDetailAndReadme(owner, repo)
                .onSuccess { bundle ->
                    if (isActive && currentTarget.value == target) {
                        detail.value = bundle.detail
                        readmeHtml.value = bundle.readmeHtml
                    }
                }
                .onFailure { e ->
                    if (isActive && currentTarget.value == target) {
                        if (detail.value == null) {
                            errorMessage.value = e.localizedMessage ?: "加载仓库详情失败"
                        } else {
                            snackbarMessage.value = "网络不可用，已显示本地缓存"
                        }
                    }
                }
            if (isActive && currentTarget.value == target) {
                isLoading.value = false
            }
        }
    }

    fun toggleStar() {
        val (owner, repo) = currentTarget.value ?: return
        if (authRepository.authState.value !is AuthState.LoggedIn) {
            promptLogin.value = true
            snackbarMessage.value = "请先登录 GitHub 账号后再 Star"
            return
        }
        viewModelScope.launch {
            starRepository.toggleStar(owner, repo)
                .onSuccess { nowStarred ->
                    promptLogin.value = false
                    snackbarMessage.value = if (nowStarred) {
                        "已 Star $owner/$repo"
                    } else {
                        "已取消 Star $owner/$repo"
                    }
                }
                .onFailure { e ->
                    promptLogin.value = false
                    snackbarMessage.value = e.localizedMessage ?: "操作失败"
                }
        }
    }

    fun summarizeReadme(forceRefresh: Boolean = false) {
        val currentDetail = detail.value ?: return
        if (isSummarizing.value) return
        viewModelScope.launch {
            isSummarizing.value = true
            aiError.value = null
            aiSummaryRepository.summarizeDetailReadme(
                owner = currentDetail.owner,
                repo = currentDetail.name,
                language = currentDetail.language,
                description = currentDetail.description,
                readmeHtml = readmeHtml.value,
                forceRefresh = forceRefresh
            ).onFailure { e ->
                aiError.value = e.localizedMessage ?: "AI 汇总失败"
            }
            isSummarizing.value = false
        }
    }

    fun showMessage(msg: String) {
        promptLogin.value = false
        snackbarMessage.value = msg
    }

    fun consumeSnackbar() {
        snackbarMessage.value = null
        promptLogin.value = false
    }

    private data class DetailAiBundle(
        val configured: Boolean,
        val summaries: Map<String, AiRepoSummary>,
        val isLoading: Boolean,
        val error: String?
    )
}
