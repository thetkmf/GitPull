package com.gitpulse.app.core.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class ChatCompletionRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double = 0.3,
    val stream: Boolean = false
)

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String
)

@Serializable
private data class ChatCompletionResponse(
    val choices: List<ChatChoice> = emptyList(),
    val error: ChatError? = null
)

@Serializable
private data class ChatChoice(
    val message: ChatMessage? = null
)

@Serializable
private data class ChatError(
    val message: String? = null
)

@Singleton
class OpenAiCompatClient @Inject constructor(
    baseClient: OkHttpClient,
    private val json: Json
) {
    private val llmClient: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun complete(
        config: AiConfig,
        systemPrompt: String,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        require(config.isConfigured) { "请先在「我的」页面配置大模型 API Key" }

        val endpoint = config.baseUrl.trimEnd('/') + "/chat/completions"
        val payload = ChatCompletionRequest(
            model = config.model.trim(),
            messages = listOf(
                ChatMessage(role = "system", content = systemPrompt),
                ChatMessage(role = "user", content = userPrompt)
            )
        )
        val bodyStr = json.encodeToString(ChatCompletionRequest.serializer(), payload)
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(bodyStr.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        llmClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching {
                    json.decodeFromString(ChatCompletionResponse.serializer(), raw).error?.message
                }.getOrNull()
                throw IOException(errMsg ?: "大模型请求失败 (HTTP ${response.code})")
            }
            val parsed = json.decodeFromString(ChatCompletionResponse.serializer(), raw)
            val content = parsed.choices.firstOrNull()?.message?.content?.trim()
            if (content.isNullOrBlank()) {
                throw IOException("大模型返回内容为空")
            }
            content
        }
    }
}
