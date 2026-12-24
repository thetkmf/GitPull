package com.gitpulse.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.gitpulse.app.core.preferences.AppThemeMode
import com.gitpulse.app.core.preferences.UserPreferencesStore
import com.gitpulse.app.core.ui.AppLayoutType
import com.gitpulse.app.data.model.AuthState
import com.gitpulse.app.data.repository.AuthRepository
import com.gitpulse.app.data.repository.StarRepository
import com.gitpulse.app.feature.detail.RepoDetailScreen
import com.gitpulse.app.feature.profile.ProfileScreen
import com.gitpulse.app.feature.search.SearchScreen
import com.gitpulse.app.feature.trending.TrendingScreen
import com.gitpulse.app.ui.theme.GitPulseTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var starRepository: StarRepository
    @Inject lateinit var preferencesStore: UserPreferencesStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleOAuthIntent(intent)
        lifecycleScope.launch {
            authRepository.restoreSession()
            if (authRepository.authState.value is AuthState.LoggedIn) {
                starRepository.refreshStarred()
            }
        }
        setContent {
            val themeMode by preferencesStore.themeModeFlow.collectAsStateWithLifecycle(
                initialValue = AppThemeMode.SYSTEM
            )
            val useDarkTheme = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            val scope = rememberCoroutineScope()
            val cycleThemeMode: () -> Unit = {
                val entries = AppThemeMode.entries
                val next = entries[(themeMode.ordinal + 1) % entries.size]
                scope.launch { preferencesStore.setThemeMode(next) }
            }

            GitPulseTheme(darkTheme = useDarkTheme, dynamicColor = true) {
                GitPulseApp(
                    themeMode = themeMode,
                    isDarkTheme = useDarkTheme,
                    onCycleThemeMode = cycleThemeMode
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "gitpull" && data.host == "oauth" && data.path?.startsWith("/callback") == true) {
            val code = data.getQueryParameter("code")
            val state = data.getQueryParameter("state")
            lifecycleScope.launch {
                authRepository.handleOAuthDeepLinkCallback(code, state)
                    .onSuccess {
                        starRepository.refreshStarred()
                    }
            }
        }
    }
}

private enum class MainTab(val label: String, val icon: ImageVector) {
    TRENDING("热点", Icons.Rounded.LocalFireDepartment),
    SEARCH("搜索", Icons.Outlined.Search),
    PROFILE("我的", Icons.Outlined.Person)
}

@Composable
private fun GitPulseApp(
    themeMode: AppThemeMode,
    isDarkTheme: Boolean,
    onCycleThemeMode: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var detailOwner by rememberSaveable { mutableStateOf<String?>(null) }
    var detailRepo by rememberSaveable { mutableStateOf<String?>(null) }

    val openRepo: (String, String) -> Unit = { owner, repo ->
        detailOwner = owner
        detailRepo = repo
    }
    val closeDetail: () -> Unit = {
        detailOwner = null
        detailRepo = null
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val layoutType = AppLayoutType.fromWidth(maxWidth)

        if (detailOwner != null && detailRepo != null) {
            BackHandler(onBack = closeDetail)
            RepoDetailScreen(
                owner = detailOwner!!,
                repo = detailRepo!!,
                layoutType = layoutType,
                isDarkTheme = isDarkTheme,
                onBack = closeDetail,
                onNavigateToLogin = {
                    closeDetail()
                    selectedTab = MainTab.PROFILE.ordinal
                }
            )
            return@BoxWithConstraints
        }

        if (layoutType.useNavigationRail) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                        header = {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "GitPulse",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    ) {
                        MainTab.entries.forEachIndexed { index, tab ->
                            NavigationRailItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }

                    VerticalDivider()

                    MainTabContent(
                        selectedTab = MainTab.entries[selectedTab],
                        layoutType = layoutType,
                        themeMode = themeMode,
                        onCycleThemeMode = onCycleThemeMode,
                        onOpenRepo = openRepo,
                        onNavigateToProfile = { selectedTab = MainTab.PROFILE.ordinal },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    NavigationBar {
                        MainTab.entries.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                MainTabContent(
                    selectedTab = MainTab.entries[selectedTab],
                    layoutType = layoutType,
                    themeMode = themeMode,
                    onCycleThemeMode = onCycleThemeMode,
                    onOpenRepo = openRepo,
                    onNavigateToProfile = { selectedTab = MainTab.PROFILE.ordinal },
                    modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                )
            }
        }
    }
}

@Composable
private fun MainTabContent(
    selectedTab: MainTab,
    layoutType: AppLayoutType,
    themeMode: AppThemeMode,
    onCycleThemeMode: () -> Unit,
    onOpenRepo: (owner: String, repo: String) -> Unit,
    onNavigateToProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (selectedTab) {
        MainTab.TRENDING -> TrendingScreen(
            layoutType = layoutType,
            themeMode = themeMode,
            onCycleThemeMode = onCycleThemeMode,
            onOpenRepo = onOpenRepo,
            onNavigateToLogin = onNavigateToProfile,
            modifier = modifier
        )
        MainTab.SEARCH -> SearchScreen(
            layoutType = layoutType,
            onOpenRepo = onOpenRepo,
            onNavigateToLogin = onNavigateToProfile,
            modifier = modifier
        )
        MainTab.PROFILE -> ProfileScreen(
            layoutType = layoutType,
            onOpenRepo = onOpenRepo,
            modifier = modifier
        )
    }
}
