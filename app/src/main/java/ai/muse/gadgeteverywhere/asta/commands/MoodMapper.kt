package ai.muse.gadgeteverywhere.asta.commands

import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import org.json.JSONObject

/**
 * `mood` → existing P1 pose (task 3.16, design D9). Only the five existing poses; new expressions
 * need P2 artwork and are rejected `unknown_mood`. Not persisted across processes (on purpose).
 */
object MoodMapper {
    const val NAME = "mood"
    val PARAMS = setOf("mood", "ttl_s")
    const val DEFAULT_TTL_S = 120L
    const val MIN_TTL_S = 5L
    const val MAX_TTL_S = 3600L

    val POSES: Map<String, AvatarState> = linkedMapOf(
        "calm" to AvatarState.IDLE,
        "focus" to AvatarState.THINKING,
        "alert" to AvatarState.LISTENING,
        "sleepy" to AvatarState.SLEEP,
        "uneasy" to AvatarState.ERROR,
    )

    sealed class Request {
        data class Set(val mood: String, val pose: AvatarState, val ttlS: Long) : Request()
        object Clear : Request()
    }

    fun parse(params: JSONObject): Request {
        Params.requireOnly(params, PARAMS)
        val mood = Params.string(params, "mood")
        val ttl = Params.optLong(params, "ttl_s")
        if (mood == "clear") return Request.Clear
        val pose = POSES[mood] ?: throw IllegalArgumentException("unknown_mood")
        val t = ttl ?: DEFAULT_TTL_S
        require(t in MIN_TTL_S..MAX_TTL_S) { "ttl_s must be $MIN_TTL_S..$MAX_TTL_S" }
        return Request.Set(mood, pose, t)
    }

    /** Pose asset name used in the payload (matches the P1 file stems). */
    fun poseName(pose: AvatarState): String = when (pose) {
        AvatarState.IDLE -> "idle"
        AvatarState.THINKING -> "think"
        AvatarState.LISTENING -> "listen"
        AvatarState.SLEEP -> "sleep"
        AvatarState.ERROR -> "error"
        AvatarState.SPEAKING -> "speak"
        AvatarState.BOOT -> "boot"
    }

    /** Validates, then hands the override to [apply] (pose, ttl ms; null pose = clear). */
    fun run(params: JSONObject, apply: (AvatarState?, Long) -> Unit): JSONObject = when (val r = parse(params)) {
        is Request.Clear -> {
            apply(null, 0L)
            JSONObject().put("mood", "clear")
        }
        is Request.Set -> {
            apply(r.pose, r.ttlS * 1000L)
            JSONObject().put("mood", r.mood).put("pose", poseName(r.pose)).put("ttl_s", r.ttlS)
        }
    }
}
