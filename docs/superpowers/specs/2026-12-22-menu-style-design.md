# Desain: Gaya menu popup

## Tujuan
Menu popup (grid aksi) lebih ringan dan lebih rapi, dengan tiga gaya yang sama dengan System Monitor.

## Keputusan (disetujui)
- Tiga gaya: **Classic**, **Cyber**, **Modern**. Dipilih terpisah dari tema warna (Sistem/Gelap/Terang/Kustom).
- Panel **menyusut** mengikuti slot terpakai (tanpa baris dan kolom kosong). Indeks slot tidak berubah.
- Satu lapis per tile (maksimal dua), efek tekan memakai `RippleDrawable`.
- Warna aksen opsional (`null` = bawaan gaya).
- Tanpa blur dan tanpa animasi yang berjalan terus. Semua latar digambar sekali saat menu dibuka.

## Gaya
| Gaya | Panel | Tile | Ikon |
|---|---|---|---|
| Classic | sudut 22dp, solid | kotak datar 16dp | langsung di tile, warna teks |
| Cyber | sudut miring + garis aksen, font monospace | sudut miring + garis tipis | warna aksen |
| Modern | sudut 28dp | tanpa kotak | lingkaran tint aksen |

Cyber memakai palet gelap kecuali tema Kustom dipilih. Tema Kustom memilih teks gelap/terang otomatis dari warna latar.

## Di luar cakupan
Panel Favorit, System Panel, Volume Panel, dan tombol melayang.

## Kontrak logika
```kotlin
internal fun computeMenuLayout(cells: List<MenuCell>, gridCols: Int = 3, gridRows: Int = 3): MenuLayout
```
Hasil: jumlah baris/kolom terpakai dan posisi relatif tiap tile. Kosong menghasilkan 1×1.

## Pengujian
Unit test untuk `computeMenuLayout`; tampilan diuji di HP lewat APK debug dari CI.
