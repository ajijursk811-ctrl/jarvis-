package app.shilex.android.assistant

/**
 * Spoken stop commands ("Masuka sab band ho jaye", "band karo", "ruk jao"). They are checked on
 * the words the user says, before Gemini answers, so the whole assistant can stop at once.
 */
object StopWords {
    private val PHRASES = listOf(
        "sab band", "sab band karo", "sab band ho jaye", "sab band kar do", "band karo", "band ho jao",
        "band ho jaye", "ruk jao", "ruk jaao", "chup ho jao", "chup raho", "chup ho ja", "stop", "stop karo",
        "stop it", "band kar do", "bas karo", "bas bas", "ruko", "ruk ja",
        "সব বন্ধ", "বন্ধ করো", "থামো", "চুপ করো",
        "सब बंद", "बंद करो", "रुक जाओ", "चुप हो जाओ", "रुको",
    )

    /** True when the words are a request to stop everything. Short phrases only, so normal talk isn't cut. */
    fun isStop(text: String): Boolean {
        val t = text.lowercase().trim().trimEnd('.', '!', '।', '?')
        if (t.isEmpty() || t.length > 60) return false
        return PHRASES.any { p -> t == p || t.startsWith("$p ") || t.endsWith(" $p") || t.contains(" $p ") }
    }
}
