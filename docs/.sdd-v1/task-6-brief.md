# Brief Tugas 6: `WorkspaceWatcher` + `QuietGate`
**Menutup** 4.4, 4.5 (bagian logika). **Review Focus 1.**
**Files:** Create `asta/data/WorkspaceWatcher.kt`, `asta/data/QuietGate.kt`; Test `WorkspaceWatcherTest.kt`, `QuietGateTest.kt`.
**Interfaces:**
- `interface FileSource { fun stat(relativePath: String): FileStat?; fun readText(relativePath: String, maxBytes: Int): String? }`; `data class FileStat(val lastModified: Long, val size: Long)`
- `class WorkspaceWatcher<T : Any>(source: FileSource, path: String, maxBytes: Int, parse: (String) -> T?) { var current: T?; fun tick(): Boolean /* true bila current berubah */ }` — hanya membaca bila `stat` berubah; parse gagal → `current` dipertahankan.
- `class QuietGate(private val nowMs: () -> Long, private val isQuiet: () -> Boolean, private val lastUserInteractionMs: () -> Long, private val exemptMs: Long = 120_000) { fun checkProactive(command: String) }` — melempar `IllegalStateException("quiet_hours")` bila `isQuiet()` dan `nowMs() - lastUserInteractionMs() > exemptMs`.
- [ ] **Step 1 (tes):** `watcher_reads_only_on_change` (sumber tiruan menghitung `readText`; 3 tick tanpa perubahan → 1 baca); `watcher_keeps_last_good_on_broken` (valid → rusak → `current` tetap nilai valid, `tick()` false); `watcher_ignores_oversize`; `watcher_missing_file_keeps_none`; `gate_blocks_proactive_in_quiet`; `gate_allows_within_120s_of_interaction`; `gate_blocks_at_120s_plus_1ms`; `gate_allows_when_not_quiet`.
- [ ] **Step 2:** GAGAL. **Step 3:** implementasi. **Step 4:** PASS. **Step 5:** Checkpoint.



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

