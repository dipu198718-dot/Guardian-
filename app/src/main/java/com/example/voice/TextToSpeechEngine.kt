package com.example.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.ai.VoicePersonalityEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class TextToSpeechEngine(
    context: Context,
    private val personalityEngine: VoicePersonalityEngine
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _selectedVoiceSummary = MutableStateFlow("Initializing female voice...")
    val selectedVoiceSummary: StateFlow<Boolean> get() = _isSpeaking
    val voiceStatusLabel: StateFlow<String> = _selectedVoiceSummary.asStateFlow()

    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.08f
    private var preferredLocaleTag: String = "hi-IN"
    private var isCallSleepActive: Boolean = false
    private var isNightModeActive: Boolean = false

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isInitialized = true
            applyLocaleAndFemaleVoice(preferredLocaleTag)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                }
            })
        } else {
            _selectedVoiceSummary.value = "System TTS unavailable on device"
        }
    }

    fun updateSettings(rate: Float, pitch: Float, languageTag: String, nightMode: Boolean = isNightModeActive) {
        speechRate = rate.coerceIn(0.6f, 1.6f)
        speechPitch = pitch.coerceIn(0.7f, 1.5f)
        preferredLocaleTag = languageTag
        isNightModeActive = nightMode
        if (isInitialized) {
            val effectiveRate = if (isNightModeActive) minOf(speechRate, 0.90f) else speechRate
            val effectivePitch = if (isNightModeActive) minOf(speechPitch, 0.98f) else speechPitch
            tts?.setSpeechRate(effectiveRate)
            tts?.setPitch(effectivePitch)
            applyLocaleAndFemaleVoice(languageTag)
        }
    }

    fun setCallSleepMode(sleeping: Boolean) {
        isCallSleepActive = sleeping
        if (sleeping) {
            stopSpeaking()
        }
    }

    fun speak(
        rawText: String,
        isCriticalSecurityAlert: Boolean = false,
        isExternalMediaActive: Boolean = false,
        forceSpeak: Boolean = false
    ): Boolean {
        if (!isInitialized) return false
        if (isCallSleepActive && !forceSpeak) return false
        if (isExternalMediaActive && !isCriticalSecurityAlert && !forceSpeak) {
            // Media-aware: do not interrupt music or video unless critical security alert or explicit request
            return false
        }

        val clean = personalityEngine.formatSpeechText(rawText)
        if (clean.isBlank()) return false

        val engine = tts ?: return false
        val effectiveRate = if (isNightModeActive) minOf(speechRate, 0.90f) else speechRate
        val effectivePitch = if (isNightModeActive) minOf(speechPitch, 0.98f) else speechPitch
        engine.setSpeechRate(effectiveRate)
        engine.setPitch(effectivePitch)

        // Split into clauses for natural breathing pauses
        val clauses = clean.split(Regex("(?<=[.!?।,])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (clauses.isEmpty()) return false

        val params = Bundle()
        clauses.forEachIndexed { index, clause ->
            val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(clause, queueMode, params, "aira_${UUID.randomUUID()}")
            if (index < clauses.lastIndex) {
                engine.playSilentUtterance(140L, TextToSpeech.QUEUE_ADD, "pause_$index")
            }
        }
        return true
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isInitialized = false
    }

    private fun applyLocaleAndFemaleVoice(languageTag: String) {
        val engine = tts ?: return
        val locale = Locale.forLanguageTag(languageTag)
        val res = engine.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale("en", "IN"))
        }
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val preferredVoice = pickBestFemaleVoice(voices, locale)
        if (preferredVoice != null) {
            engine.voice = preferredVoice
            val offlineTag = if (!preferredVoice.isNetworkConnectionRequired) "Offline" else "Network"
            _selectedVoiceSummary.value = "${preferredVoice.locale.displayLanguage} Female ($offlineTag)"
        } else {
            _selectedVoiceSummary.value = "${locale.displayLanguage} System Voice"
        }
    }

    private fun pickBestFemaleVoice(voices: Set<Voice>, targetLocale: Locale): Voice? {
        val localeMatches = voices.filter {
            it.locale.language == targetLocale.language
        }.ifEmpty {
            voices.filter { it.locale.language == "en" }
        }
        if (localeMatches.isEmpty()) return null

        val femaleHints = listOf("female", "sfg", "hie", "hia", "hin", "en-in-x-end", "hi-in-x-hia", "hi-in-x-hie")
        return localeMatches.sortedWith(
            compareByDescending<Voice> { v ->
                val n = v.name.lowercase()
                femaleHints.any { it in n }
            }.thenByDescending { !it.isNetworkConnectionRequired }
                .thenByDescending { it.quality }
        ).firstOrNull()
    }
}
