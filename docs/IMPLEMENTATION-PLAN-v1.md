# v1 Karakter — Rencana Implementasi

> **Untuk agen pelaksana:** WAJIB pakai `superpowers:subagent-driven-development` (disarankan) atau `superpowers:executing-plans`. Langkah memakai kotak centang (`- [ ]`). TDD wajib: tes ditulis dan terbukti GAGAL dulu; **dilarang mengubah tes agar cocok dengan implementasi** (kecuali Asta memintanya).

**Tujuan:** Membangun layar Avatar Home Asta yang hidup (landscape + portrait), Jam Tenang dinamis, Mode Malam, navigasi, overlay, Pengaturan, dan rotasi yang aman memori/sesi.

**Arsitektur:** Logika murni (state machine, resolver, parser, cache, grid, gestur) dipisah dari View dan diuji sebagai JVM unit test. Satu `HomeActivity` + `AstaSession` (pemilik sesi mic/TTS/state, berumur-aplikasi) agar rotasi tidak memutus apa pun. Kode baru di subpaket `asta/`; titik sentuh ke kode upstream minimal.

**Tech Stack:** Kotlin, Android Views terprogram (tanpa Compose/XML layout), JUnit 4 (JVM), AndroidX Test (instrumentasi), `org.json`, `java.time` (desugaring), font Inter, Material Symbols Rounded.

**Spec:** `openspec/changes/v1-karakter/` (proposal, design, `specs/*/spec.md`, `tasks.md`). Nomor "Menutup tasks.md x.y" di tiap tugas mengacu ke `tasks.md`. Sumber angka visual: `docs/DESIGN-BRIEF.md`.

## Global Constraints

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

---

## Peta berkas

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

---

## Strategi tes

| Lapis | Alat | Apa | Dijalankan |
|---|---|---|---|
| JVM unit | JUnit 4 + `org.json:json` (stub Android `org.json` tidak berjalan di JVM) | semua kelas "murni" di peta; setiap `Scenario` spec yang bisa dihitung tanpa View | lokal `./gradlew :app:testDebugUnitTest`; CI (tugas 1) |
| Statis | `lintDebug`, `scripts/audit_strings.py`, uji inventaris aset | string "Muse", aset di luar daftar, putih murni | lokal + CI |
| Instrumentasi | AndroidX Test + `ActivityScenario` (+ UiAutomator bila perlu) di Pocophone F1 | transisi ≤ 500 ms, batas cache nyata, rotasi, sesi mic tiruan | lokal di device (`:app:connectedDebugAndroidTest`); CI hanya meng-*compile* (`assembleDebugAndroidTest`) |
| Skrip device | `scripts/*.sh` via `adb` | `dumpsys meminfo`, suhu, rotasi 100×, soak | manual terjadwal (tugas 19–22) |
| Manual terpandu | checklist tertulis (ada di tugas) | mic WhisperIME nyata saat rotasi, gestur navigasi gestur, keterbacaan 1/2 m, anti burn-in | Asta di device |

Aturan: View tidak diuji untuk logika — logika hidup di kelas murni. Tes instrumentasi mengukur perilaku yang hanya ada di device (memori, waktu, sesi).

---

## Fase A — Fondasi (tanpa UI)

### Tugas 1: Infrastruktur build & CI
**Menutup tasks.md** 1.1, 1.2.
**Files:** Modify `app/build.gradle.kts`, `.github/workflows/ci.yml`; Create `app/src/test/java/ai/muse/gadgeteverywhere/asta/SmokeTest.kt`.
**Interfaces:** Produces: modul `test` JVM berjalan; `java.time` tersedia di `minSdk 24`.
- [ ] **Step 1:** Tulis `SmokeTest` yang memakai `org.json.JSONObject("{}")` dan `java.time.Instant.parse("2026-12-04T00:00:00Z")`, `assertEquals(1796342400L, instant.epochSecond)`.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests "*SmokeTest"` → harus GAGAL (org.json tidak berjalan di JVM / `java.time` tidak terselesaikan).
- [ ] **Step 3:** Tambah `testImplementation("org.json:json:20240303")`; aktifkan `compileOptions { isCoreLibraryDesugaringEnabled = true }` + `coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")` **[verifikasi: versi terbaru yang kompatibel dengan AGP proyek; cek lewat Gradle resolve]**. Tambah langkah `./gradlew :app:testDebugUnitTest` di `ci.yml` sebelum `assembleDebug` (kedua baris matrix).
- [ ] **Step 4:** Ulang perintah Step 2 → PASS; jalankan `./gradlew -PmodernRuntime=false :app:assembleDebug :app:lintDebug` → sukses (bila toolchain lokal tersedia; bila tidak, andalkan CI dan laporkan).
- [ ] **Step 5:** Checkpoint.

### Tugas 2: `AstaTheme` + `AstaSettings`
**Menutup** 2.1, 2.2.
**Files:** Create `asta/theme/AstaTheme.kt`, `asta/settings/AstaSettings.kt`; Test `AstaThemeTest.kt`, `AstaSettingsTest.kt`.
**Interfaces:**
- Produces `object AstaTheme { val colors: Colors; val text: TextTokens; val motion: Motion; val grid: GridTokens }` dengan `Colors.bgBase: Int` (= `0xFF0C0B0D.toInt()`) dan seterusnya sesuai spec `design-tokens`; `TextTokens.clockHome = 104f` dst. (sp); `Motion.crossfadeMs = 180`, `transitionMaxMs = 500`, `errorHoldMs = 8000`, `bootMs = 2000`, `idleFps = 15`, `listenFps = 30`; `GridTokens.marginHLandscapeDp = 40`, `marginHPortraitDp = 24`, `gutterDp = 16`.
- Produces `interface SettingsStore { fun read(): JSONObject; fun write(value: JSONObject) }`; `class AstaSettings(store: SettingsStore)` dengan properti bertipe: `name: String` (default "Asta"), `accent: Accent`, `clock24: Boolean`, `glanceText: String`, `brightnessDay: Float` (0,6), `brightnessNight: Float` (0,1), `nightMode: NightSetting {AUTO, ALWAYS, OFF}`, `clockOffAtNight: Boolean`, `idleFps: Int` (15), `orientation: OrientationMode {AUTO, LOCK_LANDSCAPE, LOCK_PORTRAIT}`, `quietFollowDynamic: Boolean` (true), `quietManual: ManualRange` (23:00–07:00 semua hari), `sleepAfterMin: Int` (15); `fun setName(value: String): Boolean` (false bila kosong/spasi/ > 16 setelah trim; tidak mengubah nilai).
- [ ] **Step 1 (tes):** `AstaThemeTest`: `assertEquals(0xFF0C0B0D.toInt(), AstaTheme.colors.bgBase)` untuk setiap token tabel brief §2.5 (satu `assertEquals` per token); `no_pure_white`: iterasi semua properti warna, `assertNotEquals(0xFFFFFFFF.toInt(), it)`. `AstaSettingsTest`: `defaults()` memeriksa semua nilai default di atas; `blank_name_rejected()` → `setName("   ")` bernilai false dan `name == "Asta"`; `long_name_rejected()` (17 karakter); `legacy_keys_untouched()` — store berisi `{"token":"x"}`, setelah `setName("Bintang")` kunci `token` tetap dan `asta.name == "Bintang"`.
- [ ] **Step 2:** Jalankan `./gradlew :app:testDebugUnitTest --tests "*AstaThemeTest" --tests "*AstaSettingsTest"` → GAGAL (kelas belum ada).
- [ ] **Step 3:** Implementasikan kedua berkas; pembungkus menulis hanya sub-objek `asta` dan mempertahankan kunci lain; `ManualRange` didefinisikan di Tugas 7, jadi di sini beri `data class ManualRange(val startMin: Int, val endMin: Int, val days: Set<java.time.DayOfWeek>)` di `QuietHours.kt` lebih dulu (berkas dibuat di tugas ini dengan hanya kelas itu).
- [ ] **Step 4:** Ulang → PASS. **Step 5:** Checkpoint.

