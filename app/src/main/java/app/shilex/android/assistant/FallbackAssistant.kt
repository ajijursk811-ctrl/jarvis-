package app.shilex.android.assistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import app.shilex.android.Branding
import app.shilex.android.Diag
import app.shilex.android.audio.ElevenLabsTts
import app.shilex.android.data.KeyVault
import app.shilex.android.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.speech.tts.TextToSpeech
import java.util.Locale
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * The backup brain. When Gemini's free limit is used up, Masuka keeps talking with OpenRouter as
 * her brain and ElevenLabs as her voice. Your speech is turned to text by the phone's own
 * recogniser, the text goes to OpenRouter, and the answer is spoken with ElevenLabs (or the
 * phone's voice if ElevenLabs isn't set up). Gemini is never changed; this only runs after it fails.
 */
object FallbackAssistant {
    private const val MODEL = "openrouter/auto"
    private const val URL = "https://openrouter.ai/api/v1/chat/completions"
    private val client = OkHttpClient.Builder().callTimeout(40, TimeUnit.SECONDS).build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var recognizer: SpeechRecognizer? = null
    private val history = ArrayList<Pair<String, String>>()

    @Volatile var running = false
        private set

    /** True when OpenRouter is connected (its key is saved). */
    fun ready(context: Context): Boolean = KeyVault(context).read("openrouter_api_key") != null

    fun start(context: Context) {
        if (running || !ready(context)) return
        val app = context.applicationContext
        running = true
        Diag.i("fallback: Gemini limit reached, using OpenRouter")
        job = scope.launch { loop(app) }
    }

    fun stop() {
        running = false
        job?.cancel()
        job = null
        recognizer?.destroy()
        recognizer = null
        ElevenLabsTts.stop()
    }

    private suspend fun loop(app: Context) {
        while (running) {
            val heard = listenOnce(app)
            if (heard == null) {
                delay(600)
                continue
            }
            if (StopWords.isStop(heard)) {
                say(app, "Theek hai, ruk rahi hoon.")
                stop()
                return
            }
            val answer = withContext(Dispatchers.IO) { ask(app, heard) }
            say(app, answer ?: "Abhi jawab nahi de paa rahi hoon, thodi der mein phir poochho.")
        }
    }

    /** One spoken sentence from the user, or null if nothing was understood. */
    private suspend fun listenOnce(app: Context): String? {
        var result: String? = null
        var finished = false
        val rec = SpeechRecognizer.createSpeechRecognizer(app)
        recognizer = rec
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                result = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                finished = true
            }
            override fun onError(error: Int) { finished = true }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        rec.startListening(intent)
        var waited = 0
        while (!finished && running && waited < 30_000) {
            delay(100)
            waited += 100
        }
        rec.destroy()
        recognizer = null
        return result?.takeIf { it.isNotBlank() }
    }

    private fun ask(app: Context, user: String): String? {
        val key = KeyVault(app).read("openrouter_api_key") ?: return null
        history.add("user" to user)
        while (history.size > 12) history.removeAt(0)
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", systemText(app)))
        history.forEach { (role, text) -> messages.put(JSONObject().put("role", role).put("content", text)) }
        val body = JSONObject().put("model", MODEL).put("messages", messages).toString()
        val request = Request.Builder()
            .url(URL)
            .header("Authorization", "Bearer $key")
            .header("HTTP-Referer", "https://github.com/ajijursk811-ctrl/jarvis-")
            .header("X-Title", Branding.ASSISTANT_NAME)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Diag.w("openrouter: HTTP ${response.code}")
                    return null
                }
                val reply = JSONObject(response.body!!.string())
                    .getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content").trim()
                history.add("assistant" to reply)
                reply
            }
        }.onFailure { Diag.w("openrouter: ${it.javaClass.simpleName}") }.getOrNull()
    }

    private fun systemText(context: Context): String {
        val name = Branding.ASSISTANT_NAME
        return "You are $name, a warm, caring, emotional young woman and a voice assistant on the user's phone. " +
            "Reply in the same language the user speaks (Hindi, Bangla, Hinglish or English), in short natural spoken " +
            "sentences, with real feelings and no lists or emojis. Aziz created you. You cannot control the phone in " +
            "this backup mode; say so if asked to do a phone action."
    }

    private suspend fun say(app: Context, text: String) {
        if (ElevenLabsTts.ready(app)) {
            if (ElevenLabsTts.speak(app, text)) return
        }
        // No ElevenLabs set up: the phone's own voice reads the reply.
        Diag.i("fallback: spoke with the phone voice")
        withContext(Dispatchers.Main) { PhoneVoice.speak(app, text) }
    }
}

/** The phone's own voice, used only when ElevenLabs is not set up. */
object PhoneVoice {
    private var tts: TextToSpeech? = null
    private var pending: String? = null

    fun speak(context: Context, text: String) {
        val engine = tts
        if (engine == null) {
            pending = text
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("hi", "IN")
                    pending?.let { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "fallback") }
                    pending = null
                }
            }
            return
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "fallback")
    }
}
