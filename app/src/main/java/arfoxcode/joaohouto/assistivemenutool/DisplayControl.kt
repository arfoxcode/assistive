package arfoxcode.joaohouto.assistivemenutool

import android.content.Context

/** Kontrak antara panel (UI) dan pengaturan sistem (logika). */
interface DisplayControl {
    fun canWrite(): Boolean
    fun requestPermission()
    fun brightnessPercent(): Int          // 0..100
    fun setBrightnessPercent(percent: Int)
    fun timeoutMs(): Int
    fun setTimeoutMs(ms: Int)
}

/** Kerangka logika. Isi setiap TODO; nilai sementara hanya agar panel bisa dilihat. */
class SystemDisplayControl(private val context: Context) : DisplayControl {
    override fun canWrite(): Boolean = true              // TODO: Settings.System.canWrite(context)
    override fun requestPermission() {}                  // TODO: ACTION_MANAGE_WRITE_SETTINGS + package URI
    override fun brightnessPercent(): Int = 50           // TODO: baca SCREEN_BRIGHTNESS, ubah ke persen
    override fun setBrightnessPercent(percent: Int) {}   // TODO: mode manual, lalu tulis nilai
    override fun timeoutMs(): Int = 60_000               // TODO: baca SCREEN_OFF_TIMEOUT
    override fun setTimeoutMs(ms: Int) {}                // TODO: tulis SCREEN_OFF_TIMEOUT
}
