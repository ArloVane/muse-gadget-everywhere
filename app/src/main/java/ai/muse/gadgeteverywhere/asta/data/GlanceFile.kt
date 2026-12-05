package ai.muse.gadgeteverywhere.asta.data

import ai.muse.gadgeteverywhere.asta.theme.IconNames
import java.time.Instant
import org.json.JSONException
import org.json.JSONObject

enum class Urgency { U0, U1, U2, SUCCESS }

data class GlanceContent(
    val text: String,
    val meta: String?,
    val icon: String,
    val urgency: Urgency,
    val progress: Float?,
    val expiresAt: Instant?,
    /** v2 (design D12): hidden while guest mode is on. Optional in the file, default false. */
    val isPrivate: Boolean = false,
)

/** Parser for workspace/asta/glance.json. Returns null for anything invalid. */
object GlanceFile {
    const val MAX_BYTES = 4096
    const val MAX_TEXT = 80
    const val MAX_META = 60
    const val DEFAULT_ICON = "schedule"

    fun parse(text: String): GlanceContent? {
        if (text.toByteArray(Charsets.UTF_8).size > MAX_BYTES) return null
        val obj = try {
            JSONObject(text)
        } catch (e: JSONException) {
            return null
        }

        val version = obj.opt("version") as? Number ?: return null
        if (version.toDouble() != 1.0) return null

        val main = obj.opt("text") as? String ?: return null
        if (main.isBlank() || main.codePointCount(0, main.length) > MAX_TEXT) return null

        // Over-long or non-string meta is dropped (the card stays valid without it).
        val meta = (obj.opt("meta") as? String)
            ?.takeIf { it.isNotEmpty() && it.codePointCount(0, it.length) <= MAX_META }

        val iconRaw = obj.opt("icon") as? String
        val icon = if (iconRaw != null && iconRaw in IconNames.N5) iconRaw else DEFAULT_ICON

        val urgency = when ((obj.opt("urgency") as? String)?.uppercase()) {
            "U1" -> Urgency.U1
            "U2" -> Urgency.U2
            "SUCCESS" -> Urgency.SUCCESS
            else -> Urgency.U0
        }

        val progress: Float? = when (val p = obj.opt("progress")) {
            null, JSONObject.NULL -> null
            is Number -> {
                val d = p.toDouble()
                if (d.isNaN() || d < 0.0 || d > 1.0) return null
                d.toFloat()
            }
            else -> return null
        }

        // A present-but-unparseable expiry invalidates the file: stale content must not live forever.
        val expiresAt: Instant? = when (val e = obj.opt("expires_at")) {
            null, JSONObject.NULL -> null
            is String -> parseIsoInstant(e) ?: return null
            else -> return null
        }

        // v2 `private`: only a real JSON `true` marks the glance private (anything else = public).
        val isPrivate = obj.opt("private") == true

        return GlanceContent(main, meta, icon, urgency, progress, expiresAt, isPrivate)
    }
}

object GlanceSelector {
    /** File (not expired) > manual text (U0, schedule icon) > nothing. */
    fun select(fromFile: GlanceContent?, manualText: String, now: Instant): GlanceContent? =
        select(fromFile, manualText, now, guest = false)

    /**
     * v2: in guest mode a `private` file glance is skipped (falls back to the Pengaturan text, or
     * no card). The file itself is untouched; the glance returns when guest mode ends.
     */
    fun select(fromFile: GlanceContent?, manualText: String, now: Instant, guest: Boolean): GlanceContent? {
        if (fromFile != null && !(guest && fromFile.isPrivate)) {
            val exp = fromFile.expiresAt
            if (exp == null || now.isBefore(exp)) return fromFile
        }
        val manual = manualText.trim()
        if (manual.isEmpty()) return null
        val end = if (manual.codePointCount(0, manual.length) > GlanceFile.MAX_TEXT) {
            manual.offsetByCodePoints(0, GlanceFile.MAX_TEXT)
        } else {
            manual.length
        }
        return GlanceContent(manual.substring(0, end), null, GlanceFile.DEFAULT_ICON, Urgency.U0, null, null)
    }
}