### Tugas 3: `AvatarStateMachine`
**Menutup** 3.1.
**Files:** Create `asta/avatar/AvatarStateMachine.kt`; Test `AvatarStateMachineTest.kt`.
**Interfaces:**
- `enum class AvatarState { BOOT, IDLE, LISTENING, THINKING, SPEAKING, ERROR, SLEEP }`
- `enum class TimeoutKind { BOOT, ERROR, THINKING, SLEEP }`
- `sealed interface AvatarEvent { object AppStarted; object ConnectionReady; object ConnectionLost; object Tap; object MicStarted; object SpeechResult; object Cancelled; object RecognizerError; object TtsStarted; object TtsDone; object TtsError; object Interaction; data class Timeout(val kind: TimeoutKind) }`
- `sealed interface AvatarEffect { data class StateChanged(val from: AvatarState, val to: AvatarState); data class Schedule(val kind: TimeoutKind, val delayMs: Long); data class Cancel(val kind: TimeoutKind) }`
- `class AvatarStateMachine(private val sleepAfterMs: Long = 15 * 60_000L) { var state: AvatarState; fun onEvent(event: AvatarEvent): List<AvatarEffect> }` — murni, tanpa `Handler`.
- [ ] **Step 1 (tes):** `transition_table` parametris: satu baris per entri tabel spec (mis. `IDLE + Tap → LISTENING`, `LISTENING + SpeechResult → THINKING`, `THINKING + TtsStarted → SPEAKING`, `SPEAKING + TtsDone → IDLE`, `ERROR + Timeout(ERROR) → IDLE`, `IDLE + Timeout(SLEEP) → SLEEP`, `SLEEP + Interaction → IDLE`, `* + ConnectionLost → ERROR`, `* + AppStarted → BOOT`); `error_schedules_8s`: masuk `ERROR` menghasilkan `Schedule(ERROR, 8000)`; `invalid_event_ignored`: `IDLE + TtsDone` → state `IDLE`, efek kosong; `boot_needs_both`: `BOOT` + `Timeout(BOOT)` saja tetap `BOOT` sampai `ConnectionReady`, dan sebaliknya; `thinking_times_out_30s`: efek `Schedule(THINKING, 30000)` dan `Timeout(THINKING)` → `IDLE`; `sleep_schedule_resets_on_interaction`: tiap `Interaction` saat `IDLE` menghasilkan `Cancel(SLEEP)` lalu `Schedule(SLEEP, 900000)`; matriks penuh `all_states_all_events_never_throw` (7 × 13 kombinasi).
- [ ] **Step 2:** jalankan `--tests "*AvatarStateMachineTest"` → GAGAL. **Step 3:** implementasi (satu `when` bersarang; `Schedule/Cancel` sesuai tes). **Step 4:** PASS. **Step 5:** Checkpoint.

### Tugas 4: Penjadwal perilaku idle + cache bitmap + pembatas frame
**Menutup** 3.2, 3.3, 3.4. **Memuat uji risiko memori bitmap (lapis JVM).**
**Files:** Create `asta/avatar/Schedulers.kt`, `asta/avatar/BoundedAssetCache.kt`, `asta/avatar/FramePacer.kt`; Test `SchedulersTest.kt`, `BoundedAssetCacheTest.kt`, `FramePacerTest.kt`.
**Interfaces:**
- `class BlinkScheduler(random: java.util.Random) { fun nextDelayMs(): Long /* 3000..7000 */; fun isDouble(): Boolean /* p=0.10 */; val closedMs: Long = 120 }`
- `object BreathCurve { fun scaleY(tMs: Long): Float /* 1.000..1.012, periode 4000 */ }`
- `class SpeakMouthScheduler(random: java.util.Random) { fun nextSwapDelayMs(): Long /* 125..167 ms dasar ±30 */ }` (6–8 tukar/detik)
- `class BoundedAssetCache<V : Any>(val maxBytes: Long, private val sizeOf: (V) -> Long, private val loader: (String) -> V) { fun get(name: String): V; fun retain(names: Set<String>); val totalBytes: Long; val decodeCount: Int; fun contains(name: String): Boolean }` — melempar `IllegalStateException("cache budget")` bila himpunan `retain` + permintaan saat ini sendiri melebihi `maxBytes`; entri di luar himpunan `retain` dibuang lebih dulu sebelum menolak.
- `class FramePacer(private val minIntervalNanos: Long) { fun shouldDraw(nowNanos: Long): Boolean }`
- [ ] **Step 1 (tes):**
  - `SchedulersTest`: `blink_delays_in_range` (200 sampel seed 42: semua ∈ [3000, 7000]); `double_blink_rate` (10.000 sampel: proporsi ∈ [0,08; 0,12]); `breath_bounds_and_period` (`scaleY(0)=1.0`, `scaleY(2000)=1.012` ±1e-4, `scaleY(4000)=1.0`); `mouth_rate` (1.000 sampel: rata-rata tukar/detik ∈ [6,8]).
  - `BoundedAssetCacheTest` (tiruan: `V = ByteArray`, `sizeOf = { it.size.toLong() }`): `budget_never_exceeded` (4 entri @ 3.097.600 byte = 880² × 4, `maxBytes = 16 * 1024 * 1024`, `retain` lalu `get` bergantian 1.000×, `totalBytes <= maxBytes` di tiap langkah); `retain_releases_others` (setelah `retain(setOf("a"))` hanya "a" tersisa); `second_get_is_cached` (`decodeCount` tidak naik); `over_budget_throws` (entri 10 MB × 2 dipin → `IllegalStateException`); `real_pair_sizes_fit`: konstanta `4 * 880 * 880 * 4L + 1L * 880 * 880 * 4 <= 16 * 1024 * 1024` (empat bitmap pasangan + satu statis).
  - `FramePacerTest`: `limits_to_15fps` (menggambar bila selisih ≥ 66.666.666 ns; 60 fps simulasi 1 detik menghasilkan 15 ±1 gambar); `limits_to_30fps`.
- [ ] **Step 2:** jalankan tiga kelas tes → GAGAL. **Step 3:** implementasi; `BreathCurve` = `1f + 0.012f * (0.5f - 0.5f * cos(2π t/4000))`; `BoundedAssetCache` tidak memakai `LruCache` (akuntansi byte sendiri). **Step 4:** PASS. **Step 5:** Checkpoint.

