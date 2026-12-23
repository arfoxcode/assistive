package arfoxcode.joaohouto.assistivemenutool

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * Faktor inSampleSize (pangkat dua) terbesar yang membuat sisi terpendek gambar
 * tetap >= [targetPx], supaya CENTER_CROP tidak perlu memperbesar (tetap tajam).
 */
internal fun sampleSizeFor(width: Int, height: Int, targetPx: Int): Int {
    if (width <= 0 || height <= 0 || targetPx <= 0) return 1
    val shortest = minOf(width, height)
    var sample = 1
    while (shortest / (sample * 2) >= targetPx) sample *= 2
    return sample
}

/** Decode gambar seukuran kebutuhan, bukan seukuran file aslinya. Null jika gagal. */
internal fun decodeSampledBitmap(path: String, targetPx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)   // hanya membaca ukuran, tanpa alokasi piksel
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, targetPx)
    }
    return BitmapFactory.decodeFile(path, options)
}
