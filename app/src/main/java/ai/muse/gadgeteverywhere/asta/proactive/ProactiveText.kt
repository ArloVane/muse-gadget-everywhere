package ai.muse.gadgeteverywhere.asta.proactive

import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Fixed user-facing wording of proactive cards (Bahasa Indonesia, no "Muse"). Content comes from the files. */
object ProactiveText {
    const val LABEL_BRIEFING = "Briefing pagi"
    const val LABEL_WINDDOWN = "Menjelang tidur"
    const val LABEL_REMINDER = "Pengingat"
    const val LABEL_SUMMARY = "Selama Jam Tenang"

    const val WINDDOWN_TITLE = "Waktunya tidur?"
    const val BTN_SLEEP = "Ya, tidur"
    const val BTN_SNOOZE = "Nanti 15 menit"
    const val BTN_DISMISS = "Tidak sekarang"
    const val ID_SLEEP = "sleep"
    const val ID_SNOOZE = "snooze"
    const val ID_DISMISS = "dismiss"

    const val GUEST_CHIP = "Mode Tamu"

    private val MONTHS = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

    /** "23.30" (Indonesian time separator). */
    fun time(t: LocalTime): String = "%02d.%02d".format(t.hour, t.minute)

    fun bedtimeLine(t: LocalTime): String = "Jam tidur pukul ${time(t)}"

    /** "hari ini" / "besok" / "10 Des" relative to the day the reminder is shown. */
    fun dueRelative(due: LocalDate, shownOn: LocalDate): String = when (ChronoUnit.DAYS.between(shownOn, due)) {
        0L -> "hari ini"
        1L -> "besok"
        else -> "${due.dayOfMonth} ${MONTHS[due.monthValue - 1]}"
    }

    fun reminderLine(title: String, amount: String?, dueRel: String): String =
        buildString {
            append(title)
            if (amount != null) append(" · ").append(amount)
            append(" · jatuh tempo ").append(dueRel)
        }

    fun reminderTitle(count: Int, single: String): String = if (count == 1) single else "$count pengingat"

    /** One sentence for all items of a slot: "Pengingat: Listrik jatuh tempo besok dan Internet jatuh tempo hari ini." */
    fun reminderSpeech(parts: List<Pair<String, String>>): String =
        "Pengingat: " + joinAnd(parts.map { (title, rel) -> "$title jatuh tempo $rel" }) + "."

    fun summaryTitle(count: Int): String = "$count pengingat tertunda"

    fun more(n: Int): String = "+$n lainnya"

    internal fun joinAnd(xs: List<String>): String = when (xs.size) {
        0 -> ""
        1 -> xs[0]
        else -> xs.dropLast(1).joinToString(", ") + " dan " + xs.last()
    }
}
