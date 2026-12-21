package arfoxcode.joaohouto.assistivemenutool

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.ComposeView
import androidx.compose.foundation.layout.widthIn
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewTreeLifecycleOwner

/**
 * Owns the floating system-monitor window. Sampling and window movement stay
 * outside the composable renderer so SystemMonitorCard remains UI-only.
 */
class SystemMonitorOverlay(
    context: Context,
    private val windowManager: WindowManager,
    private val settings: SettingsRepository
) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val reader = SystemStatsReader(appContext)
    private val lifecycleOwner = OverlayLifecycleOwner()
    private val prefs = settings.prefs

    private var stats by mutableStateOf(reader.read())
    private var selectedTheme by mutableStateOf(
        MonitorTheme.fromId(settings.systemMonitorTheme)
    )

    private val view: ComposeView = ComposeView(context).apply {
        ViewTreeLifecycleOwner.set(this, lifecycleOwner)
        setContent {
            SystemMonitorCard(
                stats = stats,
                theme = selectedTheme,
                modifier = Modifier.widthIn(min = 190.dp, max = 260.dp)
            )
        }
    }

    private val layoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = prefs.getInt(KEY_MONITOR_X, dp(16))
        y = prefs.getInt(KEY_MONITOR_Y, dp(120))
    }

    private var lastRawX = 0f
    private var lastRawY = 0f
    private var startX = 0
    private var startY = 0
    private var isDragging = false
    private var isScreenOn = true
    private var isAttached = false

    private val updateRunnable = object : Runnable {
        override fun run() {
            if (!isAttached || !isScreenOn) return
            stats = reader.read()
            handler.postDelayed(this, UPDATE_INTERVAL_MS)
        }
    }

    private val preferenceListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsRepository.KEY_SYSTEM_MONITOR_THEME) {
                selectedTheme = MonitorTheme.fromId(settings.systemMonitorTheme)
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
                        stats = reader.read()
                        handler.removeCallbacks(updateRunnable)
                        handler.postDelayed(updateRunnable, UPDATE_INTERVAL_MS)
                    }
                }
            }
        }
    }

    init {
        view.setOnTouchListener(::handleTouch)
    }

    fun show() {
        if (isAttached) return
        lifecycleOwner.start()
        try {
            windowManager.addView(view, layoutParams)
            isAttached = true
            prefs.registerOnSharedPreferenceChangeListener(preferenceListener)
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            appContext.registerReceiver(screenReceiver, filter)
            stats = reader.read()
            handler.postDelayed(updateRunnable, UPDATE_INTERVAL_MS)
        } catch (error: Exception) {
            isAttached = false
            lifecycleOwner.stop()
            throw error
        }
    }

    fun dismiss() {
        if (!isAttached) return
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
        isAttached = false
        view.disposeComposition()
        lifecycleOwner.stop()
    }

    fun isShowing(): Boolean = isAttached

    private fun handleTouch(view: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastRawX = event.rawX
                lastRawY = event.rawY
                startX = layoutParams.x
                startY = layoutParams.y
                isDragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - lastRawX).toInt()
                val dy = (event.rawY - lastRawY).toInt()
                if (kotlin.math.abs(dx) > TOUCH_SLOP || kotlin.math.abs(dy) > TOUCH_SLOP) {
                    isDragging = true
                }
                if (isDragging) {
                    layoutParams.x = startX + dx
                    layoutParams.y = startY + dy
                    if (isAttached) {
                        try {
                            windowManager.updateViewLayout(this.view, layoutParams)
                        } catch (_: Exception) {
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isDragging) savePosition()
                return true
            }
        }
        return true
    }

    private fun savePosition() {
        prefs.edit()
            .putInt(KEY_MONITOR_X, layoutParams.x)
            .putInt(KEY_MONITOR_Y, layoutParams.y)
            .apply()
    }

    private fun dp(value: Int): Int =
        (value * appContext.resources.displayMetrics.density).toInt()

    private class OverlayLifecycleOwner : LifecycleOwner {
        private val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry

        fun start() {
            registry.currentState = Lifecycle.State.CREATED
            registry.currentState = Lifecycle.State.STARTED
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun stop() {
            registry.currentState = Lifecycle.State.DESTROYED
        }
    }

    companion object {
        private const val UPDATE_INTERVAL_MS = 2_000L
        private const val TOUCH_SLOP = 4
        private const val KEY_MONITOR_X = "system_monitor_x"
        private const val KEY_MONITOR_Y = "system_monitor_y"
    }
}
