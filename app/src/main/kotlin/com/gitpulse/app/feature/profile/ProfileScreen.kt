package com.gitpulse.app.feature.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.gitpulse.app.core.ai.AiConfig
import com.gitpulse.app.core.ai.AiProviderPreset
import com.gitpulse.app.core.ui.AppLayoutType
import com.gitpulse.app.core.ui.BrowserLauncher
import com.gitpulse.app.data.model.AuthState
import com.gitpulse.app.data.model.DeviceCodeSession
import com.gitpulse.app.data.model.GitHubUser
import com.gitpulse.app.data.model.StarredRepo
import java.util.Locale

private val StarGold = Color(0xFFE3B341)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    layoutType: AppLayoutType,
    onOpenRepo: (owner: String, repo: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    LaunchedEffect(state.pendingWebAuthUrl) {
        val url = state.pendingWebAuthUrl ?: return@LaunchedEffect
        BrowserLauncher.openUrl(context, url)
        viewModel.consumeWebAuthUrl()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(
                        text = "我的与设置",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    if (state.authState is AuthState.LoggedIn) {
                        IconButton(onClick = { viewModel.refreshStarred() }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "刷新 Star 列表")
                        }
                        IconButton(onClick = { viewModel.logout() }) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "退出登录")
                        }
                    }
                }
            )

            when (val auth = state.authState) {
                AuthState.Checking -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                AuthState.LoggedOut -> {
                    LoginAndSettingsContent(
                        initialClientId = state.initialClientId,
                        initialClientSecret = state.initialClientSecret,
                        deviceSession = state.deviceSession,
                        isSubmitting = state.isSubmittingAuth,
                        errorMessage = state.authError,
                        aiConfig = state.aiConfig,
                        isTestingAi = state.isTestingAi,
                        onStartWebOAuth = viewModel::startWebOAuth,
                        onStartDeviceFlow = viewModel::startDeviceFlow,
                        onCancelDeviceFlow = viewModel::cancelDeviceFlow,
                        onLoginWithPat = viewModel::loginWithPat,
                        onSaveAiConfig = viewModel::saveAiConfig,
                        onTestAiConnection = viewModel::testAiConnection
                    )
                }

                is AuthState.LoggedIn -> {
                    LoggedInContent(
                        user = auth.user,
                        starredRepos = state.starredRepos,
                        isRefreshing = state.isRefreshingStarred,
                        isLoadingMore = state.isLoadingMoreStarred,
                        canLoadMore = state.canLoadMoreStarred,
                        aiConfig = state.aiConfig,
                        isTestingAi = state.isTestingAi,
                        layoutType = layoutType,
                        onRefresh = viewModel::refreshStarred,
                        onLoadMore = viewModel::loadMoreStarred,
                        onOpenRepo = { onOpenRepo(it.owner, it.name) },
                        onOpenProfile = { BrowserLauncher.openUrl(context, auth.user.htmlUrl) },
                        onUnstar = viewModel::unstar,
                        onSaveAiConfig = viewModel::saveAiConfig,
                        onTestAiConnection = viewModel::testAiConnection
                    )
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

@Composable
private fun LoginAndSettingsContent(
    initialClientId: String,
    initialClientSecret: String,
    deviceSession: DeviceCodeSession?,
    isSubmitting: Boolean,
    errorMessage: String?,
    aiConfig: AiConfig,
    isTestingAi: Boolean,
    onStartWebOAuth: (String, String) -> Unit,
    onStartDeviceFlow: (String) -> Unit,
    onCancelDeviceFlow: () -> Unit,
    onLoginWithPat: (String) -> Unit,
    onSaveAiConfig: (AiConfig) -> Unit,
    onTestAiConnection: (AiConfig) -> Unit
) {
    val context = LocalContext.current
    var loginMethod by rememberSaveable { mutableIntStateOf(0) } // 0: DeepLink OAuth, 1: Device Flow, 2: PAT
    var clientId by rememberSaveable(initialClientId) { mutableStateOf(initialClientId) }
    var clientSecret by rememberSaveable(initialClientSecret) { mutableStateOf(initialClientSecret) }
    var patToken by rememberSaveable { mutableStateOf("") }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        ElevatedCard(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "登录你的 GitHub 账号",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "登录后 API 限额提升至 5,000 次/小时，支持一键 Star 与同步我的 Star 列表。所有凭证使用 Android Keystore AES-GCM 本地加密。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("自动回跳登录", "设备码登录", "PAT 令牌").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = loginMethod == idx,
                            onClick = { loginMethod = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, 3),
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                when (loginMethod) {
                    0 -> {
                        Text(
                            text = "在 GitHub OAuth App 设置页将 Redirect URI 改为 gitpull://oauth/callback 并填入 Client Secret，授权完成后浏览器会自动切回 App。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = clientSecret,
                            onValueChange = { clientSecret = it },
                            label = { Text("GitHub OAuth Client Secret") },
                            placeholder = { Text("在 GitHub OAuth App 页面生成并粘贴") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { onStartWebOAuth(clientId, clientSecret) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("打开 GitHub 授权（完成后自动返回）")
                        }
                    }

                    1 -> {
                        if (deviceSession != null) {
                            DeviceCodePendingCard(
                                session = deviceSession,
                                onCopyCode = {
                                    copyToClipboard(context, deviceSession.userCode)
                                    Toast.makeText(context, "已复制授权码 ${deviceSession.userCode}", Toast.LENGTH_SHORT).show()
                                },
                                onOpenGitHub = {
                                    copyToClipboard(context, deviceSession.userCode)
                                    BrowserLauncher.openUrl(context, deviceSession.verificationUri)
                                },
                                onCancel = onCancelDeviceFlow
                            )
                        } else {
                            Button(
                                onClick = { onStartDeviceFlow(clientId) },
                                enabled = !isSubmitting,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("获取 8 位设备授权码（无需 Secret）")
                            }
                        }
                    }

                    else -> {
                        OutlinedTextField(
                            value = patToken,
                            onValueChange = { patToken = it },
                            label = { Text("GitHub Personal Access Token") },
                            placeholder = { Text("ghp_xxxx 或 github_pat_xxxx") },
                            leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = {
                                BrowserLauncher.openUrl(
                                    context,
                                    "https://github.com/settings/tokens/new?description=GitPull&scopes=read:user,public_repo"
                                )
                            }
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("去 GitHub 一键生成 Token")
                        }
                        Button(
                            onClick = { onLoginWithPat(patToken) },
                            enabled = !isSubmitting && patToken.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("使用 Token 登录")
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        AiSettingsCard(
            config = aiConfig,
            isTesting = isTestingAi,
            onSave = onSaveAiConfig,
            onTest = onTestAiConnection,
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiSettingsCard(
    config: AiConfig,
    isTesting: Boolean,
    onSave: (AiConfig) -> Unit,
    onTest: (AiConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(!config.isConfigured) }
    var selectedPreset by remember(config.preset) { mutableStateOf(config.preset) }
    var baseUrl by remember(config.baseUrl) { mutableStateOf(config.baseUrl) }
    var model by remember(config.model) { mutableStateOf(config.model) }
    var apiKey by remember(config.apiKey) { mutableStateOf(config.apiKey) }

    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI 大模型配置（翻译与汇总）",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (config.isConfigured) {
                            "已启用：${config.preset.label} · ${config.model}"
                        } else {
                            "未配置 API Key · 点击展开配置"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "收起" else "配置")
                }
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiProviderPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = {
                                selectedPreset = preset
                                if (preset != AiProviderPreset.CUSTOM) {
                                    baseUrl = preset.defaultBaseUrl
                                    model = preset.defaultModel
                                }
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL（OpenAI 兼容端点）") },
                    placeholder = { Text("https://api.deepseek.com/v1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("模型名称（Model）") },
                    placeholder = { Text("deepseek-chat / qwen-plus / gemini-2.5-flash") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key（本地 AES-GCM 加密存储）") },
                    placeholder = { Text("sk-...") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            onSave(AiConfig(selectedPreset, baseUrl, model, apiKey))
                            expanded = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("保存配置")
                    }
                    OutlinedButton(
                        onClick = { onTest(AiConfig(selectedPreset, baseUrl, model, apiKey)) },
                        enabled = !isTesting && apiKey.isNotBlank() && baseUrl.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("测试连接")
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceCodePendingCard(
    session: DeviceCodeSession,
    onCopyCode: () -> Unit,
    onOpenGitHub: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "请在 GitHub 页面输入以下授权码",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = session.userCode,
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                IconButton(onClick = onCopyCode) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "复制授权码")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onOpenGitHub,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("复制授权码并打开 GitHub 授权页")
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "等待你在浏览器完成授权...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            TextButton(onClick = onCancel) {
                Text("取消")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoggedInContent(
    user: GitHubUser,
    starredRepos: List<StarredRepo>,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    aiConfig: AiConfig,
    isTestingAi: Boolean,
    layoutType: AppLayoutType,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenRepo: (StarredRepo) -> Unit,
    onOpenProfile: () -> Unit,
    onUnstar: (StarredRepo) -> Unit,
    onSaveAiConfig: (AiConfig) -> Unit,
    onTestAiConnection: (AiConfig) -> Unit
) {
    val horizontalPadding = if (layoutType == AppLayoutType.COMPACT) 16.dp else 24.dp

    PullToRefreshBox(
        isRefreshing = isRefreshing && starredRepos.isNotEmpty(),
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        if (layoutType.gridColumns > 1) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(layoutType.gridColumns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 8.dp,
                    bottom = 24.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalItemSpacing = 14.dp
            ) {
                item(key = "user_header", span = StaggeredGridItemSpan.FullLine) {
                    UserHeaderCard(user = user, onOpenProfile = onOpenProfile)
                }
                item(key = "ai_settings", span = StaggeredGridItemSpan.FullLine) {
                    AiSettingsCard(
                        config = aiConfig,
                        isTesting = isTestingAi,
                        onSave = onSaveAiConfig,
                        onTest = onTestAiConnection,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item(key = "starred_title", span = StaggeredGridItemSpan.FullLine) {
                    SectionTitle(count = starredRepos.size, isRefreshing = isRefreshing)
                }
                items(items = starredRepos, key = { it.fullName }) { repo ->
                    StarredRepoCard(
                        repo = repo,
                        onClick = { onOpenRepo(repo) },
                        onUnstar = { onUnstar(repo) }
                    )
                }
                if (canLoadMore) {
                    item(key = "load_more", span = StaggeredGridItemSpan.FullLine) {
                        LoadMoreFooter(isLoading = isLoadingMore, onLoadMore = onLoadMore)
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
                item(key = "user_header") {
                    UserHeaderCard(user = user, onOpenProfile = onOpenProfile)
                }
                item(key = "ai_settings") {
                    AiSettingsCard(
                        config = aiConfig,
                        isTesting = isTestingAi,
                        onSave = onSaveAiConfig,
                        onTest = onTestAiConnection,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item(key = "starred_title") {
                    SectionTitle(count = starredRepos.size, isRefreshing = isRefreshing)
                }
                items(items = starredRepos, key = { it.fullName }) { repo ->
                    StarredRepoCard(
                        repo = repo,
                        onClick = { onOpenRepo(repo) },
                        onUnstar = { onUnstar(repo) }
                    )
                }
                if (canLoadMore) {
                    item(key = "load_more") {
                        LoadMoreFooter(isLoading = isLoadingMore, onLoadMore = onLoadMore)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserHeaderCard(
    user: GitHubUser,
    onOpenProfile: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp)
        ) {
            AsyncImage(
                model = user.avatarUrl,
                contentDescription = user.login,
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "@${user.login}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (user.bio.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = user.bio,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatBadge(label = "仓库", value = user.publicRepos)
                    StatBadge(label = "关注者", value = user.followers)
                    StatBadge(label = "正在关注", value = user.following)
                }
            }
        }
    }
}

@Composable
private fun StatBadge(label: String, value: Int) {
    Text(
        text = "$label $value",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SectionTitle(count: Int, isRefreshing: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    ) {
        Text(
            text = "我的 Star 仓库（$count）",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (isRefreshing && count == 0) {
            Spacer(modifier = Modifier.width(10.dp))
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StarredRepoCard(
    repo: StarredRepo,
    onClick: () -> Unit,
    onUnstar: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                AsyncImage(
                    model = repo.avatarUrl,
                    contentDescription = repo.owner,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = repo.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onUnstar, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "取消 Star",
                        tint = StarGold
                    )
                }
            }

            if (repo.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = repo.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (!repo.language.isNullOrBlank()) {
                    Text(
                        text = repo.language,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                        text = formatStarCount(repo.totalStars),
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
                            text = formatStarCount(repo.forks),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadMoreFooter(isLoading: Boolean, onLoadMore: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        } else {
            OutlinedButton(onClick = onLoadMore) {
                Text("加载更多 Star 仓库")
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("GitHub Device Code", text))
}

private fun formatStarCount(value: Int): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
    value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000f)
    else -> value.toString()
}
