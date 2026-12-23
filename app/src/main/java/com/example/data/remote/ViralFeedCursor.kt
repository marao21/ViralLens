package com.example.data.remote

import com.example.data.model.NicheCategory
import com.example.data.model.ViralVideo
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Tracks multi-source pagination across YouTube's `videos?chart=mostPopular`
 * (fast, 1 quota unit per 50 videos) and `search?type=video` across rolling
 * time windows and viral seed queries so users get a virtually infinite feed
 * for any country, category, duration, and view threshold.
 */
data class ViralFeedCursor(
    val trendingPageToken: String? = null,
    val trendingExhausted: Boolean = false,
    val searchPageToken: String? = null,
    val searchWindowIndex: Int = 0,
    val queryIndex: Int = 0,
    val globalCountryCursor: Int = 0,
    val searchQuotaHit: Boolean = false,
    val hasMore: Boolean = true,
)

data class ViralFeedPage(
    val videos: List<ViralVideo>,
    val nextCursor: ViralFeedCursor,
    val warningMessage: String? = null,
)

object ViralSearchSeeds {
    /**
     * Rolling publication windows (in days ago; 0 = unbounded all-time).
     * Starts fresh (last 30d) for trending virals, then widens progressively
     * so every scroll brings new 1M+ view videos without running dry.
     */
    val TIME_WINDOWS_DAYS = listOf(30L, 90L, 180L, 365L, 730L, 1825L, 0L)

