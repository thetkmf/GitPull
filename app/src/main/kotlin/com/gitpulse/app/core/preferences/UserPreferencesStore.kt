package com.gitpulse.app.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class AppThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色")
}

enum class TrendingViewMode(val label: String) {
    CARDS("卡片列表"),
    IMMERSIVE_PAGER("沉浸刷屏")
}

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "gitpulse_prefs")

@Singleton
class UserPreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val trendingViewModeKey = stringPreferencesKey("trending_view_mode")

    val themeModeFlow: Flow<AppThemeMode> = context.userPrefsDataStore.data.map { prefs ->
        val raw = prefs[themeModeKey]
        AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.SYSTEM
    }

    val trendingViewModeFlow: Flow<TrendingViewMode> = context.userPrefsDataStore.data.map { prefs ->
        val raw = prefs[trendingViewModeKey]
        TrendingViewMode.entries.firstOrNull { it.name == raw } ?: TrendingViewMode.CARDS
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setTrendingViewMode(mode: TrendingViewMode) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[trendingViewModeKey] = mode.name
        }
    }
}
