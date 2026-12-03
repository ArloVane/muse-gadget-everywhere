package ai.muse.gadgeteverywhere.asta.ui

import java.time.DayOfWeek
import java.time.LocalDate

/** Indonesian user-facing text of the Home screen, and its pure formatting helpers (no android.*). */
object HomeText {
    const val STATE_THINKING = "Memproses"
    const val STATE_OFFLINE = "Offline"
    const val STATE_ERROR = "Ada masalah"

    const val HINT_INBOX = "Inbox"
    const val HINT_TODAY = "Hari Ini"
    const val HINT_TOOLS = "Alat"
    const val HINT_HOME_MEDIA = "Rumah"

    private val DAYS = mapOf(
        DayOfWeek.MONDAY to "Senin",
        DayOfWeek.TUESDAY to "Selasa",
        DayOfWeek.WEDNESDAY to "Rabu",
        DayOfWeek.THURSDAY to "Kamis",
        DayOfWeek.FRIDAY to "Jumat",
        DayOfWeek.SATURDAY to "Sabtu",
        DayOfWeek.SUNDAY to "Minggu",
    )
    private val MONTHS = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des",
    )

    /** "Kamis, 4 Des". */
    fun date(d: LocalDate): String = "${DAYS.getValue(d.dayOfWeek)}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"

    /** "07:45"; 12-hour mode keeps two digits ("07:45", "12:05") so the width never jumps. */
    fun time(hour: Int, minute: Int, clock24: Boolean): String {
        val h = if (clock24) hour else (hour % 12).let { if (it == 0) 12 else it }
        return two(h) + ":" + two(minute)
    }

    /** "07\n45": hour above minute (portrait night clock). */
    fun timeStacked(hour: Int, minute: Int, clock24: Boolean): String =
        time(hour, minute, clock24).replace(':', '\n')

    private fun two(n: Int): String = if (n < 10) "0$n" else n.toString()
}
