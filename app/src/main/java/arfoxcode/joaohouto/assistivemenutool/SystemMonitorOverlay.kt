package arfoxcode.joaohouto.assistivemenutool

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Window mengambang untuk System Monitor.
 *
 * Satu instance = satu siklus show() → dismiss(). Setelah dismiss() jangan
 * dipakai lagi; buat instance baru (owner lifecycle-nya sudah DESTROYED).
 * Status "terbuka" disimpan oleh pemanggil (FloatingButtonService), bukan di sini.
 */
class SystemMonitorOverlay(
    context: Context,
    private val windowManager: WindowManager,
    private val settings: SettingsRepository,
    private val onClose: () -> Unit
) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val prefs = settings.prefs
    private val owner = OverlayOwner()

    private var reader = SystemStatsReader(appContext)
    private var minTemp: Float? = null
    private var maxTemp: Float? = null

    private fun readStats(): SystemStats {
        val next = reader.read()
        val (min, max) = updateRange(minTemp, maxTemp, next.batteryTempC)
        minTemp = min
        maxTemp = max
        return next.copy(batteryMinC = min, batteryMaxC = max)
    }

    private var stats by mutableStateOf(EMPTY_STATS)
    private var style by mutableStateOf(resolveMonitorStyle(settings))
    private var expanded by mutableStateOf(settings.systemMonitorExpanded)
    private var scale by mutableStateOf(settings.systemMonitorScale)

    private var dockRight by mutableStateOf(prefs.getBoolean(KEY_DOCK_RIGHT, false))

    private val composeView = ComposeView(context).apply {
        setContent {
            MonitorWindow(stats, style, expanded, dockRight, scale)
        }
    }

    // Window memakai pembungkus yang mengambil semua sentuhan. Tanpa ini Surface milik Compose
    // menelan sentuhan di atas kartu, sehingga widget sering tidak bisa digeser.
    private val view = TouchCaptureLayout(context).apply {
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        addView(composeView)
    }

    private val layoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = prefs.getInt(KEY_MONITOR_X, dp(16))
        y = prefs.getInt(KEY_MONITOR_Y, dp(120))
    }

    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var isDragging = false
    private var zone = TouchZone.BODY
    private var dockRequested = false
    private var startScale = 1f
    private var startWidth = 0
    private var startHeight = 0
    private var isScreenOn = true
    private var isAttached = false

    private val updateRunnable = object : Runnable {
        override fun run() {
            if (!isAttached || !isScreenOn) return
            stats = readStats()
            handler.postDelayed(this, UPDATE_INTERVAL_MS)
        }
    }

    private val styleKeys = setOf(
        SettingsRepository.KEY_SYSTEM_MONITOR_THEME,
        SettingsRepository.KEY_SYSTEM_MONITOR_ICON_SET,
        SettingsRepository.KEY_SYSTEM_MONITOR_BG,
        SettingsRepository.KEY_SYSTEM_MONITOR_ACCENT,
        SettingsRepository.KEY_SYSTEM_MONITOR_EXPANDED,
        SettingsRepository.KEY_SYSTEM_MONITOR_SCALE
    )

    // Harus disimpan di properti: SharedPreferences hanya memegang referensi lemah.
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in styleKeys) {
            style = resolveMonitorStyle(settings)
            expanded = settings.systemMonitorExpanded
            scale = settings.systemMonitorScale
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    handler.removeCallbacks(updateRunnable)
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    if (isAttached) {
                        // Reader baru: counter lama sudah basi, kecepatan pertama = 0.
                        reader = SystemStatsReader(appContext)
                        stats = readStats()
                        handler.removeCallbacks(updateRunnable)
                        handler.postDelayed(updateRunnable, UPDATE_INTERVAL_MS)
                    }
                }
            }
        }
    }

    init {
        view.setOnTouchListener(::handleTouch)
        // Ukuran berubah (skala, ringkas/detail): pastikan widget tetap di dalam layar.
        view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            view.post { reposition() }
        }
    }

    fun show() {
        if (isAttached) return

        var viewAdded = false
        var preferencesRegistered = false
        var receiverRegistered = false

        owner.start()
        try {
            windowManager.addView(view, layoutParams)
            viewAdded = true
            isAttached = true

            prefs.registerOnSharedPreferenceChangeListener(preferenceListener)
            preferencesRegistered = true

            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            ContextCompat.registerReceiver(
                appContext, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true

            stats = readStats() // baseline awal untuk perhitungan kecepatan jaringan
            handler.postDelayed(updateRunnable, UPDATE_INTERVAL_MS)
            view.post { reposition() }
        } catch (error: Exception) {
            // Rollback seluruh resource. Jangan tinggalkan overlay tanpa pemilik.
            isAttached = false
            handler.removeCallbacks(updateRunnable)

            if (receiverRegistered) {
                try {
                    appContext.unregisterReceiver(screenReceiver)
                } catch (_: Exception) {
                }
            }
            if (preferencesRegistered) {
                try {
                    prefs.unregisterOnSharedPreferenceChangeListener(preferenceListener)
                } catch (_: Exception) {
                }
            }
            if (viewAdded) {
                try {
                    windowManager.removeViewImmediate(view)
                } catch (_: Exception) {
                    try {
                        windowManager.removeView(view)
                    } catch (_: Exception) {
                    }
                }
            }
            try {
                composeView.disposeComposition()
            } catch (_: Exception) {
            }
            owner.stop()
            throw error
        }
    }

    fun dismiss() {
        if (!isAttached) return
        isAttached = false
        handler.removeCallbacks(updateRunnable)
        prefs.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        try {
            appContext.unregisterReceiver(screenReceiver)
        } catch (_: IllegalArgumentException) {
        }
        savePosition()
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
        composeView.disposeComposition()
        owner.stop()
    }

    fun isShowing(): Boolean = isAttached

    /** Dipanggil saat layar diputar atau ukuran konten berubah. */
    fun clampToScreen() = reposition()

    /** Tersembunyi: tempel ke tepi. Terbuka: cukup jaga tetap di dalam layar. */
    private fun reposition() {
        if (!isAttached || view.width == 0 || view.height == 0 || isDragging) return
        val dm = appContext.resources.displayMetrics
        var (x, y) = clampPosition(
            layoutParams.x, layoutParams.y,
            view.width, view.height, dm.widthPixels, dm.heightPixels
        )
        if (!expanded) x = dockedX(dockRight, dm.widthPixels, view.width)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            // Agar tab di tepi tidak direbut gesture "kembali" milik sistem.
            view.systemGestureExclusionRects =
                if (expanded) emptyList() else listOf(android.graphics.Rect(0, 0, view.width, view.height))
        }
        if (x != layoutParams.x || y != layoutParams.y) {
            layoutParams.x = x
            layoutParams.y = y
            try {
                windowManager.updateViewLayout(view, layoutParams)
            } catch (_: Exception) {
            }
        }
    }

    private fun handleTouch(@Suppress("UNUSED_PARAMETER") v: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                startX = layoutParams.x
                startY = layoutParams.y
                startScale = scale
                startWidth = view.width
                startHeight = view.height
                zone = touchZone(event.x, event.y, view.width, view.height, dp(CONTROL_ZONE_DP), expanded)
                isDragging = false
                dockRequested = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!isDragging && (kotlin.math.abs(dx) > TOUCH_SLOP || kotlin.math.abs(dy) > TOUCH_SLOP)) {
                    isDragging = true
                }
                if (!isDragging || !isAttached) return true
                if (zone == TouchZone.RESIZE) {
                    scale = scaleFromDrag(startScale, dx, dy, startWidth, startHeight)
                    dockRequested = shouldDock(startScale, dx, dy, startWidth, startHeight)
                } else {
                    layoutParams.x = startX + dx.toInt()
                    layoutParams.y = startY + dy.toInt()
                    try {
                        windowManager.updateViewLayout(view, layoutParams)
                    } catch (_: Exception) {
                    }
                }
            }
            MotionEvent.ACTION_UP -> when {
                isDragging -> finishDrag()
                // post: jangan melepas view saat ia masih memproses sentuhan ini.
                zone == TouchZone.CLOSE -> handler.post { onClose() }
                zone == TouchZone.BODY -> if (expanded) dock() else settings.systemMonitorExpanded = true
            }
            MotionEvent.ACTION_CANCEL -> if (isDragging) finishDrag()
        }
        return true
    }

    private fun finishDrag() {
        isDragging = false
        when {
            zone == TouchZone.RESIZE && dockRequested -> {
                scale = startScale
                dock()
            }
            zone == TouchZone.RESIZE -> settings.systemMonitorScale = scale   // simpan sekali
            !expanded -> rememberSide()
        }
        reposition()
        savePosition()
    }

    private fun dock() {
        rememberSide()
        settings.systemMonitorExpanded = false
    }

    private fun rememberSide() {
        dockRight = isRightSide(layoutParams.x, view.width, appContext.resources.displayMetrics.widthPixels)
        prefs.edit().putBoolean(KEY_DOCK_RIGHT, dockRight).apply()
    }

    private fun savePosition() {
        prefs.edit()
            .putInt(KEY_MONITOR_X, layoutParams.x)
            .putInt(KEY_MONITOR_Y, layoutParams.y)
            .apply()
    }

    private fun dp(value: Int): Int =
        (value * appContext.resources.displayMetrics.density).toInt()

    private class TouchCaptureLayout(context: Context) : android.widget.FrameLayout(context) {
        override fun onInterceptTouchEvent(ev: MotionEvent?) = true
    }

    /** Compose di luar Activity butuh LifecycleOwner DAN SavedStateRegistryOwner di view tree. */
    private class OverlayOwner : SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val controller = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry

        init {
            // Wajib sebelum state naik ke CREATED.
            controller.performAttach()
            controller.performRestore(null)
        }

        fun start() { registry.currentState = Lifecycle.State.RESUMED }
        fun stop() { registry.currentState = Lifecycle.State.DESTROYED }
    }

    companion object {
        private const val UPDATE_INTERVAL_MS = 2_000L
        private const val TOUCH_SLOP = 8
        private const val CONTROL_ZONE_DP = 36
        private const val KEY_MONITOR_X = "system_monitor_x"
        private const val KEY_MONITOR_Y = "system_monitor_y"
        private const val KEY_DOCK_RIGHT = "system_monitor_dock_right"

        private val EMPTY_STATS = SystemStats(0, 0, 0, 0, NetworkType.NONE, 0, 0)
    }
}
