# CLAUDE.md — muse-gadget-everywhere (fork Atha)

Fork pribadi dari `hypery11/muse-gadget-everywhere`: runtime Android open-source yang
menjadikan HP Android sebagai Muse Gadget (pairing & cloud lewat SDK resmi Meta yang
tidak diubah). Target device: **Pocophone F1 (beryllium), LineageOS 22.2 / Android 15**,
sudah di-root Magisk — HP cadangan khusus project ini, zona bebas eksperimen.

Tujuan project: gadget Muse personal sesuai keinginan pemiliknya, dibangun bertahap:
**Fondasi** (build vanilla lolos CI & terpasang) → **v1 Karakter** (layar idle Asta yang
hidup + nama/tema custom) → **v2 Power** (perintah custom, event proaktif, loop suara).

## Aturan keras project ini

- **JANGAN PERNAH mengubah `vendor/muse-gadget-sdk`** (submodule SDK resmi, pinned).
  Perubahan hanya di shell Kotlin (`app/src/main/java/`) dan overlay Python
  (`app/src/main/python/androidtv/`).
- Build rilis lewat **GitHub Actions CI** (`.github/workflows/ci.yml`, matrix universal
  + modern). Build lokal hanya untuk cek cepat, bukan sumber APK final.
- APK hasil fork harus bisa terpasang **berdampingan** dengan versi resmi
  (rencana: `applicationId` berbeda) supaya A/B test tidak perlu uninstall/re-pair.
- Urutan aset visual: design system ditulis dulu, lalu daftar kebutuhan aset
  (nama, tempat pakai, rasio, arah visual). Dilarang mengarang aset sebelum itu.

## Workflow project ini: bangun-project (ultimate)

Project ini dibangun mengikuti skill `bangun-project`. Pembagian kepemilikan fase (WAJIB, mencegah spec ganda):

- **PRD = satu-satunya dokumen "apa & kenapa"** (`PRD.md`, ditulis via product-management:write-spec).
- **OpenSpec = satu-satunya sumber spec teknis** (folder `openspec/`). Dilarang menulis design doc/spec lain di luar OpenSpec.
- **Superpowers = disiplin eksekusi saja** (writing-plans, subagent-driven-development, TDD, verification-before-completion). Ia tidak menulis spec.
- **Desain UI:** riset pola Mobbin dulu (MCP Mobbin) → `DESIGN-BRIEF.md`, lalu frontend-design. Design system project ini berkuasa di atas selera generik.
- **Verifikasi tidak bisa dilewati:** test/build/lint + cek nyata di device target + review oleh agent code-reviewer sebelum dinyatakan selesai.
- **Deploy:** preview dulu, produksi hanya dengan persetujuan operator (Asta). Host & URL dicatat di `HANDOVER.md`.
- **Model:** Sonnet default, Opus hanya arsitektur tersulit, Fable dilarang (berbayar di luar jatah Pro).
