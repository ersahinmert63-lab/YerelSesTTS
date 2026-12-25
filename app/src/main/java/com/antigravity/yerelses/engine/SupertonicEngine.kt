package com.antigravity.yerelses.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.util.Log
import com.antigravity.yerelses.model.ExpressionLevel
import com.antigravity.yerelses.model.PronunciationRule
import com.antigravity.yerelses.model.SynthesisStats
import com.antigravity.yerelses.model.YerelVoice
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.EnumMap
import java.util.Random
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class SupertonicEngine private constructor() {

    private data class VoiceStyleArrays(
        val ttlData: FloatArray,
        val ttlShape: LongArray,
        val dpData: FloatArray,
        val dpShape: LongArray
    )

    private val inferenceLock = ReentrantLock()
    private var loadedDirPath: String? = null
    private var loadedWithXnnpack: Boolean? = null
    private var env: OrtEnvironment? = null
    private var dpSession: OrtSession? = null
    private var textEncSession: OrtSession? = null
    private var vectorEstSession: OrtSession? = null
    private var vocoderSession: OrtSession? = null
    private var textProcessor: ExpressiveTextProcessor? = null
    private val styles = EnumMap<YerelVoice, VoiceStyleArrays>(YerelVoice::class.java)

    var sampleRate: Int = 44_100
        private set
    var activeBackendName: String = "CPU"
        private set

    private var baseChunkSize: Int = 512
    private var chunkCompressFactor: Int = 6
    private var latentDim: Int = 24

    fun ensureLoaded(modelsDir: File, useXnnpack: Boolean = true) {
        inferenceLock.withLock {
            if (loadedDirPath == modelsDir.absolutePath &&
                loadedWithXnnpack == useXnnpack &&
                dpSession != null &&
                vocoderSession != null
            ) {
                return
            }
            releaseLocked()

            val ttsJson = JSONObject(File(modelsDir, "tts.json").readText(Charsets.UTF_8))
            val ae = ttsJson.getJSONObject("ae")
            val ttl = ttsJson.getJSONObject("ttl")
            sampleRate = ae.getInt("sample_rate")
            baseChunkSize = ae.getInt("base_chunk_size")
            chunkCompressFactor = ttl.getInt("chunk_compress_factor")
            latentDim = ttl.getInt("latent_dim")

            val ortEnv = OrtEnvironment.getEnvironment()

            var backend = "CPU"
            val sessions = if (useXnnpack) {
                runCatching {
                    val xnnOpts = OrtSession.SessionOptions().apply {
                        setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                        setMemoryPatternOptimization(true)
                        addXnnpack(mapOf("intra_op_num_threads" to "4"))
                        setIntraOpNumThreads(1)
                    }
                    try {
                        createSessions(ortEnv, modelsDir, xnnOpts).also {
                            backend = "XNNPACK"
                        }
                    } finally {
                        xnnOpts.close()
                    }
                }.onFailure { ex ->
                    Log.w(TAG, "XNNPACK unavailable, falling back to CPU: ${ex.message}")
                }.getOrNull()
            } else null

            val finalSessions = sessions ?: run {
                val cpuOpts = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(4)
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                    setMemoryPatternOptimization(true)
                }
                try {
                    createSessions(ortEnv, modelsDir, cpuOpts).also {
                        backend = "CPU"
                    }
                } finally {
                    cpuOpts.close()
                }
            }

            val processor = ExpressiveTextProcessor(File(modelsDir, "unicode_indexer.json"))
            styles.clear()
            for (voice in YerelVoice.entries) {
                styles[voice] = loadVoiceStyle(File(modelsDir, voice.styleFile))
            }

            env = ortEnv
            dpSession = finalSessions[0]
            textEncSession = finalSessions[1]
            vectorEstSession = finalSessions[2]
            vocoderSession = finalSessions[3]
            textProcessor = processor
            loadedDirPath = modelsDir.absolutePath
            loadedWithXnnpack = useXnnpack
            activeBackendName = backend
        }
    }

    private fun createSessions(
        ortEnv: OrtEnvironment,
        modelsDir: File,
        opts: OrtSession.SessionOptions
    ): Array<OrtSession> {
        val created = mutableListOf<OrtSession>()
        return try {
            val dp = ortEnv.createSession(File(modelsDir, "duration_predictor.onnx").absolutePath, opts)
            created += dp
            val te = ortEnv.createSession(File(modelsDir, "text_encoder.onnx").absolutePath, opts)
            created += te
            val ve = ortEnv.createSession(File(modelsDir, "vector_estimator.onnx").absolutePath, opts)
            created += ve
            val vo = ortEnv.createSession(File(modelsDir, "vocoder.onnx").absolutePath, opts)
            created += vo
            arrayOf(dp, te, ve, vo)
        } catch (t: Throwable) {
            created.forEach { runCatching { it.close() } }
            throw t
        }
    }

    fun synthesizeStreaming(
        modelsDir: File,
        text: String,
        requestedVoice: YerelVoice,
        speechSpeed: Float,
        qualitySteps: Int,
        expressionLevel: ExpressionLevel,
        autoDetectLanguage: Boolean,
        voiceBlend: Float = 0.0f,
        styleIntensity: Float = 1.0f,
        dialogueVoiceShift: Boolean = true,
        useXnnpack: Boolean = true,
        pronunciationRules: List<PronunciationRule> = emptyList(),
        isCancelled: () -> Boolean,
        onPcmChunk: (ByteArray) -> Unit
    ): SynthesisStats {
        ensureLoaded(modelsDir, useXnnpack)

        val processor = textProcessor ?: error("Metin işleyici hazır değil.")
        val lang = if (autoDetectLanguage) {
            processor.detectLanguage(text, requestedVoice.langCode)
        } else {
            requestedVoice.langCode
        }
        val activeVoice = if (autoDetectLanguage) {
            if (lang == "tr") YerelVoice.TR_M1 else YerelVoice.EN_F1
        } else {
            requestedVoice
        }

        val chunks = processor.splitIntoExpressiveChunks(
            rawText = text,
            expressionLevel = expressionLevel,
            dialogueVoiceShift = dialogueVoiceShift,
            pronunciationRules = pronunciationRules,
            lang = lang
        )
        if (chunks.isEmpty()) {
            return SynthesisStats(0f, 0f, 0f, 0, lang, activeBackendName, 0)
        }

        val dialogueChunkCount = chunks.count { it.isDialogue }
        val startTimeNs = System.nanoTime()
        var totalAudioSamples = 0L
        val steps = qualitySteps.coerceIn(2, 16)
        val baseSpeed = speechSpeed.coerceIn(0.6f, 1.9f)

        // Double-buffered producer-consumer queue so chunk N+1 synthesizes while chunk N plays
        val queue = ArrayBlockingQueue<ByteArray>(4)
        val producerError = AtomicReference<Throwable?>(null)

        val producer = Thread {
            try {
                inferenceLock.withLock {
                    val ortEnv = env ?: error("ONNX ortamı hazır değil.")
                    val primaryStyle = styles[activeVoice] ?: error("Ses stili bulunamadı: ${activeVoice.styleFile}")
                    val secondaryStyle = styles[activeVoice.opposite()] ?: primaryStyle

                    val narratorMixed = buildBlendedStyle(
                        primary = primaryStyle,
                        secondary = secondaryStyle,
                        blend = voiceBlend.coerceIn(0f, 0.45f),
                        intensity = styleIntensity.coerceIn(0.80f, 1.25f)
                    )
                    val narratorTtl = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(narratorMixed.ttlData), narratorMixed.ttlShape)
                    val narratorDp = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(narratorMixed.dpData), narratorMixed.dpShape)

                    val needDialogue = dialogueVoiceShift && dialogueChunkCount > 0
                    val dialogueMixed = if (needDialogue) {
                        buildBlendedStyle(
                            primary = primaryStyle,
                            secondary = secondaryStyle,
                            blend = (voiceBlend + 0.24f).coerceAtMost(0.55f),
                            intensity = (styleIntensity + 0.06f).coerceAtMost(1.25f)
                        )
                    } else null
                    val dlgTtl = dialogueMixed?.let {
                        OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(it.ttlData), it.ttlShape)
                    }
                    val dlgDp = dialogueMixed?.let {
                        OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(it.dpData), it.dpShape)
                    }

                    try {
                        chunks.forEachIndexed { idx, chunk ->
                            if (isCancelled()) return@forEachIndexed
                            val effectiveSpeed = (baseSpeed * chunk.speedMultiplier).coerceIn(0.55f, 2.1f)
                            val useTtl = if (chunk.isDialogue && dlgTtl != null) dlgTtl else narratorTtl
                            val useDp = if (chunk.isDialogue && dlgDp != null) dlgDp else narratorDp

                            val pcmSamples = inferSingleChunk(
                                ortEnv = ortEnv,
                                processor = processor,
                                ttlTensor = useTtl,
                                dpStyleTensor = useDp,
                                text = chunk.text,
                                lang = lang,
                                totalSteps = steps,
                                speed = effectiveSpeed,
                                isCancelled = isCancelled
                            )
                            if (isCancelled() || pcmSamples == null) return@forEachIndexed

                            applyEdgeFade(pcmSamples, sampleRate, fadeMs = 8)
                            val pcmBytes = floatsToPcm16Le(pcmSamples)
                            totalAudioSamples += pcmSamples.size
                            enqueueCancellable(queue, pcmBytes, isCancelled)

                            if (idx < chunks.lastIndex && !isCancelled()) {
                                val silenceSamples = (chunk.pauseAfterSec * sampleRate).toInt().coerceAtLeast(0)
                                if (silenceSamples > 0) {
                                    totalAudioSamples += silenceSamples
                                    enqueueCancellable(queue, ByteArray(silenceSamples * 2), isCancelled)
                                }
                            }
                        }
                    } finally {
                        runCatching { dlgTtl?.close() }
                        runCatching { dlgDp?.close() }
                        runCatching { narratorTtl.close() }
                        runCatching { narratorDp.close() }
                    }
                }
            } catch (t: Throwable) {
                producerError.set(t)
            } finally {
                // Always signal consumer to finish
                while (!queue.offer(END_OF_STREAM, 50, TimeUnit.MILLISECONDS)) {
                    if (isCancelled()) {
                        queue.clear()
                        queue.offer(END_OF_STREAM)
                        break
                    }
                }
            }
        }.apply {
            isDaemon = true
            name = "YerelSes-Producer"
            start()
        }

        try {
            while (!isCancelled()) {
                val item = queue.poll(100, TimeUnit.MILLISECONDS) ?: continue
                if (item === END_OF_STREAM) break
                onPcmChunk(item)
            }
        } finally {
            producer.join(if (isCancelled()) 1500 else 5000)
        }

        producerError.get()?.let { if (!isCancelled()) throw it }

        val elapsedSec = ((System.nanoTime() - startTimeNs) / 1_000_000_000.0).toFloat()
        val audioSec = totalAudioSamples.toFloat() / sampleRate.toFloat()
        val rtf = if (audioSec > 0.01f) elapsedSec / audioSec else 0f
        return SynthesisStats(
            audioDurationSec = audioSec,
            inferenceTimeSec = elapsedSec,
            rtf = rtf,
            chunkCount = chunks.size,
            langUsed = lang,
            backendName = activeBackendName,
            dialogueChunks = dialogueChunkCount
        )
    }

    private fun enqueueCancellable(
        queue: ArrayBlockingQueue<ByteArray>,
        data: ByteArray,
        isCancelled: () -> Boolean
    ) {
        while (!isCancelled()) {
            if (queue.offer(data, 80, TimeUnit.MILLISECONDS)) return
        }
    }

    private fun buildBlendedStyle(
        primary: VoiceStyleArrays,
        secondary: VoiceStyleArrays,
        blend: Float,
        intensity: Float
    ): VoiceStyleArrays {
        val ttl = blendAndScale(primary.ttlData, secondary.ttlData, blend, intensity)
        val dp = blendAndScale(primary.dpData, secondary.dpData, blend, intensity)
        return VoiceStyleArrays(ttl, primary.ttlShape, dp, primary.dpShape)
    }

    private fun blendAndScale(
        a: FloatArray,
        b: FloatArray,
        blend: Float,
        intensity: Float
    ): FloatArray {
        val n = min(a.size, b.size)
        val inv = 1f - blend
        val out = FloatArray(a.size)
        var sum = 0.0
        for (i in 0 until n) {
            val mixed = a[i] * inv + b[i] * blend
            out[i] = mixed
            sum += mixed
        }
        for (i in n until a.size) {
            out[i] = a[i]
            sum += a[i]
        }
        if (kotlin.math.abs(intensity - 1.0f) > 0.005f && out.isNotEmpty()) {
            val mean = (sum / out.size).toFloat()
            for (i in out.indices) {
                out[i] = mean + (out[i] - mean) * intensity
            }
        }
        return out
    }

    private fun inferSingleChunk(
        ortEnv: OrtEnvironment,
        processor: ExpressiveTextProcessor,
        ttlTensor: OnnxTensor,
        dpStyleTensor: OnnxTensor,
        text: String,
        lang: String,
        totalSteps: Int,
        speed: Float,
        isCancelled: () -> Boolean
    ): FloatArray? {
        val dp = dpSession ?: return null
        val te = textEncSession ?: return null
        val ve = vectorEstSession ?: return null
        val vo = vocoderSession ?: return null

        val (textIds, textMask) = processor.preprocessAndTokenize(text, lang)
        val seqLen = textIds.size.toLong()
        val textIdsTensor = OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(textIds), longArrayOf(1L, seqLen))
        val textMaskTensor = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(textMask), longArrayOf(1L, 1L, seqLen))

        var dpResult: OrtSession.Result? = null
        var textEncResult: OrtSession.Result? = null
        var totalStepTensor: OnnxTensor? = null
        var latentMaskTensor: OnnxTensor? = null
        var vocoderResult: OrtSession.Result? = null
        var finalLatentTensor: OnnxTensor? = null

        try {
            dpResult = dp.run(
                mapOf(
                    "text_ids" to textIdsTensor,
                    "style_dp" to dpStyleTensor,
                    "text_mask" to textMaskTensor
                )
            )
            val dpVal = dpResult.get(0).value
            val rawDur = when (dpVal) {
                is FloatArray -> dpVal[0]
                is Array<*> -> (dpVal[0] as FloatArray)[0]
                else -> 2.0f
            }
            val duration = max(0.35f, rawDur / speed)
            if (isCancelled()) return null

            textEncResult = te.run(
                mapOf(
                    "text_ids" to textIdsTensor,
                    "style_ttl" to ttlTensor,
                    "text_mask" to textMaskTensor
                )
            )
            val textEmbTensor = textEncResult.get(0) as OnnxTensor
            if (isCancelled()) return null

            val wavLen = max((baseChunkSize * chunkCompressFactor).toLong(), (duration * sampleRate).toLong())
            val chunkSize = baseChunkSize * chunkCompressFactor
            val latentLen = max(1, ((wavLen + chunkSize - 1) / chunkSize).toInt())
            val latDim = latentDim * chunkCompressFactor
            val latentShape = longArrayOf(1L, latDim.toLong(), latentLen.toLong())
            val latentMaskShape = longArrayOf(1L, 1L, latentLen.toLong())

            val latentMask = FloatArray(latentLen) { 1.0f }
            var xt = sampleGaussian(latDim * latentLen)
            latentMaskTensor = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(latentMask), latentMaskShape)
            totalStepTensor = OnnxTensor.createTensor(ortEnv, floatArrayOf(totalSteps.toFloat()))

            for (step in 0 until totalSteps) {
                if (isCancelled()) return null
                val currentStepTensor = OnnxTensor.createTensor(ortEnv, floatArrayOf(step.toFloat()))
                val noisyTensor = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(xt), latentShape)
                var stepResult: OrtSession.Result? = null
                try {
                    stepResult = ve.run(
                        mapOf(
                            "noisy_latent" to noisyTensor,
                            "text_emb" to textEmbTensor,
                            "style_ttl" to ttlTensor,
                            "latent_mask" to latentMaskTensor,
                            "text_mask" to textMaskTensor,
                            "current_step" to currentStepTensor,
                            "total_step" to totalStepTensor
                        )
                    )
                    val outTensor = stepResult.get(0) as OnnxTensor
                    val buf = outTensor.floatBuffer
                    buf.rewind()
                    val nextXt = FloatArray(buf.remaining())
                    buf.get(nextXt)
                    xt = nextXt
                } finally {
                    runCatching { stepResult?.close() }
                    runCatching { currentStepTensor.close() }
                    runCatching { noisyTensor.close() }
                }
            }
            if (isCancelled()) return null

            finalLatentTensor = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(xt), latentShape)
            vocoderResult = vo.run(mapOf("latent" to finalLatentTensor))
            val wavTensor = vocoderResult.get(0) as OnnxTensor
            val wavBuf = wavTensor.floatBuffer
            wavBuf.rewind()
            val fullSamples = FloatArray(wavBuf.remaining())
            wavBuf.get(fullSamples)

            val trimmedLen = min(fullSamples.size, (duration * sampleRate).toInt()).coerceAtLeast(1)
            return if (trimmedLen < fullSamples.size) {
                fullSamples.copyOf(trimmedLen)
            } else {
                fullSamples
            }
        } finally {
            runCatching { vocoderResult?.close() }
            runCatching { finalLatentTensor?.close() }
            runCatching { totalStepTensor?.close() }
            runCatching { latentMaskTensor?.close() }
            runCatching { textEncResult?.close() }
            runCatching { dpResult?.close() }
            runCatching { textMaskTensor.close() }
            runCatching { textIdsTensor.close() }
        }
    }

    private fun loadVoiceStyle(file: File): VoiceStyleArrays {
        val root = JSONObject(file.readText(Charsets.UTF_8))
        val ttlObj = root.getJSONObject("style_ttl")
        val dpObj = root.getJSONObject("style_dp")
        val (ttlData, ttlShape) = flattenStyleTensor(ttlObj)
        val (dpData, dpShape) = flattenStyleTensor(dpObj)
        return VoiceStyleArrays(ttlData, ttlShape, dpData, dpShape)
    }

    private fun flattenStyleTensor(obj: JSONObject): Pair<FloatArray, LongArray> {
        val dimsArr = obj.getJSONArray("dims")
        val shape = LongArray(dimsArr.length()) { dimsArr.getLong(it) }
        val dataNode = obj.getJSONArray("data")
        val out = ArrayList<Float>(shape.fold(1L) { acc, v -> acc * v }.toInt())
        collectFloats(dataNode, out)
        return FloatArray(out.size) { out[it] } to shape
    }

    private fun collectFloats(arr: JSONArray, out: ArrayList<Float>) {
        for (i in 0 until arr.length()) {
            val elem = arr.get(i)
            if (elem is JSONArray) {
                collectFloats(elem, out)
            } else if (elem is Number) {
                out.add(elem.toFloat())
            }
        }
    }

    private fun sampleGaussian(size: Int): FloatArray {
        val rng = Random()
        val arr = FloatArray(size)
        for (i in 0 until size) {
            val u1 = max(1e-10, rng.nextDouble())
            val u2 = rng.nextDouble()
            arr[i] = (sqrt(-2.0 * ln(u1)) * cos(2.0 * Math.PI * u2)).toFloat()
        }
        return arr
    }

    private fun applyEdgeFade(samples: FloatArray, sampleRate: Int, fadeMs: Int) {
        val fadeSamples = min((sampleRate * fadeMs) / 1000, samples.size / 4)
        for (i in 0 until fadeSamples) {
            val g = i.toFloat() / fadeSamples.toFloat()
            samples[i] *= g
            samples[samples.lastIndex - i] *= g
        }
    }

    private fun floatsToPcm16Le(samples: FloatArray): ByteArray {
        val buf = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            val clamped = max(-1.0f, min(1.0f, s))
            buf.putShort((clamped * 32767f).toInt().toShort())
        }
        return buf.array()
    }

    private fun releaseLocked() {
        runCatching { dpSession?.close() }
        runCatching { textEncSession?.close() }
        runCatching { vectorEstSession?.close() }
        runCatching { vocoderSession?.close() }
        dpSession = null
        textEncSession = null
        vectorEstSession = null
        vocoderSession = null
        textProcessor = null
        styles.clear()
        loadedDirPath = null
        loadedWithXnnpack = null
    }

    companion object {
        private const val TAG = "SupertonicEngine"
        private val END_OF_STREAM = ByteArray(0)

        @Volatile
        private var instance: SupertonicEngine? = null

        fun getInstance(): SupertonicEngine =
            instance ?: synchronized(this) {
                instance ?: SupertonicEngine().also { instance = it }
            }
    }
}
