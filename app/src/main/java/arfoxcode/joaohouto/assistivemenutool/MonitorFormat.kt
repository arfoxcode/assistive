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
