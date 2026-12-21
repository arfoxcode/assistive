# System Monitor Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Widget mengambang untuk memantau penyimpanan, RAM, dan jaringan.

**Architecture:** `SystemStatsReader` membaca data, `SystemMonitorOverlay` menggambar window, `FloatingButtonService` hanya menyambungkan keduanya.

**Tech Stack:** Kotlin, Android View, Compose (halaman pengaturan), SharedPreferences, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-21-system-monitor-design.md`

## Global Constraints
- minSdk 24, diuji di Android 12. Tanpa library baru.
- Izin baru hanya `ACCESS_NETWORK_STATE`.
- Pembaruan 2000 ms, berhenti saat layar mati.
- Path kode: `app/src/main/java/arfoxcode/joaohouto/assistivemenutool/`
- Test: `./gradlew testDebugUnitTest` dijalankan lewat GitHub Actions (`.github/workflows/test.yml`), karena JStudio tidak bisa menjalankannya.

## Review Focus
- Toggle cepat berkali-kali: tetap satu window dan satu timer.
- Rotasi layar: widget tetap di dalam layar.
- Izin overlay dicabut: tidak crash.
- Total penyimpanan atau RAM 0: tampil 0%, tidak bagi nol.
- Layar mati lalu hidup: kecepatan tidak melonjak palsu.

---

### Task 1: Logika (Dion)
**Files:** Create `SystemStatsReader.kt`, `app/src/test/java/arfoxcode/joaohouto/assistivemenutool/SystemStatsTest.kt`

**Produces:** `NetworkType`, `SystemStats`, `SystemStatsReader(context).read()` sesuai spec, serta fungsi murni:
- `bytesPerSec(prev: Long, now: Long, elapsedMs: Long): Long`
- `percent(used: Long, total: Long): Int`

- [ ] Tulis test:
```kotlin
@Test fun speed() = assertEquals(500L, bytesPerSec(1000, 2000, 2000))
@Test fun counterReset() = assertEquals(0L, bytesPerSec(2000, 1000, 2000))
@Test fun unsupported() = assertEquals(0L, bytesPerSec(-1, 1000, 2000))
@Test fun zeroTime() = assertEquals(0L, bytesPerSec(1000, 2000, 0))
@Test fun zeroTotal() = assertEquals(0, percent(10, 0))
@Test fun half() = assertEquals(50, percent(5, 10))
```
- [ ] Jalankan test, pastikan gagal (fungsi belum ada).
- [ ] Implementasikan fungsi dan `SystemStatsReader`.
- [ ] Tambah `ACCESS_NETWORK_STATE` di `AndroidManifest.xml`.
- [ ] Jalankan test, pastikan 6 lulus. Commit `feat: system stats reader`.

### Task 2: Tema dan pengaturan
**Files:** Create `MonitorTheme.kt`, `res/drawable/ic_mon_{storage,ram,network}_{classic,cyber,modern}.xml`; Modify `SettingsRepository.kt`

**Produces:**
- `data class MonitorStyle(bg: Int, accent: Int, text: Int, cornerDp: Int, monospace: Boolean, storageIcon: Int, ramIcon: Int, networkIcon: Int)`
- `fun resolveMonitorStyle(settings: SettingsRepository): MonitorStyle`
- Properti: `monitorTheme`, `monitorIconSet` (`classic|cyber|modern`, default `classic`), `monitorBgColor: Int?`, `monitorAccentColor: Int?` (null = bawaan tema), `monitorEnabled`, `monitorExpanded`, `monitorX`, `monitorY`

- [ ] Buat 9 drawable vector 24dp.
- [ ] Tambah properti dan `resolveMonitorStyle`.
- [ ] Build `./gradlew assembleDebug`, harus sukses. Commit `feat: monitor themes`.

### Task 3: Window dan aksi menu
**Files:** Create `SystemMonitorOverlay.kt`; Modify `MenuAction.kt`, `FloatingButtonService.kt`, `MainActivity.kt` (`ActionPickerDialog`, kategori Tools), kedua `strings.xml`

**Consumes:** Task 1 dan 2.

**Produces:** `SystemMonitorOverlay(context, windowManager, settings)` dengan `show()`, `hide()`, `toggle()`, `refreshStyle()`, `destroy()`; `MenuAction.SYSTEM_MONITOR`

- [ ] Buat overlay: geser, ketuk untuk ringkas/detail, posisi dibatasi ke layar, timer 2000 ms.
- [ ] Daftarkan receiver `SCREEN_OFF`/`SCREEN_ON`; saat hidup lagi, buat ulang reader.
- [ ] Sambungkan ke `MenuAction` (`iconRes`, `labelRes`), daftar pilihan aksi, `executeAction`, `prefsListener`.
- [ ] `destroy()` di `onDestroy` tanpa mengubah `monitorEnabled`; `onCreate` memulihkan widget.
- [ ] Uji di HP: toggle 10x, geser, rotasi, matikan layar, mode pesawat, restart service, cabut izin overlay. Commit `feat: system monitor overlay`.

### Task 4: Halaman pengaturan
**Files:** Create `MonitorSettingsSection.kt`; Modify `MainActivity.kt`

**Consumes:** properti Task 2.

**Produces:** `@Composable fun MonitorSettingsSection(settings: SettingsRepository)`

- [ ] Ubah `ModernCard`, `ColorChip`, `ColorPickerDialog` dari `private` ke `internal`.
- [ ] Buat pilihan tema, set ikon, warna latar, warna aksen, dan tombol reset warna.
- [ ] Pasang di `MainScreen`.
- [ ] Uji di HP: tiap perubahan langsung terlihat di widget dan tersimpan setelah aplikasi ditutup. Commit `feat: monitor settings`.
