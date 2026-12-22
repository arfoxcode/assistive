# Menu Style Implementation Plan

**Goal:** Tiga gaya menu popup, panel menyusut, ripple, aksen.
**Spec:** `docs/superpowers/specs/2026-12-22-menu-style-design.md`
**Branch:** `feature/menu-style` (dari `perf/optimize`)

### Task 1: Layout murni
- [ ] `MenuLayout.kt` + `MenuLayoutTest.kt` (tile tunggal, 4 aksi bawaan, tile 2×2 + slot 8, span terpotong, kosong).
- [ ] CI hijau.

### Task 2: Gaya dan pengaturan
- [ ] `MenuStyle.kt`: enum, aksen bawaan, `ChamferDrawable`.
- [ ] `SettingsRepository`: `menuStyle`, `menuAccentColor` (nullable).

### Task 3: Render di service
- [ ] `resolveTheme` (teks otomatis untuk warna kustom), panel, grid menyusut, tile per gaya, ripple, flag hardware accelerated.

### Task 4: Pengaturan di aplikasi
- [ ] Pilihan gaya, warna aksen + reset, pratinjau mengikuti gaya, string baru.
- [ ] CI hijau + APK debug; uji di HP.
