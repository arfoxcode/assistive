package arfoxcode.joaohouto.assistivemenutool

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import kotlin.math.roundToInt

/** Kontrak antara panel (UI) dan pengaturan sistem (logika). */
interface DisplayControl {
    fun canWrite(): Boolean
    fun requestPermission()
    fun brightnessPercent(): Int          // 0..100
    fun setBrightnessPercent(percent: Int)
    fun timeoutMs(): Int
    fun setTimeoutMs(ms: Int)
}

/** Membaca dan menulis setelan layar lewat Settings.System (izin WRITE_SETTINGS). */
class SystemDisplayControl(private val context: Context) : DisplayControl {
    private val resolver get() = context.contentResolver

    override fun canWrite(): Boolean = Settings.System.canWrite(context)

    override fun requestPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)   // context berupa Service
        runCatching { context.startActivity(intent) }
    }

    override fun brightnessPercent(): Int = rawToPercent(
        Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, MAX_RAW / 2)
    )

    override fun setBrightnessPercent(percent: Int) {
        if (!canWrite()) return
        runCatching {
            // Mode otomatis akan menimpa nilai kita, jadi ubah ke manual dulu
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, percentToRaw(percent))
        }
    }

    override fun timeoutMs(): Int = Settings.System.getInt(
        resolver, Settings.System.SCREEN_OFF_TIMEOUT, DEFAULT_TIMEOUT_MS
    )

    override fun setTimeoutMs(ms: Int) {
        if (!canWrite()) return
        runCatching { Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, ms) }
    }

    companion object {
        private const val DEFAULT_TIMEOUT_MS = 60_000
        private const val MAX_RAW = 255
        private const val MIN_RAW = 5   // supaya layar tidak gelap total

        internal fun percentToRaw(percent: Int): Int =
            (percent * MAX_RAW / 100f).roundToInt().coerceIn(MIN_RAW, MAX_RAW)

        internal fun rawToPercent(raw: Int): Int =
            (raw * 100f / MAX_RAW).roundToInt().coerceIn(0, 100)
    }
}
