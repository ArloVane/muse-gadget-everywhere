# Kontrak berkas proaktif (untuk penulis Muse)

Asta punya tiga "acara proaktif": **briefing pagi**, **wind-down sebelum tidur**, dan **pengingat tagihan & langganan**.
Pembagian kerjanya tetap (spec `openspec/changes/v2-power/specs/proactive-engine/spec.md`, design D3):

- **Muse menulis konten** — apa yang ditampilkan/diucapkan dan sampai kapan berlaku — ke tiga berkas di workspace gadget, lewat `file.write`.
- **App memutuskan kapan, apakah boleh, dan bagaimana** — jam, Jam Tenang, Mode Tamu, batas frekuensi, kartu, suara. Ini tetap jalan walau cloud putus.

App **tidak mengarang konten**. Tanpa berkas yang valid dan belum kedaluwarsa, acaranya tidak terjadi.

| Berkas (relatif ke workspace) | Untuk | Contoh valid |
|---|---|---|
| `asta/briefing.json` | Briefing pagi | [proactive/briefing.json](proactive/briefing.json) |
| `asta/winddown.json` | Wind-down sebelum tidur | [proactive/winddown.json](proactive/winddown.json) |
| `asta/reminders.json` | Pengingat tagihan & langganan | [proactive/reminders.json](proactive/reminders.json) |

Ketiga contoh di atas diuji otomatis oleh `ProactiveContractDocsTest` (harus selalu lolos parser app).

## Aturan umum (ketiga berkas)

- Objek JSON UTF-8, **maksimal 8 KiB**. Berkas lebih besar atau JSON rusak **diabaikan**; app tetap memakai isi valid terakhir yang pernah dibacanya (pola v1). Berkas dihapus = kontennya hilang.
- `version` wajib bernilai `1`.
- Semua waktu ISO-8601 **dengan offset** (`2026-12-06T07:00:00+09:00` atau `...Z`). Tanpa offset = tidak valid.
- Panjang teks dihitung dalam karakter (code point), bukan byte.
- Tulis atomik lewat `file.write` (berkas sementara lalu rename). Perubahan berlaku **≤ 30 detik** (tick engine).
- Kedaluwarsa dihitung dari jam sistem gadget setiap tick.
- Mode Tamu: konten `private` tidak tampil dan tidak diucapkan; pengirimannya **ditunda**, tidak dibuang.

## Penjaga pengiriman (berlaku untuk semua acara)

Setiap kartu/ucapan proaktif melewati satu gerbang, berurutan:

1. **Jam Tenang** — ditahan, kecuali pemilik menyentuh layar dalam 120 detik terakhir. (Hanya timer milik pemilik yang boleh berbunyi di Jam Tenang; acara proaktif tidak.)
2. **Mode Tamu** — konten `private` ditahan.
3. **Frekuensi** — maks **6 kiriman per hari** (kalender lokal), jeda **≥ 10 menit**, dan setiap `id` (+ jenis/offset) **paling banyak sekali** — tercatat di ledger app, juga setelah restart.
4. Tidak menimpa overlay Mendengar/Berbicara/Berpikir (dicoba lagi ≥ 15 detik kemudian).

Pengingat yang tertahan selama Jam Tenang digabung menjadi **satu kartu ringkasan** saat Jam Tenang berakhir (tanpa suara).

## `asta/briefing.json`

| Kolom | Tipe | Wajib | Aturan |
|---|---|---|---|
| `version` | angka | ya | `1` |
| `id` | string | ya | ≤ 40 karakter. Satu `id` = satu briefing (tidak diulang). Saran: tanggal, mis. `"2026-12-06"`. |
| `updated_at` | waktu | ya | Briefing yang `updated_at`-nya lebih dari **18 jam** lalu tidak dikirim. |
| `expires_at` | waktu | ya | Setelah ini briefing tidak dikirim. |
| `title` | string | tidak | ≤ 40. Default "Selamat pagi". |
| `lines` | larik | ya | 1–5 objek `{ "text": ≤ 80 karakter, "icon"?: nama ikon }`. Ikon tak dikenal diabaikan. |
| `speech` | string | tidak | ≤ 400 karakter, diucapkan dalam Bahasa Indonesia. |
| `private` | boolean | tidak | Default `false`. Hanya `true` (boolean JSON) yang dihitung. |

Kapan tampil — saat pemilik "bangun", yaitu yang lebih dulu dari:

- (b) **Jam Tenang berakhir** → kartu tampil **tanpa suara**;
- (a) **sentuhan pertama pemilik** setelah Jam Tenang berakhir (atau setelah 04:00 bila hari itu tak ada Jam Tenang) → kartu tampil **dan `speech` diucapkan** (sekali per `id`).

