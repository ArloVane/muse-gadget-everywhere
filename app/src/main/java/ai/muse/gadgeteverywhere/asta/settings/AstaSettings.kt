package ai.muse.gadgeteverywhere.asta.settings

import ai.muse.gadgeteverywhere.AppSettings
import ai.muse.gadgeteverywhere.asta.data.ManualRange
import android.content.Context
import java.time.DayOfWeek
import org.json.JSONArray
import org.json.JSONObject

/** Backing store for the whole settings JSON (legacy keys + the "asta" sub-object). */
interface SettingsStore {
    fun read(): JSONObject
    fun write(value: JSONObject)
}

/** Production adapter over the unchanged [AppSettings]. */
class AppSettingsStore(context: Context) : SettingsStore {
    private val appContext: Context = context.applicationContext ?: context
    override fun read(): JSONObject = AppSettings.read(appContext)
    override fun write(value: JSONObject) = AppSettings.write(appContext, value)
}

enum class Accent(val key: String) {
    GOLD("gold"), GREEN("green"), RED("red");

    companion object {
        fun fromKey(key: String?): Accent = values().firstOrNull { it.key == key } ?: GOLD
    }
}

enum class NightSetting(val key: String) {
    AUTO("auto"), ALWAYS("always"), OFF("off");

    companion object {
        fun fromKey(key: String?): NightSetting = values().firstOrNull { it.key == key } ?: AUTO
    }
}

enum class OrientationMode(val key: String) {
    AUTO("auto"), LOCK_LANDSCAPE("lock_landscape"), LOCK_PORTRAIT("lock_portrait");

    companion object {
        fun fromKey(key: String?): OrientationMode = values().firstOrNull { it.key == key } ?: AUTO
    }
}

/**
 * Typed wrapper over the "asta" sub-object. Every read re-reads the store; every write
 * touches only the "asta" key and preserves all other top-level keys.
 */
class AstaSettings(private val store: SettingsStore) {

    private fun section(): JSONObject = store.read().optJSONObject(SECTION) ?: JSONObject()

    private fun update(block: (JSONObject) -> Unit) = synchronized(LOCK) {
        val root = store.read()
        val asta = root.optJSONObject(SECTION) ?: JSONObject()
        block(asta)
        root.put(SECTION, asta)
        store.write(root)
    }

    var name: String
        get() = normalizeName(section().optString(K_NAME, DEFAULT_NAME)) ?: DEFAULT_NAME
        private set(value) = update { it.put(K_NAME, value) }

    /** Returns false (value unchanged) if blank or longer than 16 code points after trim. */
    fun setName(value: String): Boolean {
        val trimmed = normalizeName(value) ?: return false
        name = trimmed
        return true
    }

    var accent: Accent
        get() = Accent.fromKey(section().optString(K_ACCENT, null))
        set(v) = update { it.put(K_ACCENT, v.key) }

    var clock24: Boolean
        get() = section().optBoolean(K_CLOCK24, true)
        set(v) = update { it.put(K_CLOCK24, v) }

    var glanceText: String
        get() = section().optString(K_GLANCE, "")
        set(v) = update { it.put(K_GLANCE, v) }

    var brightnessDay: Float
        get() = fraction(K_BRIGHT_DAY, 0.6f)
        set(v) = update { it.put(K_BRIGHT_DAY, v.coerceIn(0f, 1f).toDouble()) }

    var brightnessNight: Float
        get() = fraction(K_BRIGHT_NIGHT, 0.1f)
        set(v) = update { it.put(K_BRIGHT_NIGHT, v.coerceIn(0f, 1f).toDouble()) }

    var nightMode: NightSetting
        get() = NightSetting.fromKey(section().optString(K_NIGHT, null))
        set(v) = update { it.put(K_NIGHT, v.key) }

    var clockOffAtNight: Boolean
        get() = section().optBoolean(K_CLOCK_OFF_NIGHT, false)
        set(v) = update { it.put(K_CLOCK_OFF_NIGHT, v) }

    /** 15 or 30 only; anything else reads as 15. */
    var idleFps: Int
        get() = section().optInt(K_IDLE_FPS, 15).let { if (it == 15 || it == 30) it else 15 }
        set(v) = update { it.put(K_IDLE_FPS, if (v == 30) 30 else 15) }

    var orientation: OrientationMode
        get() = OrientationMode.fromKey(section().optString(K_ORIENTATION, null))
        set(v) = update { it.put(K_ORIENTATION, v.key) }

    var quietFollowDynamic: Boolean
        get() = section().optBoolean(K_QUIET_FOLLOW, true)
        set(v) = update { it.put(K_QUIET_FOLLOW, v) }

    var quietManual: ManualRange
        get() = readManual(section().optJSONObject(K_QUIET_MANUAL))
        set(v) = update {
            it.put(
                K_QUIET_MANUAL,
                JSONObject()
                    .put("startMin", v.startMin)
                    .put("endMin", v.endMin)
                    .put("days", JSONArray(v.days.map { d -> d.value }.sorted())),
            )
        }

