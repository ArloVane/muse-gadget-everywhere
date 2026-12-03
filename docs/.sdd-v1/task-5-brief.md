# Brief Tugas 5: Parser kontrak glance & Jam Tenang
**Menutup** 4.1, 4.2, 4.3. **Review Focus 1, 2.**
**Files:** Create `asta/data/GlanceFile.kt`, modify `asta/data/QuietHours.kt` (dari Tugas 2); Test `GlanceFileTest.kt`, `QuietHoursFileTest.kt`, `QuietHoursResolverTest.kt`.
**Interfaces:**
- `enum class Urgency { U0, U1, U2, SUCCESS }`; `data class GlanceContent(val text: String, val meta: String?, val icon: String, val urgency: Urgency, val progress: Float?, val expiresAt: java.time.Instant?)`
- `object GlanceFile { const val MAX_BYTES = 4096; fun parse(text: String): GlanceContent? }` (null bila tak valid, `version != 1`, `text` kosong/ > 80, progress di luar 0..1; ikon tak dikenal → `"schedule"`; ukuran > `MAX_BYTES` → null)
- `object GlanceSelector { fun select(fromFile: GlanceContent?, manualText: String, now: java.time.Instant): GlanceContent? }` — prioritas berkas (belum kedaluwarsa) > teks manual (U0, ikon `schedule`) > null
- `data class QuietWindow(val start: Instant, val end: Instant)`, `data class QuietWindows(val updatedAt: Instant, val windows: List<QuietWindow>)`
- `object QuietHoursFile { const val MAX_BYTES = 8192; fun parse(text: String): QuietWindows? }` (mengabaikan jendela `end <= start`; 1–14 jendela; null bila tidak ada yang valid)
- `enum class QuietSource { DYNAMIC, MANUAL }`; `data class QuietDecision(val quiet: Boolean, val source: QuietSource, val dynamicCoveredUntil: Instant?)`
- `object QuietHoursResolver { fun resolve(now: java.time.ZonedDateTime, manual: ManualRange, dynamic: QuietWindows?, followDynamic: Boolean): QuietDecision }`
- [ ] **Step 1 (tes):**
  - `GlanceFileTest`: `valid_full_example` (contoh persis dari spec → semua kolom terisi); `broken_json_null`; `oversize_null` (4.097 byte); `text_81_chars_null`; `unknown_icon_falls_back`; `selector_priority` (tiga skenario spec); `expired_file_ignored`.
  - `QuietHoursFileTest`: contoh spec valid; `end_before_start_dropped_others_kept`; `fifteen_windows_rejected`; `oversize_null`.
  - `QuietHoursResolverTest` (zona `Asia/Tokyo`): `dynamic_active` (jendela 2026-12-04T23:30+09:00–2026-12-05T07:00+09:00: 01:00 aktif; 20:00 tidak); `dynamic_overrides_manual` (jendela 02:00–09:00, manual 23:00–07:00, sekarang 23:30 → `quiet=false`, source DYNAMIC); `expired_after_7d` (`updatedAt` = now − 7 hari − 1 menit → source MANUAL); `after_last_window_falls_to_manual`; `follow_off_uses_manual`; `manual_crosses_midnight` (Sabtu 02:00, semua hari → aktif); `manual_day_pills` (Sen–Jum saja, Sabtu 23:30 → tidak; Jumat 23:30 → ya; Sabtu 02:00 → ya karena dimulai Jumat); `manual_start_equals_end_disabled`; `dst_free_timezone_change` (sama instan, zona berbeda `Asia/Jakarta` menghasilkan keputusan manual berbeda sesuai jam lokal).
- [ ] **Step 2:** tiga kelas → GAGAL. **Step 3:** implementasi (`OffsetDateTime.parse`; `Instant` untuk perbandingan dinamis; manual memakai `ZonedDateTime` lokal). **Step 4:** PASS. **Step 5:** Checkpoint.