### Tugas 5: Parser kontrak glance & Jam Tenang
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

### Tugas 6: `WorkspaceWatcher` + `QuietGate`
**Menutup** 4.4, 4.5 (bagian logika). **Review Focus 1.**
**Files:** Create `asta/data/WorkspaceWatcher.kt`, `asta/data/QuietGate.kt`; Test `WorkspaceWatcherTest.kt`, `QuietGateTest.kt`.
**Interfaces:**
- `interface FileSource { fun stat(relativePath: String): FileStat?; fun readText(relativePath: String, maxBytes: Int): String? }`; `data class FileStat(val lastModified: Long, val size: Long)`
- `class WorkspaceWatcher<T : Any>(source: FileSource, path: String, maxBytes: Int, parse: (String) -> T?) { var current: T?; fun tick(): Boolean /* true bila current berubah */ }` — hanya membaca bila `stat` berubah; parse gagal → `current` dipertahankan.
- `class QuietGate(private val nowMs: () -> Long, private val isQuiet: () -> Boolean, private val lastUserInteractionMs: () -> Long, private val exemptMs: Long = 120_000) { fun checkProactive(command: String) }` — melempar `IllegalStateException("quiet_hours")` bila `isQuiet()` dan `nowMs() - lastUserInteractionMs() > exemptMs`.
- [ ] **Step 1 (tes):** `watcher_reads_only_on_change` (sumber tiruan menghitung `readText`; 3 tick tanpa perubahan → 1 baca); `watcher_keeps_last_good_on_broken` (valid → rusak → `current` tetap nilai valid, `tick()` false); `watcher_ignores_oversize`; `watcher_missing_file_keeps_none`; `gate_blocks_proactive_in_quiet`; `gate_allows_within_120s_of_interaction`; `gate_blocks_at_120s_plus_1ms`; `gate_allows_when_not_quiet`.
- [ ] **Step 2:** GAGAL. **Step 3:** implementasi. **Step 4:** PASS. **Step 5:** Checkpoint.

### Tugas 7: `LayoutSpec`, `PixelShift`, `GestureRouter`, `AutoReturnTimer`, `NightPolicy/BrightnessPlan`
**Menutup** 5.1, 5.2, 6.1, 6.2, bagian murni 5.3.
**Files:** Create `asta/layout/LayoutSpec.kt`, `asta/layout/PixelShift.kt`, `asta/layout/GestureRouter.kt`, `asta/layout/AutoReturnTimer.kt`, `asta/night/NightController.kt` (hanya bagian murni); Test `LayoutSpecTest.kt`, `PixelShiftTest.kt`, `GestureRouterTest.kt`, `AutoReturnTimerTest.kt`, `NightPolicyTest.kt`.
**Interfaces:**
- `data class Insets(val left: Float, val top: Float, val right: Float, val bottom: Float)` (dp); `data class RectDp(val l: Float, val t: Float, val r: Float, val b: Float)`
- `enum class Layout { LANDSCAPE, PORTRAIT }`; `data class AstaLayout(val kind: Layout, val bar: RectDp, val stage: RectDp, val rail: RectDp?, val clock: RectDp, val date: RectDp, val glance: RectDp, val hintTop: RectDp, val hintBottom: RectDp, val avatarBox: RectDp, val contentWidthDp: Float)`
- `object LayoutSpec { fun compute(widthDp: Float, heightDp: Float, cutout: Insets, gestureInsets: Insets): AstaLayout }` — `kind` dari rasio (tinggi > lebar → PORTRAIT)
- `object PixelShift { fun offsetDp(index: Int): Pair<Int, Int>; fun next(index: Int): Int; const val INTERVAL_MS = 180_000L }`
- `enum class AstaScreen { HOME, INBOX, TODAY, HOME_MEDIA, TOOLS, SETTINGS, FRAME }`; `object GestureRouter { fun decide(screen: AstaScreen, startX: Float, startY: Float, dx: Float, dy: Float, layout: AstaLayout, gestureInsets: Insets): AstaScreen? }`
- `class AutoReturnTimer { fun onShown(screen: AstaScreen, nowMs: Long); fun onTouch(nowMs: Long); fun isDue(nowMs: Long): Boolean }` — periode per layar di `AstaTheme.motion`
- `enum class DayNight { DAY, NIGHT }`; `object NightPolicy { fun decide(setting: NightSetting, quiet: Boolean): DayNight }`; `data class BrightnessResult(val windowBrightness: Float, val overlayAlpha: Float)`; `object BrightnessPlan { fun compute(requested: Float, daytimeMax: Float, systemMin: Float): BrightnessResult }` (alpha lapisan hitam 0–0,5 bila `requested*daytimeMax < systemMin`)
- [ ] **Step 1 (tes):**
  - `LayoutSpecTest`: landscape 817×393, cutout kiri 32: `contentWidth ≈ 737` hanya bila inset dihitung sesuai brief (assert `stage` kolom 1–7 lebar ±(7×46+6×16)), `rail` kolom 8–12; portrait 393×817 cutout atas 32: `bar.t = 56`, `bar.b = 88`, `avatarBox` 320×320, `clock.t ≥ 464`, `glance.t = 640`, `hintBottom` di 769–793; `portrait_upside_down_cutout_bottom` (cutout bawah 32 → margin bawah 56, bar.t = 24); `kind_from_ratio` (817×393 → LANDSCAPE, 393×817 → PORTRAIT, 600×600 → LANDSCAPE); `cutout_swaps_side` (landscape cutout kanan menggeser rail, bukan stage).
  - `PixelShiftTest`: `nine_distinct_positions` (indeks 0..8 → 9 pasangan unik, semuanya ∈ {-6,0,6}²); `cycle_27_min` (27 × `next` kembali ke indeks awal setelah 9 langkah); `never_exceeds_6dp`.
  - `GestureRouterTest` (tabel; portrait 393×817 `gestureInsets` kiri/kanan 24): `down_from_inbox_hint_band_opens_inbox` (start y 70, dy +120); `down_from_screen_edge_ignored` (start y 2); `horizontal_from_edge_ignored` (start x 10, dx +150 → null); `horizontal_from_content_right_opens_today` (start x 100, dx +150 → TODAY); `left_swipe_opens_media` (dx −150 → HOME_MEDIA); `up_from_bottom_hint_opens_tools` (start y 780, dy −120); `up_from_system_gesture_inset_ignored`; `side_to_side_forbidden` (screen=TODAY, dx −150 → HOME); `below_threshold_null`; `vertical_dominant_over_horizontal`.
  - `AutoReturnTimerTest`: `periods` (INBOX 30 000, TODAY 60 000, HOME_MEDIA 60 000, TOOLS 30 000, SETTINGS 120 000; HOME tidak pernah due; FRAME tidak pernah due); `touch_resets` (di TOOLS sentuh pada 25 000 → due pada 55 000, bukan 30 000); `no_api_for_rotation` — tes dokumentasi: `AutoReturnTimer` tidak punya metode `onRotate` (reflection assert) → rotasi tidak bisa me-reset.
  - `NightPolicyTest`: AUTO+quiet → NIGHT; AUTO+tidak quiet → DAY; ALWAYS → NIGHT; OFF+quiet → DAY. `BrightnessPlanTest` (digabung): `requested 0.10 × max 0.60 = 0.06` dengan `systemMin 0.10` → alpha ∈ (0, 0,5], `windowBrightness = 0.10`; `requested 0.60` → alpha 0.