Tulis briefing **sebelum** pemilik bangun (mis. malam sebelumnya). Briefing yang `updated_at`-nya lebih dari 3 jam *setelah* momen bangun dianggap untuk pagi berikutnya.

Nama ikon yang dikenal (sama dengan `glance.json`): `mic`, `mic_off`, `close`, `settings`, `expand_more`, `expand_less`, `chevron_left`, `chevron_right`, `notifications`, `schedule`, `alarm`, `timer`, `snooze`, `bedtime`, `wb_sunny`, `cloud`, `thermostat`, `lightbulb`, `power`, `door_front`, `ac_unit`, `bolt`, `play_arrow`, `pause`, `skip_previous`, `skip_next`, `music_note`, `photo_camera`, `document_scanner`, `edit_note`, `home`, `fitness_center`, `wifi_off`, `warning`, `check_circle`, `lock`, `visibility_off`, `battery_charging_full`, `device_thermostat`.

## `asta/winddown.json`

| Kolom | Tipe | Wajib | Aturan |
|---|---|---|---|
| `version` | angka | ya | `1` |
| `id` | string | ya | ≤ 40 karakter. |
| `updated_at` | waktu | ya | |
| `expires_at` | waktu | ya | Setelah ini berkas diabaikan (app kembali memakai Jam Tenang). |
| `bedtime` | waktu | tidak | Target jam tidur. Tanpa ini: awal Jam Tenang dinamis berikutnya (`quiet-hours.json`), lalu rentang manual di Pengaturan. |
| `lead_min` | bilangan bulat | tidak | 10–120, default 30. Wind-down mulai sekian menit sebelum target. |
| `message` | string | tidak | ≤ 120. Diucapkan **sekali** di awal (tidak saat Jam Tenang) dan ditulis di kartu. |

Yang terjadi di awal jendela: layar masuk Mode Malam lebih awal (meredup bertahap), lalu kartu "Waktunya tidur?" dengan tombol **"Ya, tidur"** dan **"Nanti 15 menit"** (maks 2 kali tunda; kartu ketiga menawarkan "Tidak sekarang").
"Ya, tidur" menyalakan Mode Malam penuh sampai Jam Tenang berikutnya berakhir dan mengirim event `winddown.accepted` (`notify:true`, data `{id, bedtime}`) ke Muse.
Bila Jam Tenang sudah aktif saat jendela dimulai, wind-down dilewati (`skipped_quiet` di ledger). Mengubah `bedtime` menjadwalkan ulang dalam ≤ 30 detik.

## `asta/reminders.json`

| Kolom | Tipe | Wajib | Aturan |
|---|---|---|---|
| `version` | angka | ya | `1` |
| `updated_at` | waktu | ya | |
| `items` | larik | ya | ≤ 30 item. Item tak valid diabaikan; item lain tetap dipakai. |

Tiap item:

| Kolom | Tipe | Wajib | Aturan |
|---|---|---|---|
| `id` | string | ya | ≤ 40. `id` ganda: yang pertama dipakai. |
| `kind` | string | ya | `"bill"` atau `"subscription"`. |
| `title` | string | ya | ≤ 40. |
| `amount_text` | string | tidak | ≤ 20, ditampilkan apa adanya (format yen ditentukan Muse, mis. `"¥8.200"`). |
| `due` | tanggal | ya | `YYYY-MM-DD` (tanggal lokal). |
| `remind_days_before` | larik angka | tidak | Bilangan bulat 0–14, default `[1, 0]` (H-1 dan hari-H). |
| `remind_at` | string | tidak | `HH:MM` lokal, default `"10:00"`. |

Pada tiap `due − n hari` pukul `remind_at` app menampilkan satu kartu (judul, nominal, jatuh tempo) dan, bila bukan Jam Tenang, satu kalimat ucapan. Beberapa item di slot yang sama digabung dalam satu kartu.
Pengingat **selalu dianggap privat** (Mode Tamu menahannya). Slot yang tidak sempat terkirim sampai hari itu berakhir dibuang (tercatat di ledger), dan item dengan `due` lewat lebih dari 2 hari diabaikan.
Kunci ledger memakai `id` + `due` + offset, jadi `id` yang sama untuk tagihan bulan berikutnya (dengan `due` baru) tetap diingatkan.

## Ledger (milik app, bukan untuk ditulis Muse)

`filesDir/asta-state/proactive-ledger.json`, di luar workspace (tidak terjangkau `file.write`). Mencatat kiriman, pembuangan beserta alasannya (`expired`, `daily_cap`, …), `skipped_quiet`, dan tombol wind-down. Entri lebih dari 14 hari dibersihkan otomatis.
