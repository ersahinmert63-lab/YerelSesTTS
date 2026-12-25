package com.antigravity.yerelses.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antigravity.yerelses.data.ModelRepository
import com.antigravity.yerelses.data.PronunciationDictionary
import com.antigravity.yerelses.data.YerelPrefs
import com.antigravity.yerelses.engine.SupertonicEngine
import com.antigravity.yerelses.model.ExpressionLevel
import com.antigravity.yerelses.model.ModelDownloadState
import com.antigravity.yerelses.model.PronunciationRule
import com.antigravity.yerelses.model.ScenePreset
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
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
    val lastStats: SynthesisStats? = null,
    val isExportingWav: Boolean = false,
    val exportMessage: String? = null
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

    fun applyScenePreset(preset: ScenePreset) {
        updateSettings {
            it.copy(
                speechSpeed = preset.speed,
                expressionLevel = preset.expression,
                voiceBlend = preset.voiceBlend,
                styleIntensity = preset.styleIntensity,
                dialogueVoiceShift = preset.dialogueShift
            )
        }
        _uiState.update { it.copy(statusText = "Sahne: ${preset.labelTr} (${preset.subtitleTr})") }
    }

    fun exportDictionaryToUri(uri: Uri) {
        val json = dict.toJsonString(_uiState.value.pronunciationRules)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Dosya açılamadı.")
            }.onSuccess {
                _uiState.update {
                    it.copy(exportMessage = "Sözlük JSON olarak dışa aktarıldı", errorText = null)
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(errorText = "Sözlük kaydedilemedi: ${ex.localizedMessage ?: "Bilinmiyor"}")
                }
            }
        }
    }

    fun importDictionaryFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: throw IllegalStateException("Dosya okunamadı.")
                val parsed = dict.parseJsonRules(raw).getOrThrow()
                val merged = dict.mergeImportedRules(_uiState.value.pronunciationRules, parsed)
                parsed.size to merged
            }.onSuccess { (importedCount, merged) ->
                _uiState.update {
                    it.copy(
                        pronunciationRules = merged,
                        exportMessage = "$importedCount kural içe aktarıldı",
                        errorText = null
                    )
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(errorText = "JSON içe aktarma hatası: ${ex.localizedMessage ?: "Bilinmiyor"}")
                }
            }
        }
    }

    fun exportTestTextToWav(uri: Uri) {
        val state = _uiState.value
        val text = state.testText.trim()
        if (text.isEmpty()) {
            _uiState.update { it.copy(errorText = "Dışa aktarmak için metin alanı boş olmamalı.") }
            return
        }
        if (!modelRepo.isReady()) {
            _uiState.update { it.copy(errorText = "Önce çevrimdışı Supertonic 3 modellerini indirin.") }
            return
        }
        if (state.isExportingWav) return

        stopPlayback()
        cancelFlag.set(false)
        val settings = state.settings
        val rules = if (settings.usePronunciationDict) state.pronunciationRules else emptyList()
        val modelsDir = modelRepo.resolveActiveDir()
        val tempPcm = File(getApplication<Application>().cacheDir, "yerelses_export_temp.pcm")

        _uiState.update {
            it.copy(
                isExportingWav = true,
                exportMessage = null,
                errorText = null,
                statusText = "WAV dışa aktarılıyor…"
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            var totalPcmBytes = 0L
            runCatching {
                FileOutputStream(tempPcm).use { pcmOut ->
                    engine.synthesizeStreaming(
                        modelsDir = modelsDir,
                        text = text,
                        requestedVoice = settings.selectedVoice,
                        speechSpeed = settings.speechSpeed,
                        qualitySteps = settings.qualitySteps,
                        expressionLevel = settings.expressionLevel,
                        autoDetectLanguage = settings.autoDetectLanguage,
                        voiceBlend = settings.voiceBlend,
                        styleIntensity = settings.styleIntensity,
                        dialogueVoiceShift = settings.dialogueVoiceShift,
                        useXnnpack = settings.useXnnpack,
                        pronunciationRules = rules,
                        isCancelled = { cancelFlag.get() },
                        onPcmChunk = { chunk ->
                            pcmOut.write(chunk)
                            totalPcmBytes += chunk.size
                        }
                    )
                }
                if (totalPcmBytes <= 0L) {
                    throw IllegalStateException("Ses verisi üretilemedi.")
                }

                val sampleRate = 44_100
                val header = buildWavHeader(
                    pcmDataSize = totalPcmBytes,
                    sampleRate = sampleRate,
                    channels = 1,
                    bitsPerSample = 16
                )
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(header)
                    tempPcm.inputStream().use { input ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                        }
                    }
                } ?: throw IllegalStateException("Hedef WAV dosyası açılamadı.")

                val mb = totalPcmBytes / (1024.0 * 1024.0)
                val sec = (totalPcmBytes / 2.0) / sampleRate
                _uiState.update {
                    it.copy(
                        isExportingWav = false,
                        exportMessage = String.format(java.util.Locale.US, "WAV kaydedildi (%.1f sn · %.2f MB)", sec, mb),
                        statusText = "WAV dışa aktarım tamamlandı"
                    )
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isExportingWav = false,
                        errorText = "WAV kaydetme hatası: ${ex.localizedMessage ?: ex.javaClass.simpleName}",
                        statusText = "Hazır"
                    )
                }
            }
            runCatching { if (tempPcm.exists()) tempPcm.delete() }
        }
    }

    private fun buildWavHeader(
        pcmDataSize: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = (channels * (bitsPerSample / 8)).toShort()
        val totalDataLen = pcmDataSize + 36L
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort()) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmDataSize.toInt())
        }.array()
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