- [ ] **Step 2:** GAGAL. **Step 3:** implementasi; angka dari `AstaTheme.grid`. **Step 4:** PASS. **Step 5:** Checkpoint.

### Tugas 8: `SentenceSplitter` + `CaptionModel`
**Menutup** 7.5 (logika).
**Files:** Create `asta/ui/CaptionPanel.kt` (bagian murni dulu); Test `CaptionModelTest.kt`.
**Interfaces:** `object SentenceSplitter { fun split(text: String): List<String> }`; `class CaptionModel(maxLinesLandscape: Int = 4, maxLinesPortrait: Int = 5) { fun start(sentences: List<String>); fun advance(); val active: String?; val previous: String?; val index: Int }`
- [ ] **Step 1 (tes):** `splits_on_sentence_punctuation` ("Halo. Ini jawaban." → ["Halo.", "Ini jawaban."]); `keeps_abbreviation_decimals` ("Harganya 3.5 juta. Ok?" → 2 kalimat); `advance_moves_active_to_previous` (aktif "Ini jawaban.", previous "Halo."); `restart_does_not_repeat` (`start` dengan daftar sama setelah `advance` tidak mereset `index` bila dipanggil lewat `restore(index)` yang dipakai rotasi); `empty_text_no_crash`.
- [ ] **Step 2–5:** GAGAL → implementasi → PASS → checkpoint.

---

## Fase B — Aset & tema Android

### Tugas 9: Font, ikon, string, audit
**Menutup** 1.3, 1.4, 1.5, 2.3.
**Files:** Create `app/src/main/res/font/inter_regular.ttf`, `inter_medium.ttf`, `inter_semibold.ttf`, `app/src/main/res/drawable/ic_*.xml` (39 ikon daftar N5), `scripts/audit_strings.py`, `scripts/audit_allowlist.txt`, `app/src/test/.../AssetInventoryTest.kt`, `NOTICE` (atribusi); Modify `res/values/strings.xml`, `res/values/colors.xml`, `asta/theme/Fonts.kt` (baru).
**Interfaces:** Produces `object Fonts { fun regular(ctx): Typeface; fun medium(ctx): Typeface; fun semibold(ctx): Typeface }`; `ic_<nama>` mengikuti nama Material Symbols (mis. `ic_mic`, `ic_bedtime`).
- [ ] **Step 1 (tes):** `AssetInventoryTest` (JVM, membaca direktori proyek via `System.getProperty("user.dir")`): `p1_assets_present` (12 nama persis `asta_*` di `assets/asta/`); `no_unknown_assets` (tidak ada berkas lain); `all_are_1200_square_rgba` (baca header PNG: lebar = tinggi = 1200, color type 6). Skrip audit: `python3 scripts/audit_strings.py` harus keluar kode 1 selama "Muse" generik ada di `strings.xml`.
- [ ] **Step 2:** jalankan keduanya → audit GAGAL (kode 1, daftar pelanggaran); inventaris PASS atau GAGAL sesuai fakta (laporkan apa adanya).
- [ ] **Step 3:** Unduh Inter dari rilis resmi `rsms/inter` (verifikasi nama berkas dan lisensi OFL di rilis) dan ikon dari `google/material-design-icons` (Apache 2.0); konversi SVG → VectorDrawable dengan `vd-tool` atau Android Studio; tulis atribusi di `NOTICE`; ganti string "Muse" di `strings.xml` (pakai placeholder nama dinamis `%1$s`, bukan literal "Asta"), sisakan hanya atribusi/pairing di `audit_allowlist.txt`. Ikon launcher N1 = tugas operator (non-blokir, jangan buat).
- [ ] **Step 4:** `python3 scripts/audit_strings.py` → kode 0; `./gradlew :app:lintDebug` → bersih. **Step 5:** Checkpoint.

---

## Fase C — View & sesi

### Tugas 10: `FrameClock` + `AvatarView`
**Menutup** 3.4 (bagian Android), 3.5. **Review Focus 4 (aset hilang).**
**Files:** Create `asta/avatar/FrameClock.kt`, `asta/avatar/AvatarView.kt`; Test instrumentasi `AvatarViewTest.kt`.
**Interfaces:** Consumes `AvatarStateMachine`, `BoundedAssetCache`, `BlinkScheduler`, `BreathCurve`, `SpeakMouthScheduler`, `FramePacer`.
- `class FrameClock(private val pacerFactory: () -> FramePacer) { fun start(onFrame: (nowNanos: Long) -> Unit); fun stop(); fun setMinIntervalNanos(v: Long); val isRunning: Boolean }` (pembungkus `Choreographer.postFrameCallback`)
- `class AvatarView(context: Context, private val cache: BoundedAssetCache<Bitmap>, private val assetLoader: (String) -> Bitmap) : FrameLayout { fun showState(state: AvatarState, animate: Boolean); fun setNightFilter(on: Boolean); fun setSpeaking(active: Boolean); fun onStopped(); val lastTransitionMs: Long }`
- [ ] **Step 1 (tes instrumentasi, device):** `transition_idle_to_listening_within_500ms` (ukur dari `showState` sampai crossfade selesai via `lastTransitionMs ≤ 500`); `cache_total_le_16mb_after_transition` (jumlah `bitmap.byteCount` di cache ≤ 16 × 1024 × 1024 dan bitmap `idle` sudah dilepas setelah transisi selesai); `missing_asset_falls_back_to_idle` (loader melempar untuk `asta_think_base` → tidak crash, pose idle tampil, kesalahan di logcat); `no_frames_when_stopped` (`onStopped()` → `FrameClock.isRunning == false`); `night_filter_matrix` (`ColorMatrix`: luminans × 0,35, G/B × 0,15 — periksa nilai matriks); `no_decode_on_reshow_same_state`.
- [ ] **Step 2:** `./gradlew :app:connectedDebugAndroidTest --tests "*AvatarViewTest"` → GAGAL (kelas tak ada). **Step 3:** implementasi: dua `ImageView` untuk crossfade 180 ms (`DecelerateInterpolator` setara `cubic-bezier(0,0,0,1)` via `PathInterpolator(0f,0f,0f,1f)`), loncat translasi −8 dp → 0, `pivotY` di titik tambat kaki (1120/1200 tinggi kotak), decode di satu thread latar, `retain(setOf(aktif, target))` dipanggil setelah transisi; decode skala ±880 px **[verifikasi di device: pilih `inDensity/inTargetDensity` vs `createScaledBitmap` berdasarkan puncak memori dan kualitas]**. **Step 4:** PASS di device. **Step 5:** Checkpoint.

