package com.example.sosrescue

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

class VoiceSosHelper(
    private val context:     Context,
    private val onTrigger:   () -> Unit,
    private val onListening: () -> Unit,
    private val onError:     (String) -> Unit,
    private val onResult:    (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())

    private val triggerWords = listOf(
        "help", "sos", "emergency", "danger", "save me",
        "bachao", "madad", "help me", "call police",
        "bachao mujhe", "koi hai", "please help"
    )

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition not available on this device")
            return
        }

        // Fully destroy old instance first
        destroyRecognizer()

        // Wait 400ms for system to release microphone before creating new one
        handler.postDelayed({
            try {
                recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                recognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { onListening() }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                    override fun onEndOfSpeech() {}

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val heard   = matches?.firstOrNull()?.lowercase() ?: ""
                        onResult(heard)
                        val triggered = triggerWords.any { word -> heard.contains(word) }
                        if (triggered) onTrigger()
                        else onError("Said: \"$heard\"\nSay 'help' or 'SOS' to activate")
                    }

                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH       -> "No speech detected in 1 minute. Say 'Help' or 'SOS'"
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected in 1 minute. Try again"
                            SpeechRecognizer.ERROR_AUDIO          -> "Audio error. Check microphone"
                            SpeechRecognizer.ERROR_NETWORK        -> "Network error. Try again"
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Microphone busy. Try again in a moment"
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                            else -> "Error ($error). Try again"
                        }
                        onError(msg)
                    }
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN")
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 60000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 60000L)
                }

                recognizer?.startListening(intent)
            } catch (e: Exception) {
                onError("Could not start microphone. Try again.")
            }
        }, 400)
    }

    private fun destroyRecognizer() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (e: Exception) { }
        recognizer = null
    }

    fun stopListening() {
        handler.removeCallbacksAndMessages(null)
        destroyRecognizer()
    }
}