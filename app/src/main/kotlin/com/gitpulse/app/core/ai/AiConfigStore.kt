package com.gitpulse.app.core.ai

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gitpulse.app.core.auth.TokenCrypto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class AiProviderPreset(
    val label: String,
    val defaultBaseUrl: String,
    val defaultModel: String
) {
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
    QWEN("通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen-plus"),
    SILICONFLOW("硅基流动", "https://api.siliconflow.cn/v1", "Qwen/Qwen2.5-7B-Instruct"),
    GEMINI("Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.5-flash"),
    OPENAI("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
    CUSTOM("自定义", "", "")
}

data class AiConfig(
    val preset: AiProviderPreset = AiProviderPreset.DEEPSEEK,
    val baseUrl: String = AiProviderPreset.DEEPSEEK.defaultBaseUrl,
    val model: String = AiProviderPreset.DEEPSEEK.defaultModel,
    val apiKey: String = ""
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && model.isNotBlank() && apiKey.isNotBlank()
}

private val Context.aiConfigDataStore: DataStore<Preferences> by preferencesDataStore(name = "gitpulse_ai_config")

@Singleton
class AiConfigStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crypto: TokenCrypto
) {
    private val presetKey = stringPreferencesKey("ai_preset")
    private val baseUrlKey = stringPreferencesKey("ai_base_url")
    private val modelKey = stringPreferencesKey("ai_model")
    private val encryptedApiKey = stringPreferencesKey("ai_encrypted_api_key")

    val configFlow: Flow<AiConfig> = context.aiConfigDataStore.data.map { prefs ->
        val preset = AiProviderPreset.entries.firstOrNull { it.name == prefs[presetKey] }
            ?: AiProviderPreset.DEEPSEEK
        val baseUrl = prefs[baseUrlKey]?.takeIf { it.isNotBlank() } ?: preset.defaultBaseUrl
        val model = prefs[modelKey]?.takeIf { it.isNotBlank() } ?: preset.defaultModel
        val apiKey = prefs[encryptedApiKey]?.let { crypto.decrypt(it) }.orEmpty()
        AiConfig(preset = preset, baseUrl = baseUrl, model = model, apiKey = apiKey)
    }

    suspend fun getConfig(): AiConfig = configFlow.first()

    suspend fun saveConfig(config: AiConfig) {
        val cleanKey = config.apiKey.trim()
        context.aiConfigDataStore.edit { prefs ->
            prefs[presetKey] = config.preset.name
            prefs[baseUrlKey] = config.baseUrl.trim().trimEnd('/')
            prefs[modelKey] = config.model.trim()
            if (cleanKey.isBlank()) {
                prefs.remove(encryptedApiKey)
            } else {
                prefs[encryptedApiKey] = crypto.encrypt(cleanKey)
            }
        }
    }
}
