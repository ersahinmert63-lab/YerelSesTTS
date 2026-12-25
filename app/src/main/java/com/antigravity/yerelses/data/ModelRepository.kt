package com.antigravity.yerelses.data

import android.content.Context
import com.antigravity.yerelses.model.ModelDownloadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class ModelFileSpec(
    val remotePath: String,
    val localName: String,
    val minBytes: Long
)

class ModelRepository(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    val primaryModelsDir: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "models").apply {
            if (!exists()) mkdirs()
        }

    private val fallbackModelsDir: File
        get() = File(context.filesDir, "models")

    fun resolveActiveDir(): File {
        return if (hasAllFiles(primaryModelsDir)) {
            primaryModelsDir
        } else if (hasAllFiles(fallbackModelsDir)) {
            fallbackModelsDir
        } else {
            primaryModelsDir
        }
    }

    fun checkState(): ModelDownloadState {
        val dir = resolveActiveDir()
        val missing = REQUIRED_FILES.filterNot { isValid(File(dir, it.localName), it.minBytes) }
        return if (missing.isEmpty()) {
            val totalBytes = REQUIRED_FILES.sumOf { File(dir, it.localName).length() }
            ModelDownloadState.Ready(totalSizeMb = totalBytes / (1024.0 * 1024.0))
        } else {
            ModelDownloadState.Missing(missing.size, REQUIRED_FILES.size)
        }
    }

    fun isReady(): Boolean = hasAllFiles(primaryModelsDir) || hasAllFiles(fallbackModelsDir)

    suspend fun downloadMissingModels(
        onProgress: (ModelDownloadState.Downloading) -> Unit
    ): Result<ModelDownloadState.Ready> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = primaryModelsDir
            val total = REQUIRED_FILES.size
            REQUIRED_FILES.forEachIndexed { idx, spec ->
                val target = File(dir, spec.localName)
                if (isValid(target, spec.minBytes)) return@forEachIndexed

                val url = "$HF_BASE/${spec.remotePath}"
                val request = Request.Builder().url(url).get().build()
                val tmp = File(dir, "${spec.localName}.tmp")

                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("${spec.localName} indirilemedi (HTTP ${resp.code})")
                    }
                    val body = resp.body ?: throw IllegalStateException("${spec.localName} boş yanıt")
                    val expectedLen = body.contentLength()
                    var downloaded = 0L
                    var lastEmit = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(tmp).use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val r = input.read(buf)
                                if (r <= 0) break
                                out.write(buf, 0, r)
                                downloaded += r
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 120 || downloaded == expectedLen) {
                                    lastEmit = now
                                    onProgress(
                                        ModelDownloadState.Downloading(
                                            fileName = spec.localName,
                                            fileIndex = idx + 1,
                                            totalFiles = total,
                                            bytesDone = downloaded,
                                            bytesTotal = expectedLen.coerceAtLeast(downloaded)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
            }
            val totalBytes = REQUIRED_FILES.sumOf { File(dir, it.localName).length() }
            ModelDownloadState.Ready(totalSizeMb = totalBytes / (1024.0 * 1024.0))
        }
    }

    private fun hasAllFiles(dir: File): Boolean =
        dir.exists() && REQUIRED_FILES.all { isValid(File(dir, it.localName), it.minBytes) }

    private fun isValid(file: File, minBytes: Long): Boolean = file.exists() && file.length() >= minBytes

    companion object {
        private const val HF_BASE = "https://huggingface.co/Supertone/supertonic-3/resolve/main"

        val REQUIRED_FILES: List<ModelFileSpec> = listOf(
            ModelFileSpec("onnx/tts.json", "tts.json", 1_000L),
            ModelFileSpec("onnx/unicode_indexer.json", "unicode_indexer.json", 50_000L),
            ModelFileSpec("voice_styles/M1.json", "M1.json", 50_000L),
            ModelFileSpec("voice_styles/F1.json", "F1.json", 50_000L),
            ModelFileSpec("onnx/duration_predictor.onnx", "duration_predictor.onnx", 1_000_000L),
            ModelFileSpec("onnx/text_encoder.onnx", "text_encoder.onnx", 10_000_000L),
            ModelFileSpec("onnx/vocoder.onnx", "vocoder.onnx", 50_000_000L),
            ModelFileSpec("onnx/vector_estimator.onnx", "vector_estimator.onnx", 100_000_000L)
        )
    }
}