    fun publishedAfterIso(windowIndex: Int): String? {
        val days = TIME_WINDOWS_DAYS.getOrNull(windowIndex) ?: return null
        if (days <= 0L) return null
        return Instant.now().minus(days, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString()
    }

    fun relevanceLanguageFor(regionCode: String): String? = when (regionCode.uppercase()) {
        "BR", "PT" -> "pt"
        "US", "GB", "CA", "AU" -> "en"
        "ES", "MX", "AR" -> "es"
        "FR" -> "fr"
        "DE" -> "de"
        "IT" -> "it"
        "JP" -> "ja"
        "KR" -> "ko"
        "HK", "TW" -> "zh"
        else -> null
    }

    /**
     * High-yield viral discovery seeds rotated ONLY after the pure empty-query
     * catalog pass for a time window is exhausted. Index 0 is always "" (broadest).
     */
    fun seedsFor(regionCode: String, categoryId: String): List<String> {
        val lang = relevanceLanguageFor(regionCode)
        if (categoryId != "0" && categoryId.isNotBlank()) {
            val catSeeds = categorySeeds(categoryId, lang)
            return if (NicheCategory.isCustomNiche(categoryId) && catSeeds.isNotEmpty()) {
                catSeeds
            } else {
                listOf("") + catSeeds
            }
        }
        return when (lang) {
            "pt" -> listOf(
                "",
                "como",
                "historia",
                "desafio",
                "segredo",
                "teste",
                "verdade",
                "brasil",
                "documentario",
                "misterio",
                "experimento",
                "explicado",
            )
            "es" -> listOf(
                "",
                "como",
                "historia",
                "reto",
                "secreto",
                "verdad",
                "documental",
                "experimento",
                "misterio",
                "increible",
            )
            "fr" -> listOf(
                "",
                "comment",
                "histoire",
                "defi",
                "secret",
                "experience",
                "documentaire",
                "mystere",
            )
            "de" -> listOf(
                "",
                "wie",
                "geschichte",
                "experiment",
                "geheimnis",
                "doku",
                "warum",
                "test",
            )
            "it" -> listOf(
                "",
                "come",
                "storia",
                "sfida",
                "segreto",
                "esperimento",
                "documentario",
                "mistero",
            )
            "ja" -> listOf("", "検証", "解説", "挑戦", "秘密", "歴史", "世界")
            "ko" -> listOf("", "실험", "챌린지", "이야기", "비밀", "리뷰", "역사")
            "zh" -> listOf("", "挑戰", "實測", "秘密", "故事", "開箱", "世界")
            else -> listOf(
                "",
                "how",
                "challenge",
                "secret",
                "story",
                "experiment",
                "truth",
                "explained",
                "documentary",
                "tested",
                "mystery",
                "survive",
            )
        }
    }

    private fun categorySeeds(categoryId: String, lang: String?): List<String> {
        val isPt = lang == "pt"
        val isEs = lang == "es"
        return when (categoryId) {
            "24" -> if (isPt) listOf("desafio", "experimento", "react", "vlog", "pegadinha", "sobrevivi", "comprei")
            else if (isEs) listOf("reto", "experimento", "reaccion", "vlog", "broma", "sobrevivi")
            else listOf("challenge", "experiment", "reaction", "vlog", "survived", "bought")

            "20" -> if (isPt) listOf("gameplay", "minecraft", "gta", "recorde", "zerei", "desafio", "segredo")
            else if (isEs) listOf("gameplay", "minecraft", "gta", "record", "reto", "secreto")
            else listOf("gameplay", "minecraft", "gta", "speedrun", "challenge", "secret")

            "28" -> if (isPt) listOf("tecnologia", "inteligencia artificial", "celular", "ciencia", "review", "teste")
            else if (isEs) listOf("tecnologia", "inteligencia artificial", "ciencia", "review", "prueba")
            else listOf("tech", "ai", "iphone", "science", "review", "tested")

            "23" -> if (isPt) listOf("comedia", "humor", "stand up", "sketch", "engraçado", "parodia")
            else if (isEs) listOf("comedia", "humor", "stand up", "parodia", "gracioso")
            else listOf("comedy", "stand up", "sketch", "funny", "parody")

            "17" -> if (isPt) listOf("futebol", "gols", "treino", "luta", "corrida", "melhores momentos")
            else if (isEs) listOf("futbol", "goles", "highlights", "entrenamiento", "pelea")
            else listOf("football", "highlights", "training", "fight", "world record")

            "27" -> if (isPt) listOf("historia", "explicado", "como funciona", "documentario", "curiosidades", "financas")
            else if (isEs) listOf("historia", "explicado", "como funciona", "documental", "curiosidades")
            else listOf("explained", "history", "documentary", "how it works", "science", "money")

            "25" -> if (isPt) listOf("reportagem", "documentario", "brasil", "mundo", "entrevista", "investigacao")
            else if (isEs) listOf("reportaje", "documental", "entrevista", "investigacion", "noticias")
            else listOf("documentary", "investigation", "interview", "breaking", "report")

            "26" -> if (isPt) listOf("receita", "dica", "transformacao", "rotina", "maquiagem", "moda", "tutorial")
            else if (isEs) listOf("receta", "tutorial", "transformacion", "rutina", "estilo")
            else listOf("recipe", "tutorial", "transformation", "routine", "style", "diy")

            "22" -> if (isPt) listOf("minha vida", "viagem", "mudanca", "historia real", "vlog", "testei")
            else if (isEs) listOf("viaje", "historia real", "vlog", "mi vida", "probe")
            else listOf("travel", "vlog", "my life", "true story", "day in the life")

            NicheCategory.NICHE_STORIES -> if (isPt) listOf(
                "historia real", "misterio", "caso real", "curiosidades", "documentario", "como aconteceu"
            ) else if (isEs) listOf(
                "historia real", "misterio", "caso real", "documental", "curiosidades"
            ) else listOf(
                "true story", "mystery explained", "untold story", "documentary", "what happened"
            )

            NicheCategory.NICHE_PSYCHOLOGY -> if (isPt) listOf(
                "psicologia", "comportamento humano", "manipulacao", "mente humana", "linguagem corporal", "sinais psicologicos"
            ) else if (isEs) listOf(
                "psicologia", "comportamiento humano", "manipulacion", "mente humana", "lenguaje corporal"
            ) else listOf(
                "psychology", "human behavior", "dark psychology", "body language", "why people"
            )

            NicheCategory.NICHE_HABITS -> if (isPt) listOf(
                "habitos", "produtividade", "disciplina", "dopamina", "rotina matinal", "foco"
            ) else if (isEs) listOf(
                "habitos", "productividad", "disciplina", "dopamina", "rutina"
            ) else listOf(
                "habits", "dopamine detox", "productivity", "discipline", "morning routine"
            )

            NicheCategory.NICHE_FINANCE -> if (isPt) listOf(
                "financas pessoais", "erros financeiros", "dinheiro", "educacao financeira", "cartao de credito", "como economizar"
            ) else if (isEs) listOf(
                "finanzas personales", "errores de dinero", "educacion financiera", "como ahorrar"
            ) else listOf(
                "personal finance", "money mistakes", "saving money", "financial freedom", "credit card"
            )

            NicheCategory.NICHE_TECH_AI -> if (isPt) listOf(
                "inteligencia artificial", "ferramentas ia", "tecnologia", "chatgpt", "automacao", "produtividade ia"
            ) else if (isEs) listOf(
                "inteligencia artificial", "herramientas ia", "tecnologia", "chatgpt"
            ) else listOf(
                "ai tools", "artificial intelligence", "tech explained", "productivity apps", "automation"
            )

            "1" -> if (isPt) listOf("filme", "resumo", "curta", "analise", "cena", "trailer", "animacao")
            else if (isEs) listOf("pelicula", "resumen", "corto", "escena", "animacion", "analisis")
            else listOf("short film", "explained", "movie", "scene", "animation", "trailer")

            else -> emptyList()
        }
    }

    /**
     * High-yield queries proven against the live YouTube Data API to surface
     * small-channel (<100K subs) & medium-channel videos with 1M+ views.
     */
    fun outlierSeedsFor(regionCode: String, categoryId: String): List<String> {
        val lang = relevanceLanguageFor(regionCode)
        if (categoryId != "0" && categoryId.isNotBlank()) {
            val catSeeds = categorySeeds(categoryId, lang)
            if (catSeeds.isNotEmpty()) return catSeeds
        }
        return when (lang) {
            "pt" -> listOf("desafio", "explicado", "documentario", "historia", "experimento", "curiosidades", "teste")
            "es" -> listOf("reto", "documental", "explicado", "historia", "experimento", "misterio")
            "fr" -> listOf("documentaire", "experience", "histoire", "defi", "mystere")
            "de" -> listOf("doku", "experiment", "geschichte", "warum", "test")
            "it" -> listOf("documentario", "esperimento", "storia", "sfida", "mistero")
            "ja" -> listOf("検証", "解説", "挑戦", "歴史", "実験")
            "ko" -> listOf("실험", "챌린지", "이야기", "리뷰", "역사")
            "zh" -> listOf("實測", "挑戰", "故事", "秘密", "開箱")
            else -> listOf("explained", "documentary", "challenge", "story", "experiment", "mystery", "tested")
        }
    }
}