## Global Constraints (dari rencana)

- `vendor/muse-gadget-sdk` **tidak boleh diubah**; `git diff -- vendor/muse-gadget-sdk` harus kosong di akhir tiap tugas.
- Overlay Python (`app/src/main/python/androidtv/`) **tidak diubah** di v1.
- `applicationId = ai.asta.gadget`; `namespace` tetap `ai.muse.gadgeteverywhere` (jangan direfaktor).
- `minSdk 24`, `targetSdk 35`, `compileSdk 35`.
- Cache bitmap avatar ≤ **16 MB** (`16 * 1024 * 1024` byte); hanya pasangan aktif + target.
- Transisi pose ≤ **500 ms**; FPS: idle ≤ 15, listening ≤ 30, transisi ≤ 60 maks 600 ms, malam 0.
- Auto-kembali: B 30, C 60, D 60, E 30, F 120 detik. Error: pose 8 detik lalu idle. Boot 2 detik.
- Kontrak berkas: `workspace/asta/glance.json` (≤ 4 KiB) dan `workspace/asta/quiet-hours.json` (≤ 8 KiB); jalur lewat `DeviceBridge.workspaceFile` (pagar jalur yang ada); kedaluwarsa Jam Tenang 7 hari.
- Tanpa root; tanpa bayangan/elevasi; tanpa putih murni; tanpa string "Muse" di teks pengguna (kecuali daftar putih atribusi).
- Perilaku API yang belum pasti ditandai **[verifikasi di device]** — jangan dianggap benar sampai tugas 21 mencatat hasilnya.
- **Commit dan push hanya bila Asta memintanya.** Langkah "checkpoint" di bawah = jalankan `git status`/`git diff --stat` dan laporkan; commit hanya atas permintaan, dengan gaya pesan riwayat repo dan baris `Co-Authored-By` dari konfigurasi sesi.

## Review Focus

Masukan/kondisi yang disiratkan spec tetapi paling mungkin menggigit pemakai; tiap butir punya tes di tugas pemilik (tertera):

1. **Berkas kontrak ditulis setengah jalan / rusak / sangat besar** → tampilan tidak berkedip atau crash; isi valid terakhir dipertahankan (Tugas 5, 6, 13).
2. **Jam/zona waktu sistem berubah, atau HP melewati tengah malam saat rentang manual melewati tengah malam** → status Jam Tenang tepat (Tugas 5).
3. **Rotasi saat transisi avatar, saat overlay Listening/Speaking, atau berturut-turut cepat** → tanpa crash, tanpa decode ulang, tanpa sesi putus (Tugas 11, 17, 18, 20).
4. **Aset gambar hilang/rusak, atau izin mikrofon ditolak / pengenal suara tidak ada** → pose `idle`/`error` yang jujur, bukan crash (Tugas 10, 11, 15).
5. **Nama panggilan kosong, sangat panjang, atau berisi karakter khusus; teks glance 80 karakter** → ditolak/dipotong rapi, tata letak utuh (Tugas 2, 12, 16).


## Review Focus (dari rencana)

Masukan/kondisi yang disiratkan spec tetapi paling mungkin menggigit pemakai; tiap butir punya tes di tugas pemilik (tertera):

1. **Berkas kontrak ditulis setengah jalan / rusak / sangat besar** → tampilan tidak berkedip atau crash; isi valid terakhir dipertahankan (Tugas 5, 6, 13).
2. **Jam/zona waktu sistem berubah, atau HP melewati tengah malam saat rentang manual melewati tengah malam** → status Jam Tenang tepat (Tugas 5).
3. **Rotasi saat transisi avatar, saat overlay Listening/Speaking, atau berturut-turut cepat** → tanpa crash, tanpa decode ulang, tanpa sesi putus (Tugas 11, 17, 18, 20).
4. **Aset gambar hilang/rusak, atau izin mikrofon ditolak / pengenal suara tidak ada** → pose `idle`/`error` yang jujur, bukan crash (Tugas 10, 11, 15).
5. **Nama panggilan kosong, sangat panjang, atau berisi karakter khusus; teks glance 80 karakter** → ditolak/dipotong rapi, tata letak utuh (Tugas 2, 12, 16).


