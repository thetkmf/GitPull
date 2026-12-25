package com.gitpulse.app.feature.trending

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.gitpulse.app.core.preferences.AppThemeMode
import com.gitpulse.app.core.preferences.TrendingViewMode
import com.gitpulse.app.core.ui.AppLayoutType
import com.gitpulse.app.core.ui.RepoSkeletonList
import com.gitpulse.app.data.model.TrendingLanguage
import com.gitpulse.app.data.model.TrendingRepo
import com.gitpulse.app.data.model.TrendingSince
import com.gitpulse.app.data.repository.AiRepoSummary
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale

private val StarGold = Color(0xFFE3B341)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendingScreen(
    layoutType: AppLayoutType,
    themeMode: AppThemeMode,
    onCycleThemeMode: () -> Unit,
    onOpenRepo: (owner: String, repo: String) -> Unit,
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenReadme: (owner: String, repo: String) -> Unit = onOpenRepo,
    viewModel: TrendingViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val horizontalPadding = if (layoutType == AppLayoutType.COMPACT) 16.dp else 24.dp
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val message = state.snackbarMessage ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = if (state.promptLogin) "去登录" else null,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed && state.promptLogin) {
            onNavigateToLogin()
        }
        viewModel.consumeSnackbar()
    }

    val isImmersive = state.viewMode == TrendingViewMode.IMMERSIVE_PAGER && state.repos.isNotEmpty()

    Box(modifier = modifier.fillMaxSize()) {
        if (isImmersive) {
            // 沉浸刷屏：隐藏顶栏与筛选栏，整屏一页，上下滑切换（TikTok 式）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surface,
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
            ) {
                ImmersiveTrendingPager(
                    state = state,
                    initialPage = viewModel.pagerIndex,
                    onPageChanged = viewModel::onPagerPageChanged,
                    onRequestSummary = viewModel::ensureAiSummary,
                    onToggleStar = viewModel::toggleStar,
                    onOpenRepo = onOpenRepo,
                    onOpenReadme = onOpenReadme,
                    onCopyClone = { repo ->
                        copyCloneUrl(context, "https://github.com/${repo.fullName}.git")
                        viewModel.showMessage("已复制 git clone 命令")
                    },
                    onGoConfigureAi = onNavigateToLogin,
                    onLoadMore = viewModel::loadMore,
                    modifier = Modifier.fillMaxSize()
                )

                // 顶部悬浮控制按钮
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(end = 8.dp, top = 4.dp)
                ) {
                    ImmersiveOverlayButton(
                        icon = Icons.Outlined.ViewAgenda,
                        contentDescription = "切换为卡片列表模式",
                        onClick = { viewModel.toggleViewMode() }
                    )
                    ImmersiveOverlayButton(
                        icon = when (themeMode) {
                            AppThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                            AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                            AppThemeMode.DARK -> Icons.Outlined.DarkMode
                        },
                        contentDescription = "切换主题：${themeMode.label}",
                        onClick = onCycleThemeMode
                    )
                    ImmersiveOverlayButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "刷新",
                        onClick = { viewModel.refresh() }
                    )
                }
            }
        } else {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!layoutType.useNavigationRail) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = "GitPull 热点",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleViewMode() }) {
                        Icon(
                            imageVector = if (state.viewMode == TrendingViewMode.CARDS) {
                                Icons.Outlined.ViewCarousel
                            } else {
                                Icons.Outlined.ViewAgenda
                            },
                            contentDescription = if (state.viewMode == TrendingViewMode.CARDS) {
                                "切换为沉浸刷屏模式"
                            } else {
                                "切换为卡片列表模式"
                            }
                        )
                    }
                    IconButton(onClick = onCycleThemeMode) {
                        Icon(
                            imageVector = when (themeMode) {
                                AppThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                                AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                                AppThemeMode.DARK -> Icons.Outlined.DarkMode
                            },
                            contentDescription = "切换主题：${themeMode.label}"
                        )
                    }
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "刷新"
                        )
                    }
                }
            )

            // Responsive filter header
            if (layoutType == AppLayoutType.EXPANDED) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding)
                ) {
                    SinceSegmentedBar(
                        selected = state.since,
                        onSelect = viewModel::selectSince,
                        modifier = Modifier.width(300.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    LanguageFilterRow(
                        selected = state.language,
                        onSelect = viewModel::selectLanguage,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                SinceSegmentedBar(
                    selected = state.since,
                    onSelect = viewModel::selectSince,
                    modifier = Modifier
                        .padding(horizontal = horizontalPadding)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LanguageFilterRow(
                    selected = state.language,
                    onSelect = viewModel::selectLanguage,
                    contentPadding = PaddingValues(horizontal = horizontalPadding)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            when {
                state.repos.isEmpty() && state.isRefreshing -> {
                    RepoSkeletonList(layoutType = layoutType)
                }

                state.repos.isEmpty() && state.errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = state.errorMessage ?: "加载失败",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { viewModel.refresh() }) {
                                Text("重试")
                            }
                        }
                    }
                }

                else -> {
                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing && state.repos.isNotEmpty(),
                        onRefresh = { viewModel.refresh() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (layoutType.gridColumns > 1) {
                            LazyVerticalStaggeredGrid(
                                columns = StaggeredGridCells.Fixed(layoutType.gridColumns),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = horizontalPadding,
                                    end = horizontalPadding,
                                    top = 12.dp,
                                    bottom = 24.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalItemSpacing = 14.dp
                            ) {
                                if (state.errorMessage != null) {
                                    item(
                                        key = "error_banner",
                                        span = StaggeredGridItemSpan.FullLine
                                    ) {
                                        OfflineErrorBanner(message = state.errorMessage!!)
                                    }
                                }
                                items(items = state.repos, key = { it.fullName }) { repo ->
                                    val key = repo.fullName.lowercase()
                                    TrendingRepoCard(
                                        repo = repo,
                                        sinceLabel = state.since.label,
                                        isStarred = key in state.starredFullNames,
                                        isRead = key in state.readFullNames,
                                        onToggleStar = { viewModel.toggleStar(repo) },
                                        onClick = { onOpenRepo(repo.owner, repo.name) }
                                    )
                                }
                                if (state.hasMore) {
                                    item(
                                        key = "load_more_footer",
                                        span = StaggeredGridItemSpan.FullLine
                                    ) {
                                        LoadMoreFooter(onLoadMore = viewModel::loadMore)
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = horizontalPadding,
                                    end = horizontalPadding,
                                    top = 8.dp,
                                    bottom = 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (state.errorMessage != null) {
                                    item(key = "error_banner") {
                                        OfflineErrorBanner(message = state.errorMessage!!)
                                    }
                                }
                                items(items = state.repos, key = { it.fullName }) { repo ->
                                    val key = repo.fullName.lowercase()
                                    TrendingRepoCard(
                                        repo = repo,
                                        sinceLabel = state.since.label,
                                        isStarred = key in state.starredFullNames,
                                        isRead = key in state.readFullNames,
                                        onToggleStar = { viewModel.toggleStar(repo) },
                                        onClick = { onOpenRepo(repo.owner, repo.name) }
                                    )
                                }
                                if (state.hasMore) {
                                    item(key = "load_more_footer") {
                                        LoadMoreFooter(onLoadMore = viewModel::loadMore)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

private const val PREFETCH_DISTANCE = 2

@Composable
private fun ImmersiveTrendingPager(
    state: TrendingUiState,
    initialPage: Int,
    onPageChanged: (Int) -> Unit,
    onRequestSummary: (TrendingRepo, Boolean) -> Unit,
    onToggleStar: (TrendingRepo) -> Unit,
    onOpenRepo: (owner: String, repo: String) -> Unit,
    onOpenReadme: (owner: String, repo: String) -> Unit,
    onCopyClone: (TrendingRepo) -> Unit,
    onGoConfigureAi: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 从 ViewModel 恢复上次停留的页码：进详情返回、切换卡片模式或 Tab 后不会回到第 1 条
    val restoredPage = initialPage.coerceIn(0, (state.repos.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(
        initialPage = restoredPage,
        pageCount = { state.repos.size }
    )

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page -> onPageChanged(page) }
    }

    // 距离已加载内容末尾还有 2 页时提前加载下一批（每批 5 条），等用户滑到新页面时已经就绪
    LaunchedEffect(pagerState, state.repos.size, state.hasMore) {
        if (!state.hasMore) return@LaunchedEffect
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page >= state.repos.size - PREFETCH_DISTANCE) {
                    onLoadMore()
                }
            }
    }

    VerticalPager(
        state = pagerState,
        modifier = modifier,
        beyondViewportPageCount = 1,
        key = { page -> state.repos.getOrNull(page)?.fullName ?: page }
    ) { page ->
        val repo = state.repos.getOrNull(page) ?: return@VerticalPager
        val key = repo.fullName.lowercase()
        ImmersiveRepoPage(
            repo = repo,
            totalCount = state.totalCount,
            since = state.since,
            sinceLabel = state.since.label,
            snapshots = state.starSnapshots[key].orEmpty(),
            isStarred = key in state.starredFullNames,
            isLastPage = page == state.repos.lastIndex,
            hasMore = state.hasMore,
            aiConfigured = state.aiConfigConfigured,
            summary = state.aiSummaries[key],
            isSummarizing = key in state.summarizingRepos,
            aiError = state.aiErrors[key],
            onRequestSummary = { forceRefresh -> onRequestSummary(repo, forceRefresh) },
            onToggleStar = { onToggleStar(repo) },
            onOpenRepo = { onOpenRepo(repo.owner, repo.name) },
            onOpenReadme = { onOpenReadme(repo.owner, repo.name) },
            onCopyClone = { onCopyClone(repo) },
            onGoConfigureAi = onGoConfigureAi
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImmersiveRepoPage(
    repo: TrendingRepo,
    totalCount: Int,
    since: TrendingSince,
    sinceLabel: String,
    snapshots: List<StarSnapshot>,
    isStarred: Boolean,
    isLastPage: Boolean,
    hasMore: Boolean,
    aiConfigured: Boolean,
    summary: AiRepoSummary?,
    isSummarizing: Boolean,
    aiError: String?,
    onRequestSummary: (Boolean) -> Unit,
    onToggleStar: () -> Unit,
    onOpenRepo: () -> Unit,
    onOpenReadme: () -> Unit,
    onCopyClone: () -> Unit,
    onGoConfigureAi: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    // 点击 AI 翻译后（生成中 / 已有结果 / 失败重试）AI 区域自动撑满剩余卡片；可收起回趋势图
    var aiCollapsed by rememberSaveable(repo.fullName) { mutableStateOf(false) }
    val hasAiContent = summary != null || isSummarizing || aiError != null
    val showAiPanel = hasAiContent && !aiCollapsed

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 20.dp, end = 16.dp, top = 6.dp, bottom = 18.dp)
        ) {
            // 顶部：排名 + 周期增长
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = colorScheme.primary,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "#${repo.rank} / ${totalCount.coerceAtLeast(repo.rank)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                if (repo.starsInPeriod > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "+${formatCount(repo.starsInPeriod)} $sinceLabel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 作者与仓库名
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = repo.avatarUrl,
                    contentDescription = repo.owner,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surfaceVariant)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = repo.owner,
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = repo.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (!repo.language.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(parseLanguageColor(repo.languageColorHex))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = repo.language ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                        tint = colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${formatCount(repo.totalStars)} Stars",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                if (repo.forks > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.CallSplit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${formatCount(repo.forks)} Forks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (repo.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = repo.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 剩余卡片空间：未使用 AI 时展示近一周上升趋势折线图；AI 生成后自动占满
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (showAiPanel) {
                    AiSummaryPanel(
                        summary = summary,
                        isLoading = isSummarizing,
                        errorMessage = aiError,
                        onRegenerate = { onRequestSummary(true) },
                        onRetry = { onRequestSummary(summary != null) },
                        onCollapse = if (summary != null) ({ aiCollapsed = true }) else null,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        AiCtaBar(
                            isConfigured = aiConfigured,
                            hasCachedSummary = summary != null,
                            onGenerate = { onRequestSummary(false) },
                            onExpandCached = { aiCollapsed = false },
                            onGoConfigure = onGoConfigureAi
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        WeeklyStarTrendCard(
                            repo = repo,
                            since = since,
                            snapshots = snapshots,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = when {
                    !isLastPage -> "上滑看下一个 ↑"
                    hasMore -> "正在加载更多…"
                    else -> "已到最后一条"
                },
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant
            )
        }

        // 右侧操作栏（TikTok 式）
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 40.dp)
        ) {
            RailActionButton(
                icon = if (isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                label = if (isStarred) "已 Star" else "Star",
                contentDescription = if (isStarred) "取消 Star" else "Star 仓库",
                tint = if (isStarred) StarGold else colorScheme.onSurface,
                onClick = onToggleStar
            )
            RailActionButton(
                icon = Icons.Outlined.Description,
                label = "README",
                contentDescription = "查看完整 README",
                onClick = onOpenReadme
            )
            RailActionButton(
                icon = Icons.Outlined.ContentCopy,
                label = "Clone",
                contentDescription = "复制 git clone 命令",
                onClick = onCopyClone
            )
        }
    }
}

@Composable
private fun RailActionButton(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp
        ) {
            IconButton(onClick = onClick, modifier = Modifier.size(52.dp)) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ImmersiveOverlayButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AiSummaryPanel(
    summary: AiRepoSummary?,
    isLoading: Boolean,
    errorMessage: String?,
    onRegenerate: () -> Unit,
    onRetry: () -> Unit,
    onCollapse: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        color = colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "AI 翻译与速览",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                when {
                    isLoading -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )

                    summary != null -> {
                        TextButton(onClick = onRegenerate) {
                            Text("重新生成")
                        }
                        if (onCollapse != null) {
                            IconButton(
                                onClick = onCollapse,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "收起 AI 结果",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "AI 正在阅读 README 并生成中文速览…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                summary != null -> {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = summary.translatedDescription,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    // 右侧操作栏悬浮在卡片之上，正文区预留出右下方避让空间，保证文字不被按钮遮挡
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(end = 36.dp)
                    ) {
                        Surface(
                            color = colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "核心看点",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = summary.summaryPoints,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                    lineHeight = 22.sp,
                                    maxLines = 14,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "由 ${summary.modelName} 生成 · 已本地缓存",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                errorMessage != null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.error,
                                textAlign = TextAlign.Center,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            FilledTonalButton(onClick = onRetry) {
                                Text("重试生成")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiCtaBar(
    isConfigured: Boolean,
    hasCachedSummary: Boolean,
    onGenerate: () -> Unit,
    onExpandCached: () -> Unit,
    onGoConfigure: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    when {
        !isConfigured -> {
            Surface(
                color = colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI 翻译与速览",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "配置大模型 API Key 后可用",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = onGoConfigure) {
                        Text("去配置")
                    }
                }
            }
        }

        hasCachedSummary -> {
            FilledTonalButton(
                onClick = onExpandCached,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("查看 AI 翻译与速览")
            }
        }

        else -> {
            FilledTonalButton(
                onClick = onGenerate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("生成 AI 翻译与速览")
            }
        }
    }
}

@Composable
private fun WeeklyStarTrendCard(
    repo: TrendingRepo,
    since: TrendingSince,
    snapshots: List<StarSnapshot>,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val trend = remember(repo.fullName, repo.totalStars, repo.starsInPeriod, since, snapshots) {
        buildWeeklyStarTrend(repo, since, snapshots = snapshots)
    }
    Surface(
        color = colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "近 7 天 Star 上升趋势",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = trend.sourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trend.weeklyGain > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "+${formatCount(trend.weeklyGain)} 近7天",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(end = 40.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(46.dp)
                        .padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatCount(trend.endStars),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatCount(trend.startStars),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
                StarTrendChart(
                    trend = trend,
                    lineColor = colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 46.dp, end = 40.dp)
            ) {
                trend.points.forEach { point ->
                    Text(
                        text = point.dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = if (point.isToday) {
                            colorScheme.primary
                        } else {
                            colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        },
                        fontWeight = if (point.isToday) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StarTrendChart(
    trend: WeeklyStarTrend,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val fillBrush = remember(lineColor) {
        Brush.verticalGradient(
            colors = listOf(
                lineColor.copy(alpha = 0.34f),
                lineColor.copy(alpha = 0.02f)
            )
        )
    }
    Canvas(modifier = modifier.padding(vertical = 6.dp)) {
        val points = trend.points
        val count = points.size
        if (count < 2) return@Canvas

        val chartWidth = size.width
        val chartHeight = size.height
        val minValue = points.minOf { it.cumulativeStars }.toFloat()
        val maxValue = points.maxOf { it.cumulativeStars }.toFloat()
        val isFlat = maxValue == minValue
        val range = (maxValue - minValue).takeIf { it > 0f } ?: 1f
        val extra = range * 0.18f
        val low = if (isFlat) minValue - 1f else minValue - extra
        val high = if (isFlat) maxValue + 1f else maxValue + extra
        val span = (high - low).takeIf { it > 0f } ?: 1f

        val gridColor = lineColor.copy(alpha = 0.12f)
        for (i in 0..2) {
            val y = chartHeight * i / 2f
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(chartWidth, y),
                strokeWidth = 1.5f
            )
        }

        val cellWidth = chartWidth / count
        val coords = points.mapIndexed { index, point ->
            val x = cellWidth * (index + 0.5f)
            val y = chartHeight - ((point.cumulativeStars - low) / span) * chartHeight
            Offset(x, y.coerceIn(2f, chartHeight - 2f))
        }

        // 平滑曲线：用相邻点中点作为贝塞尔控制点
        val linePath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                val prev = coords[i - 1]
                val cur = coords[i]
                val midX = (prev.x + cur.x) / 2f
                cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, chartHeight)
            lineTo(coords.first().x, chartHeight)
            close()
        }
        drawPath(path = fillPath, brush = fillBrush)
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        coords.forEachIndexed { index, offset ->
            if (index == coords.lastIndex) {
                drawCircle(
                    color = lineColor.copy(alpha = 0.22f),
                    radius = 8.dp.toPx(),
                    center = offset
                )
                drawCircle(
                    color = lineColor,
                    radius = 4.dp.toPx(),
                    center = offset
                )
            } else {
                drawCircle(
                    color = lineColor.copy(alpha = 0.85f),
                    radius = 2.5.dp.toPx(),
                    center = offset
                )
            }
        }
    }
}

@Composable
private fun LoadMoreFooter(onLoadMore: () -> Unit) {
    LaunchedEffect(Unit) {
        onLoadMore()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "正在加载更多…",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SinceSegmentedBar(
    selected: TrendingSince,
    onSelect: (TrendingSince) -> Unit,
    modifier: Modifier = Modifier
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        TrendingSince.entries.forEachIndexed { index, since ->
            SegmentedButton(
                selected = selected == since,
                onClick = { onSelect(since) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = TrendingSince.entries.size
                ),
                label = {
                    Text(
                        text = since.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}

@Composable
private fun LanguageFilterRow(
    selected: TrendingLanguage,
    onSelect: (TrendingLanguage) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(TrendingLanguage.entries) { language ->
            FilterChip(
                selected = selected == language,
                onClick = { onSelect(language) },
                label = {
                    Text(
                        text = language.displayName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}

@Composable
private fun OfflineErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "离线缓存模式：$message",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrendingRepoCard(
    repo: TrendingRepo,
    sinceLabel: String,
    isStarred: Boolean,
    isRead: Boolean,
    onToggleStar: () -> Unit,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .alpha(if (isRead) 0.65f else 1f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = if (repo.rank <= 3) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "#${repo.rank}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (repo.rank <= 3) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                AsyncImage(
                    model = repo.avatarUrl,
                    contentDescription = repo.owner,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Normal
                            )
                        ) {
                            append("${repo.owner} / ")
                        }
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        ) {
                            append(repo.name)
                        }
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = onToggleStar,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isStarred) "取消 Star" else "Star 仓库",
                        tint = if (isStarred) StarGold else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (repo.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = repo.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!repo.language.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(parseLanguageColor(repo.languageColorHex))
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = repo.language,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = formatCount(repo.totalStars),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (repo.forks > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.CallSplit,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = formatCount(repo.forks),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (repo.starsInPeriod > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "+${formatCount(repo.starsInPeriod)} $sinceLabel",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                if (isRead) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "已读",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun copyCloneUrl(context: Context, cloneUrl: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Git Clone", "git clone $cloneUrl"))
}

private fun parseLanguageColor(hex: String?): Color {
    if (hex.isNullOrBlank()) return Color(0xFF6E7781)
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(Color(0xFF6E7781))
}

private fun formatCount(value: Int): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
    value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000f)
    else -> value.toString()
}
