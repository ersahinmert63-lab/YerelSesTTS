package com.antigravity.yerelses.tts

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import android.util.Log
import com.antigravity.yerelses.data.ModelRepository
import com.antigravity.yerelses.data.PronunciationDictionary
import com.antigravity.yerelses.data.YerelPrefs
import com.antigravity.yerelses.engine.SupertonicEngine
import com.antigravity.yerelses.model.YerelVoice
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min

class YerelSesTtsService : TextToSpeechService() {

    private lateinit var prefs: YerelPrefs
    private lateinit var modelRepo: ModelRepository
    private lateinit var dict: PronunciationDictionary
    private val engine by lazy { SupertonicEngine.getInstance() }
    private val generation = AtomicLong(0L)

    @Volatile
    private var currentLang = "tur"
    @Volatile
    private var currentCountry = "TUR"

    override fun onCreate() {
        super.onCreate()
        prefs = YerelPrefs(applicationContext)
        modelRepo = ModelRepository(applicationContext)
        dict = PronunciationDictionary(applicationContext)
    }

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        val norm = lang?.lowercase(Locale.ROOT).orEmpty()
        val normCountry = country?.uppercase(Locale.ROOT).orEmpty()
        return when {
            norm == "tur" || norm == "tr" -> {
                if (normCountry == "TUR" || normCountry == "TR") {
                    TextToSpeech.LANG_COUNTRY_AVAILABLE
                } else {
                    TextToSpeech.LANG_AVAILABLE
                }
            }
            norm == "eng" || norm == "en" -> {
                if (normCountry == "USA" || normCountry == "US" || normCountry == "GBR" || normCountry == "GB") {
                    TextToSpeech.LANG_COUNTRY_AVAILABLE
                } else {
                    TextToSpeech.LANG_AVAILABLE
                }
            }
            else -> TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onGetLanguage(): Array<String> = arrayOf(currentLang, currentCountry, "")

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int {
        val avail = onIsLanguageAvailable(lang, country, variant)
        if (avail >= TextToSpeech.LANG_AVAILABLE) {
            val norm = lang?.lowercase(Locale.ROOT).orEmpty()
            if (norm == "tur" || norm == "tr") {
                currentLang = "tur"
                currentCountry = "TUR"
            } else {
                currentLang = "eng"
                currentCountry = "USA"
            }
        }
        return avail
    }

    override fun onGetVoices(): List<Voice> = listOf(
        Voice(
            YerelVoice.TR_M1.voiceName,
            Locale("tr", "TR"),
            Voice.QUALITY_VERY_HIGH,
            Voice.LATENCY_LOW,
            false,
            setOf("offline", "neural", "expressive", "xnnpack")
        ),
        Voice(
            YerelVoice.EN_F1.voiceName,
            Locale("en", "US"),
            Voice.QUALITY_VERY_HIGH,
            Voice.LATENCY_LOW,
            false,
            setOf("offline", "neural", "expressive", "xnnpack")
        )
    )

    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String {
        val voice = YerelVoice.fromLanguage(lang) ?: prefs.load().selectedVoice
        return voice.voiceName
    }

    override fun onIsValidVoiceName(voiceName: String?): Int =
        if (YerelVoice.fromVoiceName(voiceName) != null) {
            TextToSpeech.SUCCESS
        } else {
            TextToSpeech.ERROR
        }

    override fun onLoadVoice(voiceName: String?): Int {
        val voice = YerelVoice.fromVoiceName(voiceName) ?: return TextToSpeech.ERROR
        currentLang = voice.iso3Lang
        currentCountry = voice.iso3Country
        return TextToSpeech.SUCCESS
    }

    override fun onStop() {
        generation.incrementAndGet()
    }

    override fun onSynthesizeText(request: SynthesisRequest?, callback: SynthesisCallback?) {
        if (request == null || callback == null) return
        val myGen = generation.incrementAndGet()
        val text = request.charSequenceText?.toString()?.trim().orEmpty()
        if (text.isEmpty()) {
            callback.start(44_100, AudioFormat.ENCODING_PCM_16BIT, 1)
            callback.done()
            return
        }

        if (!modelRepo.isReady()) {
            Log.e(TAG, "Supertonic 3 model files are missing.")
            callback.error(TextToSpeech.ERROR_NOT_INSTALLED_YET)
            return
        }

        val settings = prefs.load()
        val requestedVoice = YerelVoice.fromVoiceName(request.voiceName)
            ?: YerelVoice.fromLanguage(request.language)
            ?: settings.selectedVoice

        val reqRate = (request.speechRate.takeIf { it > 0 } ?: 100) / 100f
        val effectiveSpeed = (settings.speechSpeed * reqRate).coerceIn(0.6f, 2.0f)
        val rules = if (settings.usePronunciationDict) dict.loadRules() else emptyList()

        val modelsDir = modelRepo.resolveActiveDir()
        var started = false

        try {
            engine.synthesizeStreaming(
                modelsDir = modelsDir,
                text = text,
                requestedVoice = requestedVoice,
                speechSpeed = effectiveSpeed,
                qualitySteps = settings.qualitySteps,
                expressionLevel = settings.expressionLevel,
                autoDetectLanguage = settings.autoDetectLanguage,
                voiceBlend = settings.voiceBlend,
                styleIntensity = settings.styleIntensity,
                dialogueVoiceShift = settings.dialogueVoiceShift,
                useXnnpack = settings.useXnnpack,
                pronunciationRules = rules,
                isCancelled = { generation.get() != myGen },
                onPcmChunk = { pcmBytes ->
                    if (generation.get() != myGen) return@synthesizeStreaming
                    if (!started) {
                        callback.start(engine.sampleRate, AudioFormat.ENCODING_PCM_16BIT, 1)
                        started = true
                    }
                    val maxBuf = callback.maxBufferSize.coerceAtLeast(1024)
                    var offset = 0
                    while (offset < pcmBytes.size && generation.get() == myGen) {
                        val len = min(maxBuf, pcmBytes.size - offset)
                        val rc = callback.audioAvailable(pcmBytes, offset, len)
                        if (rc != TextToSpeech.SUCCESS) {
                            generation.incrementAndGet()
                            return@synthesizeStreaming
                        }
                        offset += len
                    }
                }
            )
            if (generation.get() == myGen) {
                if (!started) {
                    callback.start(engine.sampleRate, AudioFormat.ENCODING_PCM_16BIT, 1)
                }
                callback.done()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Synthesis failed", t)
            callback.error()
        }
    }

    companion object {
        private const val TAG = "YerelSesTtsService"
    }
}
