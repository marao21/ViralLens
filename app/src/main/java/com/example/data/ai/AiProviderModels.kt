package com.example.data.ai

enum class AiBadgeTier {
    FREE,
    HYBRID,
    PAID,
    DEPENDS,
}

enum class AiProtocol {
    GEMINI_FIREBASE,
    OPENAI_COMPAT,
    ANTHROPIC,
}

enum class AiProviderId(
    val displayName: String,
    val shortName: String,
    val badgeText: String,
    val badgeTier: AiBadgeTier,
    val protocol: AiProtocol,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val needsKey: Boolean,
    val needsBaseUrl: Boolean,
    val helperTip: String,
    val consoleUrl: String,
    val howToGetSteps: List<String>,
) {
    GEMINI(
        displayName = "Google Gemini",
        shortName = "Gemini",
        badgeText = "grátis",
        badgeTier = AiBadgeTier.FREE,
        protocol = AiProtocol.GEMINI_FIREBASE,
        defaultBaseUrl = "",
        defaultModel = "gemini-4-hydrogen",
        needsKey = false,
        needsBaseUrl = false,
        helperTip = "Já integrado via Firebase AI Logic — sem chave para texto/análises (fallback automático p/ gemini-3.5-flash-lite).",
        consoleUrl = "",
        howToGetSteps = listOf(
            "O Google Gemini já funciona pronto dentro do ViralLens sem precisar criar chave.",
            "Para análises, roteiros VIDEO.md, Radar, Match do Canal e chat, é 100% gratuito no plano Spark.",
            "Apenas a geração direta de capa 16:9 no app exige o plano Blaze no Firebase (ou use \"Copiar prompt p/ Gemini\").",
        ),
    ),
    GROQ(
        displayName = "Groq",
        shortName = "Groq",
        badgeText = "grátis",
        badgeTier = AiBadgeTier.FREE,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        needsKey = true,
        needsBaseUrl = false,
        helperTip = "Respostas ultra rápidas com camada gratuita real sem cartão.",
        consoleUrl = "https://console.groq.com/keys",
        howToGetSteps = listOf(
            "Acesse console.groq.com e entre com sua conta Google ou e-mail.",
            "No menu lateral, clique em \"API Keys\".",
            "Toque em \"Create API Key\", dê um nome (ex.: ViralLens) e copie a chave (gsk_...).",
            "Cole aqui, escolha um modelo (ou toque em \"Ver modelos\") e toque em \"Testar\".",
        ),
    ),
    CEREBRAS(
        displayName = "Cerebras",
        shortName = "Cerebras",
        badgeText = "grátis",
        badgeTier = AiBadgeTier.FREE,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.cerebras.ai/v1",
        defaultModel = "llama-3.3-70b",
        needsKey = true,
        needsBaseUrl = false,
        helperTip = "Velocidade altíssima com camada gratuita generosa.",
        consoleUrl = "https://cloud.cerebras.ai/",
        howToGetSteps = listOf(
            "Acesse cloud.cerebras.ai e crie sua conta gratuita.",
            "Abra a aba \"API Keys\" no painel.",
            "Clique em \"Generate API Key\" e copie a chave.",
            "Cole aqui, clique em \"Testar\" e salve para usar nas análises.",
        ),
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        shortName = "OpenRouter",
        badgeText = "grátis e pago",
        badgeTier = AiBadgeTier.HYBRID,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "meta-llama/llama-3.3-70b-instruct:free",
        needsKey = true,
        needsBaseUrl = false,
        helperTip = "Uma chave só para centenas de modelos; os que terminam em :free não cobram.",
        consoleUrl = "https://openrouter.ai/keys",
        howToGetSteps = listOf(
            "Acesse openrouter.ai e crie sua conta (pode entrar com Google).",
            "Vá em \"Keys\" (openrouter.ai/keys) e clique em \"Create Key\".",
            "Copie a chave gerada (sk-or-...).",
            "Cole aqui e toque em \"Ver modelos\" para escolher um modelo com :free (grátis) ou pago.",
        ),
    ),
    OLLAMA(
        displayName = "Ollama (no seu PC)",
        shortName = "Ollama",
        badgeText = "grátis",
        badgeTier = AiBadgeTier.FREE,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "http://192.168.0.10:11434/v1",
        defaultModel = "llama3.1",
        needsKey = false,
        needsBaseUrl = true,
        helperTip = "Roda no seu PC sem chave. No celular, use um túnel HTTPS (ex.: Tailscale/Cloudflare) ou IP da mesma rede.",
        consoleUrl = "https://ollama.com/download",
        howToGetSteps = listOf(
            "Instale o Ollama no computador (ollama.com) e baixe um modelo (ex.: ollama run llama3.1).",
            "Para o celular acessar fora de localhost, exponha com OLLAMA_HOST=0.0.0.0 ou use Tailscale/Cloudflare Tunnel (HTTPS recomendado no Android).",
            "Informe a URL terminando em /v1 e o nome do modelo.",
            "Toque em \"Ver modelos\" ou \"Testar\" para validar a conexão.",
        ),
    ),
    LM_STUDIO(
        displayName = "LM Studio (no seu PC)",
        shortName = "LM Studio",
        badgeText = "grátis",
        badgeTier = AiBadgeTier.FREE,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "http://192.168.0.10:1234/v1",
        defaultModel = "local-model",
        needsKey = false,
        needsBaseUrl = true,
        helperTip = "Roda modelos locais no PC sem chave. Use a URL terminando em /v1 (HTTPS via túnel recomendado no Android).",
        consoleUrl = "https://lmstudio.ai/",
        howToGetSteps = listOf(
            "Instale o LM Studio no PC (lmstudio.ai) e carregue um modelo.",
            "Na aba \"Local Server\", inicie o servidor na porta 1234 (ativando CORS/rede local).",
            "No celular, informe o endereço do PC (preferencialmente HTTPS via Tailscale/Cloudflare) terminando em /v1.",
            "Toque em \"Ver modelos\" e \"Testar\".",
        ),
    ),
    OPENAI(
        displayName = "OpenAI",
        shortName = "OpenAI",
        badgeText = "pago",
        badgeTier = AiBadgeTier.PAID,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        needsKey = true,
        needsBaseUrl = false,
        helperTip = "Modelos GPT oficiais (cobrança por uso na sua conta OpenAI).",
        consoleUrl = "https://platform.openai.com/api-keys",
        howToGetSteps = listOf(
            "Acesse platform.openai.com e faça login.",
            "Adicione créditos em \"Billing\" (obrigatório para a API responder).",
            "Vá em \"API Keys\" → \"Create new secret key\" e copie (sk-...).",
            "Cole aqui, escolha um modelo (ex.: gpt-4o-mini) e toque em \"Testar\".",
        ),
    ),
    ANTHROPIC(
        displayName = "Claude (Anthropic)",
        shortName = "Claude",
        badgeText = "pago",
        badgeTier = AiBadgeTier.PAID,
        protocol = AiProtocol.ANTHROPIC,
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-sonnet-4-20250514",
        needsKey = true,
        needsBaseUrl = false,
        helperTip = "Excelente qualidade de roteiros e estratégia em PT-BR (cobrança por uso).",
        consoleUrl = "https://console.anthropic.com/settings/keys",
        howToGetSteps = listOf(
            "Acesse console.anthropic.com e crie sua conta.",
            "Adicione créditos em \"Billing\".",
            "Abra \"API Keys\" → \"Create Key\" e copie (sk-ant-...).",
            "Cole aqui e toque em \"Testar\".",
        ),
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        shortName = "DeepSeek",
        badgeText = "pago, barato",
        badgeTier = AiBadgeTier.PAID,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        needsKey = true,
        needsBaseUrl = false,
        helperTip = "Custo muito baixo por análise mantendo boa qualidade.",
        consoleUrl = "https://platform.deepseek.com/api_keys",
        howToGetSteps = listOf(
            "Acesse platform.deepseek.com e entre na sua conta.",
            "Coloque um pequeno saldo em \"Top up\".",
            "Vá em \"API keys\" → \"Create new API key\" e copie (sk-...).",
            "Cole aqui, mantenha \"deepseek-chat\" e toque em \"Testar\".",
        ),
    ),
    MISTRAL(
        displayName = "Mistral",
        shortName = "Mistral",
        badgeText = "grátis e pago",
        badgeTier = AiBadgeTier.HYBRID,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.mistral.ai/v1",
        defaultModel = "mistral-small-latest",
        needsKey = true,
        needsBaseUrl = false,
        helperTip = "Tem plano gratuito de experimento (La Plateforme) com verificação de telefone.",
        consoleUrl = "https://console.mistral.ai/api-keys",
        howToGetSteps = listOf(
            "Acesse console.mistral.ai e crie sua conta.",
            "Ative o plano Experiment (grátis) ou adicione créditos.",
            "Vá em \"API Keys\" → \"Create new key\" e copie.",
            "Cole aqui e clique em \"Testar\".",
        ),
    ),
    XAI(
        displayName = "xAI (Grok)",
        shortName = "Grok",
        badgeText = "pago",
        badgeTier = AiBadgeTier.PAID,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.x.ai/v1",
        defaultModel = "grok-3-mini",
        needsKey = true,
        needsBaseUrl = false,
        helperTip = "Acesso oficial aos modelos Grok da xAI.",
        consoleUrl = "https://console.x.ai/",
        howToGetSteps = listOf(
            "Acesse console.x.ai e entre com sua conta X ou e-mail.",
            "Ative cobrança em \"Billing\".",
            "Vá em \"API Keys\" → \"Create API key\" e copie (xai-...).",
            "Cole aqui e clique em \"Testar\".",
        ),
    ),
    TOGETHER(
        displayName = "Together AI",
        shortName = "Together",
        badgeText = "grátis e pago",
        badgeTier = AiBadgeTier.HYBRID,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.together.xyz/v1",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo-Free",
        needsKey = true,
        needsBaseUrl = false,
        helperTip = "Vários modelos open-source (incluindo opções -Free e pagas rápidas).",
        consoleUrl = "https://api.together.ai/settings/api-keys",
        howToGetSteps = listOf(
            "Acesse api.together.ai e crie sua conta.",
            "Vá em Settings → API Keys e copie sua chave.",
            "Cole aqui e toque em \"Ver modelos\" para escolher um modelo grátis ou pago.",
            "Toque em \"Testar\" para validar.",
        ),
    ),
    CUSTOM(
        displayName = "Outro (compatível com OpenAI)",
        shortName = "Outro",
        badgeText = "depende",
        badgeTier = AiBadgeTier.DEPENDS,
        protocol = AiProtocol.OPENAI_COMPAT,
        defaultBaseUrl = "",
        defaultModel = "",
        needsKey = true,
        needsBaseUrl = true,
        helperTip = "Qualquer servidor/API que siga o padrão /v1/chat/completions da OpenAI.",
        consoleUrl = "",
        howToGetSteps = listOf(
            "Copie a URL base do provedor (ex.: https://meu-provedor.com/v1).",
            "Cole sua chave API (se o servidor exigir).",
            "Digite o ID exato do modelo (ou toque em \"Ver modelos\").",
            "Toque em \"Testar\" para confirmar que a resposta JSON funciona.",
        ),
    ),
    ;

    val suggestedModels: List<AiModelOption>
        get() = when (this) {
            GEMINI -> listOf(
                AiModelOption("gemini-4-hydrogen", "Gemini 4 Hydrogen (padrão)", isFree = true),
                AiModelOption("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite (ultra rápido)", isFree = true),
                AiModelOption("gemini-3.8-flash", "Gemini 3.8 Flash", isFree = true),
            )
            GROQ -> listOf(
                AiModelOption("llama-3.3-70b-versatile", "Llama 3.3 70B Versatile", isFree = true),
                AiModelOption("llama-3.1-8b-instant", "Llama 3.1 8B Instant", isFree = true),
                AiModelOption("meta-llama/llama-4-scout-17b-16e-instruct", "Llama 4 Scout 17B", isFree = true),
                AiModelOption("meta-llama/llama-4-maverick-17b-128e-instruct", "Llama 4 Maverick 17B", isFree = true),
                AiModelOption("qwen/qwen3-32b", "Qwen 3 32B", isFree = true),
                AiModelOption("deepseek-r1-distill-llama-70b", "DeepSeek R1 Distill 70B", isFree = true),
                AiModelOption("gemma2-9b-it", "Gemma 2 9B IT", isFree = true),
                AiModelOption("moonshotai/kimi-k2-instruct", "Kimi K2 Instruct", isFree = true),
            )
            CEREBRAS -> listOf(
                AiModelOption("llama-3.3-70b", "Llama 3.3 70B", isFree = true),
                AiModelOption("llama3.1-8b", "Llama 3.1 8B", isFree = true),
                AiModelOption("qwen-3-32b", "Qwen 3 32B", isFree = true),
                AiModelOption("deepseek-r1-distill-llama-70b", "DeepSeek R1 Distill 70B", isFree = true),
            )
            OPENROUTER -> listOf(
                AiModelOption("meta-llama/llama-3.3-70b-instruct:free", "Llama 3.3 70B (:free)", isFree = true),
                AiModelOption("deepseek/deepseek-r1:free", "DeepSeek R1 (:free)", isFree = true),
                AiModelOption("deepseek/deepseek-chat-v3-0324:free", "DeepSeek V3 (:free)", isFree = true),
                AiModelOption("google/gemini-2.0-flash-exp:free", "Gemini 2.0 Flash Exp (:free)", isFree = true),
                AiModelOption("qwen/qwen3-235b-a22b:free", "Qwen 3 235B (:free)", isFree = true),
                AiModelOption("qwen/qwen-2.5-72b-instruct:free", "Qwen 2.5 72B (:free)", isFree = true),
                AiModelOption("mistralai/mistral-small-3.1-24b-instruct:free", "Mistral Small 3.1 (:free)", isFree = true),
                AiModelOption("z-ai/glm-4.5-air:free", "GLM 4.5 Air (:free)", isFree = true),
                AiModelOption("openai/gpt-4o-mini", "OpenAI GPT-4o Mini", isFree = false),
                AiModelOption("openai/gpt-4.1", "OpenAI GPT-4.1", isFree = false),
                AiModelOption("anthropic/claude-sonnet-4", "Claude Sonnet 4", isFree = false),
                AiModelOption("google/gemini-2.5-flash", "Google Gemini 2.5 Flash", isFree = false),
                AiModelOption("x-ai/grok-3-mini-beta", "xAI Grok 3 Mini", isFree = false),
            )
            OLLAMA -> listOf(
                AiModelOption("llama3.1", "Llama 3.1", isFree = true),
                AiModelOption("llama3.2", "Llama 3.2", isFree = true),
                AiModelOption("qwen2.5", "Qwen 2.5", isFree = true),
                AiModelOption("qwen3", "Qwen 3", isFree = true),
                AiModelOption("deepseek-r1:8b", "DeepSeek R1 8B", isFree = true),
                AiModelOption("mistral", "Mistral", isFree = true),
                AiModelOption("gemma3", "Gemma 3", isFree = true),
                AiModelOption("phi4", "Phi-4", isFree = true),
            )
            LM_STUDIO -> listOf(
                AiModelOption("local-model", "Modelo carregado (padrão)", isFree = true),
                AiModelOption("llama-3.2-3b-instruct", "Llama 3.2 3B Instruct", isFree = true),
                AiModelOption("qwen2.5-7b-instruct", "Qwen 2.5 7B Instruct", isFree = true),
                AiModelOption("deepseek-r1-distill-qwen-7b", "DeepSeek R1 Distill Qwen 7B", isFree = true),
                AiModelOption("mistral-7b-instruct-v0.3", "Mistral 7B Instruct", isFree = true),
            )
            OPENAI -> listOf(
                AiModelOption("gpt-4.1", "GPT-4.1", isFree = false),
                AiModelOption("gpt-4.1-mini", "GPT-4.1 Mini", isFree = false),
                AiModelOption("gpt-4.1-nano", "GPT-4.1 Nano", isFree = false),
                AiModelOption("gpt-4o", "GPT-4o", isFree = false),
                AiModelOption("gpt-4o-mini", "GPT-4o Mini", isFree = false),
                AiModelOption("o4-mini", "o4-mini", isFree = false),
                AiModelOption("o3-mini", "o3-mini", isFree = false),
            )
            ANTHROPIC -> listOf(
                AiModelOption("claude-sonnet-4-20250514", "Claude Sonnet 4", isFree = false),
                AiModelOption("claude-opus-4-20250514", "Claude Opus 4", isFree = false),
                AiModelOption("claude-3-7-sonnet-latest", "Claude 3.7 Sonnet", isFree = false),
                AiModelOption("claude-3-5-sonnet-latest", "Claude 3.5 Sonnet", isFree = false),
                AiModelOption("claude-3-5-haiku-latest", "Claude 3.5 Haiku", isFree = false),
            )
            DEEPSEEK -> listOf(
                AiModelOption("deepseek-chat", "DeepSeek Chat (V3)", isFree = false),
                AiModelOption("deepseek-reasoner", "DeepSeek Reasoner (R1)", isFree = false),
            )
            MISTRAL -> listOf(
                AiModelOption("mistral-small-latest", "Mistral Small", isFree = true),
                AiModelOption("open-mistral-nemo", "Open Mistral Nemo", isFree = true),
                AiModelOption("mistral-medium-latest", "Mistral Medium", isFree = false),
                AiModelOption("mistral-large-latest", "Mistral Large", isFree = false),
                AiModelOption("codestral-latest", "Codestral", isFree = false),
                AiModelOption("pixtral-large-latest", "Pixtral Large", isFree = false),
            )
            XAI -> listOf(
                AiModelOption("grok-3", "Grok 3", isFree = false),
                AiModelOption("grok-3-mini", "Grok 3 Mini", isFree = false),
                AiModelOption("grok-3-fast", "Grok 3 Fast", isFree = false),
                AiModelOption("grok-2-latest", "Grok 2", isFree = false),
            )
            TOGETHER -> listOf(
                AiModelOption("meta-llama/Llama-3.3-70B-Instruct-Turbo-Free", "Llama 3.3 70B Turbo Free", isFree = true),
                AiModelOption("deepseek-ai/DeepSeek-R1-Distill-Llama-70B-free", "DeepSeek R1 70B Free", isFree = true),
                AiModelOption("meta-llama/Meta-Llama-3.1-8B-Instruct-Turbo", "Llama 3.1 8B Turbo", isFree = false),
                AiModelOption("Qwen/Qwen2.5-72B-Instruct-Turbo", "Qwen 2.5 72B Turbo", isFree = false),
                AiModelOption("deepseek-ai/DeepSeek-V3", "DeepSeek V3", isFree = false),
                AiModelOption("mistralai/Mixtral-8x22B-Instruct-v0.1", "Mixtral 8x22B", isFree = false),
            )
            CUSTOM -> emptyList()
        }

    companion object {
        fun fromName(name: String?): AiProviderId =
            entries.firstOrNull { it.name == name } ?: GEMINI
    }
}

data class AiProviderConfig(
    val providerId: AiProviderId = AiProviderId.GEMINI,
    val apiKey: String = "",
    val model: String = providerId.defaultModel,
    val baseUrl: String = providerId.defaultBaseUrl,
) {
    val isReady: Boolean
        get() = when (providerId) {
            AiProviderId.GEMINI -> true
            AiProviderId.OLLAMA, AiProviderId.LM_STUDIO -> baseUrl.isNotBlank() && model.isNotBlank()
            AiProviderId.CUSTOM -> baseUrl.isNotBlank() && model.isNotBlank()
            else -> apiKey.isNotBlank() && model.isNotBlank()
        }
}

data class AiModelOption(
    val id: String,
    val label: String = id,
    val isFree: Boolean = id.contains(":free", ignoreCase = true) || id.contains("-free", ignoreCase = true),
)
