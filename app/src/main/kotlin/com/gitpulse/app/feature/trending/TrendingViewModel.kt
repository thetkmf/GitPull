package com.gitpulse.app.feature.trending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gitpulse.app.data.model.AuthState
import com.gitpulse.app.data.model.TrendingLanguage
import com.gitpulse.app.data.model.TrendingRepo
import com.gitpulse.app.data.model.TrendingSince
import com.gitpulse.app.data.repository.AuthRepository
import com.gitpulse.app.data.repository.ReadHistoryRepository
import com.gitpulse.app.data.repository.StarRepository
import com.gitpulse.app.data.repository.TrendingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrendingUiState(
    val since: TrendingSince = TrendingSince.DAILY,
    val language: TrendingLanguage = TrendingLanguage.ALL,
    val repos: List<TrendingRepo> = emptyList(),
    val starredFullNames: Set<String> = emptySet(),
    val readFullNames: Set<String> = emptySet(),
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
    readHistoryRepository: ReadHistoryRepository
) : ViewModel() {

    private val selectedSince = MutableStateFlow(TrendingSince.DAILY)
    private val selectedLanguage = MutableStateFlow(TrendingLanguage.ALL)
    private val isRefreshing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val snackbarMessage = MutableStateFlow<String?>(null)
    private val promptLogin = MutableStateFlow(false)

    private val reposFlow = combine(selectedSince, selectedLanguage) { since, lang ->
        since to lang
    }.flatMapLatest { (since, lang) ->
        repository.observeTrending(since, lang)
    }

    val uiState: StateFlow<TrendingUiState> = combine(
        selectedSince,
        selectedLanguage,
        reposFlow,
        starRepository.starredFullNames,
        readHistoryRepository.readFullNames,
        authRepository.authState,
        isRefreshing,
        errorMessage,
        snackbarMessage,
        promptLogin
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        TrendingUiState(
            since = values[0] as TrendingSince,
            language = values[1] as TrendingLanguage,
            repos = values[2] as List<TrendingRepo>,
            starredFullNames = values[3] as Set<String>,
            readFullNames = values[4] as Set<String>,
            isLoggedIn = values[5] is AuthState.LoggedIn,
            isRefreshing = values[6] as Boolean,
            errorMessage = values[7] as String?,
            snackbarMessage = values[8] as String?,
            promptLogin = values[9] as Boolean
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
        refresh()
    }

    fun selectLanguage(language: TrendingLanguage) {
        if (selectedLanguage.value == language) return
        selectedLanguage.value = language
        refresh()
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

    fun consumeSnackbar() {
        snackbarMessage.value = null
        promptLogin.value = false
    }
}
