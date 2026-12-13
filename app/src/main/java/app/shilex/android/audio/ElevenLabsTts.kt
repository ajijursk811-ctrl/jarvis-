package app.shilex.android.audio

import android.content.Context
import android.media.MediaPlayer
import app.shilex.android.Diag
import app.shilex.android.data.KeyVault
import app.shilex.android.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * ElevenLabs voice for Masuka: when a key and a voice ID are set (Settings → Extra services), her
 * replies are spoken with that voice instead of Gemini's built-in one. The text still comes from
 * Gemini; only the sound changes. Off when either is missing, and on any error it falls back.
 */
object ElevenLabsTts {
    private const val MODEL = "eleven_multilingual_v2"
    private val client = OkHttpClient.Builder()
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    /** True when natural voice can be used right now. */
    fun ready(context: Context): Boolean {
        val s = Settings(context)
        return s.elevenVoiceId.isNotBlank() && KeyVault(context).read("elevenlabs_api_key") != null
    }

    /** Fetches the reply as MP3 from ElevenLabs and plays it. Returns false if it could not. */
    suspend fun speak(context: Context, text: String): Boolean {
        val app = context.applicationContext
        val key = KeyVault(app).read("elevenlabs_api_key") ?: return false
        val voice = Settings(app).elevenVoiceId.trim()
        if (voice.isEmpty() || text.isBlank()) return false
        val mp3 = withContext(Dispatchers.IO) { fetch(key, voice, text.take(1500)) } ?: return false
        return withContext(Dispatchers.Main) { play(app, mp3) }
    }

    private fun fetch(key: String, voice: String, text: String): ByteArray? {
        val body = JSONObject()
            .put("text", text)
            .put("model_id", MODEL)
            .toString()
        val request = Request.Builder()
            .url("https://api.elevenlabs.io/v1/text-to-speech/$voice")
            .header("xi-api-key", key)
            .header("Accept", "audio/mpeg")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Diag.w("elevenlabs: HTTP ${response.code}")
                    return null
                }
                response.body?.bytes()
            }
        }.onFailure { Diag.w("elevenlabs: ${it.javaClass.simpleName}") }.getOrNull()
    }

    private var player: MediaPlayer? = null

    private fun play(context: Context, mp3: ByteArray): Boolean {
        val file = File(context.cacheDir, "masuka_voice.mp3")
        return runCatching {
            file.writeBytes(mp3)
            player?.release()
            player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                start()
            }
            true
        }.onFailure { Diag.w("elevenlabs: play failed (${it.javaClass.simpleName})") }.getOrDefault(false)
    }

    /** Stops her voice at once (for example when the user interrupts or says stop). */
    fun stop() {
        runCatching { player?.stop() }
        player?.release()
        player = null
    }
}