## Peta berkas (dari rencana)

Semua jalur Kotlin relatif ke `app/src/main/java/ai/muse/gadgeteverywhere/`; tes JVM di `app/src/test/java/ai/muse/gadgeteverywhere/asta/` (nama `<Kelas>Test.kt`); tes instrumentasi di `app/src/androidTest/java/ai/muse/gadgeteverywhere/asta/`.

| Berkas (baru kecuali ditandai) | Tanggung jawab | Murni (JVM)? |
|---|---|---|
| `asta/theme/AstaTheme.kt` | semua token (warna, sp/dp, durasi, easing) | ya |
| `asta/theme/Fonts.kt` | muat Inter, `tnum` | tidak |
| `asta/settings/AstaSettings.kt` | pembungkus bertipe di atas `AppSettings` (sub-objek `asta`) | ya (store tiruan) |
| `asta/avatar/AvatarStateMachine.kt` | state + tabel transisi + efek | ya |
| `asta/avatar/Schedulers.kt` | `BlinkScheduler`, `BreathCurve`, `SpeakMouthScheduler` | ya |
| `asta/avatar/BoundedAssetCache.kt` | cache berbatas byte | ya |
| `asta/avatar/FramePacer.kt` + `FrameClock.kt` | pembatas FPS; pembungkus `Choreographer` | pacer ya |
| `asta/avatar/AvatarView.kt` | View avatar | tidak |
| `asta/data/GlanceFile.kt` | parse + pemilih glance | ya |
| `asta/data/QuietHours.kt` | parse, `ManualRange`, `QuietHoursResolver` | ya |
| `asta/data/WorkspaceWatcher.kt` | polling 5 dtk, simpan isi valid terakhir | ya (sumber tiruan) |
| `asta/data/QuietGate.kt` | tolak `speech.say`/`screen.show` proaktif | ya |
| `asta/layout/LayoutSpec.kt` | grid landscape/portrait, zona | ya |
| `asta/layout/PixelShift.kt` | pola 3×3 | ya |
| `asta/layout/GestureRouter.kt` + `AutoReturnTimer.kt` | zona gestur, timer | ya |
| `asta/night/NightController.kt` | `NightPolicy`, `BrightnessPlan` (murni) + pengendali jendela | sebagian |
| `asta/session/AstaSession.kt` | pemilik sesi berumur-aplikasi, `HomeUiState` | sebagian |
| `asta/session/SpeechListener.kt` | pembungkus `SpeechRecognizer` di balik `SpeechEngine` | sebagian |
| `asta/ui/*` | `ClockView`, `StatusBar`, `GlanceCard`, `EdgeHints`, `PrivacyIndicator`, layout landscape/portrait, `ScreenHost`, `EmptyStateScreen`, `FrameScreen`, overlay, `SettingsScreen` | tidak |
| `asta/ui/HomeActivity.kt` + `HomeController.kt` | host, rotasi, pemulihan state | tidak |
| `asta/ui/CaptionPanel.kt` | `SentenceSplitter`, `CaptionModel` murni + View | sebagian |
| *ubah* `GadgetApplication.kt`, `NativeMedia.kt`, `GadgetService.kt`, `DeviceBridge.kt`, `DisplayActivity.kt`, `AppSettings.kt` (hanya baca), `AndroidManifest.xml`, `res/values/strings.xml`, `colors.xml`, `.github/workflows/ci.yml`, `app/build.gradle.kts` | titik sentuh minimal | — |
| `scripts/audit_strings.py`, `scripts/soak_sample.sh`, `scripts/rotate_100x.sh` | audit dan pengukuran di device | — |

