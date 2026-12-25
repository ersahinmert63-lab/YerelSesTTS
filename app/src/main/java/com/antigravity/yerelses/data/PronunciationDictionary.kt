package com.antigravity.yerelses.data

import android.content.Context
import com.antigravity.yerelses.model.PronunciationRule
import org.json.JSONArray
import org.json.JSONObject
import java.util.regex.Pattern

class PronunciationDictionary(context: Context) {

    private val prefs = context.getSharedPreferences(YerelPrefs.PREFS_NAME, Context.MODE_PRIVATE)

    fun loadRules(): List<PronunciationRule> {
        val raw = prefs.getString(KEY_RULES, null) ?: return defaultRules()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val p = o.optString("pattern").trim()
                    val r = o.optString("replacement")
                    if (p.isNotEmpty()) {
                        add(PronunciationRule(p, r, o.optBoolean("enabled", true)))
                    }
                }
            }.ifEmpty { defaultRules() }
        }.getOrDefault(defaultRules())
    }

    fun saveRules(rules: List<PronunciationRule>) {
        val arr = JSONArray()
        for (rule in rules) {
            arr.put(
                JSONObject()
                    .put("pattern", rule.pattern)
                    .put("replacement", rule.replacement)
                    .put("enabled", rule.enabled)
            )
        }
        prefs.edit().putString(KEY_RULES, arr.toString()).apply()
    }

    fun resetToDefaults(): List<PronunciationRule> {
        val defaults = defaultRules()
        saveRules(defaults)
        return defaults
    }

    fun toJsonString(rules: List<PronunciationRule>): String {
        val arr = JSONArray()
        for (rule in rules) {
            arr.put(
                JSONObject()
                    .put("pattern", rule.pattern)
                    .put("replacement", rule.replacement)
                    .put("enabled", rule.enabled)
            )
        }
        return JSONObject()
            .put("version", 1)
            .put("rules", arr)
            .toString(2)
    }

    fun parseJsonRules(rawJson: String): Result<List<PronunciationRule>> = runCatching {
        val trimmed = rawJson.trim()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            JSONObject(trimmed).optJSONArray("rules")
                ?: throw IllegalArgumentException("JSON içinde 'rules' dizisi bulunamadı.")
        }
        val list = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val p = o.optString("pattern").trim()
                val r = o.optString("replacement").trim()
                if (p.isNotEmpty() && r.isNotEmpty()) {
                    add(PronunciationRule(p, r, o.optBoolean("enabled", true)))
                }
            }
        }
        if (list.isEmpty()) throw IllegalArgumentException("Geçerli telaffuz kuralı bulunamadı.")
        list
    }

    fun mergeImportedRules(
        existing: List<PronunciationRule>,
        imported: List<PronunciationRule>
    ): List<PronunciationRule> {
        val importedKeys = imported.map { it.pattern.lowercase() }.toSet()
        val kept = existing.filterNot { it.pattern.lowercase() in importedKeys }
        val merged = imported + kept
        saveRules(merged)
        return merged
    }

    companion object {
        private const val KEY_RULES = "pronunciation_rules_json"

        fun defaultRules(): List<PronunciationRule> = listOf(
            PronunciationRule("API", "ey pi ay"),
            PronunciationRule("PDF", "pe de fe"),
            PronunciationRule("TTS", "te te se"),
            PronunciationRule("USB", "yu es bi"),
            PronunciationRule("SSH", "es es eyç"),
            PronunciationRule("AI", "ey ay"),
            PronunciationRule("GPU", "ci pi yu"),
            PronunciationRule("CPU", "si pi yu"),
            PronunciationRule("RAM", "rem"),
            PronunciationRule("GitHub", "git hab"),
            PronunciationRule("sudo", "su do"),
            PronunciationRule("brew", "biruv"),
            PronunciationRule("macOS", "mek o es"),
            PronunciationRule("Wi-Fi", "vay fay"),
            PronunciationRule("Dr.", "Doktor"),
            PronunciationRule("Prof.", "Profesör"),
            PronunciationRule("vb.", "ve benzeri"),
            PronunciationRule("vs.", "vesaire"),
            PronunciationRule("ör.", "örneğin"),
            PronunciationRule("m²", "metrekare")
        )

        fun apply(text: String, rules: List<PronunciationRule>): String {
            var out = text
            for (rule in rules) {
                if (!rule.enabled || rule.pattern.isBlank()) continue
                val pat = rule.pattern.trim()
                val isAlnumWord = pat.all { it.isLetterOrDigit() || it == '_' }
                val regex = if (isAlnumWord) {
                    Regex("(?<![\\p{L}\\p{N}_])${Pattern.quote(pat)}(?![\\p{L}\\p{N}_])", RegexOption.IGNORE_CASE)
                } else {
                    Regex(Pattern.quote(pat), RegexOption.IGNORE_CASE)
                }
                out = regex.replace(out) { rule.replacement }
            }
            return out
        }
    }
}