### Tugas 11: `AstaSession`, `SpeechListener`, kait ke upstream
**Menutup** 7.1, 7.2. **Review Focus 3, 4.**
**Files:** Create `asta/session/AstaSession.kt`, `asta/session/SpeechListener.kt`; Modify `GadgetApplication.kt` (inisialisasi sesi), `NativeMedia.kt:52-62` (teruskan `onStart/onDone/onError` ke sesi), `GadgetService.kt:39` (`connectionChanged` → sesi); Test JVM `AstaSessionTest.kt`, `SpeechListenerTest.kt`; instrumentasi `SessionSurvivesActivityRecreateTest.kt`.
**Interfaces:**
- `interface SpeechEngine { fun start(onRms: (Float) -> Unit, onResult: (String) -> Unit, onError: (Int) -> Unit); fun stop(); fun cancel(); val isListening: Boolean }` (implementasi nyata membungkus `SpeechRecognizer`; tiruan di tes)
- `class SpeechListener(engine: SpeechEngine, hasPermission: () -> Boolean, hasRecognizer: () -> Boolean, sink: (SpeechOutcome) -> Unit) { fun begin(); fun cancel() }`; `sealed interface SpeechOutcome { data class Text(val value: String); object PermissionDenied; object NoRecognizer; data class Failure(val code: Int); data class Level(val rms: Float) }`
- `object AstaSession { val machine: AvatarStateMachine; var ui: HomeUiState; var pixelShiftIndex: Int; var lastUserInteractionMs: Long; fun addObserver(o: SessionObserver); fun removeObserver(o: SessionObserver); fun dispatch(e: AvatarEvent) }`; `data class HomeUiState(val screen: AstaScreen, val overlay: OverlayKind?, val scrollIndex: Map<AstaScreen, Int>, val captionIndex: Int, val settingsSection: String?, val editBuffer: Map<String, String>)`; `interface SessionObserver { fun onAvatarState(from: AvatarState, to: AvatarState); fun onLevel(rms: Float); fun onConnection(connected: Boolean) }`
- [ ] **Step 1 (tes JVM):** `listener_permission_denied_emits_denied_without_starting_engine`; `listener_no_recognizer_emits_no_recognizer`; `listener_result_emits_text`; `listener_no_rms_still_ok` (engine tanpa `onRms` tidak melempar); `session_observer_removed_gets_no_events`; `session_state_survives_observer_swap` (hapus semua observer, daftarkan baru → `machine.state` sama dan `ui` sama); `tts_done_while_idle_is_ignored` (lewat `dispatch`).
- [ ] **Step 1b (tes instrumentasi — SESI MIC):** `SessionSurvivesActivityRecreateTest`: (a) luncurkan `HomeActivity` (Tugas 12 menyediakan; tes ditandai `@Ignore("menunggu Tugas 12")` dan DIAKTIFKAN di Tugas 17), (b) mulai `SpeechListener` dengan `FakeSpeechEngine` yang tetap `isListening`, (c) `scenario.recreate()` dan juga rotasi, (d) assert: instans engine sama, `isListening` masih true, `onError` tidak dipanggil, lalu `FakeSpeechEngine.deliver("jam berapa")` menghasilkan `SpeechOutcome.Text`.
- [ ] **Step 2:** `--tests "*AstaSessionTest" --tests "*SpeechListenerTest"` → GAGAL. **Step 3:** implementasi; `AstaSession` diinisialisasi `GadgetApplication.onCreate`; `NativeMedia` memanggil `AstaSession.dispatch(AvatarEvent.TtsStarted/TtsDone/TtsError)` (satu baris tiap callback); `SpeechEngine` nyata membuat `SpeechRecognizer` di main thread (batasan API) dan memilih on-device bila tersedia seperti `VoiceActivity`. **Step 4:** PASS. **Step 5:** Checkpoint.

### Tugas 12: Komponen Home + layout + `HomeActivity` (landscape & portrait, malam)
**Menutup** 5.3 (pengendali), 5.4, 5.5, 5.6, 5.7. **Review Focus 5 (nama panjang, glance 80 karakter).**
**Files:** Create `asta/ui/ClockView.kt`, `StatusBar.kt`, `GlanceCard.kt`, `EdgeHints.kt`, `PrivacyIndicator.kt`, `HomeLayoutLandscape.kt`, `HomeLayoutPortrait.kt`, `HomeController.kt`, `HomeActivity.kt`; Modify `AndroidManifest.xml` (HomeActivity jadi `LAUNCHER` + `LEANBACK_LAUNCHER`; `ControlActivity` hilangkan `intent-filter` LAUNCHER; `configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"`, `launchMode="singleTop"`, `exported="true"`), lengkapi `NightController` dengan pengendali jendela.
**Interfaces:**
- `class HomeController(activity: HomeActivity, settings: AstaSettings, session: AstaSession) { fun build(config: Configuration, insets: WindowInsets); fun rebuild(config: Configuration, insets: WindowInsets); fun detachAll(); fun showScreen(screen: AstaScreen); val currentLayout: AstaLayout }`
- `class NightController(window: Window, settings: AstaSettings) { fun apply(mode: DayNight, quiet: QuietDecision); fun onUserTouch(); fun onStop() }`
- [ ] **Step 1 (tes instrumentasi):** `home_landscape_hierarchy` (di 817×393: avatar `x` di kolom 1–7 per `LayoutSpec`, jam di rail; tidak ada tampilan di luar bar/glance/hint); `home_portrait_stack_order` (avatar.y < clock.y < date.y < glance.y); `glance_hidden_when_empty` dan `avatar_does_not_move_when_glance_toggles` (koordinat avatar sama sebelum/sesudah, portrait); `night_layout_only_red_elements` (semua `TextView` memakai `#A3261C`/`#5C1711`, latar hitam); `clock_not_clipped_portrait_night` (`getGlobalVisibleRect` penuh pada "23:59", dua baris); `privacy_indicator_not_in_cutout_band`; `clock_tnum_stable_width` ("11:11" vs "07:45" lebar sama); `launcher_is_home` (query `PackageManager` untuk MAIN/LAUNCHER → `HomeActivity`); `long_name_ellipsized` (nama 16 karakter tidak memecah tata letak).
- [ ] **Step 2:** `--tests "*HomeLayoutTest"` di device → GAGAL. **Step 3:** implementasi: root `FrameLayout` (`contentRoot` + lapisan indikator privasi di atas); inset dibaca dari `WindowInsets` (`displayCutout`, `systemBars`, `systemGestures`) **[verifikasi di device: edge-to-edge dipaksa di targetSdk 35]**; `FLAG_KEEP_SCREEN_ON`; jam tick tiap menit memakai `Handler` yang dibatalkan di `onStop`; pixel shift tiap 3 menit pada `contentRoot` (indeks dari `AstaSession`); fade 3 detik siang→malam; sentuh-untuk-lihat. **Step 4:** PASS di device. **Step 5:** Checkpoint.

