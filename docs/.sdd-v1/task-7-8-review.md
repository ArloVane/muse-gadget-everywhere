# Review Tugas 7 + 8

- Spec compliance: ✅ (lengkap; semua berkas dan semua nama tes di brief ada; sesi yang mati tidak meninggalkan potongan setengah jadi)
- Quality: Approved

Telusuran assert (manual, tanpa kompilasi): LayoutSpecTest (landscape stage 72..490, rail.r 777/745, portrait bar 56..88, avatar 320, clock.t 464, glance.t 640, hint 769..793, upside-down 24/761), GestureRouterTest (semua 14 kasus, termasuk band bar 56..88, band bawah 769..793, edge 24/32), PixelShiftTest, AutoReturnTimerTest, NightPolicyTest (alpha 0.4 / 0.5 / 0; window 0.10 / 0.36), CaptionModelTest (split "3.5", "dr.", restore clamp) — semuanya LULUS terhadap implementasi. Tidak ada `android.*` di kelas murni; import/simbol (AstaTheme.grid/motion, NightSetting.AUTO/ALWAYS/OFF) ada dan cocok; `Math.floorMod` aman di API 24.

Temuan:
1. [Minor] layout/LayoutSpec.kt:22-36 — `AstaLayout` punya dua field tambahan (`widthDp`, `heightDp`) di luar tanda tangan brief/rencana. Aman karena hanya `compute` yang membuat instansnya (tidak ada pemanggil lain di repo), tetapi tugas lain yang membuat `AstaLayout(...)` langsung (mis. tes tiruan) harus mengisi dua argumen itu — beri tahu tugas pengguna (GestureRouter butuh keduanya).
2. [Minor] layout/LayoutSpec.kt:99-102 — spec home-screen: kaki avatar landscape ditambatkan 24 dp dari dasar; implementasi memusatkan avatar vertikal di stage (±289 dp pada 393 dp). Tidak diuji brief; sesuaikan di tugas UI (Tugas 12) bila perlu.
3. [Minor] layout/GestureRouter.kt:15 — `MIN_DISTANCE_DP = 80` tidak ada di brief/spec (pilihan implementer; cocok dengan tes). Pemanggil wajib mengirim koordinat dalam dp, bukan px.
4. [Minor] ui/CaptionPanel.kt:8 — daftar singkatan ("mis", "sdr", dll.) bisa salah menahan pemisahan bila kalimat sungguh berakhir dengan kata itu (mis. "...kirim ke sdr."); risiko kecil, abaikan atau tinjau saat uji nyata.
5. [Minor] Tes tambahan di luar brief (tidak masalah, semuanya lulus): `landscape_*`, `horizontal_outside_gesture_inset_but_under_32_ignored`, `back_from_vertical_screens`, `settings_and_frame_have_no_swipe_routes`, `not_due_before_any_screen_shown`, `overlay_alpha_capped_at_half`, `advance_past_end_stays_on_last`, `text_without_terminator_is_one_sentence`.

Hitungan: Critical 0, Important 0, Minor 5.
Catatan CI: RED/GREEN belum dijalankan (tidak ada Java/Gradle); bagian View CaptionPanel dan pengendali jendela NightController memang belum ada (disengaja, tugas berikutnya).
