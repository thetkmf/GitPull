package com.gitpulse.app.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gitpulse.app.data.model.AuthState
import com.gitpulse.app.data.model.SearchRepoItem
import com.gitpulse.app.data.model.SearchSortOption
import com.gitpulse.app.data.repository.AuthRepository
import com.gitpulse.app.data.repository.SearchRepository
import com.gitpulse.app.data.repository.StarRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val sort: SearchSortOption = SearchSortOption.STARS,
    val totalCount: Int = 0,
    val items: List<SearchRepoItem> = emptyList(),
    val starredFullNames: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val promptLogin: Boolean = false
)

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
    private val authRepository: AuthRepository,
    private val starRepository: StarRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val sortFlow = MutableStateFlow(SearchSortOption.STARS)
    private val totalCountFlow = MutableStateFlow(0)
    private val itemsFlow = MutableStateFlow<List<SearchRepoItem>>(emptyList())
    private val isLoadingFlow = MutableStateFlow(false)
    private val isLoadingMoreFlow = MutableStateFlow(false)
    private val hasMoreFlow = MutableStateFlow(false)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val snackbarFlow = MutableStateFlow<String?>(null)
    private val promptLoginFlow = MutableStateFlow(false)

    private var currentPage = 1
    private var searchJob: Job? = null

    val uiState: StateFlow<SearchUiState> = combine(
        queryFlow,
        sortFlow,
        totalCountFlow,
        itemsFlow,
        starRepository.starredFullNames,
        isLoadingFlow,
        isLoadingMoreFlow,
        hasMoreFlow,
        errorFlow,
        snackbarFlow,
        promptLoginFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        SearchUiState(
            query = values[0] as String,
            sort = values[1] as SearchSortOption,
            totalCount = values[2] as Int,
            items = values[3] as List<SearchRepoItem>,
            starredFullNames = values[4] as Set<String>,
            isLoading = values[5] as Boolean,
            isLoadingMore = values[6] as Boolean,
            hasMore = values[7] as Boolean,
            errorMessage = values[8] as String?,
            snackbarMessage = values[9] as String?,
            promptLogin = values[10] as Boolean
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState()
    )

    init {
        viewModelScope.launch {
            combine(queryFlow, sortFlow) { q, s -> q.trim() to s }
                .debounce(450L)
                .distinctUntilChanged()
                .collect { (query, sort) ->
                    if (query.isBlank()) {
                        searchJob?.cancel()
                        itemsFlow.value = emptyList()
                        totalCountFlow.value = 0
                        hasMoreFlow.value = false
                        errorFlow.value = null
                        isLoadingFlow.value = false
                    } else {
                        executeSearch(query, sort)
                    }
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        queryFlow.value = newQuery
    }

    fun selectSort(sort: SearchSortOption) {
        sortFlow.value = sort
    }

    fun submitSearchNow() {
        val q = queryFlow.value.trim()
        if (q.isNotBlank()) {
            executeSearch(q, sortFlow.value)
        }
    }

    private fun executeSearch(query: String, sort: SearchSortOption) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            currentPage = 1
            isLoadingFlow.value = true
            errorFlow.value = null
            searchRepository.searchRepositories(query = query, sort = sort, page = 1)
                .onSuccess { result ->
                    totalCountFlow.value = result.totalCount
                    itemsFlow.value = result.items
                    hasMoreFlow.value = result.hasMore
                }
                .onFailure { e ->
                    errorFlow.value = e.localizedMessage ?: "搜索失败，请稍后重试"
                }
            isLoadingFlow.value = false
        }
    }

    fun loadMore() {
        if (isLoadingMoreFlow.value || !hasMoreFlow.value) return
        val q = queryFlow.value.trim()
        if (q.isBlank()) return
        viewModelScope.launch {
            isLoadingMoreFlow.value = true
            val nextPage = currentPage + 1
            searchRepository.searchRepositories(query = q, sort = sortFlow.value, page = nextPage)
                .onSuccess { result ->
                    currentPage = nextPage
                    val existingKeys = itemsFlow.value.map { it.fullName.lowercase() }.toHashSet()
                    itemsFlow.value = itemsFlow.value + result.items.filter { existingKeys.add(it.fullName.lowercase()) }
                    hasMoreFlow.value = result.hasMore
                }
                .onFailure { e ->
                    snackbarFlow.value = e.localizedMessage ?: "加载更多失败"
                }
            isLoadingMoreFlow.value = false
        }
    }

    fun toggleStar(item: SearchRepoItem) {
        if (authRepository.authState.value !is AuthState.LoggedIn) {
            promptLoginFlow.value = true
            snackbarFlow.value = "请先登录 GitHub 账号后再 Star"
            return
        }
        viewModelScope.launch {
            starRepository.toggleStar(item.owner, item.name)
                .onSuccess { nowStarred ->
                    promptLoginFlow.value = false
                    snackbarFlow.value = if (nowStarred) "已 Star ${item.fullName}" else "已取消 Star ${item.fullName}"
                }
                .onFailure { e ->
                    promptLoginFlow.value = false
                    snackbarFlow.value = e.localizedMessage ?: "操作失败"
                }
        }
    }

    fun consumeSnackbar() {
        snackbarFlow.value = null
        promptLoginFlow.value = false
    }
}
