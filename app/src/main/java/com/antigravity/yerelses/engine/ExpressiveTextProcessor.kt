package com.antigravity.yerelses.engine

import com.antigravity.yerelses.data.PronunciationDictionary
import com.antigravity.yerelses.model.ExpressionLevel
import com.antigravity.yerelses.model.PronunciationRule
import org.json.JSONArray
import java.io.File
import java.text.Normalizer
import kotlin.math.max

data class ExpressiveChunk(
    val text: String,
    val speedMultiplier: Float,
    val pauseAfterSec: Float,
    val isDialogue: Boolean = false
)

class ExpressiveTextProcessor(unicodeIndexerFile: File) {

    private val indexer: LongArray

    init {
        val raw = unicodeIndexerFile.readText(Charsets.UTF_8)
        val arr = JSONArray(raw)
        indexer = LongArray(arr.length()) { i -> arr.optLong(i, -1L) }
    }

    fun preprocessAndTokenize(text: String, lang: String): Pair<LongArray, FloatArray> {
        val cleanLang = if (lang == "tr" || lang == "en") lang else "en"
        val normalized = preprocessText(text, cleanLang)
        val wrapped = "<$cleanLang>$normalized</$cleanLang>"

        val ids = ArrayList<Long>(wrapped.length)
        var i = 0
        while (i < wrapped.length) {
            val cp = wrapped.codePointAt(i)
            i += Character.charCount(cp)
            if (cp in indexer.indices) {
                val mapped = indexer[cp]
                if (mapped >= 0L) {
                    ids.add(mapped)
                }
            }
        }
        if (ids.isEmpty()) {
            val dotIdx = '.'.code
            if (dotIdx in indexer.indices && indexer[dotIdx] >= 0L) {
                ids.add(indexer[dotIdx])
            } else {
                ids.add(0L)
            }
        }
        val textIds = LongArray(ids.size) { ids[it] }
        val textMask = FloatArray(ids.size) { 1.0f }
        return textIds to textMask
    }

    fun splitIntoExpressiveChunks(
        rawText: String,
        expressionLevel: ExpressionLevel,
        dialogueVoiceShift: Boolean = true,
        pronunciationRules: List<PronunciationRule> = emptyList(),
        lang: String = "tr",
        maxLen: Int = MAX_CHUNK_CHARS
    ): List<ExpressiveChunk> {
        var prepared = rawText.trim()
        if (prepared.isEmpty()) return emptyList()

        if (lang == "tr" && pronunciationRules.isNotEmpty()) {
            prepared = PronunciationDictionary.apply(prepared, pronunciationRules)
        }

        val paragraphs = prepared.split(Regex("\\n\\s*\\n"))
        val segments = mutableListOf<Pair<String, Boolean>>() // text to isDialogue

        for (para in paragraphs) {
            val cleanPara = para.replace(Regex("\\s+"), " ").trim()
            if (cleanPara.isEmpty()) continue

            if (dialogueVoiceShift) {
                val splitByQuotes = splitNarrationAndDialogue(cleanPara)
                for ((segText, isDlg) in splitByQuotes) {
                    for (sub in chunkByLength(segText, maxLen)) {
                        segments += sub to isDlg
                    }
                }
            } else {
                for (sub in chunkByLength(cleanPara, maxLen)) {
                    segments += sub to false
                }
            }
        }

        val v = expressionLevel.prosodyVariance
        val baseRate = expressionLevel.baseRateMultiplier
        val basePause = expressionLevel.pauseDurationSec

        return segments.mapIndexed { idx, (chunk, isDialogue) ->
            val hasExclaim = chunk.contains('!')
            val hasQuestion = chunk.contains('?')
            val hasEllipsis = chunk.contains("…") || chunk.contains("...")
            val nextIsDifferentSpeaker = idx < segments.lastIndex && segments[idx + 1].second != isDialogue

            val speedMult = when {
                hasEllipsis -> baseRate - v * 0.85f
                hasExclaim && isDialogue -> baseRate + v * 0.90f
                hasExclaim -> baseRate + v * 0.55f
                hasQuestion && isDialogue -> baseRate - v * 0.15f
                hasQuestion -> baseRate - v * 0.25f
                isDialogue -> baseRate + v * 0.30f
                else -> baseRate
            }.coerceIn(0.84f, 1.16f)

            val pauseAfter = when {
                nextIsDifferentSpeaker -> max(0.18f, basePause * 0.85f)
                hasEllipsis -> basePause + 0.18f
                hasQuestion -> basePause + 0.10f
                hasExclaim -> basePause + 0.08f
                else -> basePause
            }.coerceIn(0.12f, 0.55f)

            ExpressiveChunk(
                text = chunk,
                speedMultiplier = speedMult,
                pauseAfterSec = pauseAfter,
                isDialogue = isDialogue
            )
        }
    }

