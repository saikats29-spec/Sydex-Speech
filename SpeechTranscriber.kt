package com.local.meetingassistant.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Wraps Android's built-in speech recognizer to provide continuous
 * transcription for as long as the user is recording. No API key or
 * internet connection is required on devices with on-device recognition
 * support (most phones from the last few years).
 */
class SpeechTranscriber(
    private val context: Context,
    private val onPartialUpdate: (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    private val fullTranscript = StringBuilder()
    private var listening = false

    fun start() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onPartialUpdate("[Speech recognition is not available on this device]")
            return
        }
        fullTranscript.clear()
        listening = true
        recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle) {
                val matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    fullTranscript.append(text).append(" ")
                    onPartialUpdate(fullTranscript.toString())
                }
                // Restart listening automatically to capture a continuous conversation
                if (listening) restartListening()
            }

            override fun onError(error: Int) {
                // Common on silence timeouts — just restart and keep listening
                if (listening) restartListening()
            }

            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        restartListening()
    }

    private fun restartListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        recognizer?.startListening(intent)
    }

    fun stop(): String {
        listening = false
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
        return fullTranscript.toString().trim()
    }
}
