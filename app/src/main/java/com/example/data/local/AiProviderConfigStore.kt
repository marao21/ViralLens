package com.example.data.local

import android.content.Context
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.AiProviderId

private const val PREFS_NAME = "virallens_ai_providers"
private const val KEY_ACTIVE_PROVIDER = "active_provider_id"

class AiProviderConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadActiveProviderId(): AiProviderId =
        AiProviderId.fromName(prefs.getString(KEY_ACTIVE_PROVIDER, AiProviderId.GEMINI.name))

    fun setActiveProviderId(providerId: AiProviderId) {
        prefs.edit().putString(KEY_ACTIVE_PROVIDER, providerId.name).apply()
    }

    fun loadConfig(providerId: AiProviderId): AiProviderConfig {
        val key = prefs.getString(keyFor(providerId, "key"), null)?.trim().orEmpty()
        val model = prefs.getString(keyFor(providerId, "model"), null)?.trim()
            .takeUnless { it.isNullOrBlank() } ?: providerId.defaultModel
        val baseUrl = prefs.getString(keyFor(providerId, "url"), null)?.trim()
            .takeUnless { it.isNullOrBlank() } ?: providerId.defaultBaseUrl
        return AiProviderConfig(
            providerId = providerId,
            apiKey = key,
            model = model,
            baseUrl = baseUrl,
        )
    }

    fun loadActiveConfig(): AiProviderConfig = loadConfig(loadActiveProviderId())

    fun saveConfig(config: AiProviderConfig, makeActive: Boolean = false) {
        val editor = prefs.edit()
        val p = config.providerId
        val cleanedKey = config.apiKey.trim()
        if (cleanedKey.isEmpty()) {
            editor.remove(keyFor(p, "key"))
        } else {
            editor.putString(keyFor(p, "key"), cleanedKey)
        }
        editor.putString(keyFor(p, "model"), config.model.trim())
        editor.putString(keyFor(p, "url"), config.baseUrl.trim())
        if (makeActive) {
            editor.putString(KEY_ACTIVE_PROVIDER, p.name)
        }
        editor.apply()
    }

    fun loadConfiguredProviderIds(): Set<AiProviderId> =
        AiProviderId.entries.filterTo(mutableSetOf()) { id ->
            when (id) {
                AiProviderId.GEMINI -> true
                AiProviderId.OLLAMA, AiProviderId.LM_STUDIO -> {
                    val savedUrl = prefs.getString(keyFor(id, "url"), null)?.trim().orEmpty()
                    savedUrl.isNotBlank()
                }
                else -> loadConfig(id).isReady
            }
        }

    private fun keyFor(providerId: AiProviderId, field: String): String =
        "provider_${providerId.name}_$field"
}