    var sleepAfterMin: Int
        get() = section().optInt(K_SLEEP_AFTER, 15).let { if (it > 0) it else 15 }
        set(v) = update { it.put(K_SLEEP_AFTER, if (v > 0) v else 15) }

    /** BCP-47 tag used by speech.say when the caller gives no language. Blank reads as the default. */
    var ttsLanguage: String
        get() = section().optString(K_TTS_LANG, DEFAULT_TTS_LANGUAGE).trim().ifEmpty { DEFAULT_TTS_LANGUAGE }
        set(v) = update { it.put(K_TTS_LANG, v.trim().ifEmpty { DEFAULT_TTS_LANGUAGE }) }

    /** Guest Mode (Pengaturan → Privasi): hides `private` content. Persisted. */
    var guest: Boolean
        get() = section().optBoolean(K_GUEST, false)
        set(v) = update { it.put(K_GUEST, v) }

    /**
     * Pengaturan → Suara: "Pengenal suara lokal (cadangan)" (spec voice-loop, task 5.8). Default
     * OFF; only the owner changes it — the app never switches it on by itself (no router).
     */
    var voiceBackup: Boolean
        get() = section().optBoolean(K_VOICE_BACKUP, false)
        set(v) = update { it.put(K_VOICE_BACKUP, v) }

    /** Per-event switches for the proactive engine (all on by default). */
    var proactiveBriefing: Boolean
        get() = proactiveFlag(P_BRIEFING)
        set(v) = setProactiveFlag(P_BRIEFING, v)

    var proactiveWinddown: Boolean
        get() = proactiveFlag(P_WINDDOWN)
        set(v) = setProactiveFlag(P_WINDDOWN, v)

    var proactiveReminders: Boolean
        get() = proactiveFlag(P_REMINDERS)
        set(v) = setProactiveFlag(P_REMINDERS, v)

    private fun proactiveFlag(key: String): Boolean =
        section().optJSONObject(K_PROACTIVE)?.optBoolean(key, true) ?: true

    private fun setProactiveFlag(key: String, value: Boolean) = update {
        val p = it.optJSONObject(K_PROACTIVE) ?: JSONObject()
        it.put(K_PROACTIVE, p.put(key, value))
    }

    private fun fraction(key: String, default: Float): Float {
        val d = section().optDouble(key, default.toDouble())
        return if (d.isNaN()) default else d.toFloat().coerceIn(0f, 1f)
    }

    private fun readManual(o: JSONObject?): ManualRange {
        if (o == null) return DEFAULT_MANUAL
        val start = o.optInt("startMin", DEFAULT_MANUAL.startMin)
        val end = o.optInt("endMin", DEFAULT_MANUAL.endMin)
        if (start !in 0..1439 || end !in 0..1439) return DEFAULT_MANUAL
        val arr = o.optJSONArray("days") ?: return ManualRange(start, end, ALL_DAYS)
        val days = HashSet<DayOfWeek>()
        for (i in 0 until arr.length()) {
            val n = arr.optInt(i, 0)
            if (n in 1..7) days.add(DayOfWeek.of(n))
        }
        return ManualRange(start, end, days)
    }

    companion object {
        /** Shared lock for every read-modify-write of the settings JSON. */
        val LOCK = Any()
        const val SECTION = "asta"
        const val DEFAULT_NAME = "Asta"
        const val NAME_MAX = 16

        private const val K_NAME = "name"
        private const val K_ACCENT = "accent"
        private const val K_CLOCK24 = "clock24"
        private const val K_GLANCE = "glanceText"
        private const val K_BRIGHT_DAY = "brightnessDay"
        private const val K_BRIGHT_NIGHT = "brightnessNight"
        private const val K_NIGHT = "nightMode"
        private const val K_CLOCK_OFF_NIGHT = "clockOffAtNight"
        private const val K_IDLE_FPS = "idleFps"
        private const val K_ORIENTATION = "orientation"
        private const val K_QUIET_FOLLOW = "quietFollowDynamic"
        private const val K_QUIET_MANUAL = "quietManual"
        private const val K_SLEEP_AFTER = "sleepAfterMin"
        private const val K_TTS_LANG = "ttsLanguage"
        private const val K_GUEST = "guest"
        private const val K_VOICE_BACKUP = "voiceBackup"
        private const val K_PROACTIVE = "proactive"
        private const val P_BRIEFING = "briefing"
        private const val P_WINDDOWN = "winddown"
        private const val P_REMINDERS = "reminders"
        const val DEFAULT_TTS_LANGUAGE = "id-ID"

        private val ALL_DAYS: Set<DayOfWeek> = DayOfWeek.values().toSet()
        private val DEFAULT_MANUAL = ManualRange(startMin = 1380, endMin = 420, days = ALL_DAYS)

        /** Trimmed name, or null if empty or over 16 code points. */
        internal fun normalizeName(raw: String): String? {
            val t = raw.trim()
            if (t.isEmpty()) return null
            if (t.codePointCount(0, t.length) > NAME_MAX) return null
            return t
        }
    }
}
