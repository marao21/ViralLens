package com.example.data.ai

import android.util.Log
import com.example.data.model.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val TAG = "ExternalAiClient"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

/**
 * Holds the user-selected AI provider at runtime so every analyzer can route
 * transparently between built-in Google Gemini (Firebase AI Logic) and any
 * configured external provider (Groq, Cerebras, OpenRouter, OpenAI, Claude, etc.).
 */
object AiProviderRuntime {
    @Volatile
    var activeConfig: AiProviderConfig = AiProviderConfig(providerId = AiProviderId.GEMINI)

    val client: ExternalAiClient = ExternalAiClient()

    fun isExternalActive(): Boolean {
        val cfg = activeConfig
        return cfg.providerId != AiProviderId.GEMINI && cfg.isReady
    }
}

class ExternalAiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build(),
) {

    suspend fun generateJson(
        systemInstruction: String,
        prompt: String,
        schemaHint: String,
        maxTokens: Int = 4096,
        config: AiProviderConfig = AiProviderRuntime.activeConfig,
        onProgressChars: (Int) -> Unit = {},
    ): String {
        val fullSystem = buildString {
            appendLine(systemInstruction.trim())
            appendLine()
            appendLine("RESPONDA APENAS COM UM ÚNICO OBJETO JSON VÁLIDO (sem texto extra fora do JSON, sem comentários e sem markdown).")
            if (schemaHint.isNotBlank()) {
                appendLine("ESQUEMA JSON OBRIGATÓRIO (mantenha exatamente estas chaves):")
                appendLine(schemaHint.trim())
            }
        }
        val raw = generateText(
            systemInstruction = fullSystem,
            messages = listOf(ChatMessage(id = "u1", isUser = true, text = prompt)),
            maxTokens = maxTokens,
            expectJson = true,
            config = config,
        )
        onProgressChars(raw.length)
        return extractJsonObject(raw)
    }

    suspend fun generateChatReply(
        systemInstruction: String,
        contextIntro: String,
        history: List<ChatMessage>,
        userQuestion: String,
        maxTokens: Int = 2048,
        config: AiProviderConfig = AiProviderRuntime.activeConfig,
        onDelta: (String) -> Unit = {},
    ): String {
        val turns = buildList {
            if (contextIntro.isNotBlank()) {
                add(ChatMessage(id = "ctx_u", isUser = true, text = contextIntro))
                add(ChatMessage(id = "ctx_a", isUser = false, text = "Perfeito! Tenho os dados deste vídeo em mãos. O que deseja explorar?"))
            }
            history.forEach { msg ->
                if (msg.text.isNotBlank()) add(msg)
            }
            add(ChatMessage(id = "q_now", isUser = true, text = userQuestion))
        }
        val reply = generateText(
            systemInstruction = systemInstruction,
            messages = turns,
            maxTokens = maxTokens,
            expectJson = false,
            config = config,
        )
        if (reply.isNotBlank()) onDelta(reply)
        return reply
    }

    suspend fun testConnection(config: AiProviderConfig): Result<String> = withContext(Dispatchers.IO) {
        if (config.providerId == AiProviderId.GEMINI) {
            return@withContext Result.success("Google Gemini já está pronto via Firebase AI Logic (sem chave).")
        }
        if (!config.isReady) {
            return@withContext Result.failure(
                IllegalArgumentException("Preencha os campos obrigatórios (chave/URL/modelo) antes de testar.")
            )
        }
        val startMs = System.currentTimeMillis()
        runCatching {
            val reply = generateText(
                systemInstruction = "Responda apenas OK.",
                messages = listOf(ChatMessage(id = "t", isUser = true, text = "Responda apenas: OK")),
                maxTokens = 16,
                expectJson = false,
                config = config,
            )
            val elapsedMs = System.currentTimeMillis() - startMs
            if (reply.isBlank()) {
                throw IOException("O servidor respondeu vazio.")
            }
            "Conectado! ${config.providerId.shortName} (${config.model}) respondeu em ${elapsedMs} ms."
        }
    }

    suspend fun listModels(config: AiProviderConfig): Result<List<AiModelOption>> = withContext(Dispatchers.IO) {
        if (config.providerId == AiProviderId.GEMINI) {
            return@withContext Result.success(AiProviderId.GEMINI.suggestedModels)
        }
        val baseUrl = normalizedBaseUrl(config)
        if (baseUrl.isBlank()) {
            return@withContext if (config.providerId.suggestedModels.isNotEmpty()) {
                Result.success(config.providerId.suggestedModels)
            } else {
                Result.failure(IllegalArgumentException("Informe a URL base do provedor primeiro."))
            }
        }
        if (config.providerId.needsKey && config.apiKey.isBlank() && config.providerId != AiProviderId.OPENROUTER) {
            return@withContext if (config.providerId.suggestedModels.isNotEmpty()) {
                Result.success(config.providerId.suggestedModels)
            } else {
                Result.failure(IllegalArgumentException("Cole a chave API de ${config.providerId.displayName} para buscar modelos."))
            }
        }

        val url = if (config.providerId == AiProviderId.ANTHROPIC) {
            "$baseUrl/models?limit=1000"
        } else {
            "$baseUrl/models"
        }

        val liveResult = runCatching {
            val allItems = mutableListOf<AiModelOption>()
            var nextUrl: String? = url
            var pageGuard = 0
            while (nextUrl != null && pageGuard < 5) {
                pageGuard++
                val pageReq = Request.Builder()
                    .url(nextUrl)
                    .get()
                    .header("Accept", "application/json")
                    .also { applyAuthHeaders(it, config) }
                    .build()
                httpClient.newCall(pageReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        if (config.providerId == AiProviderId.ANTHROPIC && resp.code == 404 && allItems.isEmpty()) {
                            return@runCatching config.providerId.suggestedModels
                        }
                        throw IOException(friendlyHttpError(config.providerId, resp.code, body))
                    }
                    val root = JSONObject(body)
                    val data = root.optJSONArray("data") ?: root.optJSONArray("models") ?: JSONArray()
                    for (i in 0 until data.length()) {
                        val obj = data.optJSONObject(i) ?: continue
                        val id = obj.optString("id", "").ifBlank { obj.optString("name", "") }.trim()
                        if (id.isBlank()) continue
                        val displayName = obj.optString("display_name", "").ifBlank {
                            obj.optString("name", "")
                        }.ifBlank { id }.trim()
                        val isFree = id.contains(":free", ignoreCase = true) ||
                            id.contains("-free", ignoreCase = true) ||
                            isOpenRouterZeroPricing(obj)
                        allItems.add(AiModelOption(id = id, label = displayName, isFree = isFree))
                    }
                    val hasMore = root.optBoolean("has_more", false)
                    val lastId = root.optString("last_id", "")
                    nextUrl = if (config.providerId == AiProviderId.ANTHROPIC && hasMore && lastId.isNotBlank()) {
                        "$baseUrl/models?limit=1000&after_id=$lastId"
                    } else {
                        null
                    }
                }
            }
            (allItems + config.providerId.suggestedModels)
                .distinctBy { it.id }
                .sortedWith(compareByDescending<AiModelOption> { it.isFree }.thenBy { it.id.lowercase() })
        }
        if (liveResult.isSuccess) {
            liveResult
        } else if (config.providerId.suggestedModels.isNotEmpty()) {
            Log.w(TAG, "Falling back to built-in model catalog for ${config.providerId.name}", liveResult.exceptionOrNull())
            Result.success(config.providerId.suggestedModels)
        } else {
            liveResult
        }
    }

    private fun isOpenRouterZeroPricing(obj: JSONObject): Boolean {
        val pricing = obj.optJSONObject("pricing") ?: return false
        val prompt = pricing.optString("prompt", "").toDoubleOrNull() ?: return false
        val completion = pricing.optString("completion", "").toDoubleOrNull() ?: return false
        return prompt == 0.0 && completion == 0.0
    }

    private suspend fun generateText(
        systemInstruction: String,
        messages: List<ChatMessage>,
        maxTokens: Int,
        expectJson: Boolean,
        config: AiProviderConfig,
    ): String = withContext(Dispatchers.IO) {
        when (config.providerId.protocol) {
            AiProtocol.ANTHROPIC -> callAnthropicMessages(systemInstruction, messages, maxTokens, config)
            AiProtocol.OPENAI_COMPAT -> callOpenAiCompatible(systemInstruction, messages, maxTokens, expectJson, config)
            AiProtocol.GEMINI_FIREBASE -> throw IllegalStateException("Use Firebase.ai para Google Gemini.")
        }
    }

    private fun callOpenAiCompatible(
        systemInstruction: String,
        messages: List<ChatMessage>,
        maxTokens: Int,
        expectJson: Boolean,
        config: AiProviderConfig,
    ): String {
        val baseUrl = normalizedBaseUrl(config)
        if (baseUrl.isBlank()) throw IllegalArgumentException("URL base não configurada para ${config.providerId.displayName}.")
        if (config.model.isBlank()) throw IllegalArgumentException("Informe o modelo de ${config.providerId.displayName}.")
        if (config.providerId.needsKey && config.apiKey.isBlank()) {
            throw IllegalArgumentException("Chave API de ${config.providerId.displayName} não configurada.")
        }

        val endpoint = "$baseUrl/chat/completions"
        val firstTry = executeOpenAiPayload(endpoint, systemInstruction, messages, maxTokens, useJsonFormat = expectJson, config = config)
        if (firstTry.isSuccess) return firstTry.getOrThrow()

        val err = firstTry.exceptionOrNull()
        // Many free OpenRouter/Ollama/Groq models reject response_format=json_object with HTTP 400
        if (expectJson && err is HttpStatusException && (err.code == 400 || err.code == 422)) {
            Log.w(TAG, "Provider ${config.providerId.name} rejected json_object format; retrying plain prompt")
            return executeOpenAiPayload(endpoint, systemInstruction, messages, maxTokens, useJsonFormat = false, config = config)
                .getOrThrow()
        }
        throw err ?: IOException("Falha desconhecida ao chamar ${config.providerId.displayName}.")
    }

    private fun executeOpenAiPayload(
        endpoint: String,
        systemInstruction: String,
        messages: List<ChatMessage>,
        maxTokens: Int,
        useJsonFormat: Boolean,
        config: AiProviderConfig,
    ): Result<String> = runCatching {
        val msgArray = JSONArray().apply {
            if (systemInstruction.isNotBlank()) {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemInstruction)
                })
            }
            messages.forEach { m ->
                put(JSONObject().apply {
                    put("role", if (m.isUser) "user" else "assistant")
                    put("content", m.text)
                })
            }
        }
        val payload = JSONObject().apply {
            put("model", config.model.trim())
            put("messages", msgArray)
            put("max_tokens", maxTokens)
            if (useJsonFormat) {
                put("response_format", JSONObject().put("type", "json_object"))
            }
        }
        val reqBuilder = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")

        applyAuthHeaders(reqBuilder, config)

        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw HttpStatusException(resp.code, friendlyHttpError(config.providerId, resp.code, body))
            }
            val json = JSONObject(body)
            val choice = json.optJSONArray("choices")?.optJSONObject(0)
                ?: throw IOException("Resposta inválida de ${config.providerId.displayName}: sem choices.")
            val message = choice.optJSONObject("message")
                ?: throw IOException("Resposta inválida de ${config.providerId.displayName}: sem message.")
            val rawContent = message.opt("content")
            when (rawContent) {
                is String -> rawContent.trim()
                is JSONArray -> {
                    val sb = StringBuilder()
                    for (i in 0 until rawContent.length()) {
                        val part = rawContent.optJSONObject(i) ?: continue
                        sb.append(part.optString("text", ""))
                    }
                    sb.toString().trim()
                }
                else -> ""
            }
        }
    }

    private fun callAnthropicMessages(
        systemInstruction: String,
        messages: List<ChatMessage>,
        maxTokens: Int,
        config: AiProviderConfig,
    ): String {
        if (config.apiKey.isBlank()) {
            throw IllegalArgumentException("Chave API do Claude (Anthropic) não configurada.")
        }
        if (config.model.isBlank()) {
            throw IllegalArgumentException("Informe o modelo do Claude (ex.: claude-sonnet-4-20250514).")
        }
        val baseUrl = normalizedBaseUrl(config)
        val endpoint = "$baseUrl/messages"
        val msgArray = JSONArray().apply {
            messages.forEach { m ->
                put(JSONObject().apply {
                    put("role", if (m.isUser) "user" else "assistant")
                    put("content", m.text)
                })
            }
        }
        val payload = JSONObject().apply {
            put("model", config.model.trim())
            put("max_tokens", maxTokens)
            if (systemInstruction.isNotBlank()) {
                put("system", systemInstruction)
            }
            put("messages", msgArray)
        }
        val reqBuilder = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("x-api-key", config.apiKey.trim())
            .header("anthropic-version", "2023-06-01")

        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw HttpStatusException(resp.code, friendlyHttpError(config.providerId, resp.code, body))
            }
            val json = JSONObject(body)
            val contentArr = json.optJSONArray("content") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until contentArr.length()) {
                val block = contentArr.optJSONObject(i) ?: continue
                if (block.optString("type") == "text") {
                    sb.append(block.optString("text", ""))
                }
            }
            return sb.toString().trim()
        }
    }

    private fun applyAuthHeaders(builder: Request.Builder, config: AiProviderConfig) {
        if (config.providerId == AiProviderId.ANTHROPIC) {
            if (config.apiKey.isNotBlank()) {
                builder.header("x-api-key", config.apiKey.trim())
            }
            builder.header("anthropic-version", "2023-06-01")
        } else {
            if (config.apiKey.isNotBlank()) {
                builder.header("Authorization", "Bearer ${config.apiKey.trim()}")
            }
            if (config.providerId == AiProviderId.OPENROUTER) {
                builder.header("HTTP-Referer", "https://virallens.app")
                builder.header("X-Title", "ViralLens")
            }
        }
    }

    private fun normalizedBaseUrl(config: AiProviderConfig): String =
        config.baseUrl.trim().trimEnd('/')

    private fun extractJsonObject(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.startsWith("{") && cleaned.endsWith("}")) return cleaned
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return cleaned.substring(start, end + 1)
        }
        return cleaned
    }

    private fun friendlyHttpError(provider: AiProviderId, code: Int, body: String): String {
        val detail = runCatching {
            val json = JSONObject(body)
            val errObj = json.optJSONObject("error")
            errObj?.optString("message", "").orEmpty()
                .ifBlank { json.optString("message", "") }
        }.getOrDefault("").take(220)

        return when (code) {
            401 -> "Chave API de ${provider.displayName} inválida ou expirada ($code)."
            402 -> "Créditos insuficientes na conta ${provider.displayName} ($code). Use um modelo :free ou adicione saldo."
            403 -> "Acesso negado por ${provider.displayName} ($code). ${detail.ifBlank { "Verifique permissões da chave." }}"
            404 -> "Modelo ou URL não encontrada em ${provider.displayName} ($code). ${detail.ifBlank { "Confira o nome do modelo." }}"
            429 -> "Limite temporário atingido em ${provider.displayName} (429). Aguarde um pouco ou troque para outro modelo/IA."
            else -> "Erro ${provider.displayName} ($code): ${detail.ifBlank { body.take(140) }}"
        }
    }

    private class HttpStatusException(val code: Int, message: String) : IOException(message)
}
