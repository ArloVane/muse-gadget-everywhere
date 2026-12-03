package ai.muse.gadgeteverywhere.asta.ui.settings

import ai.muse.gadgeteverywhere.asta.ui.AstaText
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Process
import android.os.SystemClock
import java.util.Locale

/** Status level of a health row: drives the dot colour (green / amber / red / tertiary). */
enum class HealthLevel { OK, WARN, BAD, UNKNOWN }

/**
 * Pure formatting of the read-only health rows (spec settings): a value that is not available is
 * "tidak tersedia", never zero. Thresholds: battery temperature warns at 40 C and is bad above
 * 42 C (soak limit, design Risks); battery warns under 20% and is bad under 10% when not charging.
 */
object HealthFormatter {
    private val ID = Locale("id", "ID")

    fun battery(percent: Double?, plugged: Boolean?): String {
        if (percent == null || percent.isNaN() || percent < 0) return AstaText.UNAVAILABLE
        val p = Math.round(percent.coerceIn(0.0, 100.0)).toInt()
        return when (plugged) {
            true -> "$p% · ${AstaText.CHARGING}"
            false -> "$p% · ${AstaText.NOT_CHARGING}"
            null -> "$p%"
        }
    }

    fun temperature(c: Double?): String {
        if (c == null || c.isNaN()) return AstaText.UNAVAILABLE
        return String.format(ID, "%.1f °C", c)
    }

    /** Whole minutes, hours, days ("2 j 15 m", "3 hari 4 j"); seconds are noise on a 24/7 gadget. */
    fun uptime(ms: Long): String {
        if (ms < 0) return AstaText.UNAVAILABLE
        val totalMin = ms / 60_000L
        val days = totalMin / (24 * 60)
        val hours = (totalMin / 60) % 24
        val mins = totalMin % 60
        return when {
            days > 0 -> "$days hari $hours j"
            hours > 0 -> "$hours j $mins m"
            else -> "$mins m"
        }
    }

    fun connection(connected: Boolean?): String = when (connected) {
        true -> AstaText.CONNECTED
        false -> AstaText.DISCONNECTED
        null -> AstaText.UNAVAILABLE
    }

    fun temperatureLevel(c: Double?): HealthLevel = when {
        c == null || c.isNaN() -> HealthLevel.UNKNOWN
        c > 42.0 -> HealthLevel.BAD
        c >= 40.0 -> HealthLevel.WARN
        else -> HealthLevel.OK
    }

    fun batteryLevel(percent: Double?, plugged: Boolean?): HealthLevel = when {
        percent == null || percent.isNaN() || percent < 0 -> HealthLevel.UNKNOWN
        plugged == true || percent >= 20.0 -> HealthLevel.OK
        percent >= 10.0 -> HealthLevel.WARN
        else -> HealthLevel.BAD
    }

    fun connectionLevel(connected: Boolean?): HealthLevel = when (connected) {
        true -> HealthLevel.OK
        false -> HealthLevel.WARN
        null -> HealthLevel.UNKNOWN
    }
}

/** One snapshot of the device values (null = not reported). */
data class HealthSnapshot(
    val batteryPercent: Double?,
    val plugged: Boolean?,
    val temperatureC: Double?,
    val wifi: Boolean?,
    val service: Boolean?,
    val uptimeMs: Long,
)

/** Reads [HealthSnapshot] without permissions beyond ACCESS_NETWORK_STATE (already declared). */
object HealthReader {
    fun read(ctx: Context, service: Boolean?): HealthSnapshot {
        val battery: Intent? = try {
            ctx.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: RuntimeException) {
            null
        }
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) level * 100.0 / scale else null
        val pluggedRaw = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val plugged = if (battery == null || pluggedRaw < 0) null else pluggedRaw != 0
        val tenths = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val temp = if (tenths == Int.MIN_VALUE || tenths <= -1000) null else tenths / 10.0
        return HealthSnapshot(percent, plugged, temp, wifi(ctx), service, uptime())
    }

    private fun wifi(ctx: Context): Boolean? = try {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return null
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ?: false
    } catch (_: RuntimeException) {
        null
    }

    private fun uptime(): Long = SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()
}
