# Laporan Sesi D — v2 gelombang 2: Perintah custom (tasks.md seksi 3, 3.1–3.18)

Status verifikasi: **Kotlin belum dikompilasi dan tes JVM/instrumentasi belum dijalankan** (tidak ada Android SDK/JDK di mesin ini, sesuai brief). Yang sudah terbukti di sini hanya **tes Python**: `tests/test_v2_commands.py` + `tests/test_custom_commands.py` dijalankan dengan pengganti pytest mini dan stub `musegadget.executor` → **49 lulus, 0 gagal**. Semua klaim lain baru terbukti setelah CI (`assembleDebug`, `assembleDebugAndroidTest`, `lintDebug`, `testDebugUnitTest`, pytest) dan device.

Review agent `code-reviewer` sudah dijalankan: tidak ada temuan kompilasi; 2 temuan serius di `AstaTimers` **sudah diperbaiki** (lihat bawah).

## Task selesai (dicentang di tasks.md; 3.19 & 3.20 tidak disentuh)

| Task | Hasil | Tes |
|---|---|---|
| 3.1 | `GlanceSetCommand`: validasi text 1–80 code point, meta ≤ 60, icon ∈ N5, urgency `U0/U1/U2/success`, progress 0–1, ttl_s 1–86400 → `expires_at`, `private` (default false); tulis `glance.json` atomik lewat `AtomicJsonFile`; tanpa suara, tanpa QuietGate. Home langsung baca ulang (bukan tunggu 5 dtk). | `GlanceSetCommandTest` |
| 3.2 | `GlanceContent.isPrivate` (default false, hanya JSON `true`), `GlanceSelector.select(..., guest)` overload baru; overload v1 tetap. Home memakai `settings.guest`. | `GlanceSetCommandTest` (bagian 3.2) |
| 3.3 | `TimerStore` murni (set/ganti id/cancel/status, maks 5 aktif → `too_many_timers`, label ≤ 40, id `[A-Za-z0-9_-]{1,24}`) + format `timers.json` (≤ 4 KiB). | `TimerStoreTest` |
| 3.4 | `TimerSchedule.finishKind`: ≤ 1 dtk tepat waktu, ≤ 10 mnt `LATE` (bunyi sekali, kartu "Terlambat"), > 10 mnt `SILENT` (kartu saja). Timer dihapus dari berkas sebelum berbunyi → tidak bisa bunyi dua kali. | `TimerStoreTest` |
| 3.5 | `AstaTimers` (umur-aplikasi, mulai dari `AstaSession.init`): `Handler.postDelayed` tepat + cek pengaman 30 dtk; hitung mundur `MM:SS`/`H:MM:SS` di kartu glance (tick 1 dtk hanya saat ada timer & Home aktif) via `TimerGlance`. | `TimerStoreTest` (±1 dtk), `ToolsScreenModelTest` (glance) |
| 3.6 | `TimerAlarm`: nada alarm bawaan sistem (`TYPE_ALARM`, `USAGE_ALARM`), berhenti saat layar disentuh (`AstaSession.interactionHook`) atau 60 dtk; ucapan "Timer <label> selesai" (dengan percobaan ulang bila TTS belum siap); kartu lokal dengan tombol "Matikan"; event `timer.done {id,label,late}` notify. | `TimerStoreTest` (kalimat), `AstaSessionV2Test` (hook sentuh) |
| 3.7 | `TimerDelivery.decide`: Jam Tenang tidak memblokir timer; saat LISTENING penyelesaian ditahan sampai mic selesai. `QuietGate` tidak diubah (speech.say Muse tetap ditolak). | `TimerStoreTest` |
| 3.8 | Entri `SPECS` `timer` + handler di `AstaCommands`. | `test_v2_commands.py`, `TimerStoreTest` |
| 3.9 | `NoteStore` murni: add/list/delete/clear, 20 catatan (yang tertua tergeser), 280 karakter, ≤ 8 KiB (catatan multibyte memangkas yang tertua), berkas rusak → `notes_unreadable`, `add` memindah berkas rusak ke `.bak` dulu (termasuk JSON valid tapi bentuk salah). | `NoteStoreTest` |
| 3.10 | Entri `SPECS` `note` + kartu lokal "Catatan disimpan" 6 dtk (tanpa event `screen.*` ke Muse). | `NoteStoreTest`, `test_v2_commands.py` |
| 3.11 | `QuickActionsFile`: ≤ 4 item, id unik ≤ 24, label ≤ 16, ikon tak dikenal → `bolt`, berkas > 2 KiB/rusak diabaikan (tombol E tidak berubah). | `QuickActionsTest` |
| 3.12 | Entri `SPECS` `quick_actions` (`action` wajib: set/get/clear) + handler. | `QuickActionsTest`, `test_v2_commands.py` |
| 3.13 | `ToolsScreen` (layar E): tombol 140 dp (ikon 48, label 24 sp, radius 24, surface1 + garis 1 dp), landscape 3 kolom 200 dp, portrait 2 kolom 164 dp di setengah bawah; tombol tetap "Catatan"; tanpa quick action = keadaan kosong v1 (ikon, kalimat, "Kembali" 64 dp) + tombol Catatan. | `ToolsScreenModelTest` (JVM), `ToolsScreenTest` (instrumentasi, landscape + portrait) |
| 3.14 | Ketuk tombol → `quick_action.tapped {id}` notify:true + kartu singkat "Terkirim" 2,5 dtk di layar E (atau "Tidak terkirim — belum tersambung" bila runtime belum hidup). | `ToolsScreenTest` |
| 3.15 | Daftar Catatan: terbaru-dulu, hapus per item (tombol 64 dp), kembali ke Alat; auto-kembali 30 dtk v1 tetap (ScreenHost); status "Catatan" bertahan saat rotasi. | `ToolsScreenTest`, `NoteStoreTest` |
| 3.16 | `MoodMapper`: calm→idle, focus→think, alert→listen, sleepy→sleep, uneasy→error, `clear`; ttl 5–3600 (default 120); lain → `unknown_mood`. | `MoodTest` |
| 3.17 | `AvatarStateMachine`: event `MoodOverride(pose, untilMs)`, `TimeoutKind.MOOD`, efek `PoseChanged`, properti `pose`. Mood hanya tampil saat IDLE; tidak menimpa LISTENING/SPEAKING/THINKING/ERROR/BOOT, tidak membangunkan SLEEP; diterapkan setelah ucapan selesai bila TTL belum habis. Tanpa mood, daftar efek v1 identik. | `MoodTest`, `AstaSessionV2Test` |
| 3.18 | Entri `SPECS` `mood` + handler (`AstaSession.setMood`). `AstaCommands.NAMES` = tepat lima nama. | `MoodTest`, `test_v2_commands.py` |

