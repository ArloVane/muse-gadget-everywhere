package ai.muse.gadgeteverywhere.asta.voice

import java.util.Locale

/**
 * Pure TTS-language choice for `speech.say` (spec voice-loop, "Bahasa TTS bawaan id-ID").
 *
 * - Explicit `language` wins and must be available, otherwise it is rejected like v1.
 * - No `language`: use the configured default; if that is unavailable fall back to the
 *   system locale and flag it so Muse is told instead of failing silently.
 */
object SpeechLanguage {
    const val UNAVAILABLE = "requested TTS language is unavailable"

    data class Choice(val locale: Locale, val fallback: Boolean)

    fun resolve(
        explicit: String?,
        configuredDefault: String,
        systemDefault: Locale,
        isAvailable: (Locale) -> Boolean,
    ): Choice {
        if (explicit != null) {
            val wanted = Locale.forLanguageTag(explicit)
            require(isAvailable(wanted)) { UNAVAILABLE }
            return Choice(wanted, fallback = false)
        }
        val preferred = Locale.forLanguageTag(configuredDefault)
        if (isAvailable(preferred)) return Choice(preferred, fallback = false)
        require(isAvailable(systemDefault)) { UNAVAILABLE }
        return Choice(systemDefault, fallback = true)
    }
}
