package com.antigravity.yerelses.model

enum class YerelVoice(
    val voiceName: String,
    val langCode: String,
    val iso3Lang: String,
    val iso3Country: String,
    val localeTag: String,
    val styleFile: String,
    val titleTr: String,
    val subtitleTr: String,
    val sampleText: String
) {
    TR_M1(
        voiceName = "yerelses-tr-m1",
        langCode = "tr",
        iso3Lang = "tur",
        iso3Country = "TUR",
        localeTag = "tr-TR",
        styleFile = "M1.json",
        titleTr = "Türkçe · M1",
        subtitleTr = "Sıcak Erkek Anlatıcı",
        sampleText = "Merhaba! \"Bu API ve PDF desteği tamamen çevrimdışı mı?\" diye sordu. Evet, telefonunda sıfır gecikmeyle ve doğal bir tonla okuyorum!"
    ),
    EN_F1(
        voiceName = "yerelses-en-f1",
        langCode = "en",
        iso3Lang = "eng",
        iso3Country = "USA",
        localeTag = "en-US",
        styleFile = "F1.json",
        titleTr = "English · F1",
        subtitleTr = "Akıcı Kadın Anlatıcı",
        sampleText = "Hello! \"Is this really running completely offline?\" she asked. Yes, warm expressive narration right on your phone!"
    );

    fun opposite(): YerelVoice = if (this == TR_M1) EN_F1 else TR_M1

    companion object {
        fun fromVoiceName(name: String?): YerelVoice? =
            entries.firstOrNull { it.voiceName.equals(name, ignoreCase = true) }

        fun fromLanguage(lang: String?): YerelVoice? {
            if (lang.isNullOrBlank()) return null
            val norm = lang.lowercase()
            return when {
                norm.startsWith("tr") || norm.startsWith("tur") -> TR_M1
                norm.startsWith("en") || norm.startsWith("eng") -> EN_F1
                else -> null
            }
        }
    }
}

enum class ExpressionLevel(
    val labelTr: String,
    val baseRateMultiplier: Float,
    val pauseDurationSec: Float,
    val prosodyVariance: Float
) {
    CALM("Sakin", 0.94f, 0.30f, 0.04f),
    NATURAL("Doğal", 1.00f, 0.22f, 0.02f),
    EXPRESSIVE("İfadeli", 1.02f, 0.25f, 0.08f)
}

enum class QualityPreset(val steps: Int, val labelTr: String) {
    FAST(4, "Hızlı · 4"),
    BALANCED(6, "Dengeli · 6"),
    STUDIO(8, "Stüdyo · 8"),
    ULTRA(10, "Ultra · 10")
}

enum class ScenePreset(
    val labelTr: String,
    val subtitleTr: String,
    val speed: Float,
    val expression: ExpressionLevel,
    val voiceBlend: Float,
    val styleIntensity: Float,
    val dialogueShift: Boolean
) {
    CALM("Sakin", "Yumuşak & Huzurlu", 0.90f, ExpressionLevel.CALM, 0.05f, 0.92f, false),
    NOVEL("Roman", "Edebi & Diyaloglu", 1.00f, ExpressionLevel.EXPRESSIVE, 0.10f, 1.08f, true),
    NEWS("Haber", "Net & Akıcı", 1.08f, ExpressionLevel.NATURAL, 0.00f, 1.00f, false),
    DRAMATIC("Dramatik", "Güçlü & Vurgulu", 0.96f, ExpressionLevel.EXPRESSIVE, 0.22f, 1.20f, true)
}

data class PronunciationRule(
    val pattern: String,
    val replacement: String,
    val enabled: Boolean = true
)

data class YerelSesSettings(
    val selectedVoice: YerelVoice = YerelVoice.TR_M1,
    val speechSpeed: Float = 1.0f,
    val qualitySteps: Int = QualityPreset.BALANCED.steps,
    val expressionLevel: ExpressionLevel = ExpressionLevel.EXPRESSIVE,
    val autoDetectLanguage: Boolean = true,
    val voiceBlend: Float = 0.0f,
    val styleIntensity: Float = 1.0f,
    val dialogueVoiceShift: Boolean = true,
    val usePronunciationDict: Boolean = true,
    val useXnnpack: Boolean = true
)

data class SynthesisStats(
    val audioDurationSec: Float,
    val inferenceTimeSec: Float,
    val rtf: Float,
    val chunkCount: Int,
    val langUsed: String,
    val backendName: String = "CPU",
    val dialogueChunks: Int = 0
)

sealed interface ModelDownloadState {
    data object Checking : ModelDownloadState
    data class Missing(val missingCount: Int, val totalCount: Int) : ModelDownloadState
    data class Downloading(
        val fileName: String,
        val fileIndex: Int,
        val totalFiles: Int,
        val bytesDone: Long,
        val bytesTotal: Long
    ) : ModelDownloadState
    data class Ready(val totalSizeMb: Double) : ModelDownloadState
    data class Error(val message: String) : ModelDownloadState
}
