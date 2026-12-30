package dev.runvoice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Speaks through the headphones, turning music down for a moment instead of stopping it. */
class Voice(context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .build()

    private val waiting = mutableListOf<String>()
    private var ready = false
    private var speaking = 0
    private var whenQuiet: (() -> Unit)? = null
    var failed = false
        private set

    private val tts: TextToSpeech = TextToSpeech(context) { result -> handler.post { started(result) } }

    private fun started(result: Int) {
        if (result != TextToSpeech.SUCCESS) {
            failed = true
            finished()
            return
        }
        ready = true
        // The phrases are English, so a voice for another language would mangle them.
        val language = runCatching { tts.voice?.locale?.isO3Language }.getOrNull()
        if (language != "eng") tts.setLanguage(Locale.US)
        tts.setAudioAttributes(attributes)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = ended()
            @Deprecated("Required by the base class")
            override fun onError(id: String?) = ended()
            override fun onError(id: String?, code: Int) = ended()
            override fun onStop(id: String?, interrupted: Boolean) = ended()
        })
        waiting.forEach(::say)
        waiting.clear()
    }

    fun say(text: String) {
        if (!ready) {
            if (!failed) waiting += text
            return
        }
        audio.requestAudioFocus(focus)
        if (tts.speak(text, TextToSpeech.QUEUE_ADD, null, text.hashCode().toString()) == TextToSpeech.SUCCESS) speaking++
    }

    /** Runs [action] once everything has been said, or after a few seconds if speech is stuck. */
    fun afterSpeaking(action: () -> Unit) {
        whenQuiet = action
        handler.postDelayed(::finished, 20_000)
        if (speaking == 0 && waiting.isEmpty()) finished()
    }

    private fun ended() {
        handler.post {
            speaking = (speaking - 1).coerceAtLeast(0)
            if (speaking == 0) finished()
        }
    }

    private fun finished() {
        audio.abandonAudioFocusRequest(focus)
        whenQuiet?.also { whenQuiet = null }?.invoke()
    }

    fun close() {
        handler.removeCallbacksAndMessages(null)
        tts.shutdown()
        audio.abandonAudioFocusRequest(focus)
    }
}
