package com.example.lifeos.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import com.example.lifeos.domain.VoiceSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class AndroidVoiceEngine(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null

    private val _ttsReady = MutableStateFlow(false)
    val ttsReady: StateFlow<Boolean> = _ttsReady.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _speechError = MutableStateFlow<String?>(null)
    val speechError: StateFlow<String?> = _speechError.asStateFlow()

    init {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.getDefault()
                    _ttsReady.value = true
                }
            }
        }
    }

    fun isRecognitionAvailable(): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)

    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun speak(text: String, settings: VoiceSettings) {
        if (!_ttsReady.value || text.isBlank()) return
        runCatching {
            tts?.setSpeechRate(settings.speechRate.coerceIn(0.6f, 1.8f))
            tts?.setPitch(settings.speechPitch.coerceIn(0.7f, 1.5f))
            tts?.speak(text.take(1500), TextToSpeech.QUEUE_FLUSH, null, "lifeos_tts_${System.currentTimeMillis()}")
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
    }

    fun startListening(settings: VoiceSettings, onFinalResult: (String) -> Unit) {
        _speechError.value = null
        if (!hasRecordAudioPermission()) {
            _speechError.value = "Microphone permission is required for live speech dictation."
            return
        }
        if (!isRecognitionAvailable()) {
            _speechError.value = "No speech recognition service is installed on this device. You can type commands below."
            return
        }
        runCatching {
            recognizer?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(appContext)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { _isListening.value = true }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { _isListening.value = false }
                override fun onError(error: Int) {
                    _isListening.value = false
                    _speechError.value = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try speaking again or typing."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech network error. Enable offline voice packs or type below."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        else -> "Speech recognizer error ($error)."
                    }
                }
                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val top = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    _partialTranscript.value = top
                    if (top.isNotBlank()) onFinalResult(top)
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val part = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (part.isNotBlank()) _partialTranscript.value = part
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, settings.preferOfflineSpeech)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            }
            sr.startListening(intent)
        }.onFailure { err ->
            _isListening.value = false
            _speechError.value = err.message ?: "Could not start speech recognition."
        }
    }

    fun stopListening() {
        _isListening.value = false
        runCatching { recognizer?.stopListening() }
    }

    fun release() {
        runCatching {
            recognizer?.destroy()
            tts?.stop()
            tts?.shutdown()
        }
    }
}
