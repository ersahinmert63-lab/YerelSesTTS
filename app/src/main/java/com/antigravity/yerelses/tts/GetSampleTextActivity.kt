package com.antigravity.yerelses.tts

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import com.antigravity.yerelses.model.YerelVoice

class GetSampleTextActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lang = intent?.getStringExtra("language")
        val voice = YerelVoice.fromLanguage(lang) ?: YerelVoice.TR_M1
        val resultIntent = Intent().apply {
            putExtra(TextToSpeech.Engine.EXTRA_SAMPLE_TEXT, voice.sampleText)
        }
        setResult(TextToSpeech.LANG_AVAILABLE, resultIntent)
        finish()
    }
}