### Tugas 13: Pengamat berkas → kartu glance, `QuietGate` di `DeviceBridge`
**Menutup** 4.4 (kabel), 4.5 (kabel).
**Files:** Modify `DeviceBridge.kt:132-190` (dua pemanggilan `QuietGate.checkProactive("speech.say")` sebelum `media.speak(params)` dan `checkProactive("screen.show")` sebelum membuka kartu), `HomeController.kt` (tick `WorkspaceWatcher` tiap 5 detik hanya saat layar menyala + `onResume`); Test instrumentasi `GlanceIntegrationTest.kt`, `QuietGateBridgeTest.kt`.
**Interfaces:** Consumes `WorkspaceWatcher`, `GlanceSelector`, `QuietGate`, `DeviceBridge.workspaceFile`. Produces `FileSource` nyata (`WorkspaceFileSource(context)`) yang menolak dotfile dan jalur di luar workspace.
- [ ] **Step 1 (tes instrumentasi):** `glance_update_visible_within_5s` (tulis `workspace/asta/glance.json` atomik — tulis ke `.glance.json.tmp` lalu `renameTo` — ubah teks; tunggu ≤ 5 s; assert kartu berubah); `glance_partial_file_not_read` (berkas parsial berawalan titik tidak dibaca); `glance_broken_json_keeps_card`; `bridge_rejects_speech_in_quiet` (set manual rentang meliputi sekarang, tanpa interaksi; `DeviceBridge.invoke("speech.say", …)` → `{"ok":false,"error":"quiet_hours"}`); `bridge_allows_speech_after_tap`; `bridge_rejects_screen_show_in_quiet`.
- [ ] **Step 2:** GAGAL. **Step 3:** implementasi + kait. **Step 4:** PASS. **Step 5:** Checkpoint.

### Tugas 14: Navigasi, `ScreenHost`, layar kosong, Frame
**Menutup** 6.3, 6.4.
**Files:** Create `asta/ui/ScreenHost.kt`, `EmptyStateScreen.kt`, `FrameScreen.kt`; Modify `HomeController.kt`, `HomeActivity.kt` (`dispatchTouchEvent` → `GestureRouter`, catat `lastUserInteractionMs`); Test instrumentasi `NavigationTest.kt`.
**Interfaces:** `class ScreenHost(controller: HomeController) { fun show(screen: AstaScreen, animate: Boolean); fun tickAutoReturn(nowMs: Long) }`; `object EmptyStateScreen { fun build(ctx: Context, screen: AstaScreen, name: String, layout: AstaLayout): View }`.
- [ ] **Step 1 (tes instrumentasi):** `swipe_left_opens_media_within_600ms`; `back_only_to_home` (dari TODAY geser kiri → HOME); `auto_return_c_60s` (jam sistem dipercepat lewat `AutoReturnTimer` diinjeksi `nowMs`; assert HOME setelah 60.000 ms simulasi); `empty_states_have_no_fake_data` (teks layar B/C/D/E tidak memuat angka/jam/nama perangkat — assert terhadap daftar teks); `back_button_min_64dp`; `frame_empty_state_text` ("Belum ada foto"); `frame_tap_returns_to_settings`; `vertical_list_scroll_not_navigating`; `system_gesture_edge_ignored` (MotionEvent mulai di inset kiri tidak memicu navigasi).
- [ ] **Step 2–5:** GAGAL → implementasi (transisi 280 ms `PathInterpolator(0f,0f,0f,1f)`; potong langsung saat NIGHT) → PASS → checkpoint.

### Tugas 15: Overlay (Listening, Thinking, Speaking, Card, Error, Offline)
**Menutup** 7.3, 7.4, 7.5 (View), 7.6, 7.7. **Review Focus 4.**
**Files:** Create `asta/ui/ListeningOverlay.kt`, `ThinkingOverlay.kt`, `CaptionPanel.kt` (bagian View), `CardOverlay.kt`, `ErrorOverlay.kt`, `OfflineChip.kt`; Modify `DeviceBridge.kt` (`screen.show` tanpa gambar dan Home resumed → `AstaSession` → `CardOverlay`; dengan gambar/mode media → `DisplayActivity` seperti sebelumnya), `DisplayActivity.kt` (hanya token tema), `NativeMedia.kt` (pecah ujaran per kalimat untuk caption); Test instrumentasi `OverlaysTest.kt`.
**Interfaces:** `enum class OverlayKind { LISTENING, THINKING, SPEAKING, CARD, ERROR }`; `class CardOverlay(ctx: Context, layout: AstaLayout) { fun show(request: JSONObject, onAction: (String) -> Unit, onClosed: () -> Unit) }`.
- [ ] **Step 1 (tes instrumentasi):** `listening_shows_mic_indicator_within_200ms`; `listening_strip_pulses_1hz_without_rms` (tanpa RMS: tinggi strip bervariasi dalam 1 detik); `cancel_returns_idle_and_hides_indicator`; `permission_denied_shows_error_then_idle_8s` (waktu disuntik); `thinking_arc_removed_when_speaking`; `caption_advances_per_sentence`; `caption_not_restarted_by_rebuild` (panggil `rebuild` saat kalimat ke-2 → tetap kalimat ke-2); `card_contract_events` (`screen.shown` lalu `screen.action` dengan `id`); `card_auto_closes_20s_without_buttons`; `card_with_image_uses_display_activity`; `offline_chip_shown_and_avatar_error_then_idle`; `reconnect_boot_then_idle`; `quiet_blocks_card` (dari Tugas 13 tetap hijau).
- [ ] **Step 2–5:** GAGAL → implementasi → PASS → checkpoint.

### Tugas 16: Pengaturan
**Menutup** 8.1–8.6.
**Files:** Create `asta/ui/settings/SettingsScreen.kt`, `SettingsSections.kt`, `AvatarPreview.kt`, `HealthRows.kt`; Modify `HomeController.kt`; Test JVM `SettingsValidationTest.kt` (aturan murni), instrumentasi `SettingsScreenTest.kt`.
**Interfaces:** `object HealthFormatter { fun battery(percent: Double?, plugged: Boolean?): String; fun temperature(c: Double?): String; fun uptime(ms: Long): String }` (null → "tidak tersedia"); `class SettingsScreen(ctx: Context, settings: AstaSettings, session: AstaSession, layout: AstaLayout, onOpenControlPanel: () -> Unit, onOpenFrame: () -> Unit)`.
- [ ] **Step 1 (tes):** JVM: `temperature_null_is_unavailable`; `battery_format`; `uptime_format`; `name_rules` (Review Focus 5: kosong ditolak, 17 karakter ditolak, "Bintang" diterima, emoji/karakter khusus tidak merusak (panjang dihitung per code point)). Instrumentasi: `landscape_master_detail_both_visible`; `portrait_list_then_detail`; `orientation_row_has_exactly_three_options`; `orientation_persists_after_restart`; `brightness_slider_applies_live`; `quiet_status_row_dynamic_vs_manual`; `glance_manual_text_clearing_hides_card`; `preview_does_not_touch_mic_or_tts` (hitung panggilan `SpeechEngine`/TTS = 0); `preview_cache_le_16mb`; `control_panel_opens_existing_activity`; `all_buttons_min_64dp`.
- [ ] **Step 2–5:** GAGAL → implementasi (daftar panjang memakai `ScrollView`; slider kustom agar gestur app tidak bentrok; tulis pengaturan saat jari diangkat) → PASS → checkpoint.

