package com.antigravity.yerelses.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antigravity.yerelses.data.ModelRepository
import com.antigravity.yerelses.data.PronunciationDictionary
import com.antigravity.yerelses.data.YerelPrefs
import com.antigravity.yerelses.engine.SupertonicEngine
import com.antigravity.yerelses.model.ExpressionLevel
import com.antigravity.yerelses.model.ModelDownloadState
import com.antigravity.yerelses.model.PronunciationRule
import com.antigravity.yerelses.model.SynthesisStats
import com.antigravity.yerelses.model.YerelSesSettings
import com.antigravity.yerelses.model.YerelVoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

data class YerelSesUiState(
    val settings: YerelSesSettings = YerelSesSettings(),
    val modelState: ModelDownloadState = ModelDownloadState.Checking,
    val pronunciationRules: List<PronunciationRule> = emptyList(),
    val activeBackend: String = "XNNPACK",
    val testText: String = YerelVoice.TR_M1.sampleText,
    val isSynthesizing: Boolean = false,
    val isPlaying: Boolean = false,
    val statusText: String = "Hazır",
    val errorText: String? = null,
    val lastStats: SynthesisStats? = null
)

class YerelSesViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = YerelPrefs(application)
    private val modelRepo = ModelRepository(application)
    private val dict = PronunciationDictionary(application)
    private val engine = SupertonicEngine.getInstance()

    private val _uiState = MutableStateFlow(
        prefs.load().let { s ->
            YerelSesUiState(
                settings = s,
                pronunciationRules = dict.loadRules(),
                activeBackend = if (s.useXnnpack) "XNNPACK" else "CPU",
                testText = s.selectedVoice.sampleText
            )
        }
    )
    val uiState: StateFlow<YerelSesUiState> = _uiState.asStateFlow()

    private var playJob: Job? = null
    private var activeTrack: AudioTrack? = null
    private val cancelFlag = AtomicBoolean(false)

    init {
        refreshModels()
    }

    fun refreshModels() {
        viewModelScope.launch(Dispatchers.IO) {
            val state = modelRepo.checkState()
            _uiState.update { it.copy(modelState = state) }
        }
    }

    fun downloadModels() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    errorText = null,
                    statusText = "Modeller indiriliyor…",
                    modelState = ModelDownloadState.Downloading("Başlatılıyor", 0, 8, 0L, 1L)
                )
            }
            val res = modelRepo.downloadMissingModels { prog ->
                _uiState.update { it.copy(modelState = prog) }
            }
            res.onSuccess { ready ->
                _uiState.update {
                    it.copy(
                        modelState = ready,
                        statusText = "%100 Çevrimdışı Hazır"
                    )
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        modelState = ModelDownloadState.Error(ex.localizedMessage ?: "İndirme hatası"),
                        errorText = ex.localizedMessage ?: "Modeller indirilemedi."
                    )
                }
            }
        }
    }

    private fun updateSettings(transform: (YerelSesSettings) -> YerelSesSettings) {
        val updated = transform(_uiState.value.settings)
        prefs.save(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun selectVoice(voice: YerelVoice) {
        updateSettings { it.copy(selectedVoice = voice) }
        _uiState.update { it.copy(testText = voice.sampleText, errorText = null) }
    }

    fun setSpeed(speed: Float) = updateSettings { it.copy(speechSpeed = speed.coerceIn(0.6f, 1.9f)) }

    fun setQualitySteps(steps: Int) = updateSettings { it.copy(qualitySteps = steps.coerceIn(2, 16)) }

    fun setExpression(level: ExpressionLevel) = updateSettings { it.copy(expressionLevel = level) }

    fun setAutoDetectLanguage(enabled: Boolean) = updateSettings { it.copy(autoDetectLanguage = enabled) }

    fun setVoiceBlend(blend: Float) = updateSettings { it.copy(voiceBlend = blend.coerceIn(0f, 0.45f)) }

    fun setStyleIntensity(intensity: Float) = updateSettings { it.copy(styleIntensity = intensity.coerceIn(0.80f, 1.25f)) }

    fun setDialogueVoiceShift(enabled: Boolean) = updateSettings { it.copy(dialogueVoiceShift = enabled) }

    fun setUsePronunciationDict(enabled: Boolean) = updateSettings { it.copy(usePronunciationDict = enabled) }

    fun setUseXnnpack(enabled: Boolean) {
        stopPlayback()
        updateSettings { it.copy(useXnnpack = enabled) }
        _uiState.update { it.copy(activeBackend = if (enabled) "XNNPACK" else "CPU") }
    }

    fun addPronunciationRule(pattern: String, replacement: String) {
        val cleanP = pattern.trim()
        if (cleanP.isEmpty()) return
        val updated = listOf(PronunciationRule(cleanP, replacement.trim(), true)) +
            _uiState.value.pronunciationRules.filterNot { it.pattern.equals(cleanP, ignoreCase = true) }
        dict.saveRules(updated)
        _uiState.update { it.copy(pronunciationRules = updated) }
    }

    fun togglePronunciationRule(index: Int) {
        val current = _uiState.value.pronunciationRules.toMutableList()
        if (index !in current.indices) return
        current[index] = current[index].copy(enabled = !current[index].enabled)
        dict.saveRules(current)
        _uiState.update { it.copy(pronunciationRules = current) }
    }

    fun deletePronunciationRule(index: Int) {
        val current = _uiState.value.pronunciationRules.toMutableList()
        if (index !in current.indices) return
        current.removeAt(index)
        dict.saveRules(current)
        _uiState.update { it.copy(pronunciationRules = current) }
    }

    fun resetPronunciationRules() {
        val defaults = dict.resetToDefaults()
        _uiState.update { it.copy(pronunciationRules = defaults) }
    }

    fun setTestText(text: String) {
        _uiState.update { it.copy(testText = text) }
    }

    fun toggleTestPlayback(voiceOverride: YerelVoice? = null) {
        if (_uiState.value.isSynthesizing || _uiState.value.isPlaying) {
            stopPlayback()
            return
        }

        val voice = voiceOverride ?: _uiState.value.settings.selectedVoice
        if (voiceOverride != null && voiceOverride != _uiState.value.settings.selectedVoice) {
            selectVoice(voiceOverride)
        }

        val text = if (voiceOverride != null) voiceOverride.sampleText else _uiState.value.testText.trim()
        if (text.isEmpty()) {
            _uiState.update { it.copy(errorText = "Lütfen test için bir metin yazın.") }
            return
        }
        if (!modelRepo.isReady()) {
            _uiState.update { it.copy(errorText = "Önce çevrimdışı Supertonic 3 modellerini indirin.") }
            return
        }

        stopPlayback()
        cancelFlag.set(false)
        val settings = _uiState.value.settings
        val rules = if (settings.usePronunciationDict) _uiState.value.pronunciationRules else emptyList()
        val modelsDir = modelRepo.resolveActiveDir()

        _uiState.update {
            it.copy(
                isSynthesizing = true,
                isPlaying = false,
                errorText = null,
                statusText = "${voice.titleTr} hazırlanıyor…"
            )
        }

        playJob = viewModelScope.launch(Dispatchers.IO) {
            val sampleRate = 44_100
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(8192)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 4)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrElse { ex ->
                withContext(Dispatchers.Main.immediate) {
                    _uiState.update {
                        it.copy(
                            isSynthesizing = false,
                            isPlaying = false,
                            errorText = "AudioTrack hatası: ${ex.localizedMessage}"
                        )
                    }
                }
                return@launch
            }

            activeTrack = track
            var started = false

            runCatching {
                val stats = engine.synthesizeStreaming(
                    modelsDir = modelsDir,
                    text = text,
                    requestedVoice = voice,
                    speechSpeed = settings.speechSpeed,
                    qualitySteps = settings.qualitySteps,
                    expressionLevel = settings.expressionLevel,
                    autoDetectLanguage = if (voiceOverride != null) false else settings.autoDetectLanguage,
                    voiceBlend = settings.voiceBlend,
                    styleIntensity = settings.styleIntensity,
                    dialogueVoiceShift = settings.dialogueVoiceShift,
                    useXnnpack = settings.useXnnpack,
                    pronunciationRules = rules,
                    isCancelled = { cancelFlag.get() },
                    onPcmChunk = { pcm ->
                        if (cancelFlag.get()) return@synthesizeStreaming
                        if (!started) {
                            started = true
                            runCatching { track.play() }
                            _uiState.update {
                                it.copy(
                                    isSynthesizing = false,
                                    isPlaying = true,
                                    activeBackend = engine.activeBackendName,
                                    statusText = "${voice.titleTr} konuşuyor · ${engine.activeBackendName}"
                                )
                            }
                        }
                        runCatching { track.write(pcm, 0, pcm.size) }
                    }
                )
                if (!cancelFlag.get()) {
                    _uiState.update {
                        it.copy(
                            isSynthesizing = false,
                            isPlaying = false,
                            activeBackend = stats.backendName,
                            lastStats = stats,
                            statusText = "Tamamlandı · ${"%.2f".format(stats.audioDurationSec)} sn"
                        )
                    }
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isSynthesizing = false,
                        isPlaying = false,
                        errorText = "Sentez hatası: ${ex.localizedMessage ?: ex.javaClass.simpleName}",
                        statusText = "Hata oluştu"
                    )
                }
            }

            runCatching {
                track.stop()
                track.release()
            }
            if (activeTrack === track) activeTrack = null
        }
    }

    fun stopPlayback() {
        cancelFlag.set(true)
        playJob?.cancel()
        playJob = null
        activeTrack?.let { t ->
            runCatching {
                t.pause()
                t.flush()
                t.release()
            }
        }
        activeTrack = null
        _uiState.update {
            it.copy(
                isSynthesizing = false,
                isPlaying = false,
                statusText = if (it.modelState is ModelDownloadState.Ready) "Hazır" else it.statusText
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorText = null) }
    }

    override fun onCleared() {
        stopPlayback()
        super.onCleared()
    }
}