## File dibuat
- Kode: `asta/commands/{Params, GlanceSetCommand, TimerStore, TimerCommand, TimerAlarm, AstaTimers, NoteStore, QuickActions, MoodMapper}.kt`, `asta/ui/{ToolsScreen, ToolsTiles, TimerGlance}.kt`
- Tes JVM: `GlanceSetCommandTest`, `TimerStoreTest`, `NoteStoreTest`, `QuickActionsTest`, `MoodTest`, `AstaSessionV2Test`, `ToolsScreenModelTest`
- Tes instrumentasi: `androidTest/.../asta/ToolsScreenTest.kt` (hanya dikompilasi CI; dijalankan di device = fase operator)
- Tes Python: `androidtv/tests/test_v2_commands.py`
- Laporan ini

## File diubah
`asta/commands/AstaCommands.kt` (5 handler), `asta/avatar/AvatarStateMachine.kt`, `asta/session/AstaSession.kt`, `asta/data/GlanceFile.kt`, `asta/ui/HomeController.kt`, `asta/ui/AstaText.kt`, `python/androidtv/commands.py` (`CUSTOM_SPECS`), `openspec/changes/v2-power/tasks.md` (centang 3.1–3.18).
Tidak disentuh: `vendor/` (diff kosong), `.github/workflows/`, `DeviceBridge.kt` (cabang tunggal dari sesi C sudah cukup), `GadgetApplication.kt`, tes v1.

