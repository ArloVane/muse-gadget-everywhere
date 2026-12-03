# Kontrak bersama untuk semua implementer (v1 Karakter)

Repo root: /home/hatch/workspace/muse-gadget-fork/repo — JANGAN `cd` ke subfolder; pakai path absolut. Perintah Bash: satu perintah per panggilan (perintah gabungan dengan `;`/`&&`/`|` sering ditolak izin). Gunakan Read/Edit/Write untuk berkas.

## Lingkungan
- TIDAK ADA Android SDK, Gradle, maupun Java di mesin ini (`java` diblokir). Jangan mencoba memasang. Langkah "jalankan ./gradlew … → GAGAL/PASS" di brief TIDAK bisa dijalankan: tulis tes DULU (TDD), lalu implementasi, dan catat di laporan "RED/GREEN ditunda ke CI".
- Karena tak bisa compile, WAJIB cek silang statis: setiap import, nama kelas/fungsi, tanda tangan, dan API Android yang dipakai harus ada (baca berkas di repo; untuk API Android pakai yang stabil sejak API 24 atau beri guard `Build.VERSION.SDK_INT`). Kotlin: AGP 9 built-in Kotlin (KGP 2.2.x) — jangan tambah plugin kotlin-android.
- `python3` tersedia (pakai `python3 -I`). `curl`/`unzip` tersedia untuk unduhan resmi.
- JANGAN commit, JANGAN push, JANGAN sentuh `vendor/`, JANGAN ubah overlay Python `app/src/main/python/`.
- Jangan mengubah tes agar cocok dengan implementasi (tes ditulis dari brief).

## Konvensi
- Paket: `ai.muse.gadgeteverywhere.asta.<sub>`; sumber di `app/src/main/java/ai/muse/gadgeteverywhere/asta/...`.
- Tes JVM: `app/src/test/java/ai/muse/gadgeteverywhere/asta/<Kelas>Test.kt` (JUnit 4, `org.junit.Assert.*`). Tes instrumentasi: `app/src/androidTest/java/ai/muse/gadgeteverywhere/asta/` (AndroidJUnit4, `androidx.test.ext.junit.runners.AndroidJUnit4`, `androidx.test.core.app.ActivityScenario`, `InstrumentationRegistry`). Dependensi androidTest yang ADA: `androidx.test:runner:1.6.2`, `androidx.test.ext:junit:1.2.1` (membawa `androidx.test:core`). Jangan pakai UiAutomator/Espresso kecuali menambah dependensi di `app/build.gradle.kts` (hindari).
- Kelas "murni" tidak boleh mengimpor `android.*`.
- Ikuti pola Views terprogram di `Ui.kt`, `DisplayActivity.kt`, `ControlActivity.kt` (baca seperlunya, grep dulu).
- Teks pengguna Bahasa Indonesia; tanpa kata "Muse" di teks pengguna; tanpa putih murni (#FFFFFF); tanpa bayangan/elevasi.

## Keputusan yang sudah final (dari Asta)
- D8: pengecualian Jam Tenang 120 dtk untuk jawaban atas interaksi pemilik.
- Frame (A″) cangkang dengan keadaan kosong jujur ("Belum ada foto").
- Default Jam Tenang manual 23:00–07:00 semua hari.
- HomeActivity = launcher; ControlActivity dijangkau dari Pengaturan → Panel Kontrol.
- Mode Malam v1: jadwal Jam Tenang / manual (tanpa sensor cahaya).

## Rulings koordinator (berlaku bila design.md dan rencana berbeda)
- Nama & tanda tangan di **rencana** (brief) mengikat: `AvatarStateMachine.onEvent(event)` + `AvatarEffect.Schedule/Cancel`; `BoundedAssetCache<V>`; `GlanceFile.parse(text)` + `GlanceSelector.select(...)`; `QuietHoursResolver.resolve(...)`; `GestureRouter.decide(screen, startX, startY, dx, dy, layout, gestureInsets)`.
- `QuietGate` adalah kelas; `AstaSession` memegang instansnya (`AstaSession.quietGate`), dipanggil `DeviceBridge`.

## Laporan
Tulis laporan lengkap ke berkas yang disebut di dispatch: apa yang dibuat, daftar berkas (dibuat/diubah), tes yang ditulis (nama), hasil cek silang statis, hal yang harus diverifikasi CI/device, kekhawatiran. Balas ke koordinator ≤ 15 baris: Status (DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT), ringkasan satu baris, kekhawatiran, path laporan.
Jangan memanggil subagen lain (termasuk reviewer).