### Tugas 17: Rotasi dan orientasi
**Menutup** 9.1, 9.2, 9.3, 9.4. **Review Focus 3. Item uji eksplisit — SESI MIC SAAT ROTASI (R1–R6) dan MEMORI (lihat Tugas 18).**
**Files:** Create `asta/ui/OrientationController.kt`; Modify `HomeController.kt` (`rebuild`/`detachAll`), `HomeActivity.kt` (`onConfigurationChanged`), `DisplayActivity.kt` (token tema); Test instrumentasi `RotationTest.kt` + aktifkan `SessionSurvivesActivityRecreateTest` dari Tugas 11.
**Interfaces:** `class OrientationController(activity: Activity, settings: AstaSettings) { fun apply(); fun mapping(mode: OrientationMode): Int }` — `AUTO → SCREEN_ORIENTATION_FULL_SENSOR`, `LOCK_LANDSCAPE → SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, `LOCK_PORTRAIT → SCREEN_ORIENTATION_SENSOR_PORTRAIT` **[verifikasi di device: FULL_SENSOR memberi portrait terbalik di LineageOS 22.2 beryllium? interaksi dengan kunci rotasi sistem?]**.
- [ ] **Step 1 (tes instrumentasi):**
  - **R1 `rotation_while_listening_keeps_session`:** mulai Listening dengan `FakeSpeechEngine`; putar landscape → portrait; assert engine sama, `isListening` true, `onError` tidak terpanggil, indikator mic tidak absen > 1 frame (sampel via `Choreographer` selama rotasi), lalu `deliver("jam berapa")` menghasilkan `SpeechOutcome.Text`.
  - **R2 `rotation_while_speaking_no_repeat`:** TTS tiruan dengan ujaran 20 detik; putar di detik ke-5; assert `onStart` dipanggil 1×, `onDone` 1×, `CaptionModel.index` tidak turun.
  - **R3 `rotation_does_not_recreate_activity`:** `onCreate` dihitung 1× setelah 10 rotasi (`configChanges` terdaftar).
  - **R4 `connection_status_unchanged_across_10_rotations`.**
  - **R5 `activity_recreate_does_not_kill_session`:** `scenario.recreate()` saat Listening (aktifkan tes Tugas 11).
  - **R6 `night_rotation_cuts_without_wake`:** dalam NIGHT, kecerahan jendela sebelum = sesudah, tanpa animasi (durasi layout baru ≤ 1 frame), avatar tidak melompat.
  - Lainnya: `layout_follows_aspect_not_name` (portrait terbalik → layout portrait, cutout bawah); `state_preserved` (layar Pengaturan bagian Tampilan tetap, slider sama); `auto_return_not_reset_by_rotation`; `pixel_shift_index_preserved`; `rotation_not_a_flip_reaction` (tidak ada event reaksi "dibalik"); `avatar_decode_count_zero_on_rotation` (`decodeCount` sama sebelum/sesudah); `detach_all_stops_frame_clock_and_handlers` (setelah `detachAll()` tidak ada callback tertinggal).
- [ ] **Step 2:** GAGAL. **Step 3:** implementasi — `detachAll()` (hentikan `FrameClock`, batalkan `Handler`, lepas `SessionObserver`, kosongkan referensi view) → bangun pohon baru dari `LayoutSpec` → pulihkan `HomeUiState` → gambar `PrivacyIndicator` lebih dulu; transisi siang crossfade **[verifikasi di device: mekanisme crossfade rotasi]**; malam potong. **Step 4:** PASS di device. **Step 5:** Checkpoint.

---

## Fase D — Verifikasi di device (risiko memori & sesi mic ditutup di sini)

### Tugas 18: Uji memori bitmap dan rotasi 100×
**Menutup** 10.3, 10.4 (persiapan), 10.5. **Item uji eksplisit risiko memori bitmap.**
**Files:** Create `scripts/soak_sample.sh`, `scripts/rotate_100x.sh`, `app/src/androidTest/.../asta/BitmapMemoryTest.kt`.
**Interfaces:** `soak_sample.sh <package> <interval_s> <out.csv>` menulis `time,total_pss_kb,java_heap_kb,native_heap_kb,views,activities,battery_temp_c`; `rotate_100x.sh <package>` memutar 100× dengan `settings put system accelerometer_rotation 0` + `settings put system user_rotation <0..3>` lalu mengembalikan setelan **[verifikasi di device: apakah `user_rotation` memaksa rotasi pada app ber-FULL_SENSOR; cadangan: `UiDevice.setOrientationLeft/Right/Natural` pada tes instrumentasi]**.
- [ ] **Step 1 (tes instrumentasi — MEMORI BITMAP):**
  - **M1 `cache_bound_under_transition_storm`:** 200 transisi acak antar ketujuh state dalam 60 detik; di tiap langkah `totalBytes ≤ 16 MB`; setelah GC paksa `Debug.getNativeHeapAllocatedSize()` + `Runtime` Java heap ≤ baseline + 15 MB.
  - **M2 `peak_two_pairs_only`:** saat transisi `idle → speaking` jumlah bitmap di cache ≤ 4 (+1 statis) dan `byteCount` sesuai ±880 px.
  - **M3 `no_full_12_asset_load`:** memutar pratinjau melewati semua state tidak pernah membuat cache memegang 12 bitmap.
  - **M4 `rotate_20x_no_decode_no_growth`:** 20 rotasi; `decodeCount` sama; heap ≤ baseline + 5 MB.
  - **M5 `failed_decode_does_not_leak`:** 50 kegagalan decode berurutan → heap tidak naik > 2 MB.
- [ ] **Step 2:** jalankan `./gradlew :app:connectedDebugAndroidTest --tests "*BitmapMemoryTest"` → laporkan hasil apa adanya; bila ada yang gagal, perbaiki di kode (bukan di tes) lalu ulangi.
- [ ] **Step 3 (skrip):** `scripts/soak_sample.sh ai.asta.gadget 300 /tmp/meminfo.csv &` lalu `scripts/rotate_100x.sh ai.asta.gadget`; setelah GC (`adb shell am send-trim-memory ai.asta.gadget RUNNING_CRITICAL` **[verifikasi]**), bandingkan baris terakhir dengan baseline setelah 3 rotasi pemanasan.
- [ ] **Step 4 (lulus bila):** `Total PSS ≤ baseline + 10 MB`, `Activities == baseline`, `Views ≤ baseline + 50`, tidak crash (spec `runtime-stability` — Uji rotasi 100×). **Step 5:** simpan CSV dan ringkasan di `docs/VALIDATION-RESULTS.md` (tambahkan bagian baru; jangan menimpa isi lama) lalu checkpoint.

### Tugas 19: Uji stabilitas 60 menit
**Menutup** 10.4.
- [ ] **Step 1:** Pasang APK dari CI; layar menyala siang, Home idle, tanpa interaksi; jalankan `scripts/soak_sample.sh ai.asta.gadget 300 /tmp/idle60.csv` selama 60 menit.
- [ ] **Step 2:** Hitung dari CSV: `max(pss menit 10–60) − min(...) ≤ 15 MB` dan `pss(menit 60) ≤ pss(menit 10) + 10 MB`; `adb logcat -d | grep -E "FATAL EXCEPTION|ANR in"` kosong.
- [ ] **Step 3:** Hitung `frame rate` animasi dengan `adb shell dumpsys gfxinfo ai.asta.gadget framestats` selama 60 detik → rata-rata ≤ 15 per detik **[verifikasi: metode pengukuran frame yang valid untuk layar yang tidak di-redraw saat idle]**. Laporkan hasil mentah di `docs/VALIDATION-RESULTS.md`.

### Tugas 20: Uji manual terpandu — mic nyata saat rotasi, gestur, keterbacaan
**Menutup** 10.6, 10.7. **Item uji eksplisit putusnya sesi mic saat rotasi (perangkat nyata, WhisperIME).**
Checklist (Asta di device; centang dan catat hasil, termasuk yang gagal):
- [ ] **R-manual-1:** ketuk avatar → bicara kalimat 10 detik; di detik ke-3 putar HP landscape → portrait → tangkap hasil: teks akhir diterima? indikator mic tetap? tidak ada `onError` (`adb logcat -s SpeechRecognizer`)?
- [ ] **R-manual-2:** ulang di arah sebaliknya dan 3 putaran cepat berturut-turut selama Listening.
- [ ] **R-manual-3:** Speaking: minta Muse menjawab panjang (`speech.say` ≥ 15 detik); putar HP di tengah ujaran → suara tidak terpotong dan caption tidak mengulang.
- [ ] **R-manual-4:** Thinking: putar HP saat busur emas berputar → busur tetap tidak menumpuk dua instance.
- [ ] **R-manual-5:** putar HP saat layanan tersambung → chip Offline tidak muncul.
- [ ] **G-1:** navigasi gestur LineageOS (bukan 3 tombol), portrait: geser dari dalam konten ke C/D, tarik dari pita hint ke B, geser-atas dari pita hint ke E; gestur Kembali sistem dari tepi tetap bekerja.
- [ ] **K-1:** keterbacaan jam dan glance dari 1 m dan 2 m (siang & malam); catat bila token tipografi perlu disetel.
- [ ] **B-1:** anti burn-in: amati pixel shift (9 posisi/27 menit) dan peredupan 5 menit.
Bila ada yang gagal: buka perbaikan di kode terkait + tes yang mereproduksi (TDD), bukan menurunkan kriteria.

### Tugas 21: Verifikasi item "verifikasi di device"
**Menutup** 10.8, 1.6.
- [ ] `adb shell wm size` dan `wm density` dicatat dan dibandingkan dengan 2246×1080 / ≈440 dpi; jika berbeda, sesuaikan konstanta `AstaTheme.grid` lewat tes terlebih dulu.
- [ ] FULL_SENSOR dan portrait terbalik; interaksi dengan kunci rotasi sistem.
- [ ] Perilaku WhisperIME saat jendela berubah ukuran (dari R-manual).
- [ ] RMS dari WhisperIME ada/tidak (menentukan strip nyata vs denyut 1 Hz).
- [ ] `UtteranceProgressListener.onRangeStart` dari SherpaTTS ada/tidak (menentukan caption per kata vs per kalimat).
- [ ] Batas kecerahan minimum sistem untuk lapisan hitam perangkat lunak.
- [ ] Mekanisme crossfade rotasi.
- [ ] Skala decode bitmap (puncak memori).
Tulis hasil di `docs/VALIDATION-RESULTS.md`; bila suatu asumsi spec terbukti salah, ubah spec lewat revisi change (jangan diam-diam di kode).

### Tugas 22: Soak 24 jam
**Menutup** 10.9.
- [ ] **Step 1:** HP di dock, pengisian terbatas bila perlu, pengecualian optimalisasi baterai aktif, siklus siang/malam normal (Jam Tenang manual 23:00–07:00 atau berkas dinamis uji), layanan tersambung.
- [ ] **Step 2:** `scripts/soak_sample.sh ai.asta.gadget 300 /tmp/soak24.csv` selama 24 jam.
- [ ] **Step 3 (lulus bila):** nol `FATAL EXCEPTION`, nol ANR (`adb shell dumpsys dropbox --print data_app_anr` kosong untuk paket), ketuk avatar → Listening ≤ 1 detik di akhir, `PSS akhir ≤ PSS jam ke-1 + 25 MB`, layanan tidak dimatikan sistem; suhu puncak dilaporkan, peringatan jika > 42 °C berkelanjutan > 30 menit.
- [ ] **Step 4:** lampirkan grafik PSS/suhu dan ringkasan di `docs/VALIDATION-RESULTS.md`.

### Tugas 23: Penutup — berdampingan, tanpa root, vendor, review, dokumen
**Menutup** 10.1, 10.2, 10.10, 10.11, 11.2.
- [ ] **Step 1:** `./gradlew :app:testDebugUnitTest :app:lintDebug` hijau; `python3 scripts/audit_strings.py` kode 0; CI (matrix universal + modern) hijau.
- [ ] **Step 2:** `git diff -- vendor/muse-gadget-sdk` kosong.
- [ ] **Step 3:** APK CI dipasang tanpa uninstall versi resmi; keduanya di launcher; pairing resmi utuh (tanpa re-pair); Magisk disembunyikan/dimatikan untuk Asta → fitur inti jalan.
- [ ] **Step 4:** Jalankan agen **code-reviewer** (read-only) atas diff; tindak lanjuti hanya masalah serius (bug, keamanan, pelanggaran spec).
- [ ] **Step 5:** Catat hasil dan prasyarat setup (pengecualian baterai, WhisperIME, SherpaTTS) untuk `HANDOVER.md` pada fase handover; centang `tasks.md`. Jangan `openspec archive` sebelum semua tugas di atas hijau.

---

## Pemeriksaan mandiri rencana

- **Cakupan spec:** `design-tokens` → T2, T9; `avatar-state-machine` → T3, T4, T10; `home-screen` → T7, T12; `glance-line` → T5, T6, T13; `quiet-hours` → T5, T6, T13; `night-mode` → T7, T12; `screen-navigation` → T7, T14; `overlays` → T8, T11, T15; `settings` → T2, T16; `orientation-rotation` → T11, T17, T20; `runtime-stability` → T18–T23.
- **Konsistensi tipe:** `AstaScreen`, `AvatarEvent`, `AstaLayout`, `QuietDecision`, `SpeechEngine` didefinisikan sekali (T3, T5, T7, T11) dan dipakai dengan nama sama di T10–T17.
- **Risiko yang diminta:** memori bitmap → T4 (lapis JVM), T10 (`cache_total_le_16mb_after_transition`), T18 (M1–M5, rotasi 100×), T19; sesi mic saat rotasi → T11 (1b), T17 (R1–R6), T20 (R-manual-1…5).
- **Catatan jujur:** rencana ini belum dijalankan; seluruh perintah Gradle dan tes di atas belum pernah dieksekusi dan beberapa nama API/versi dependensi ditandai [verifikasi]. Tes instrumentasi butuh Pocophone F1 tersambung; CI hanya meng-compile-nya.
