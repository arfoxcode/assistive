# Desain: Widget System Monitor

## Tujuan
Widget mengambang untuk memantau penyimpanan, RAM, dan jaringan tanpa membuka aplikasi.

Di luar cakupan: CPU, suhu, baterai, nama WiFi, grafik riwayat, ikon unggahan sendiri.

## Pendekatan
- **Dipilih:** widget terpisah, dikelola `FloatingButtonService`. Tetap tampil, tanpa notifikasi baru.
- Popup sementara: paling gampang, tapi tidak bisa memantau terus.
- Service sendiri: mandiri, tapi menambah notifikasi dan logika restart.

## Perilaku
- Buka dan tutup lewat aksi menu baru `SYSTEM_MONITOR`.
- Bisa digeser. Posisi disimpan.
- Ketuk untuk ganti mode ringkas / detail.
- Status terbuka disimpan, sehingga muncul lagi setelah service restart.
- Diperbarui tiap 2 detik. Berhenti saat layar mati.

## Tampilan
| Tema | Gaya | Ikon |
|---|---|---|
| Classic (default) | abu gelap, sudut membulat, daftar | solid sederhana |
| Cyber | hitam, aksen neon, monospace, bar bersegmen | garis bersudut |
| Modern | kartu bulat, indikator ring | garis halus |

Warna latar dan aksen bisa diganti di tiap tema. Set ikon (Classic, Cyber, Modern) bisa dipilih terpisah dari tema.

## File
Baru:
- `SystemStatsReader.kt` (logika)
- `SystemMonitorOverlay.kt` (window, geser, timer)
- `MonitorTheme.kt` (warna, ikon)
- drawable ikon

Diubah:
- `MenuAction.kt`
- `MainActivity.kt`: pengaturan, dan daftar manual di `ActionPickerDialog`
- `SettingsRepository.kt`
- `FloatingButtonService.kt`: hanya memanggil overlay
- `AndroidManifest.xml`: `ACCESS_NETWORK_STATE`
- `strings.xml` (`values` dan `values-pt`)

## Kontrak logika (bagianmu)
```kotlin
enum class NetworkType { WIFI, CELLULAR, OTHER, NONE }

data class SystemStats(
    val storageUsed: Long, val storageTotal: Long,   // byte
    val ramUsed: Long, val ramTotal: Long,           // byte
    val network: NetworkType,
    val rxPerSec: Long, val txPerSec: Long           // byte per detik
)

class SystemStatsReader(private val context: Context) {
    fun read(): SystemStats
}
```

Aturan:
- Pembacaan pertama: kecepatan = 0.
- Hitung selang waktu dengan `SystemClock.elapsedRealtime()`, jangan dianggap selalu 2 detik.
- Tangani `TrafficStats.UNSUPPORTED` dan selisih negatif (jadikan 0).
- Tidak ada kode UI di kelas ini.

## Kebutuhan dan uji
- Tanpa library baru. Diuji di Android 12.
- Bug crash Android 7.x dikerjakan terpisah.
- Uji: geser, ganti tema, matikan layar, mode pesawat, restart service.
