package com.sunami.supersearch.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * On-demand system TTS word pronouncer with zero cold-start initialization cost.
 *
 * `TextToSpeech` is instantiated strictly on the first user tap of the dictionary speaker button.
 * Missing or disabled ROM TTS engines degrade silently without throwing.
 */
object LazyWordPronouncer {

    private val mainHandler: Handler by lazy(LazyThreadSafetyMode.PUBLICATION) {
        Handler(Looper.getMainLooper())
    }
    private val utteranceCounter = AtomicLong(0L)

    private val _speakingWord = MutableStateFlow<String?>(null)
    val speakingWord: StateFlow<String?> = _speakingWord.asStateFlow()

    private var ttsEngine: TextToSpeech? = null
    private var isEngineReady: Boolean = false
    private var isInitializing: Boolean = false
    private var pendingWord: String? = null

    @Volatile
    private var activeUtteranceId: String? = null

    @Volatile
    private var activeWord: String? = null

    /**
     * Selects pronunciation [Locale] purely from character script (`US`, `JAPANESE`, `KOREAN`, `SIMPLIFIED_CHINESE`).
     */
    fun selectLocaleForText(text: String): Locale {
        var hasCjkIdeograph = false
        for (ch in text) {
            val code = ch.code
            // Hiragana (3040..309F) or Katakana (30A0..30FF, 31F0..31FF)
            if (code in 0x3040..0x30FF || code in 0x31F0..0x31FF) {
                return Locale.JAPANESE
            }
            // Hangul Syllables & Jamo
            if (code in 0xAC00..0xD7AF || code in 0x1100..0x11FF || code in 0x3130..0x318F) {
                return Locale.KOREAN
            }
            // CJK Unified Ideographs
            if (code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF) {
                hasCjkIdeograph = true
            }
        }
        return if (hasCjkIdeograph) Locale.SIMPLIFIED_CHINESE else Locale.US
    }

    /**
     * Speaks [rawText] lazily (or stops active playback if [rawText] is already speaking).
     */
    fun speakOrStop(context: Context, rawText: String) {
        val word = rawText.trim()
        if (word.isEmpty()) return

        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { speakOrStopOnMain(context.applicationContext, word) }
        } else {
            speakOrStopOnMain(context.applicationContext, word)
        }
    }

    fun stopIfActive() {
        if (ttsEngine == null && _speakingWord.value == null && pendingWord == null) return
        stop()
    }

    fun stop() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { stopOnMain() }
        } else {
            stopOnMain()
        }
    }

    private fun stopOnMain() {
        pendingWord = null
        activeUtteranceId = null
        activeWord = null
        _speakingWord.value = null
        runCatching { ttsEngine?.stop() }
    }

    private fun speakOrStopOnMain(appContext: Context, word: String) {
        if (_speakingWord.value == word) {
            stopOnMain()
            return
        }

        val existing = ttsEngine
        if (existing != null && isEngineReady) {
            dispatchSpeak(existing, word)
            return
        }

        pendingWord = word
        if (isInitializing) return

        isInitializing = true
        val created = runCatching {
            TextToSpeech(appContext) { status ->
                mainHandler.post {
                    onTtsInitialized(status)
                }
            }
        }.getOrNull()

        if (created == null) {
            isInitializing = false
            isEngineReady = false
            pendingWord = null
            _speakingWord.value = null
        } else {
            ttsEngine = created
        }
    }

    private fun onTtsInitialized(status: Int) {
        isInitializing = false
        val engine = ttsEngine
        if (status != TextToSpeech.SUCCESS || engine == null) {
            isEngineReady = false
            pendingWord = null
            _speakingWord.value = null
            runCatching { engine?.shutdown() }
            ttsEngine = null
            return
        }

        runCatching {
            engine.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (utteranceId != null && utteranceId == activeUtteranceId) {
                            _speakingWord.value = activeWord
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        clearIfMatching(utteranceId)
                    }

                    @Deprecated("Required by UtteranceProgressListener")
                    override fun onError(utteranceId: String?) {
                        clearIfMatching(utteranceId)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        clearIfMatching(utteranceId)
                    }

                    override fun onStop(utteranceId: String?, interrupted: Boolean) {
                        clearIfMatching(utteranceId)
                    }
                }
            )
        }

        isEngineReady = true
        val toSpeak = pendingWord
        pendingWord = null
        if (!toSpeak.isNullOrEmpty()) {
            dispatchSpeak(engine, toSpeak)
        }
    }

    private fun dispatchSpeak(engine: TextToSpeech, word: String) {
        val targetLocale = selectLocaleForText(word)
        runCatching {
            val langResult = engine.setLanguage(targetLocale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                langResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                if (targetLocale == Locale.US) {
                    engine.setLanguage(Locale.ENGLISH)
                }
            }
        }

        val uttId = "sss_dict_${utteranceCounter.incrementAndGet()}"
        activeUtteranceId = uttId
        activeWord = word
        _speakingWord.value = word

        val speakResult = runCatching {
            engine.speak(word, TextToSpeech.QUEUE_FLUSH, null, uttId)
        }.getOrDefault(TextToSpeech.ERROR)

        if (speakResult != TextToSpeech.SUCCESS) {
            clearIfMatching(uttId)
        }
    }

    private fun clearIfMatching(utteranceId: String?) {
        if (utteranceId == null || utteranceId == activeUtteranceId) {
            activeUtteranceId = null
            activeWord = null
            _speakingWord.value = null
        }
    }
}
