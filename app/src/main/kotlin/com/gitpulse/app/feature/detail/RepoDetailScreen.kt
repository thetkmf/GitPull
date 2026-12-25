package com.gitpulse.app.feature.detail

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.gitpulse.app.core.ui.AppLayoutType
import com.gitpulse.app.core.ui.BrowserLauncher
import com.gitpulse.app.data.model.RepoDetail
import com.gitpulse.app.data.repository.AiRepoSummary
import java.util.Locale

private val DetailStarGold = Color(0xFFE3B341)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoDetailScreen(
    owner: String,
    repo: String,
    layoutType: AppLayoutType,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    collapseMetadataOnOpen: Boolean = false,
    viewModel: RepoDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = isDarkTheme

    LaunchedEffect(owner, repo) {
        viewModel.load(owner, repo)
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = if (state.promptLogin) "去登录" else null,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed && state.promptLogin) {
            onNavigateToLogin()
        }
        viewModel.consumeSnackbar()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Text(
                        text = "$owner/$repo",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleStar() }) {
                        Icon(
                            imageVector = if (state.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (state.isStarred) "取消 Star" else "Star 仓库",
                            tint = if (state.isStarred) DetailStarGold else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    state.detail?.let { detail ->
                        IconButton(
                            onClick = {
                                copyCloneCommand(context, detail.cloneUrl)
                                viewModel.showMessage("已复制 git clone 命令")
                            }
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "复制 Clone 命令")
                        }
                        IconButton(onClick = { BrowserLauncher.openUrl(context, detail.htmlUrl) }) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = "在浏览器打开")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            // 有本地缓存时直接展示内容，后台刷新期间不再整页 loading
            state.isLoading && state.detail == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "正在加载仓库详情与 README...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            state.errorMessage != null && state.detail == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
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
                        Button(onClick = { viewModel.retry() }) {
                            Text("重试")
                        }
                    }
                }
            }

            state.detail != null -> {
                val detail = state.detail!!
                if (layoutType == AppLayoutType.EXPANDED) {
                    // Tablet two-pane: left metadata sidebar + right full-height README
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Column(
                            modifier = Modifier
                                .width(360.dp)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp)
                        ) {
                            RepoMetadataCard(
                                detail = detail,
                                isStarred = state.isStarred,
                                onToggleStar = viewModel::toggleStar,
                                onCopyClone = {
                                    copyCloneCommand(context, detail.cloneUrl)
                                    viewModel.showMessage("已复制 git clone 命令")
                                },
                                onOpenHomepage = { url -> BrowserLauncher.openUrl(context, url) }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            DetailAiSummaryCard(
                                aiConfigured = state.aiConfigured,
                                summary = state.aiSummary,
                                isSummarizing = state.isSummarizing,
                                aiError = state.aiError,
                                onSummarize = { force -> viewModel.summarizeReadme(force) },
                                onGoConfigure = onNavigateToLogin
                            )
                        }
                        VerticalDivider()
                        ReadmeContainer(
                            detail = detail,
                            readmeHtml = state.readmeHtml,
                            isDark = isDark,
                            isLoading = state.isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    // Phone / Medium: 从 README 进入时自动折叠顶部卡片与 AI 汇总，直接展示 README
                    var topExpanded by rememberSaveable(owner, repo) {
                        mutableStateOf(!collapseMetadataOnOpen)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        DetailTopSummaryBar(
                            detail = detail,
                            expanded = topExpanded,
                            hasAiSummary = state.aiSummary != null,
                            isSummarizing = state.isSummarizing,
                            onToggle = { topExpanded = !topExpanded }
                        )
                        if (topExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                            ) {
                                RepoMetadataCard(
                                    detail = detail,
                                    isStarred = state.isStarred,
                                    onToggleStar = viewModel::toggleStar,
                                    onCopyClone = {
                                        copyCloneCommand(context, detail.cloneUrl)
                                        viewModel.showMessage("已复制 git clone 命令")
                                    },
                                    onOpenHomepage = { url -> BrowserLauncher.openUrl(context, url) }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                DetailAiSummaryCard(
                                    aiConfigured = state.aiConfigured,
                                    summary = state.aiSummary,
                                    isSummarizing = state.isSummarizing,
                                    aiError = state.aiError,
                                    onSummarize = { force -> viewModel.summarizeReadme(force) },
                                    onGoConfigure = onNavigateToLogin
                                )
                            }
                        }
                        HorizontalDivider()
                        ReadmeContainer(
                            detail = detail,
                            readmeHtml = state.readmeHtml,
                            isDark = isDark,
                            isLoading = state.isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailTopSummaryBar(
    detail: RepoDetail,
    expanded: Boolean,
    hasAiSummary: Boolean,
    isSummarizing: Boolean,
    onToggle: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(shape)
            .clickable(onClick = onToggle)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            AsyncImage(
                model = detail.avatarUrl,
                contentDescription = detail.owner,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${detail.owner}/${detail.name}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = formatDetailCount(detail.totalStars),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.CallSplit,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = formatDetailCount(detail.forks),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    detail.language?.let { lang ->
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = lang,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (isSummarizing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
            } else if (hasAiSummary) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "AI 已汇总",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "收起仓库信息与 AI 汇总" else "展开仓库信息与 AI 汇总",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepoMetadataCard(
    detail: RepoDetail,
    isStarred: Boolean,
    onToggleStar: () -> Unit,
    onCopyClone: () -> Unit,
    onOpenHomepage: (String) -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = detail.avatarUrl,
                    contentDescription = detail.owner,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = detail.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = detail.owner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (detail.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = detail.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                StatChip(Icons.Outlined.StarBorder, formatDetailCount(detail.totalStars))
                StatChip(Icons.AutoMirrored.Outlined.CallSplit, formatDetailCount(detail.forks))
                StatChip(Icons.Outlined.BugReport, "${formatDetailCount(detail.openIssues)} issues")
                detail.language?.let { lang ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = lang,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                detail.license?.let { lic ->
                    Text(
                        text = lic,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                detail.updatedAt?.let { date ->
                    Text(
                        text = "更新于 $date",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (detail.topics.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    detail.topics.take(6).forEach { topic ->
                        AssistChip(
                            onClick = {},
                            label = { Text(topic, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(onClick = onToggleStar) {
                    Icon(
                        imageVector = if (isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isStarred) "已 Star" else "Star")
                }
                OutlinedButton(onClick = onCopyClone) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clone")
                }
                detail.homepage?.let { url ->
                    OutlinedButton(onClick = { onOpenHomepage(url) }) {
                        Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("主页")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private class ReadmeWebViewState {
    var loadedKey: String? = null
    var pendingRestoreScrollY: Int? = null
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ReadmeContainer(
    detail: RepoDetail,
    readmeHtml: String?,
    isDark: Boolean,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    if (readmeHtml.isNullOrBlank()) {
        Box(modifier = modifier.padding(24.dp), contentAlignment = Alignment.Center) {
            if (isLoading) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "正在加载 README…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    text = "该仓库暂无 README 文档",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val styledHtml = remember(readmeHtml, isDark) {
        wrapWithGitHubMarkdownCss(readmeHtml, isDark)
    }
    val baseUrl = "https://github.com/${detail.owner}/${detail.name}/raw/${detail.defaultBranch}/"
    // 只有内容真正变化（README/仓库/主题）时才重新加载，避免父级重组（如展开/收起卡片）把 README 滚回顶部
    val contentKey = baseUrl + styledHtml
    val webState = remember { ReadmeWebViewState() }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = false
                setBackgroundColor(
                    if (isDark) android.graphics.Color.parseColor("#0D1117")
                    else android.graphics.Color.WHITE
                )
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString() ?: return false
                        if (url.startsWith("http://") || url.startsWith("https://")) {
                            BrowserLauncher.openUrl(ctx, url)
                            return true
                        }
                        return false
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        val restoreY = webState.pendingRestoreScrollY ?: return
                        webState.pendingRestoreScrollY = null
                        if (view != null) {
                            // 主题切换等被动重载后恢复到原来的阅读位置
                            view.post { view.scrollTo(0, restoreY) }
                        }
                    }
                }
            }
        },
        update = { webView ->
            if (webState.loadedKey != contentKey) {
                val isReload = webState.loadedKey != null
                val previousScrollY = if (isReload) webView.scrollY else 0
                webState.loadedKey = contentKey
                webState.pendingRestoreScrollY = if (isReload) previousScrollY else null
                webView.setBackgroundColor(
                    if (isDark) android.graphics.Color.parseColor("#0D1117")
                    else android.graphics.Color.WHITE
                )
                webView.loadDataWithBaseURL(baseUrl, styledHtml, "text/html", "UTF-8", null)
            }
        }
    )
}

private fun wrapWithGitHubMarkdownCss(bodyHtml: String, isDark: Boolean): String {
    val bg = if (isDark) "#0D1117" else "#FFFFFF"
    val fg = if (isDark) "#E6EDF3" else "#1F2328"
    val muted = if (isDark) "#8B949E" else "#656D76"
    val border = if (isDark) "#30363D" else "#D0D7DE"
    val codeBg = if (isDark) "#161B22" else "#F6F8FA"
    val link = if (isDark) "#58A6FF" else "#0969DA"
    return """
        <!DOCTYPE html>
        <html>
        <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0">
        <style>
          body {
            background-color: $bg;
            color: $fg;
            font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
            font-size: 15px;
            line-height: 1.6;
            padding: 16px;
            margin: 0;
            word-wrap: break-word;
          }
          h1, h2, h3, h4 {
            margin-top: 20px;
            margin-bottom: 10px;
            font-weight: 600;
            line-height: 1.3;
          }
          h1, h2 {
            padding-bottom: 6px;
            border-bottom: 1px solid $border;
          }
          a { color: $link; text-decoration: none; }
          img { max-width: 100%; height: auto; border-radius: 6px; }
          pre {
            background-color: $codeBg;
            padding: 12px;
            border-radius: 8px;
            overflow-x: auto;
            font-size: 13px;
            line-height: 1.45;
          }
          code {
            background-color: $codeBg;
            padding: 2px 5px;
            border-radius: 4px;
            font-family: monospace;
            font-size: 13px;
          }
          pre code { background-color: transparent; padding: 0; }
          blockquote {
            margin: 12px 0;
            padding: 4px 14px;
            color: $muted;
            border-left: 3px solid $border;
          }
          table {
            border-collapse: collapse;
            width: 100%;
            display: block;
            overflow-x: auto;
            margin: 12px 0;
          }
          th, td {
            border: 1px solid $border;
            padding: 6px 10px;
          }
          th { background-color: $codeBg; }
          hr { border: 0; border-top: 1px solid $border; margin: 16px 0; }
          ul, ol { padding-left: 22px; }
        </style>
        </head>
        <body>$bodyHtml</body>
        </html>
    """.trimIndent()
}

@Composable
private fun DetailAiSummaryCard(
    aiConfigured: Boolean,
    summary: AiRepoSummary?,
    isSummarizing: Boolean,
    aiError: String?,
    onSummarize: (Boolean) -> Unit,
    onGoConfigure: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "AI 汇总 README",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                when {
                    !aiConfigured -> TextButton(onClick = onGoConfigure) {
                        Text("去配置 Key")
                    }
                    isSummarizing -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    summary != null -> TextButton(onClick = { onSummarize(true) }) {
                        Text("重新汇总")
                    }
                    else -> FilledTonalButton(onClick = { onSummarize(false) }) {
                        Text("一键汇总")
                    }
                }
            }

            if (aiError != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = aiError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (summary != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = summary.translatedDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                if (summary.summaryPoints.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = summary.summaryPoints,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun copyCloneCommand(context: Context, cloneUrl: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Git Clone", "git clone $cloneUrl"))
}

private fun formatDetailCount(value: Int): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
    value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000f)
    else -> value.toString()
}