    private fun splitNarrationAndDialogue(paragraph: String): List<Pair<String, Boolean>> {
        val result = mutableListOf<Pair<String, Boolean>>()
        val matches = QUOTE_REGEX.findAll(paragraph).toList()
        if (matches.isEmpty()) {
            return listOf(paragraph to false)
        }
        var cursor = 0
        for (m in matches) {
            if (m.range.first > cursor) {
                val before = paragraph.substring(cursor, m.range.first).trim()
                if (before.isNotEmpty() && before.any { it.isLetterOrDigit() }) {
                    result += before to false
                }
            }
            val inner = m.value.trim('"', '“', '”', ' ').trim()
            if (inner.isNotEmpty() && inner.any { it.isLetterOrDigit() }) {
                result += inner to true
            }
            cursor = m.range.last + 1
        }
        if (cursor < paragraph.length) {
            val tail = paragraph.substring(cursor).trim()
            if (tail.isNotEmpty() && tail.any { it.isLetterOrDigit() }) {
                result += tail to false
            }
        }
        return if (result.isEmpty()) listOf(paragraph to false) else result
    }

    private fun chunkByLength(text: String, maxLen: Int): List<String> {
        if (text.length <= maxLen) return listOf(text)
        val rawChunks = mutableListOf<String>()
        val sentences = splitSentences(text)
        val buf = StringBuilder()
        for (s in sentences) {
            val cleanS = s.trim()
            if (cleanS.isEmpty()) continue
            if (cleanS.length > maxLen) {
                if (buf.isNotEmpty()) {
                    rawChunks += buf.toString().trim()
                    buf.setLength(0)
                }
                rawChunks += splitLongSentence(cleanS, maxLen)
                continue
            }
            if (buf.isNotEmpty() && buf.length + cleanS.length + 1 > maxLen) {
                rawChunks += buf.toString().trim()
                buf.setLength(0)
            }
            if (buf.isNotEmpty()) buf.append(' ')
            buf.append(cleanS)
        }
        if (buf.isNotEmpty()) rawChunks += buf.toString().trim()
        return rawChunks
    }

