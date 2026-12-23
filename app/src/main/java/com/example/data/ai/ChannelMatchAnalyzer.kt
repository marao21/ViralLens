package com.example.data.ai

import android.util.Log
import com.example.data.model.ChannelMatchProfile
import com.example.data.model.ChannelRawInfo
import com.example.data.model.NicheCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException

private const val TAG = "ChannelMatchAI"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 22_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L

private val VALID_CATEGORY_IDS = NicheCategory.ALL.map { it.id }.filter { it != "0" }.toSet()

class ChannelMatchAnalyzer {

    private val profileSchema = Schema.obj(
        properties = mapOf(
            "detectedNiche" to Schema.string(description = "Nome curto e claro do nicho real do canal em PT-BR (ex.: Entretenimento com Humor, Games de Terror, Culinária Rápida)"),
            "primaryCategoryId" to Schema.string(description = "ID numérico da categoria YouTube mais fiel: 24=Entretenimento, 23=Comédia, 20=Games, 28=Ciência & Tech, 17=Esportes, 27=Educação, 25=Notícias, 26=Estilo & Dicas, 22=Pessoas & Blogs, 1=Filmes"),
            "secondaryCategoryIds" to Schema.array(
                items = Schema.string(),
                description = "Até 2 IDs numéricos secundários compatíveis (ex.: [\"23\"] para humor junto com 24 entretenimento)"
            ),
            "searchKeywords" to Schema.array(
                items = Schema.string(),
                description = "Exatamente 4 termos curtos (2 a 3 palavras cada) em Português do Brasil para encontrar vídeos virais do MESMO nicho e vibe no YouTube"
            ),
            "contentTone" to Schema.string(description = "Tom do conteúdo em 1 frase curta em PT-BR (ex.: engraçado, rápido, ácido, reações do dia a dia)"),
            "audienceProfile" to Schema.string(description = "Público-alvo principal em 1 frase curta em PT-BR"),
            "whyTheseMatch" to Schema.string(description = "Resumo direto em 1 frase explicando que tipos de virais serão priorizados para esse canal"),
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Você é um estrategista de nichos do YouTube. Analise os dados REAIS de um canal " +
                        "(nome, descrição e títulos recentes) e identifique com precisão o nicho, subnicho, " +
                        "tom (ex.: humor, desafio, curiosidade, tutorial) e as categorias/palavras-chave " +
                        "ideais para puxar APENAS vídeos virais compatíveis com esse canal. " +
                        "Escreva tudo em Português do Brasil e use apenas IDs de categoria válidos do YouTube."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = profileSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun isTransient(e: Exception): Boolean {
        val msg = generateSequence<Throwable>(e) { it.cause }
            .take(4)
            .joinToString(" | ") { it.message.orEmpty() }
            .lowercase()
        if ("400" in msg || "401" in msg || "403" in msg || "app check" in msg) return false
        return e is RequestTimeoutException ||
            e is QuotaExceededException ||
            e is ServerException ||
            (e is UnknownException && (e.cause is IOException || "429" in msg || "503" in msg || "timeout" in msg))
    }

    suspend fun classifyChannel(
        rawInput: String,
        info: ChannelRawInfo,
    ): Result<ChannelMatchProfile> = withContext(Dispatchers.IO) {
        val prompt = buildString {
            appendLine("Analise este canal real do YouTube e mapeie seu nicho e estilo para filtrarmos apenas vídeos virais compatíveis:")
            appendLine("Nome do canal: ${info.title}")
            if (info.handle.isNotBlank()) appendLine("Handle: @${info.handle}")
            if (info.countryCode.isNotBlank()) appendLine("País: ${info.countryCode}")
            if (info.description.isNotBlank()) {
                appendLine("Descrição: ${info.description.take(500).replace("\n", " ")}")
            }
            if (info.recentVideoTitles.isNotEmpty()) {
                appendLine("Últimos vídeos publicados:")
                info.recentVideoTitles.take(12).forEach { appendLine("- $it") }
            }
            appendLine()
            appendLine("Categorias válidas: 24=Entretenimento, 23=Comédia, 20=Games, 28=Ciência & Tech, 17=Esportes, 27=Educação, 25=Notícias, 26=Estilo & Dicas, 22=Pessoas & Blogs, 1=Filmes.")
        }

        try {
            val responseText = if (AiProviderRuntime.isExternalActive()) {
                AiProviderRuntime.client.generateJson(
                    systemInstruction = "Você é um estrategista de nichos do YouTube. Analise os dados reais de um canal e responda em Português do Brasil apenas com IDs de categoria válidos do YouTube.",
                    prompt = prompt,
                    schemaHint = AiSchemaHints.CHANNEL_MATCH_JSON,
                    maxTokens = 1024,
                )
            } else {
                try {
                    withTimeout(PRIMARY_TIMEOUT_MS) { primaryModel.generateContent(prompt).text.orEmpty() }
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Primary timeout; using fallback")
                    withTimeout(FALLBACK_TIMEOUT_MS) { fallbackModel.generateContent(prompt).text.orEmpty() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isTransient(e)) throw e
                    Log.w(TAG, "Primary transient failure; using fallback", e)
                    withTimeout(FALLBACK_TIMEOUT_MS) { fallbackModel.generateContent(prompt).text.orEmpty() }
                }
            }

            if (responseText.isBlank()) {
                return@withContext Result.failure(IllegalStateException("A IA não retornou o perfil do canal. Tente novamente."))
            }

            val obj = JSONObject(responseText)
            val rawPrimary = obj.optString("primaryCategoryId", "24").trim()
            val primaryCat = if (rawPrimary in VALID_CATEGORY_IDS) rawPrimary else "24"
            val secArr = obj.optJSONArray("secondaryCategoryIds")
            val secondaryCats = if (secArr != null) {
                (0 until secArr.length())
                    .mapNotNull { secArr.optString(it).trim().takeIf { id -> id in VALID_CATEGORY_IDS && id != primaryCat } }
                    .distinct()
                    .take(2)
            } else emptyList()
            val kwArr = obj.optJSONArray("searchKeywords")
            val keywords = if (kwArr != null) {
                (0 until kwArr.length())
                    .mapNotNull { kwArr.optString(it).trim().takeIf(String::isNotBlank) }
                    .distinct()
                    .take(4)
            } else emptyList()

            Result.success(
                ChannelMatchProfile(
                    inputRaw = rawInput.trim(),
                    channelId = info.channelId,
                    channelTitle = info.title,
                    channelHandle = info.handle,
                    countryCode = info.countryCode,
                    subscriberCount = info.subscriberCount,
                    thumbnailUrl = info.thumbnailUrl,
                    detectedNiche = obj.optString("detectedNiche", "").ifBlank { NicheCategory.labelForId(primaryCat) },
                    primaryCategoryId = primaryCat,
                    secondaryCategoryIds = secondaryCats,
                    searchKeywords = keywords,
                    contentTone = obj.optString("contentTone", ""),
                    audienceProfile = obj.optString("audienceProfile", ""),
                    whyTheseMatch = obj.optString("whyTheseMatch", ""),
                    matchedAtMillis = System.currentTimeMillis(),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Channel niche analysis failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Falha ao identificar o nicho do canal."))
        }
    }
}
