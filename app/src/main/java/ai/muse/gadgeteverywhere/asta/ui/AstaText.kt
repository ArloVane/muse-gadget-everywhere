package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.layout.AstaScreen

/**
 * User-facing text for screens, overlays and settings (Indonesian; the nickname is always passed
 * in, never a literal "Asta"; no generic "Muse"). Home texts stay in [HomeText].
 */
object AstaText {
    // Overlays (spec overlays).
    const val LISTENING = "Mendengar…"
    fun thinking(name: String) = "$name mikir…"
    fun errorMisheard(name: String) = "$name nggak nangkep, coba lagi ya"
    fun errorPermission(name: String) = "$name butuh izin mikrofon untuk mendengar"
    const val ERROR_NO_RECOGNIZER = "Pengenal suara belum terpasang di HP ini"
    fun errorSpeech(name: String) = "$name nggak bisa bicara sekarang, coba lagi ya"
    const val OFFLINE_FULL = "Offline — jam, alarm, timer tetap jalan"
    const val OFFLINE_SHORT = "Offline"
    const val CANCEL_LISTENING = "Batalkan"

    // v2 voice loop (spec voice-loop)
    const val DONE_RECORDING = "Selesai"
    const val RETRY_VOICE = "Ulang"
    const val RECORDING = "Merekam…"
    fun recordingElapsed(totalSec: Long): String = "%d:%02d".format(totalSec / 60, totalSec % 60)

    // Navigation / generic.
    const val BACK = "Kembali"
    const val SETTINGS = "Pengaturan"

    // Honest empty states (spec screen-navigation): one sentence, no dates promised, no sample data.
    fun screenTitle(screen: AstaScreen): String = when (screen) {
        AstaScreen.INBOX -> "Inbox"
        AstaScreen.TODAY -> "Hari Ini"
        AstaScreen.HOME_MEDIA -> "Rumah & Media"
        AstaScreen.TOOLS -> "Alat"
        AstaScreen.SETTINGS -> SETTINGS
        AstaScreen.FRAME -> "Layar Frame"
        AstaScreen.HOME -> ""
    }

    fun emptySentence(screen: AstaScreen): String = when (screen) {
        AstaScreen.INBOX -> "Inbox belum tersedia — pesan dan percakapan akan tampil di sini di versi berikutnya."
        AstaScreen.TODAY -> "Hari Ini belum tersedia — jadwal dan ringkasan harian akan tampil di sini di versi berikutnya."
        AstaScreen.HOME_MEDIA -> "Rumah & Media belum tersedia — kontrol perangkat dan pemutar akan tampil di sini di versi berikutnya."
        // v2: E has the fixed "Catatan" tile now; the sentence covers only the missing quick actions.
        AstaScreen.TOOLS -> "Belum ada pintasan cepat — tombol akan muncul di sini setelah diatur. Catatan tetap bisa dibuka."
        else -> ""
    }

    // Screen E (Alat) v2: quick actions + notes (tasks 3.13–3.15).
    const val NOTES_TITLE = "Catatan"
    const val NOTES_EMPTY = "Belum ada catatan."
    const val NOTES_UNREADABLE = "Berkas catatan rusak dan tidak bisa dibaca."
    const val NOTE_DELETE = "Hapus catatan"
    const val BACK_TO_TOOLS = "Kembali ke Alat"
    const val SENT = "Terkirim"
    const val NOT_SENT = "Tidak terkirim — belum tersambung"

    const val FRAME_EMPTY = "Belum ada foto"
    const val FRAME_EMPTY_META = "Ketuk layar untuk kembali"

    // Settings sections (spec settings, order of DESIGN-BRIEF 2.4 F). The first section is titled
    // with the current nickname (dynamic), so no constant here.
    const val SEC_DISPLAY = "Tampilan"
    const val SEC_QUIET = "Jam Tenang"
    const val SEC_VOICE = "Suara"
    const val SEC_PRIVACY = "Privasi"
    const val SEC_HEALTH = "Kesehatan"

    // Pengaturan → Suara (v2, tasks 5.7/5.8)
    const val VOICE_LANGUAGE = "Bahasa suara bawaan"
    const val VOICE_LANGUAGE_META = "Dipakai saat jawaban tidak menyebut bahasa."
    const val VOICE_STATUS_ENGINE = "Mesin suara"
    const val VOICE_STATUS_LANGUAGE = "Bahasa terpakai"
    const val VOICE_STATUS_MUSE = "Koneksi Muse"
    const val VOICE_STATUS_MIC = "Izin mikrofon"
    const val VOICE_STATUS_WHISPER = "WhisperIME"
    const val VOICE_BACKUP = "Pengenal suara lokal (cadangan)"
    const val VOICE_BACKUP_META = "Cadangan manual. Akurasi lebih rendah dari mode biasa, dan Muse tetap diperlukan untuk menjawab."
    const val VOICE_EMPTY = "Pengaturan suara belum tersedia — pilihan suara dan mikrofon akan tampil di sini di versi berikutnya."
    const val PRIVACY_EMPTY = "Pengaturan privasi belum tersedia — mode tamu dan izin akan tampil di sini di versi berikutnya."

