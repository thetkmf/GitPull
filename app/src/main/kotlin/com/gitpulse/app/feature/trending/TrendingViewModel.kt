package com.gitpulse.app.feature.trending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gitpulse.app.core.preferences.TrendingViewMode
import com.gitpulse.app.core.preferences.UserPreferencesStore
import com.gitpulse.app.data.model.AuthState
import com.gitpulse.app.data.model.TrendingLanguage
import com.gitpulse.app.data.model.TrendingRepo
import com.gitpulse.app.data.model.TrendingSince
import com.gitpulse.app.data.repository.AiRepoSummary
import com.gitpulse.app.data.repository.AiSummaryRepository
import com.gitpulse.app.data.repository.AuthRepository
import com.gitpulse.app.data.repository.ReadHistoryRepository
import com.gitpulse.app.data.repository.StarHistoryRepository
import com.gitpulse.app.data.repository.StarRepository
import com.gitpulse.app.data.repository.TrendingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class TrendingUiState(
    val since: TrendingSince = TrendingSince.DAILY,
    val language: TrendingLanguage = TrendingLanguage.ALL,
    val viewMode: TrendingViewMode = TrendingViewMode.CARDS,
    val repos: List<TrendingRepo> = emptyList(),
    val totalCount: Int = 0,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val starSnapshots: Map<String, List<StarSnapshot>> = emptyMap(),
    val starredFullNames: Set<String> = emptySet(),
    val readFullNames: Set<String> = emptySet(),
    val aiConfigConfigured: Boolean = false,
    val aiSummaries: Map<String, AiRepoSummary> = emptyMap(),
    val summarizingRepos: Set<String> = emptySet(),
    val aiErrors: Map<String, String> = emptyMap(),
    val isLoggedIn: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val promptLogin: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TrendingViewModel @Inject constructor(
    private val repository: TrendingRepository,
    private val authRepository: AuthRepository,
    private val starRepository: StarRepository,
    private val aiSummaryRepository: AiSummaryRepository,
    private val preferencesStore: UserPreferencesStore,
    readHistoryRepository: ReadHistoryRepository,
    starHistoryRepository: StarHistoryRepository
) : ViewModel() {

    private val selectedSince = MutableStateFlow(TrendingSince.DAILY)
    private val selectedLanguage = MutableStateFlow(TrendingLanguage.ALL)
    private val isRefreshing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val snackbarMessage = MutableStateFlow<String?>(null)
    private val promptLogin = MutableStateFlow(false)
    private val summarizingRepos = MutableStateFlow<Set<String>>(emptySet())
    private val aiErrors = MutableStateFlow<Map<String, String>>(emptyMap())
    private val visibleCount = MutableStateFlow(INITIAL_PAGE_SIZE)
    private val isLoadingMore = MutableStateFlow(false)

    /** 最近一次沉浸刷屏停留的页码；离开热点页（进详情/切 Tab/切卡片模式）后返回时恢复 */
    @Volatile
    var pagerIndex: Int = 0
        private set

    private val snapshotsFlow = starHistoryRepository
        .observeSnapshotsFrom(LocalDate.now().minusDays((TREND_DAYS - 1).toLong()))

    private val allReposFlow = combine(selectedSince, selectedLanguage) { since, lang ->
        since to lang
    }.flatMapLatest { (since, lang) ->
        repository.observeTrending(since, lang)
    }

    // 列表按 5 条一批渐进展示，避免一次性组合/绘制全部页面造成卡顿
    private val pagedReposFlow = combine(allReposFlow, visibleCount) { allRepos, count ->
        val visible = allRepos.take(count)
        PagedRepos(
            visible = visible,
            total = allRepos.size,
            hasMore = count < allRepos.size
        )
    }

    private val aiStateFlow = combine(
        aiSummaryRepository.configFlow.map { it.isConfigured },
        aiSummaryRepository.summariesMapFlow,
        summarizingRepos,
        aiErrors
    ) { configured, summaries, loadingSet, errors ->
        AiFeedBundle(configured, summaries, loadingSet, errors)
    }

    val uiState: StateFlow<TrendingUiState> = combine(
        selectedSince,
        selectedLanguage,
        preferencesStore.trendingViewModeFlow,
        pagedReposFlow,
        starRepository.starredFullNames,
        readHistoryRepository.readFullNames,
        aiStateFlow,
        authRepository.authState,
        isRefreshing,
        errorMessage,
        snackbarMessage,
        promptLogin,
        isLoadingMore,
        snapshotsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val ai = values[6] as AiFeedBundle
        @Suppress("UNCHECKED_CAST")
        val paged = values[3] as PagedRepos
        @Suppress("UNCHECKED_CAST")
        TrendingUiState(
            since = values[0] as TrendingSince,
            language = values[1] as TrendingLanguage,
            viewMode = values[2] as TrendingViewMode,
            repos = paged.visible,
            totalCount = paged.total,
            hasMore = paged.hasMore,
            isLoadingMore = values[12] as Boolean,
            starSnapshots = values[13] as Map<String, List<StarSnapshot>>,
            starredFullNames = values[4] as Set<String>,
            readFullNames = values[5] as Set<String>,
            aiConfigConfigured = ai.configured,
            aiSummaries = ai.summaries,
            summarizingRepos = ai.loadingSet,
            aiErrors = ai.errors,
            isLoggedIn = values[7] is AuthState.LoggedIn,
            isRefreshing = values[8] as Boolean,
            errorMessage = values[9] as String?,
            snackbarMessage = values[10] as String?,
            promptLogin = values[11] as Boolean
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrendingUiState(isRefreshing = true)
    )

    init {
        refresh()
    }

    fun selectSince(since: TrendingSince) {
        if (selectedSince.value == since) return
        selectedSince.value = since
        visibleCount.value = INITIAL_PAGE_SIZE
        pagerIndex = 0
        refresh()
    }

    fun selectLanguage(language: TrendingLanguage) {
        if (selectedLanguage.value == language) return
        selectedLanguage.value = language
        visibleCount.value = INITIAL_PAGE_SIZE
        pagerIndex = 0
        refresh()
    }

    fun onPagerPageChanged(index: Int) {
        if (index >= 0) pagerIndex = index
    }

    /**
     * 追加下一批（5 条）。列表数据已在本地缓存/一次拉取完成，这里只做渐进展示；
     * 轻微让出主线程，确保追加发生在滑动帧之外，避免合并重组造成掉帧。
     */
    fun loadMore() {
        if (!uiState.value.hasMore || isLoadingMore.value) return
        val total = uiState.value.totalCount
        viewModelScope.launch {
            isLoadingMore.value = true
            delay(LOAD_MORE_YIELD_MS)
            visibleCount.update { current -> (current + PAGE_SIZE).coerceAtMost(total) }
            isLoadingMore.value = false
        }
    }

    fun toggleViewMode() {
        val next = if (uiState.value.viewMode == TrendingViewMode.CARDS) {
            TrendingViewMode.IMMERSIVE_PAGER
        } else {
            TrendingViewMode.CARDS
        }
        viewModelScope.launch {
            preferencesStore.setTrendingViewMode(next)
        }
    }

    fun refresh() {
        val since = selectedSince.value
        val language = selectedLanguage.value
        viewModelScope.launch {
            isRefreshing.value = true
            errorMessage.value = null
            repository.refreshTrending(since, language)
                .onFailure { throwable ->
                    errorMessage.value = throwable.localizedMessage ?: "加载失败，请检查网络连接"
                }
            isRefreshing.value = false
        }
    }

    fun ensureAiSummary(repo: TrendingRepo, forceRefresh: Boolean = false) {
        val key = repo.fullName.lowercase()
        if (!uiState.value.aiConfigConfigured) return
        if (!forceRefresh && key in uiState.value.aiSummaries) return
        if (key in summarizingRepos.value) return

        viewModelScope.launch {
            summarizingRepos.update { it + key }
            aiErrors.update { it - key }
            aiSummaryRepository.summarizeTrendingRepo(repo, forceRefresh = forceRefresh)
                .onFailure { e ->
                    aiErrors.update { it + (key to (e.localizedMessage ?: "AI 汇总失败")) }
                }
            summarizingRepos.update { it - key }
        }
    }

    fun toggleStar(repo: TrendingRepo) {
        if (authRepository.authState.value !is AuthState.LoggedIn) {
            promptLogin.value = true
            snackbarMessage.value = "请先登录 GitHub 账号后再 Star"
            return
        }
        viewModelScope.launch {
            starRepository.toggleStar(repo.owner, repo.name)
                .onSuccess { nowStarred ->
                    promptLogin.value = false
                    snackbarMessage.value = if (nowStarred) {
                        "已 Star ${repo.fullName}"
                    } else {
                        "已取消 Star ${repo.fullName}"
                    }
                }
                .onFailure { e ->
                    promptLogin.value = false
                    snackbarMessage.value = e.localizedMessage ?: "操作失败"
                }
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

    private data class AiFeedBundle(
        val configured: Boolean,
        val summaries: Map<String, AiRepoSummary>,
        val loadingSet: Set<String>,
        val errors: Map<String, String>
    )

    private data class PagedRepos(
        val visible: List<TrendingRepo>,
        val total: Int,
        val hasMore: Boolean
    )

    companion object {
        const val INITIAL_PAGE_SIZE = 5
        private const val PAGE_SIZE = 5
        private const val LOAD_MORE_YIELD_MS = 120L
    }
}
