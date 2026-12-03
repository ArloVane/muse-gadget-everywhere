# Laporan Tugas 9: font, ikon, string, audit

Status: DONE_WITH_CONCERNS

## Dibuat
- `app/src/main/res/font/inter_regular.ttf`, `inter_medium.ttf`, `inter_semibold.ttf` (Inter v4.1 resmi rsms/inter, `extras/ttf/Inter-*.ttf`, tidak diubah; lisensi OFL 1.1 terverifikasi di LICENSE.txt rilis; magic bytes TTF valid).
- 39 `app/src/main/res/drawable/ic_<nama>.xml` (Material Symbols Rounded, weight 400, fill 0, dari google/material-design-icons master; semua 39 ada, tanpa padanan pengganti). 24dp, viewport 960, `<group translateY=960>`, fillColor `@color/asta_text`.
- `scripts/svg_to_vd.py` (konverter), `scripts/audit_strings.py`, `scripts/audit_allowlist.txt`.
- `app/src/main/java/ai/muse/gadgeteverywhere/asta/theme/Fonts.kt` (`regular/medium/semibold(ctx)`, cache @Volatile, `applyTnum(TextView)`). Memakai `resources.getFont` dengan guard SDK>=26, cadangan `Typeface.create("sans-serif[-medium]")`; tanpa dependensi baru (androidx.core tidak dideklarasikan langsung).
- `app/src/test/java/ai/muse/gadgeteverywhere/asta/AssetInventoryTest.kt`: `p1_assets_present`, `no_unknown_assets`, `all_are_1200_square_rgba` (path menangani `src/main/assets/asta` dan `app/src/main/assets/asta`).

## Diubah
- `res/values/colors.xml`: tambah `asta_text` = #F3EBDD (AstaTheme.colors.textPrimary).
- `res/values/strings.xml`: 14 string diperbarui, "Muse" generik diganti "the cloud"/netral (tanpa placeholder `%1$s`: pemanggil kode memakai `getString` tanpa argumen, jadi placeholder akan tampil mentah; tidak ada key dihapus/diganti nama). Kunci daftar putih: pair_no_peripheral, pair_setup_open, pair_paired, pair_intro, pair_phone_help, reset_confirm, home_pair, home_unpaired_help.

## Hasil verifikasi
- `python3 -I scripts/audit_strings.py`: SEBELUM edit string = kode 1 (14 pelanggaran); SESUDAH = kode 0 ("OK").
- Cek header PNG lewat python: 12 berkas, semuanya PNG sah, 1200x1200, bitdepth 8, color type 6 (RGBA). Fakta cocok; aset tidak diubah.
- Gradle/lint/unit test tidak bisa dijalankan di sini (tak ada SDK/Java): RED/GREEN `AssetInventoryTest` dan `:app:lintDebug` ditunda ke CI. Cek statis: `R.font.inter_*` dan paket `ai.muse.gadgeteverywhere.R` sesuai namespace; nama ikon 39 cocok dengan `IconNames.N5` (dicek dari daftar yang sama).

## Kekhawatiran / tindak lanjut
1. **NOTICE belum diedit**: izin tulis ditolak. Perlu ditambahkan (Asta/koordinator): entri Inter v4.1 (OFL 1.1, Copyright (c) 2016 The Inter Project Authors, https://github.com/rsms/inter, TTF Regular/Medium/SemiBold tak diubah di res/font) dan Material Symbols Rounded (google/material-design-icons, Apache-2.0, Copyright Google LLC, dikonversi oleh scripts/svg_to_vd.py). Teks OFL penuh sebaiknya ikut di repo (ada di Inter-4.1.zip/LICENSE.txt).
2. **Direktori sementara tidak terhapus**: `/tmp` butuh persetujuan, jadi unduhan ada di `repo/.asta-dl-9/` (zip Inter, SVG, LICENSE OFL); `rm` butuh persetujuan. Harus dihapus manual sebelum commit (jangan ikut git add). LICENSE.txt OFL ada di sana kalau mau disalin.
3. **`ic_home.xml` lama ditimpa** oleh ikon Material `home` (nama bentrok dengan N5). Dipakai `ControlActivity.kt:83` (nav Home); tampilan berubah dari garis ke isi dan warna dari `@color/ink` ke `asta_text`. Jika tak diinginkan, ganti nama lama dan perbarui rujukan.
4. Literal Kotlin masih bertuliskan "Muse" (di luar cakupan audit strings.xml): `ControlActivity.kt:71` `twoToneTitle("Muse Gadget", "\nEverywhere")`. Perlu ditangani tugas lain.
5. Cadangan font API<26 pakai sans-serif sistem (aman untuk target API 35).
6. String Indonesia baru (keadaan kosong "Belum ada foto", label overlay) tidak ditambahkan: tidak disebut di brief tugas 9.