## Keputusan kecil
1. **Validasi dua lapis**: Python hanya nama/tipe; batas nilai (panjang, rentang, nama ikon/mood) di Kotlin. Parameter yang tergantung `action` (mis. `seconds` untuk `set`) opsional di katalog, diwajibkan di Kotlin.
2. **`quick_actions.action` wajib** (spec tidak memberi default, beda dengan `timer`/`note`).
3. **Teks keadaan kosong E diganti** (lama: "Alat belum tersedia…" sudah tidak benar). Baru: "Belum ada pintasan cepat — tombol akan muncul di sini setelah diatur. Catatan tetap bisa dibuka." Tanpa angka/"Muse" (tes v1 tetap lulus secara logika).
4. **Kartu lokal** (`CardHost.showLocalCard`, default `false`): kartu sama seperti `screen.show`, tetapi tidak mengubah `screen.status`/tidak mengirim `screen.shown` ke Muse; tombol diproses lokal.
5. **"Terkirim" berupa kartu kecil (chip) di layar E**, bukan kartu Home — supaya pemilik tidak dilempar keluar dari E setelah mengetuk.
6. **Timer selesai = bunyi + ucapan + kartu**, bukan overlay Alarm layar penuh dari DESIGN-BRIEF: overlay itu butuh aset `asta_alarm` (P2) yang belum ada; tanpa aset karangan. Saat Mode Malam kartu tidak tampil (aturan v1 "merah saja"), tapi bunyi & ucapan tetap; sentuhan mematikan bunyi.
7. Label bawaan "Timer" diucapkan "Timer selesai" (bukan "Timer Timer selesai").
8. Glance timer: teks utama = hitung mundur, meta = label (+ "· +N timer" bila lebih dari satu). Timer berjalan mengalahkan `glance.json`.
9. Cek pengaman 30 dtk di `AstaTimers` menggantikan sementara tick `ProactiveEngine` (seksi 4 belum ada).
10. `TimerDelivery` adalah cabang timer dari `DeliveryGate` masa depan (4.3); `QuietGate` tidak diubah.
11. Perbaikan dari review: (a) penanda `firing` + notifikasi data diposting (bukan inline) + `fileOutOfSync` → tidak ada rekursi saat tulis `timers.json` gagal dan berkas basi tidak diadopsi ulang (tidak bunyi dua kali); (b) ucapan timer dicoba ulang tiap 1 dtk (maks 10×) bila TTS belum siap setelah proses hidup lagi.

## Yang masih ❓
- ❓ Kompilasi Kotlin, `lintDebug`, semua tes JVM baru, dan kompilasi `ToolsScreenTest` — baru terbukti di CI.
- ❓ pytest resmi di CI (di sini memakai pengganti pytest mini + stub SDK; logika sama).
- ❓ Device: `USAGE_ALARM` mengalahkan volume media 0 / DND LineageOS; ketepatan ±1 dtk `Handler` saat layar redup/Doze; tampilan E nyata di F1 (landscape/portrait); ucapan id-ID SherpaTTS.
- ❓ Bila beberapa timer selesai bersamaan, kartu-kartunya saling menggantikan (yang terakhir terlihat); bunyi/ucapan/event tetap per timer. Perlu dicek apakah cukup.
- ❓ Probe 1.10 (nama tanpa titik diterima cloud) belum dijalankan; nama dikunci di konstanta `NAME` tiap perintah + `CUSTOM_SPECS`, jadi mudah diganti ke `asta.*`.
- Task 3.19 (instrumentasi lima perintah lewat `LocalClient` di device) dan 3.20 (verifikasi dari Muse cloud) = fase operator, tidak dikerjakan.