    // Privasi section (v2, task 4.8).
    const val GUEST = "Mode Tamu"
    const val GUEST_META = "Sembunyikan tagihan dan konten pribadi dari layar dan suara. Timer, catatan, dan jam tetap jalan."

    // Asta section.
    const val NAME = "Nama panggilan"
    const val NAME_REJECTED = "Nama harus 1–16 karakter dan tidak boleh kosong"
    const val SAVE = "Simpan"
    const val CLEAR = "Kosongkan"
    const val ACCENT = "Warna aksen"
    const val ACCENT_GOLD = "Emas"
    const val ACCENT_GREEN = "Hijau"
    const val ACCENT_RED = "Merah"
    const val CLOCK_FORMAT = "Format jam"
    const val CLOCK_24 = "24 jam"
    const val CLOCK_12 = "12 jam"
    const val GLANCE_TEXT = "Teks glance manual"
    const val GLANCE_HINT = "Kosong = kartu glance tidak tampil"
    const val FRAME_ROW = "Layar Frame"
    const val ABOUT = "Tentang"
    const val ABOUT_CREDITS = "Font Inter (SIL OFL 1.1) · Ikon Material Symbols (Apache 2.0)"
    const val CONTROL_PANEL = "Panel Kontrol"
    const val CONTROL_PANEL_META = "Pairing, layanan, dan diagnosis"

    // Display section.
    const val BRIGHT_DAY = "Kecerahan siang"
    const val BRIGHT_NIGHT = "Kecerahan malam"
    const val NIGHT_MODE = "Mode Malam"
    const val NIGHT_AUTO = "Otomatis"
    const val NIGHT_ALWAYS = "Selalu"
    const val NIGHT_OFF = "Mati"
    const val CLOCK_OFF_NIGHT = "Jam mati saat malam"
    const val CLOCK_OFF_NIGHT_META = "Layar hitam, sentuh untuk lihat jam 10 detik"
    const val IDLE_FPS = "FPS idle"
    const val ORIENTATION = "Orientasi"
    const val ORIENT_AUTO = "Otomatis"
    const val ORIENT_LANDSCAPE = "Kunci landscape"
    const val ORIENT_PORTRAIT = "Kunci portrait"
    const val PREVIEW = "Pratinjau avatar"
    const val PREVIEW_META = "Hanya peragaan: mikrofon dan suara tidak dipakai"

    // Quiet hours section.
    const val QUIET_FOLLOW = "Ikuti jadwal dinamis"
    const val QUIET_FOLLOW_META = "Dari berkas jadwal tidur bila ada dan masih berlaku"
    const val QUIET_START = "Mulai"
    const val QUIET_END = "Selesai"
    const val QUIET_DAYS = "Hari"
    val DAY_SHORT = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
    const val QUIET_STATUS = "Status"
    const val QUIET_SOURCE_MANUAL = "Manual"
    fun quietSourceDynamic(until: String) = "Dinamis, berlaku hingga $until"
    const val QUIET_ACTIVE = "Jam Tenang aktif sekarang"
    const val QUIET_INACTIVE = "Jam Tenang tidak aktif sekarang"

    // Health section.
    const val HEALTH_BATTERY = "Baterai"
    const val HEALTH_TEMP = "Suhu baterai"
    const val HEALTH_WIFI = "Wi-Fi"
    const val HEALTH_SERVICE = "Layanan"
    const val HEALTH_UPTIME = "Uptime aplikasi"
    const val UNAVAILABLE = "tidak tersedia"
    const val CONNECTED = "Tersambung"
    const val DISCONNECTED = "Terputus"
    const val CHARGING = "mengisi"
    const val NOT_CHARGING = "tidak mengisi"

    // Avatar state names for the preview chips.
    const val ST_BOOT = "Mulai"
    const val ST_IDLE = "Diam"
    const val ST_LISTEN = "Dengar"
    const val ST_THINK = "Mikir"
    const val ST_SPEAK = "Bicara"
    const val ST_ERROR = "Error"
    const val ST_SLEEP = "Tidur"
}