    fun detectLanguage(text: String, fallbackLang: String): String {
        val sample = text.take(400)
        val hasTurkishChars = sample.any { it in TURKISH_CHARS }
        if (hasTurkishChars) return "tr"

        val words = sample.lowercase().split(Regex("[^a-z]+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return fallbackLang

        val trScore = words.count { it in TURKISH_WORDS }
        val enScore = words.count { it in ENGLISH_WORDS }
        return when {
            trScore >= 2 && trScore > enScore -> "tr"
            enScore >= 2 && enScore > trScore -> "en"
            else -> fallbackLang
        }
    }

    private fun preprocessText(raw: String, lang: String): String {
        var text = Normalizer.normalize(raw, Normalizer.Form.NFKD)
        text = stripEmojis(text)

        val replacements = listOf(
            "–" to "-",
            "‑" to "-",
            "—" to "-",
            "_" to " ",
            "\u201C" to "\"",
            "\u201D" to "\"",
            "\u2018" to "'",
            "\u2019" to "'",
            "´" to "'",
            "`" to "'",
            "[" to " ",
            "]" to " ",
            "|" to " ",
            "/" to " ",
            "#" to " ",
            "→" to " ",
            "←" to " ",
            "…" to "..."
        )
        for ((k, v) in replacements) {
            text = text.replace(k, v)
        }
        text = text.replace(Regex("[♥☆♡©\\\\*]"), "")

        if (lang == "tr") {
            text = text.replace("%", " yüzde ")
                .replace("&", " ve ")
                .replace("@", " et ")
        } else {
            text = text.replace("@", " at ")
                .replace("&", " and ")
                .replace("e.g.,", "for example, ")
                .replace("i.e.,", "that is, ")
        }

        text = text.replace(" ,", ",")
            .replace(" .", ".")
            .replace(" !", "!")
            .replace(" ?", "?")
            .replace(" ;", ";")
            .replace(" :", ":")
            .replace(" '", "'")

        while (text.contains("\"\"")) text = text.replace("\"\"", "\"")
        while (text.contains("''")) text = text.replace("''", "'")

        text = text.replace(Regex("\\s+"), " ").trim()
        if (text.isNotEmpty() && !text.matches(TERMINAL_PUNCT_REGEX)) {
            text += "."
        }
        return text
    }

    private fun splitSentences(text: String): List<String> {
        val result = mutableListOf<String>()
        val parts = Regex("(?<=[.?!…])\\s+").split(text)
        for (part in parts) {
            val clean = part.trim()
            if (clean.isNotEmpty()) result += clean
        }
        return if (result.isEmpty()) listOf(text) else result
    }

    private fun splitLongSentence(sentence: String, maxLen: Int): List<String> {
        val out = mutableListOf<String>()
        val clauses = sentence.split(",")
        val buf = StringBuilder()
        for (clause in clauses) {
            val clean = clause.trim()
            if (clean.isEmpty()) continue
            if (clean.length > maxLen) {
                if (buf.isNotEmpty()) {
                    out += buf.toString().trim()
                    buf.setLength(0)
                }
                val wordBuf = StringBuilder()
                for (word in clean.split(Regex("\\s+"))) {
                    if (wordBuf.isNotEmpty() && wordBuf.length + word.length + 1 > maxLen) {
                        out += wordBuf.toString().trim()
                        wordBuf.setLength(0)
                    }
                    if (wordBuf.isNotEmpty()) wordBuf.append(' ')
                    wordBuf.append(word)
                }
                if (wordBuf.isNotEmpty()) out += wordBuf.toString().trim()
                continue
            }
            if (buf.isNotEmpty() && buf.length + clean.length + 2 > maxLen) {
                out += buf.toString().trim()
                buf.setLength(0)
            }
            if (buf.isNotEmpty()) buf.append(", ")
            buf.append(clean)
        }
        if (buf.isNotEmpty()) out += buf.toString().trim()
        return out
    }

    private fun stripEmojis(text: String): String {
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            val isEmoji = cp in 0x1F600..0x1F64F ||
                cp in 0x1F300..0x1F5FF ||
                cp in 0x1F680..0x1F6FF ||
                cp in 0x1F700..0x1F77F ||
                cp in 0x1F780..0x1F7FF ||
                cp in 0x1F800..0x1F8FF ||
                cp in 0x1F900..0x1F9FF ||
                cp in 0x1FA00..0x1FA6F ||
                cp in 0x1FA70..0x1FAFF ||
                cp in 0x2600..0x26FF ||
                cp in 0x2700..0x27BF ||
                cp in 0x1F1E6..0x1F1FF
            if (!isEmoji) sb.appendCodePoint(cp)
        }
        return sb.toString()
    }

    companion object {
        private const val MAX_CHUNK_CHARS = 240
        private val QUOTE_REGEX = Regex("“[^”]{2,}”|\"[^\"]{2,}\"")
        private val TERMINAL_PUNCT_REGEX = Regex(".*[.!?;:,'\"\\)\\]}…。」』】〉》›»]$")
        private val TURKISH_CHARS = setOf('ç', 'ğ', 'ı', 'ö', 'ş', 'ü', 'Ç', 'Ğ', 'İ', 'Ö', 'Ş', 'Ü')
        private val TURKISH_WORDS = setOf(
            "ve", "bir", "bu", "ile", "olan", "ama", "cok", "gibi", "icin", "degil",
            "daha", "kadar", "sonra", "once", "beni", "seni", "merhaba", "ben", "sen"
        )
        private val ENGLISH_WORDS = setOf(
            "the", "and", "is", "are", "was", "were", "that", "this", "with", "from",
            "your", "have", "hello", "you", "for", "not", "but", "into", "about"
        )
    }
}
