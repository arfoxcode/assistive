package arfoxcode.joaohouto.assistivemenutool

import java.util.Locale

/** Format kecepatan jaringan: "0 B/s", "512 KB/s", "1.5 MB/s". */
internal fun formatRate(bytesPerSecond: Long, locale: Locale = Locale.getDefault()): String {
    if (bytesPerSecond <= 0L) return "0 B/s"
    val value = bytesPerSecond.toDouble()
    return when {
        value >= 1024.0 * 1024.0 -> String.format(locale, "%.1f MB/s", value / (1024.0 * 1024.0))
        value >= 1024.0 -> String.format(locale, "%.0f KB/s", value / 1024.0)
        else -> String.format(locale, "%d B/s", bytesPerSecond)
    }
}

/** Persen penggunaan, atau null jika total tidak diketahui (tampil sebagai "--"). */
internal fun percentOrNull(used: Long, total: Long): Int? =
    if (total <= 0L) null else percent(used, total)

/** True jika warna ARGB terang, sehingga teks di atasnya harus gelap. */
internal fun isLightColor(argb: Int): Boolean {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0 > 0.6
}

/** Batasi posisi window agar tetap di dalam layar. */
internal fun clampPosition(
    x: Int, y: Int,
    viewWidth: Int, viewHeight: Int,
    screenWidth: Int, screenHeight: Int
): Pair<Int, Int> {
    val maxX = (screenWidth - viewWidth).coerceAtLeast(0)
    val maxY = (screenHeight - viewHeight).coerceAtLeast(0)
    return x.coerceIn(0, maxX) to y.coerceIn(0, maxY)
}

internal const val MONITOR_SCALE_MIN = 0.7f
internal const val MONITOR_SCALE_MAX = 1.5f

/** Jaga skala widget dalam rentang yang masih terbaca; nilai rusak kembali ke 1. */
internal fun clampScale(value: Float): Float =
    if (value.isNaN()) 1f else value.coerceIn(MONITOR_SCALE_MIN, MONITOR_SCALE_MAX)

internal const val BYTES_PER_GB_STORAGE = 1_000_000_000L   // Settings Android: penyimpanan desimal
internal const val BYTES_PER_GB_RAM = 1_073_741_824L       // RAM biner

/** "3.2 / 6.0 GB"; "--" jika total tidak diketahui. */
internal fun formatUsage(used: Long, total: Long, bytesPerGb: Long, locale: Locale = Locale.getDefault()): String {
    if (total <= 0L) return "--"
    fun gb(bytes: Long): String {
        val value = bytes.coerceAtLeast(0L).toDouble() / bytesPerGb
        return String.format(locale, if (value >= 10.0) "%.0f" else "%.1f", value)
    }
    return "${gb(used)} / ${gb(total)} GB"
}

internal enum class TouchZone { CLOSE, RESIZE, BODY }

/** Zona sentuh widget: pojok kanan atas = tutup, pojok kanan bawah = ubah ukuran. */
internal fun touchZone(x: Float, y: Float, width: Int, height: Int, zonePx: Int, controlsVisible: Boolean): TouchZone {
    if (!controlsVisible || x < width - zonePx) return TouchZone.BODY
    return when {
        y <= zonePx -> TouchZone.CLOSE
        y >= height - zonePx -> TouchZone.RESIZE
        else -> TouchZone.BODY
    }
}

/** Skala baru saat pojok ditarik; sebanding dengan perubahan ukuran window. */
internal fun scaleFromDrag(startScale: Float, dx: Float, dy: Float, startWidth: Int, startHeight: Int): Float {
    val size = startWidth + startHeight
    if (size <= 0) return clampScale(startScale)
    return clampScale(startScale * (1f + (dx + dy) / size))
}

internal fun dockedX(right: Boolean, screenWidth: Int, viewWidth: Int): Int =
    if (right) (screenWidth - viewWidth).coerceAtLeast(0) else 0

internal fun isRightSide(windowX: Int, viewWidth: Int, screenWidth: Int): Boolean =
    windowX + viewWidth / 2 > screenWidth / 2

/** Pojok ditarik jauh melewati ukuran minimum = minta ditempel ke samping. */
internal fun shouldDock(startScale: Float, dx: Float, dy: Float, startWidth: Int, startHeight: Int): Boolean {
    val size = startWidth + startHeight
    return size > 0 && startScale * (1f + (dx + dy) / size) < MONITOR_SCALE_MIN - 0.15f
}

internal const val BATTERY_HOT_C = 42f

/** Android melaporkan suhu dalam persepuluh derajat; 0 atau nilai tak wajar = tidak tersedia. */
internal fun batteryCelsius(tenths: Int): Float? =
    if (tenths == 0 || tenths < -400 || tenths > 1000) null else tenths / 10f

internal fun formatTemperature(celsius: Float?, locale: Locale = Locale.getDefault()): String =
    if (celsius == null) "--" else String.format(locale, "%.1f \u00B0C", celsius)

internal const val BATTERY_WARM_C = 38f

internal enum class TempLevel { NORMAL, WARM, HOT }

internal fun temperatureLevel(celsius: Float): TempLevel = when {
    celsius >= BATTERY_HOT_C -> TempLevel.HOT
    celsius >= BATTERY_WARM_C -> TempLevel.WARM
    else -> TempLevel.NORMAL
}

/** Rentang (min, max) setelah satu pembacaan; pembacaan kosong tidak mengubah apa pun. */
internal fun updateRange(min: Float?, max: Float?, value: Float?): Pair<Float?, Float?> =
    if (value == null) min to max
    else minOf(min ?: value, value) to maxOf(max ?: value, value)
