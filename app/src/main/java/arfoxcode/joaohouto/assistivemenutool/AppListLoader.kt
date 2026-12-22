package arfoxcode.joaohouto.assistivemenutool

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.lang.ref.SoftReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Satu aplikasi untuk daftar pemilih. [icon] sudah diperkecil dan siap digambar. */
data class AppInfo(val packageName: String, val label: String, val icon: ImageBitmap?)

/**
 * Memuat daftar aplikasi launcher di luar thread utama, sekali saja.
 *
 * Sebelumnya: ikon digambar sepenuh ukuran asli (adaptive icon bisa 300–430 px,
 * ±0,4–0,7 MB per ikon) di thread utama, dan daftar dimuat dua kali (Menu Layout
 * dan Favorit). Sekarang ikon diperkecil ke [ICON_PX], dan hasilnya dibagi lewat
 * SoftReference sehingga Android boleh membuangnya saat memori menipis.
 */
object AppListLoader {
    private const val ICON_PX = 112

    private val mutex = Mutex()
    @Volatile private var cache: SoftReference<List<AppInfo>>? = null

    suspend fun load(context: Context): List<AppInfo> {
        cache?.get()?.let { return it }
        return mutex.withLock {
            cache?.get()?.let { return@withLock it }
            val appContext = context.applicationContext
            val loaded = withContext(Dispatchers.Default) { query(appContext) }
            cache = SoftReference(loaded)
            loaded
        }
    }

    fun invalidate() {
        cache = null
    }

    private fun query(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val flag = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M)
            PackageManager.MATCH_ALL else 0

        return pm.queryIntentActivities(launcherIntent, flag)
            .mapNotNull { resolveInfo ->
                val appInfo = resolveInfo.activityInfo?.applicationInfo ?: return@mapNotNull null
                val pkg = appInfo.packageName
                if (pkg == context.packageName) return@mapNotNull null
                AppInfo(
                    packageName = pkg,
                    label = pm.getApplicationLabel(appInfo).toString(),
                    icon = scaledIcon(pm, pkg)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    private fun scaledIcon(pm: PackageManager, pkg: String): ImageBitmap? = try {
        val drawable = pm.getApplicationIcon(pkg)
        val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, ICON_PX, ICON_PX)
        drawable.draw(Canvas(bitmap))
        bitmap.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
