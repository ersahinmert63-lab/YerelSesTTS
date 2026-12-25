package com.antigravity.yerelses.data

import android.content.Context
import com.antigravity.yerelses.model.ExpressionLevel
import com.antigravity.yerelses.model.QualityPreset
import com.antigravity.yerelses.model.YerelSesSettings
import com.antigravity.yerelses.model.YerelVoice

class YerelPrefs(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): YerelSesSettings {
        val voice = YerelVoice.fromVoiceName(prefs.getString(KEY_VOICE, YerelVoice.TR_M1.voiceName))
            ?: YerelVoice.TR_M1
        val exprRaw = prefs.getString(KEY_EXPRESSION, ExpressionLevel.EXPRESSIVE.name)
        val expr = ExpressionLevel.entries.firstOrNull { it.name == exprRaw }
            ?: ExpressionLevel.EXPRESSIVE

        return YerelSesSettings(
            selectedVoice = voice,
            speechSpeed = prefs.getFloat(KEY_SPEED, 1.0f).coerceIn(0.6f, 1.9f),
            qualitySteps = prefs.getInt(KEY_STEPS, QualityPreset.BALANCED.steps).coerceIn(2, 16),
            expressionLevel = expr,
            autoDetectLanguage = prefs.getBoolean(KEY_AUTO_LANG, true),
            voiceBlend = prefs.getFloat(KEY_VOICE_BLEND, 0.0f).coerceIn(0f, 0.45f),
            styleIntensity = prefs.getFloat(KEY_STYLE_INTENSITY, 1.0f).coerceIn(0.80f, 1.25f),
            dialogueVoiceShift = prefs.getBoolean(KEY_DIALOGUE_SHIFT, true),
            usePronunciationDict = prefs.getBoolean(KEY_USE_PRON_DICT, true),
            useXnnpack = prefs.getBoolean(KEY_USE_XNNPACK, true)
        )
    }

    fun save(settings: YerelSesSettings) {
        prefs.edit()
            .putString(KEY_VOICE, settings.selectedVoice.voiceName)
            .putFloat(KEY_SPEED, settings.speechSpeed)
            .putInt(KEY_STEPS, settings.qualitySteps)
            .putString(KEY_EXPRESSION, settings.expressionLevel.name)
            .putBoolean(KEY_AUTO_LANG, settings.autoDetectLanguage)
            .putFloat(KEY_VOICE_BLEND, settings.voiceBlend)
            .putFloat(KEY_STYLE_INTENSITY, settings.styleIntensity)
            .putBoolean(KEY_DIALOGUE_SHIFT, settings.dialogueVoiceShift)
            .putBoolean(KEY_USE_PRON_DICT, settings.usePronunciationDict)
            .putBoolean(KEY_USE_XNNPACK, settings.useXnnpack)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "yerelses_prefs"
        private const val KEY_VOICE = "selected_voice"
        private const val KEY_SPEED = "speech_speed"
        private const val KEY_STEPS = "quality_steps"
        private const val KEY_EXPRESSION = "expression_level"
        private const val KEY_AUTO_LANG = "auto_detect_lang"
        private const val KEY_VOICE_BLEND = "voice_blend"
        private const val KEY_STYLE_INTENSITY = "style_intensity"
        private const val KEY_DIALOGUE_SHIFT = "dialogue_voice_shift"
        private const val KEY_USE_PRON_DICT = "use_pronunciation_dict"
        private const val KEY_USE_XNNPACK = "use_xnnpack"
    }
}
