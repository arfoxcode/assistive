package arfoxcode.joaohouto.assistivemenutool

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.animation.OvershootInterpolator
import android.content.res.Configuration
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import java.io.File

class FloatingButtonService : Service() {

    // ── State ────────────────────────────────────────────────────────────────

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: View
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var settings: SettingsRepository

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var isDragging = false
    private var menuOverlayView: View? = null
    private var favoritesOverlayView: View? = null
    private var systemPanelView: View? = null
    private var systemMonitorOverlay: SystemMonitorOverlay? = null
    private var volumePanelView: View? = null
    private val displayPanels by lazy {
        DisplayPanels(this, windowManager, SystemDisplayControl(this), ::resolveTheme)
    }
    private var isFlashlightOn = false
    private var isButtonHidden = false
    private var isUserStopped  = false

    // ── Idle animator — referensi disimpan agar bisa di-cancel ───────────────
    private var idleAnimator: ValueAnimator? = null

    // ── Gesture tracking ─────────────────────────────────────────────────────
    private val gestureHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var lastTapTime   = 0L
    private var tapCount      = 0
    private var longPressRunnable: Runnable? = null
    private var isLongPress   = false

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            SettingsRepository.KEY_OPACITY        -> floatingView.alpha = settings.opacity
            // Semua key yang mempengaruhi tampilan tombol → rebuild
            SettingsRepository.KEY_BUTTON_SIZE,
            SettingsRepository.KEY_BUTTON_SHAPE,
            SettingsRepository.KEY_OUTER_COLOR,
            SettingsRepository.KEY_INNER_COLOR,
            SettingsRepository.KEY_BORDER_ENABLED,
            SettingsRepository.KEY_BORDER_COLOR,
            SettingsRepository.KEY_BORDER_WIDTH,
            SettingsRepository.KEY_GRADIENT_ENABLED,
            SettingsRepository.KEY_GRADIENT_COLOR2,
            SettingsRepository.KEY_GRADIENT_TYPE,
            SettingsRepository.KEY_ICON_MODE,
            SettingsRepository.KEY_ICON_PRESET,
            SettingsRepository.KEY_ICON_CUSTOM_PATH,
            SettingsRepository.KEY_ANIMATION_STYLE -> rebuildButton()
            SettingsRepository.KEY_ROTATION_DIRECTION,
            SettingsRepository.KEY_ROTATION_SPEED -> startIdleAnimation()
        }
    }

    private val idleScreenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> stopIdleAnimation()
                Intent.ACTION_SCREEN_ON -> if (!isButtonHidden) startIdleAnimation()
            }
        }
    }

    // ── Lifecycle ────────────────────────────────────────────────────────────

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        settings = SettingsRepository(this)
        isButtonHidden = settings.buttonHidden && canShowNotifications()
        settings.prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        rebuildButton()
        androidx.core.content.ContextCompat.registerReceiver(
            this, idleScreenReceiver,
            android.content.IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            },
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        if (settings.systemMonitorEnabled && android.provider.Settings.canDrawOverlays(this)) {
            showSystemMonitor()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                isUserStopped = true
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_HIDE_BUTTON -> setButtonHidden(true)
            ACTION_SHOW_BUTTON -> setButtonHidden(false)
            ACTION_RESTART -> Unit
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!isUserStopped) scheduleRestart()
    }

    override fun onDestroy() {
        isRunning = false
        try { unregisterReceiver(idleScreenReceiver) } catch (_: IllegalArgumentException) {}
        // Hentikan idle animator — cegah memory leak
        stopIdleAnimation()
        if (isFlashlightOn) try { toggleFlashlight() } catch (_: Exception) {}
        settings.prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        systemMonitorOverlay?.dismiss()
        systemMonitorOverlay = null
        listOf(systemPanelView, volumePanelView, favoritesOverlayView, menuOverlayView).forEach {
            it?.let { v -> try { windowManager.removeView(v) } catch (_: Exception) {} }
        }
        systemPanelView = null; volumePanelView = null
        if (::windowManager.isInitialized) displayPanels.dismiss()
        favoritesOverlayView = null; menuOverlayView = null
        if (::floatingView.isInitialized) {
            try { windowManager.removeView(floatingView) } catch (_: Exception) {}
        }
        if (!isUserStopped) scheduleRestart()
        super.onDestroy()
    }



    // ── Schedule restart ──────────────────────────────────────────────────────

    private fun scheduleRestart() {
        try {
            val am = getSystemService(android.app.AlarmManager::class.java)
            val intent = Intent(this, ServiceRestartReceiver::class.java)
            val pi = android.app.PendingIntent.getBroadcast(
                this, RESTART_REQUEST_CODE, intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                android.app.PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = System.currentTimeMillis() + RESTART_DELAY_MS
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am.set(android.app.AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } else {
                am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: Exception) {}
    }

    // ── Floating button ───────────────────────────────────────────────────────

    private fun rebuildButton() {
        // Hentikan animasi idle sebelum rebuild
        stopIdleAnimation()

        val savedX = if (::params.isInitialized) params.x else 0
        val savedY = if (::params.isInitialized) params.y else dpToPx(200)

        if (::floatingView.isInitialized) {
            floatingView.setOnTouchListener(null)
            try { windowManager.removeView(floatingView) } catch (_: Exception) {}
        }

        val sizePx = dpToPx(settings.buttonSizeDp)
        floatingView = buildButtonView(sizePx)

        params = WindowManager.LayoutParams(
            sizePx, sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        windowManager.addView(floatingView, params)
        floatingView.alpha = if (isButtonHidden) 0f else settings.opacity
        floatingView.visibility = if (isButtonHidden) View.GONE else View.VISIBLE
        floatingView.setOnTouchListener(::onTouch)

        // Jangan hidupkan kembali tombol yang sengaja disembunyikan.
        floatingView.post {
            if (!isButtonHidden) startIdleAnimation()
        }
    }

    // ── Build button view — gradient + icon support ───────────────────────────

    private fun buildButtonView(sizePx: Int): View {
        val shape = settings.buttonShape
        val borderEnabled = settings.borderEnabled
        val borderColor = settings.borderColor
        val borderWidthPx = dpToPx(settings.borderWidthDp)
        val cornerRadius = when (shape) {
            SettingsRepository.SHAPE_CIRCLE -> sizePx / 2f
            SettingsRepository.SHAPE_ROUNDED_RECT -> sizePx * 0.28f
            else -> sizePx / 2f
        }

        val container = FrameLayout(this).apply {
            elevation = dpToPx(6).toFloat()
        }

        // Decode dulu: jika file hilang atau rusak, jatuh ke tampilan bawaan (titik),
        // bukan tombol transparan yang tidak terlihat.
        val customBitmap = if (settings.iconMode == SettingsRepository.ICON_MODE_CUSTOM) {
            settings.iconCustomPath.takeIf { it.isNotEmpty() }
                ?.let { runCatching { decodeSampledBitmap(it, sizePx) }.getOrNull() }
        } else null

        if (customBitmap != null) {
            // Custom image is the complete floating button surface. No inner
            // background, icon padding, tint, or decorative layer is applied.
            val clipShape = GradientDrawable().apply {
                this.shape = if (shape == SettingsRepository.SHAPE_ROUNDED_RECT)
                    GradientDrawable.RECTANGLE else GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                if (this.shape == GradientDrawable.RECTANGLE) setCornerRadius(cornerRadius)
            }
            val imageView = ImageView(this).apply {
                setImageBitmap(customBitmap)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = clipShape
                clipToOutline = true
                layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            }
            container.addView(imageView)

            // The border is the only layer allowed above a custom image.
            if (borderEnabled && borderWidthPx > 0) {
                val border = GradientDrawable().apply {
                    this.shape = if (shape == SettingsRepository.SHAPE_ROUNDED_RECT)
                        GradientDrawable.RECTANGLE else GradientDrawable.OVAL
                    setColor(Color.TRANSPARENT)
                    if (this.shape == GradientDrawable.RECTANGLE) setCornerRadius(cornerRadius)
                    setStroke(borderWidthPx, borderColor)
                }
                container.foreground = border
            }
        } else {
            val background = if (settings.gradientEnabled) {
                buildGradientDrawable(
                    sizePx, cornerRadius, settings.outerColor,
                    settings.gradientColor2, settings.gradientType,
                    borderEnabled, borderColor, borderWidthPx
                )
            } else {
                GradientDrawable().apply {
                    this.shape = GradientDrawable.RECTANGLE
                    setColor(settings.outerColor)
                    setCornerRadius(cornerRadius)
                    if (borderEnabled) setStroke(borderWidthPx, borderColor)
                }
            }
            container.background = background
            container.addView(buildIconView(sizePx))
        }

        return container
    }

    /**
     * Buat background gradient menggunakan custom Bitmap + BitmapDrawable.
     * GradientDrawable Android tidak mendukung radial gradient pada shape
     * arbitrary, sehingga kita render manual ke Bitmap.
     */
    private fun buildGradientDrawable(
        sizePx: Int,
        cornerRadius: Float,
        color1: Int,
        color2: Int,
        type: String,
        borderEnabled: Boolean,
        borderColor: Int,
        borderWidthPx: Int
    ): android.graphics.drawable.Drawable {

        // Untuk linear — GradientDrawable sudah cukup
        if (type != SettingsRepository.GRADIENT_RADIAL) {
            val orientation = when (type) {
                SettingsRepository.GRADIENT_LINEAR_LR   -> GradientDrawable.Orientation.LEFT_RIGHT
                SettingsRepository.GRADIENT_LINEAR_DIAG -> GradientDrawable.Orientation.TL_BR
                SettingsRepository.GRADIENT_LINEAR_DIAG2-> GradientDrawable.Orientation.TR_BL
                else                                     -> GradientDrawable.Orientation.TOP_BOTTOM
            }
            return GradientDrawable(orientation, intArrayOf(color1, color2)).apply {
                gradientType = GradientDrawable.LINEAR_GRADIENT
                setCornerRadius(cornerRadius)
                if (borderEnabled) setStroke(borderWidthPx, borderColor)
            }
        }

        // Radial gradient — render ke Bitmap
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                sizePx / 2f, sizePx / 2f,     // center x, center y
                sizePx / 2f,                   // radius
                color1, color2,                // center color → edge color
                Shader.TileMode.CLAMP
            )
        }

        // Clip ke bentuk yang sesuai
        val path = android.graphics.Path().apply {
            addRoundRect(
                android.graphics.RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()),
                cornerRadius, cornerRadius,
                android.graphics.Path.Direction.CW
            )
        }
        canvas.clipPath(path)
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)

        // Border — gambar manual di atas bitmap
        if (borderEnabled && borderWidthPx > 0) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = borderColor
                style = Paint.Style.STROKE
                strokeWidth = borderWidthPx.toFloat()
            }
            canvas.drawRoundRect(
                android.graphics.RectF(
                    borderWidthPx / 2f, borderWidthPx / 2f,
                    sizePx - borderWidthPx / 2f, sizePx - borderWidthPx / 2f
                ),
                cornerRadius, cornerRadius,
                borderPaint
            )
        }

        return BitmapDrawable(resources, bmp)
    }

    /**
     * Buat view icon tengah sesuai mode: dot / preset vector / custom bitmap.
     */
    private fun buildIconView(sizePx: Int): View {
        val iconMode   = settings.iconMode
        val innerColor = settings.innerColor

        return when (iconMode) {

            SettingsRepository.ICON_MODE_PRESET -> {
                // Vector icon dari preset — ditampilkan sebagai ImageView
                val preset = SettingsRepository.PRESET_ICONS
                    .find { it.id == settings.iconPreset }
                    ?: SettingsRepository.PRESET_ICONS.first()

                val iconSizePx = (sizePx * 0.52f).toInt()
                ImageView(this).apply {
                    setImageResource(preset.drawableRes)
                    setColorFilter(innerColor)
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    layoutParams = FrameLayout.LayoutParams(iconSizePx, iconSizePx, Gravity.CENTER)
                }
            }

            else -> {
                // DOT — perilaku asli: titik bulat kecil
                val innerBg = GradientDrawable().apply {
                    this.shape = GradientDrawable.OVAL
                    setColor(innerColor)
                }
                val innerSizePx = (sizePx * 0.38f).toInt()
                View(this).apply {
                    background = innerBg
                    layoutParams = FrameLayout.LayoutParams(innerSizePx, innerSizePx, Gravity.CENTER)
                }
            }
        }
    }

    // ── Idle animation system ─────────────────────────────────────────────────

    private fun startIdleAnimation() {
        stopIdleAnimation() // pastikan tidak double
        // Jangan menganimasikan tombol yang tidak dilihat siapa pun.
        if (!getSystemService(android.os.PowerManager::class.java).isInteractive) return
        val style = settings.animationStyle

        idleAnimator = when (style) {

            SettingsRepository.ANIM_PULSE -> {
                // Scale 1.0 → 1.10 → 1.0, repeat infinite
                ValueAnimator.ofFloat(1.0f, 1.10f).apply {
                    duration    = 800L
                    repeatMode  = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                    addUpdateListener { anim ->
                        val v = anim.animatedValue as Float
                        floatingView.scaleX = v
                        floatingView.scaleY = v
                    }
                    start()
                }
            }

            SettingsRepository.ANIM_BREATHING -> {
                // Opacity 0.55 → 1.0 → 0.55, repeat infinite (di atas base opacity)
                val baseAlpha = settings.opacity
                ValueAnimator.ofFloat(baseAlpha * 0.65f, baseAlpha).apply {
                    duration    = 1800L
                    repeatMode  = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                    addUpdateListener { anim ->
                        floatingView.alpha = anim.animatedValue as Float
                    }
                    start()
                }
            }

            SettingsRepository.ANIM_BOUNCE -> {
                // TranslationY 0 → -8px → 0, repeat infinite
                val bouncePx = dpToPx(4).toFloat()
                ValueAnimator.ofFloat(0f, -bouncePx).apply {
                    duration    = 500L
                    repeatMode  = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                    addUpdateListener { anim ->
                        floatingView.translationY = anim.animatedValue as Float
                    }
                    start()
                }
            }

            SettingsRepository.ANIM_GLOW -> {
                // Elevation 6dp → 20dp → 6dp — efek glow via shadow
                val basePx  = dpToPx(6).toFloat()
                val peakPx  = dpToPx(20).toFloat()
                ValueAnimator.ofFloat(basePx, peakPx).apply {
                    duration    = 1000L
                    repeatMode  = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                    addUpdateListener { anim ->
                        floatingView.elevation = anim.animatedValue as Float
                    }
                    start()
                }
            }

            SettingsRepository.ANIM_ROTATE -> {
                val direction = if (settings.rotationDirection == SettingsRepository.ROTATION_LEFT) -1f else 1f
                val speed = settings.rotationSpeed.coerceIn(1, 10)
                android.animation.ObjectAnimator.ofFloat(
                    floatingView, View.ROTATION, 0f, direction * 360f
                ).apply {
                    duration = 12000L / speed
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = android.view.animation.LinearInterpolator()
                    start()
                }
            }

            else -> null // ANIM_NONE — tidak ada animasi
        }
    }

    private fun stopIdleAnimation() {
        idleAnimator?.cancel()
        idleAnimator = null
        // Reset properti animasi ke nilai normal
        if (::floatingView.isInitialized) {
            floatingView.scaleX      = 1f
            floatingView.scaleY      = 1f
            floatingView.translationY = 0f
            floatingView.alpha       = settings.opacity
            floatingView.elevation   = dpToPx(6).toFloat()
            floatingView.rotation    = 0f
        }
    }

    // ── Touch handling ────────────────────────────────────────────────────────

    private fun onTouch(view: View, event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                initialX      = params.x; initialY = params.y
                initialTouchX = event.rawX; initialTouchY = event.rawY
                isDragging    = false
                isLongPress   = false

                // Pause animasi idle saat dipegang
                idleAnimator?.pause()
                floatingView.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start()

                val lp = Runnable {
                    if (!isDragging) {
                        isLongPress = true
                        floatingView.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                        floatingView.performHapticFeedback(
                            android.view.HapticFeedbackConstants.LONG_PRESS
                        )
                        onLongPress()
                    }
                }
                longPressRunnable = lp
                gestureHandler.postDelayed(lp, LONG_PRESS_MS)
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - initialTouchX).toInt()
                val dy = (event.rawY - initialTouchY).toInt()
                if (!isDragging && (kotlin.math.abs(dx) > DRAG_THRESHOLD ||
                                    kotlin.math.abs(dy) > DRAG_THRESHOLD)) {
                    isDragging = true
                    longPressRunnable?.let { gestureHandler.removeCallbacks(it) }
                    longPressRunnable = null
                }
                if (isDragging) {
                    params.x = initialX + dx; params.y = initialY + dy
                    windowManager.updateViewLayout(floatingView, params)
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                longPressRunnable?.let { gestureHandler.removeCallbacks(it) }
                longPressRunnable = null

                when {
                    isDragging  -> {
                        floatingView.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                        snapToEdge()
                    }
                    isLongPress -> { /* sudah dihandle */ }
                    else        -> {
                        floatingView.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                        onTap()
                    }
                }
                // Resume animasi idle
                idleAnimator?.resume()
            }
        }
        return true
    }

    // ── Gesture actions ───────────────────────────────────────────────────────

    private fun onTap() {
        val now = System.currentTimeMillis()
        if (now - lastTapTime < DOUBLE_TAP_MS) {
            tapCount = 0; lastTapTime = 0L
            gestureHandler.removeCallbacksAndMessages(SINGLE_TAP_TOKEN)
            onDoubleTap()
        } else {
            tapCount = 1; lastTapTime = now
            gestureHandler.postAtTime({
                if (tapCount == 1) { tapCount = 0; onSingleTap() }
            }, SINGLE_TAP_TOKEN, android.os.SystemClock.uptimeMillis() + DOUBLE_TAP_MS)
        }
    }

    private fun onSingleTap()  { if (menuOverlayView != null) hideMenu() else showMenu() }
    private fun onDoubleTap()  {
        if (menuOverlayView != null) hideMenu()
        AssistiveMenuAccessibilityService.instance?.execute(MenuAction.LOCK)
        floatingView.animate().scaleX(0.8f).scaleY(0.8f).setDuration(80).withEndAction {
            floatingView.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
        }.start()
    }
    private fun onLongPress()  { if (menuOverlayView != null) hideMenu(); executeLongPressAction(settings.longPressAction) }
    private fun executeLongPressAction(action: MenuAction) = executeAction(action)

    private fun snapToEdge() {
        val screenWidth  = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val sizePx   = dpToPx(settings.buttonSizeDp)
        val targetX  = if (params.x + sizePx / 2 < screenWidth / 2) 0 else screenWidth - sizePx
        val targetY  = params.y.coerceIn(0, screenHeight - sizePx)
        val startX   = params.x; val startY = params.y

        ValueAnimator.ofFloat(0f, 1f).apply {
            duration     = SNAP_DURATION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                params.x = (startX + (targetX - startX) * f).toInt()
                params.y = (startY + (targetY - startY) * f).toInt()
                try { windowManager.updateViewLayout(floatingView, params) } catch (_: Exception) {}
            }
            start()
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Semua fungsi menu, favorites, system panel, volume panel, dan action
    // helpers di bawah ini IDENTIK dengan versi sebelumnya — tidak ada
    // perubahan logic. Disertakan lengkap agar file ini standalone.
    // ══════════════════════════════════════════════════════════════════════════

    private fun showMenu() {
        val overlay = buildMenuOverlay()
        windowManager.addView(overlay, WindowManager.LayoutParams(
            MATCH_PARENT, MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ))
        menuOverlayView = overlay

        val frame   = overlay as FrameLayout
        val dimView = frame.getChildAt(0)
        val panel   = frame.getChildAt(1)

        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val btnSize = dpToPx(settings.buttonSizeDp)
        val btnCX   = params.x + btnSize / 2f
        val btnCY   = params.y + btnSize / 2f

        panel.post {
            val panelW = panel.width.toFloat()
            val panelH = panel.height.toFloat()
            val panelL = (screenW - panelW) / 2f
            val panelT = (screenH - panelH) / 2f
            panel.pivotX = (btnCX - panelL).coerceIn(0f, panelW)
            panel.pivotY = (btnCY - panelT).coerceIn(0f, panelH)
        }

        dimView.alpha = 0f
        dimView.animate().alpha(1f).setDuration(MENU_SHOW_MS).start()

        panel.scaleX = 0f; panel.scaleY = 0f; panel.alpha = 0f
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(panel, "scaleX", 0f, 1f).apply { duration = MENU_SHOW_MS + 60; interpolator = OvershootInterpolator(1.8f) },
                ObjectAnimator.ofFloat(panel, "scaleY", 0f, 1f).apply { duration = MENU_SHOW_MS + 60; interpolator = OvershootInterpolator(1.8f) },
                ObjectAnimator.ofFloat(panel, "alpha",  0f, 1f).apply { duration = 120 }
            )
            start()
        }
    }

    private fun hideMenu() {
        val overlay = menuOverlayView ?: return
        dismissFavoritesImmediate()
        val frame   = overlay as FrameLayout
        val dimView = frame.getChildAt(0)
        val panel   = frame.getChildAt(1)

        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(panel, "scaleX", panel.scaleX, 0f).apply { duration = MENU_HIDE_MS; interpolator = DecelerateInterpolator() },
                ObjectAnimator.ofFloat(panel, "scaleY", panel.scaleY, 0f).apply { duration = MENU_HIDE_MS; interpolator = DecelerateInterpolator() },
                ObjectAnimator.ofFloat(panel, "alpha",  panel.alpha,  0f).apply { duration = MENU_HIDE_MS }
            )
            start()
        }
        dimView.animate().alpha(0f).setDuration(MENU_HIDE_MS).withEndAction {
            try { windowManager.removeView(overlay) } catch (_: Exception) {}
            menuOverlayView = null
        }.start()
    }

    private fun dismissMenuImmediate() {
        menuOverlayView?.let { try { windowManager.removeView(it) } catch (_: Exception) {}; menuOverlayView = null }
    }

    private fun buildMenuOverlay(): FrameLayout {
        val overlay = FrameLayout(this)
        val dim = View(this).apply {
            setBackgroundColor(Color.argb(110, 0, 0, 0))
            setOnClickListener { hideMenu() }
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        }
        val panel = buildMenuPanel()
        panel.layoutParams = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER)
            .also { it.setMargins(dpToPx(32), 0, dpToPx(32), 0) }
        overlay.addView(dim)
        overlay.addView(panel)
        return overlay
    }

    private fun resolveTheme(): MenuTheme {
        val style = MenuStyle.fromId(settings.menuStyle)
        val custom = settings.menuTheme == SettingsRepository.THEME_CUSTOM
        val isDark = when {
            custom -> !isLightColor(settings.menuCustomColor)   // teks mengikuti terang/gelap warna latar
            style == MenuStyle.CYBER -> true                    // identitas Cyber: neon di atas gelap
            settings.menuTheme == SettingsRepository.THEME_DARK -> true
            settings.menuTheme == SettingsRepository.THEME_LIGHT -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        val panelBg = when {
            custom -> settings.menuCustomColor
            style == MenuStyle.CYBER -> Color.argb(250, 8, 13, 18)
            isDark -> Color.argb(245, 22, 22, 26)
            else -> Color.argb(245, 242, 242, 247)
        }
        val accent = settings.menuAccentColor ?: defaultMenuAccent(style, isDark)
        return MenuTheme(
            panelBg = panelBg,
            tileBg = if (isDark) Color.argb(36, 255, 255, 255) else Color.argb(16, 0, 0, 0),
            tileContBg = (accent and 0x00FFFFFF) or (0x33 shl 24),
            textColor = if (isDark) Color.WHITE else Color.argb(230, 20, 20, 20),
            labelColor = if (isDark) Color.argb(200, 255, 255, 255) else Color.argb(160, 20, 20, 20),
            isDark = isDark,
            accent = accent,
            style = style
        )
    }

    data class MenuTheme(
        val panelBg: Int, val tileBg: Int, val tileContBg: Int,
        val textColor: Int, val labelColor: Int, val isDark: Boolean,
        val accent: Int, val style: MenuStyle
    )

    // ── Menu panel — satu lapis per tile, panel menyusut mengikuti slot terpakai ─

    private fun buildMenuPanel(): View {
        val slots = settings.popupSlots.filter { !it.isEmpty }
        val theme = resolveTheme()
        val pad = dpToPx(if (theme.style == MenuStyle.MODERN) 14 else 12)
        val background: android.graphics.drawable.Drawable = when (theme.style) {
            MenuStyle.CLASSIC -> roundedRect(dpToPx(22).toFloat(), theme.panelBg)
            MenuStyle.MODERN -> roundedRect(dpToPx(28).toFloat(), theme.panelBg)
            MenuStyle.CYBER -> ChamferDrawable(
                cutPx = dpToPx(14).toFloat(), fillColor = theme.panelBg,
                strokeColor = theme.accent, strokePx = dpToPx(1).toFloat() * 1.5f
            )
        }
        return FrameLayout(this).apply {
            this.background = background
            setPadding(pad, pad, pad, pad)
            elevation = if (theme.style == MenuStyle.CYBER) 0f else dpToPx(12).toFloat()
            addView(buildMixedGrid(slots, theme))
        }
    }

    private fun buildMixedGrid(slots: List<PopupSlot>, theme: MenuTheme): View {
        val cellPx = dpToPx(MENU_ITEM_SIZE_DP)
        val gapPx = dpToPx(GAP_DP)
        val layout = computeMenuLayout(slots.map { MenuCell(it.slotIndex, it.tileSize) })
        val widthPx = cellPx * layout.cols + gapPx * (layout.cols - 1)
        val heightPx = cellPx * layout.rows + gapPx * (layout.rows - 1)
        val grid = android.widget.RelativeLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(widthPx, heightPx)
        }
        slots.forEachIndexed { index, slot ->
            val place = layout.placements[index]
            val tilePx = cellPx * place.span + gapPx * (place.span - 1)
            val tile = buildTileView(slot, tilePx, theme)
            tile.layoutParams = android.widget.RelativeLayout.LayoutParams(tilePx, tilePx).apply {
                leftMargin = place.col * (cellPx + gapPx)
                topMargin = place.row * (cellPx + gapPx)
            }
            grid.addView(tile)
        }
        return grid
    }

    private fun buildTileView(slot: PopupSlot, sizePx: Int, theme: MenuTheme): View {
        val style = theme.style
        val isLarge = sizePx > dpToPx(MENU_ITEM_SIZE_DP)
        val isAction = slot.type == PopupSlot.SlotType.ACTION

        // Modern: ikon aksi di dalam lingkaran; selain itu ikon langsung di tile.
        val circle = style == MenuStyle.MODERN && isAction
        val iconSize = (sizePx * if (circle) 0.50f else if (isAction) 0.34f else 0.46f).toInt()
        val iconPad = if (circle) (iconSize * 0.24f).toInt() else 0

        val icon = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(iconPad, iconPad, iconPad, iconPad)
            if (circle) background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(theme.tileContBg)
            }
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                .also { it.gravity = Gravity.CENTER_HORIZONTAL }
            when (slot.type) {
                PopupSlot.SlotType.ACTION -> slot.action?.let {
                    setImageResource(it.iconRes())
                    setColorFilter(theme.accent)
                }
                PopupSlot.SlotType.SHORTCUT -> loadShortcutIcon(this, slot.shortcut)
                else -> {}
            }
        }

        val labelText = when (slot.type) {
            PopupSlot.SlotType.ACTION   -> slot.action?.let { getString(it.labelRes()) } ?: ""
            PopupSlot.SlotType.SHORTCUT -> slot.shortcut?.label
                ?: slot.shortcut?.packageName?.let { getAppLabel(it) } ?: ""
            else -> ""
        }
        val label = TextView(this).apply {
            text = labelText
            textSize = if (isLarge) 13f else 11f
            setTextColor(if (style == MenuStyle.MODERN) theme.labelColor else theme.textColor)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            if (style == MenuStyle.CYBER) setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            else setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
                .also { it.gravity = Gravity.CENTER_HORIZONTAL; it.topMargin = dpToPx(6) }
        }

        val rippleColor = (theme.accent and 0x00FFFFFF) or (0x40 shl 24)
        val tileBackground: android.graphics.drawable.Drawable = when (style) {
            MenuStyle.CLASSIC -> rippleOver(
                roundedRect(dpToPx(16).toFloat(), theme.tileBg),
                roundedRect(dpToPx(16).toFloat(), Color.WHITE), rippleColor
            )
            MenuStyle.CYBER -> rippleOver(
                ChamferDrawable(
                    dpToPx(8).toFloat(), theme.tileBg,
                    (theme.accent and 0x00FFFFFF) or (0x99 shl 24), dpToPx(1).toFloat()
                ),
                ChamferDrawable(dpToPx(8).toFloat(), Color.WHITE), rippleColor
            )
            MenuStyle.MODERN -> rippleOver(
                null, roundedRect(dpToPx(20).toFloat(), Color.WHITE), rippleColor
            )
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = tileBackground
            val m = dpToPx(3)
            setPadding(m, m, m, m)
            isClickable = true
            addView(icon)
            addView(label)
            setOnClickListener { onSlotClick(slot) }
        }
    }

    private fun onSlotClick(slot: PopupSlot) {
        when (slot.type) {
            PopupSlot.SlotType.ACTION   -> executeAction(slot.action ?: return)
            PopupSlot.SlotType.SHORTCUT -> { hideMenu(); launchApp(slot.shortcut?.packageName) }
            else -> {}
        }
    }

    private fun executeAction(action: MenuAction) {
        when (action) {
            MenuAction.FAVORITES     -> showFavorites()
            MenuAction.SYSTEM_PANEL  -> { hideMenu(); showSystemPanel() }
            MenuAction.SYSTEM_MONITOR -> { hideMenu(); toggleSystemMonitor() }
            MenuAction.VOLUME_PANEL  -> { hideMenu(); showVolumePanel() }
            MenuAction.BRIGHTNESS    -> { hideMenu(); displayPanels.showBrightness() }
            MenuAction.SCREEN_TIMEOUT -> { hideMenu(); displayPanels.showTimeout() }
            MenuAction.VOLUME_UP     -> { hideMenu(); adjustVolume(AudioManager.ADJUST_RAISE) }
            MenuAction.VOLUME_DOWN   -> { hideMenu(); adjustVolume(AudioManager.ADJUST_LOWER) }
            MenuAction.OPEN_APP      -> { hideMenu(); openApp() }
            MenuAction.HIDE_BUTTON   -> { hideMenu(); toggleHideButton() }
            MenuAction.FLASHLIGHT    -> { hideMenu(); toggleFlashlight() }
            MenuAction.WIFI          -> { hideMenu(); openWifiPanel() }
            MenuAction.CELLULAR      -> { hideMenu(); openCellularSettings() }
            MenuAction.BLUETOOTH     -> { hideMenu(); openBluetoothPanel() }
            MenuAction.SILENT_MODE   -> { hideMenu(); setSilentMode() }
            MenuAction.VIBRATE_MODE  -> { hideMenu(); setVibrateMode() }
            MenuAction.AIRPLANE_MODE -> { hideMenu(); openAirplaneSettings() }
            MenuAction.SCREENSHOT    -> {
                hideMenu()
                val handler = android.os.Handler(android.os.Looper.getMainLooper())
                handler.postDelayed({
                    floatingView.visibility = View.INVISIBLE
                    handler.postDelayed({
                        AssistiveMenuAccessibilityService.instance?.execute(action)
                        handler.postDelayed({
                            floatingView.visibility = View.VISIBLE
                            floatingView.alpha = 0f
                            floatingView.animate().alpha(settings.opacity).setDuration(SCREENSHOT_RESTORE_MS).start()
                        }, SCREENSHOT_RESTORE_MS)
                    }, SCREENSHOT_CAPTURE_MS)
                }, SCREENSHOT_HIDE_MS)
            }
            MenuAction.LOCK -> {
                hideMenu()
                val executed = AssistiveMenuAccessibilityService.instance?.let { it.execute(action); true } ?: false
                if (!executed) AssistiveDeviceAdminReceiver.lockScreen(this)
            }
            else -> { hideMenu(); AssistiveMenuAccessibilityService.instance?.execute(action) }
        }
    }

    // ── Favorites ─────────────────────────────────────────────────────────────

    private fun showFavorites() {
        if (favoritesOverlayView != null) return
        val panel = buildFavoritesPanel()
        windowManager.addView(panel, WindowManager.LayoutParams(MATCH_PARENT, MATCH_PARENT, overlayWindowType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT))
        favoritesOverlayView = panel
        panel.alpha = 0f; panel.scaleX = 0.85f; panel.scaleY = 0.85f
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(MENU_SHOW_MS).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun hideFavorites() {
        val panel = favoritesOverlayView ?: return
        panel.animate().alpha(0f).scaleX(0.85f).scaleY(0.85f).setDuration(MENU_HIDE_MS).withEndAction {
            try { windowManager.removeView(panel) } catch (_: Exception) {}; favoritesOverlayView = null
        }.start()
    }

    private fun dismissFavoritesImmediate() {
        favoritesOverlayView?.let { try { windowManager.removeView(it) } catch (_: Exception) {}; favoritesOverlayView = null }
    }

    private fun buildFavoritesPanel(): FrameLayout {
        val overlay = FrameLayout(this)
        val dim = View(this).apply {
            setBackgroundColor(Color.argb(110, 0, 0, 0))
            setOnClickListener { hideFavorites() }
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        }
        val theme = resolveTheme()
        val bg: android.graphics.drawable.Drawable = when (theme.style) {
            MenuStyle.CLASSIC -> roundedRect(dpToPx(22).toFloat(), theme.panelBg)
            MenuStyle.MODERN -> roundedRect(dpToPx(28).toFloat(), theme.panelBg)
            MenuStyle.CYBER -> ChamferDrawable(dpToPx(14).toFloat(), theme.panelBg, theme.accent, dpToPx(1).toFloat() * 1.5f)
        }
        val panel = FrameLayout(this).apply {
            background = bg
            elevation = if (theme.style == MenuStyle.CYBER) 0f else dpToPx(12).toFloat()
            val p = dpToPx(if (theme.style == MenuStyle.MODERN) 14 else 12)
            setPadding(p, p, p, p)
        }
        panel.addView(buildFavoritesGrid(settings.favoriteSlots, theme))
        panel.layoutParams = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER)
            .also { it.setMargins(dpToPx(32), 0, dpToPx(32), 0) }
        overlay.addView(dim)
        overlay.addView(panel)
        return overlay
    }

    private fun buildFavoritesGrid(slots: List<AppShortcut>, theme: MenuTheme): View {
        val cellPx = dpToPx(MENU_ITEM_SIZE_DP)
        val cols = 3
        val rows = 3
        val gapPx = dpToPx(GAP_DP)
        val grid = android.widget.RelativeLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                cellPx * cols + gapPx * (cols - 1),
                cellPx * rows + gapPx * (rows - 1)
            )
        }

        // Nomor slot = posisi di grid, sama dengan halaman pengaturan. Slot tengah = Kembali.
        for (index in 0 until rows * cols) {
            if (index == FAVORITES_CENTER_SLOT) continue
            val shortcut = slots.getOrNull(index) ?: continue
            val tile = buildFavoriteTile(shortcut, cellPx, theme)
            tile.layoutParams = android.widget.RelativeLayout.LayoutParams(cellPx, cellPx).apply {
                leftMargin = (index % cols) * (cellPx + gapPx)
                topMargin = (index / cols) * (cellPx + gapPx)
            }
            grid.addView(tile)
        }

        val backTile = buildFavoritesBackTile(cellPx, theme)
        backTile.layoutParams = android.widget.RelativeLayout.LayoutParams(cellPx, cellPx).apply {
            leftMargin = cellPx + gapPx
            topMargin = cellPx + gapPx
        }
        grid.addView(backTile)
        return grid
    }

    private fun buildFavoritesBackTile(sizePx: Int, theme: MenuTheme): View {
        val style = theme.style
        val iconSize = (sizePx * 0.42f).toInt()
        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_back)
            setColorFilter(theme.accent)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                .also { it.gravity = Gravity.CENTER_HORIZONTAL }
        }
        val label = TextView(this).apply {
            text = getString(R.string.action_back_short)
            textSize = 10f
            setTextColor(theme.textColor)
            gravity = Gravity.CENTER
            maxLines = 1
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
                .also { it.gravity = Gravity.CENTER_HORIZONTAL; it.topMargin = dpToPx(4) }
        }
        val tileBackground: android.graphics.drawable.Drawable = when (style) {
            MenuStyle.CLASSIC -> rippleOver(roundedRect(dpToPx(16).toFloat(), theme.tileBg), roundedRect(dpToPx(16).toFloat(), Color.WHITE), theme.accent)
            MenuStyle.MODERN -> rippleOver(roundedRect(dpToPx(22).toFloat(), theme.tileBg), roundedRect(dpToPx(22).toFloat(), Color.WHITE), theme.accent)
            MenuStyle.CYBER -> rippleOver(ChamferDrawable(dpToPx(8).toFloat(), theme.tileBg, theme.accent, dpToPx(1).toFloat()), ChamferDrawable(dpToPx(8).toFloat(), Color.WHITE), theme.accent)
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = tileBackground
            setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
            addView(icon)
            addView(label)
            setOnClickListener { hideFavorites() }
        }
    }

    private fun buildFavoriteTile(shortcut: AppShortcut, sizePx: Int, theme: MenuTheme): View {
        val iconSize = (sizePx * 0.52f).toInt(); val margin = dpToPx(4)
        val icon = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).also { it.gravity = Gravity.CENTER_HORIZONTAL }
            if (!shortcut.isEmpty) loadShortcutIcon(this, AppShortcut(packageName = shortcut.packageName, customIcon = shortcut.customIcon))
            else { setImageResource(android.R.drawable.ic_menu_add); setColorFilter(Color.argb(120, 255, 255, 255)) }
        }
        val label = TextView(this).apply {
            text = if (!shortcut.isEmpty) shortcut.label ?: shortcut.packageName?.let { getAppLabel(it) } ?: "" else ""
            textSize = if (sizePx > dpToPx(MENU_ITEM_SIZE_DP)) 12f else 10f
            setTextColor(theme.textColor); gravity = Gravity.CENTER; maxLines = 1
            if (theme.style == MenuStyle.CYBER) setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).also { it.gravity = Gravity.CENTER_HORIZONTAL; it.topMargin = dpToPx(4) }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(margin, margin, margin, margin)
            background = when (theme.style) {
                MenuStyle.CLASSIC -> rippleOver(roundedRect(dpToPx(16).toFloat(), theme.tileBg), roundedRect(dpToPx(16).toFloat(), Color.WHITE), theme.accent)
                MenuStyle.MODERN -> rippleOver(roundedRect(dpToPx(22).toFloat(), theme.tileBg), roundedRect(dpToPx(22).toFloat(), Color.WHITE), theme.accent)
                MenuStyle.CYBER -> rippleOver(ChamferDrawable(dpToPx(8).toFloat(), theme.tileBg, theme.accent, dpToPx(1).toFloat()), ChamferDrawable(dpToPx(8).toFloat(), Color.WHITE), theme.accent)
            }
            addView(icon); addView(label)
            setOnClickListener { if (!shortcut.isEmpty) { hideFavorites(); hideMenu(); launchApp(shortcut.packageName) } }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun loadShortcutIcon(imageView: ImageView, shortcut: AppShortcut?) {
        if (shortcut == null) return
        try {
            if (!shortcut.customIcon.isNullOrEmpty()) { val bmp = AppShortcut.decodeBitmap(shortcut.customIcon); if (bmp != null) { imageView.setImageBitmap(bmp); return } }
            shortcut.packageName?.let { imageView.setImageDrawable(packageManager.getApplicationIcon(it)) }
        } catch (_: Exception) { imageView.setImageResource(android.R.drawable.sym_def_app_icon) }
    }

    private fun getAppLabel(packageName: String): String {
        return try { val info = packageManager.getApplicationInfo(packageName, 0); packageManager.getApplicationLabel(info).toString() } catch (_: Exception) { packageName }
    }

    private fun launchApp(packageName: String?) {
        packageName ?: return
        try { val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED }; if (intent != null) startActivity(intent) } catch (_: Exception) {}
    }

    private fun adjustVolume(direction: Int) { (getSystemService(AUDIO_SERVICE) as AudioManager).adjustVolume(direction, AudioManager.FLAG_SHOW_UI) }
    private fun openApp() { startActivity(Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP }) }
    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun toggleHideButton() {
        setButtonHidden(!isButtonHidden)
    }

    private fun setButtonHidden(hidden: Boolean) {
        isButtonHidden = hidden
        settings.buttonHidden = hidden
        if (::floatingView.isInitialized) {
            floatingView.animate().cancel()
            if (hidden) {
                stopIdleAnimation()
                floatingView.animate()
                    .alpha(0f)
                    .setDuration(220)
                    .withEndAction {
                        if (isButtonHidden) floatingView.visibility = View.GONE
                    }
                    .start()
            } else {
                floatingView.visibility = View.VISIBLE
                floatingView.alpha = 0f
                floatingView.animate()
                    .alpha(settings.opacity)
                    .setDuration(220)
                    .withEndAction { if (!isButtonHidden) startIdleAnimation() }
                    .start()
            }
        }
        updateForegroundNotification()
        // Notifikasi diblokir = tidak ada tombol "Show": pulihkan otomatis agar tidak terkunci.
        if (hidden && !canShowNotifications()) {
            gestureHandler.postDelayed({ if (isButtonHidden) setButtonHidden(false) }, 5_000L)
        }
    }

    private fun canShowNotifications() =
        androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()

    private fun updateForegroundNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun toggleFlashlight() {
        try { val cm = getSystemService(android.hardware.camera2.CameraManager::class.java); val cameraId = cm.cameraIdList.firstOrNull() ?: return; isFlashlightOn = !isFlashlightOn; cm.setTorchMode(cameraId, isFlashlightOn) } catch (_: Exception) {}
    }

    private fun openWifiPanel() {
        try { val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) Intent(android.provider.Settings.Panel.ACTION_WIFI) else Intent(android.provider.Settings.ACTION_WIFI_SETTINGS); intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK; startActivity(intent) } catch (_: Exception) {}
    }

    private fun openCellularSettings() {
        try { val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) Intent(android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY) else Intent(android.provider.Settings.ACTION_DATA_ROAMING_SETTINGS); intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK; startActivity(intent) } catch (_: Exception) {}
    }

    private fun openBluetoothPanel() {
        try { val action = if (android.os.Build.VERSION.SDK_INT >= 33) "android.settings.panel.action.BLUETOOTH" else android.provider.Settings.ACTION_BLUETOOTH_SETTINGS; startActivity(Intent(action).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (_: Exception) { try { startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (_: Exception) {} }
    }

    private fun setSilentMode() {
        try { val audio = getSystemService(AUDIO_SERVICE) as AudioManager; val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager; if (nm.isNotificationPolicyAccessGranted) audio.ringerMode = AudioManager.RINGER_MODE_SILENT else startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (_: Exception) {}
    }

    private fun openAirplaneSettings() {
        try { startActivity(Intent(android.provider.Settings.ACTION_AIRPLANE_MODE_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (_: Exception) {}
    }

    private fun setVibrateMode() {
        try { val audio = getSystemService(AUDIO_SERVICE) as AudioManager; audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE; val vibrator = getSystemService(android.os.Vibrator::class.java); if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) vibrator?.vibrate(android.os.VibrationEffect.createOneShot(80, android.os.VibrationEffect.DEFAULT_AMPLITUDE)) else @Suppress("DEPRECATION") vibrator?.vibrate(80) } catch (_: Exception) {}
    }

    // ── Volume Panel ──────────────────────────────────────────────────────────

    private fun showVolumePanel() {
        if (volumePanelView != null) return
        val panel = buildVolumePanelView()
        windowManager.addView(panel, WindowManager.LayoutParams(MATCH_PARENT, MATCH_PARENT, overlayWindowType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT))
        volumePanelView = panel; panel.alpha = 0f; panel.scaleX = 0.9f; panel.scaleY = 0.9f
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun hideVolumePanel() {
        val panel = volumePanelView ?: return
        panel.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(150).withEndAction { try { windowManager.removeView(panel) } catch (_: Exception) {}; volumePanelView = null }.start()
    }

    private fun buildVolumePanelView(): FrameLayout {
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        val overlay = FrameLayout(this)
        val dim = View(this).apply { setBackgroundColor(Color.argb(110, 0, 0, 0)); setOnClickListener { hideVolumePanel() }; layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT) }
        val bg = GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = dpToPx(24).toFloat(); setColor(Color.argb(245, 22, 22, 26)) }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = bg; elevation = dpToPx(12).toFloat()
            val p = dpToPx(20); setPadding(p, p, p, p)
            layoutParams = FrameLayout.LayoutParams(dpToPx(280), WRAP_CONTENT, Gravity.CENTER)
        }
        val title = TextView(this).apply { text = getString(R.string.title_volume_panel); textSize = 16f; setTextColor(Color.WHITE); setTypeface(typeface, android.graphics.Typeface.BOLD); layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).also { it.bottomMargin = dpToPx(16) } }
        panel.addView(title)
        listOf(AudioManager.STREAM_MUSIC to getString(R.string.label_volume_media), AudioManager.STREAM_RING to getString(R.string.label_volume_ring), AudioManager.STREAM_ALARM to getString(R.string.label_volume_alarm), AudioManager.STREAM_NOTIFICATION to getString(R.string.label_volume_notif)).forEach { (stream, label) ->
            val max = audio.getStreamMaxVolume(stream); val current = audio.getStreamVolume(stream)
            panel.addView(TextView(this).apply { text = label; textSize = 12f; setTextColor(Color.argb(200, 255, 255, 255)); layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).also { it.topMargin = dpToPx(8) } })
            panel.addView(android.widget.SeekBar(this).apply {
                this.max = max; progress = current
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) { progressDrawable?.colorFilter = android.graphics.BlendModeColorFilter(Color.WHITE, android.graphics.BlendMode.SRC_IN); thumb?.colorFilter = android.graphics.BlendModeColorFilter(Color.WHITE, android.graphics.BlendMode.SRC_IN) }
                else { @Suppress("DEPRECATION") progressDrawable?.setColorFilter(Color.WHITE, android.graphics.PorterDuff.Mode.SRC_IN); @Suppress("DEPRECATION") thumb?.setColorFilter(Color.WHITE, android.graphics.PorterDuff.Mode.SRC_IN) }
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).also { it.topMargin = dpToPx(4); it.bottomMargin = dpToPx(4) }
                setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: android.widget.SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) audio.setStreamVolume(stream, p, 0) }; override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}; override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {} })
            })
        }
        overlay.addView(dim); overlay.addView(panel)
        return overlay
    }

    // ── System Monitor ────────────────────────────────────────────────────────

    private fun toggleSystemMonitor() {
        val current = systemMonitorOverlay
        if (current?.isShowing() == true) {
            closeSystemMonitor()
        } else {
            showSystemMonitor()
        }
    }

    private fun closeSystemMonitor() {
        systemMonitorOverlay?.dismiss()
        systemMonitorOverlay = null
        settings.systemMonitorEnabled = false
    }

    private fun showSystemMonitor() {
        try {
            val overlay = SystemMonitorOverlay(this, windowManager, settings, onClose = ::closeSystemMonitor)
            overlay.show()
            systemMonitorOverlay = overlay
            settings.systemMonitorEnabled = true
        } catch (error: Exception) {
            systemMonitorOverlay = null
            settings.systemMonitorEnabled = false   // jangan ulangi kegagalan tiap restart
            android.util.Log.e("FloatingButtonService", "Unable to show system monitor", error)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        systemMonitorOverlay?.let { overlay -> gestureHandler.post { overlay.clampToScreen() } }
    }

    // ── System Panel ──────────────────────────────────────────────────────────

    private fun showSystemPanel() {
        if (systemPanelView != null) return
        val panel = buildSystemPanelView()
        windowManager.addView(panel, WindowManager.LayoutParams(MATCH_PARENT, MATCH_PARENT, overlayWindowType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT))
        systemPanelView = panel; panel.alpha = 0f; panel.scaleX = 0.85f; panel.scaleY = 0.85f
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun hideSystemPanel() {
        val panel = systemPanelView ?: return
        panel.animate().alpha(0f).scaleX(0.85f).scaleY(0.85f).setDuration(150).withEndAction { try { windowManager.removeView(panel) } catch (_: Exception) {}; systemPanelView = null }.start()
    }

    private fun buildSystemPanelView(): FrameLayout {
        val overlay = FrameLayout(this)
        val dim = View(this).apply { setBackgroundColor(Color.argb(110, 0, 0, 0)); setOnClickListener { hideSystemPanel() }; layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT) }
        val theme = resolveTheme()
        val bg: android.graphics.drawable.Drawable = when (theme.style) {
            MenuStyle.CLASSIC -> roundedRect(dpToPx(22).toFloat(), theme.panelBg)
            MenuStyle.MODERN -> roundedRect(dpToPx(28).toFloat(), theme.panelBg)
            MenuStyle.CYBER -> ChamferDrawable(dpToPx(14).toFloat(), theme.panelBg, theme.accent, dpToPx(1).toFloat() * 1.5f)
        }
        val cellPx = dpToPx(84); val gapPx = dpToPx(8); val padPx = dpToPx(14); val cols = 3; val totalPx = cellPx * cols + gapPx * (cols - 1)
        val panel = FrameLayout(this).apply { background = bg; elevation = if (theme.style == MenuStyle.CYBER) 0f else dpToPx(12).toFloat(); setPadding(padPx, padPx, padPx, padPx); layoutParams = FrameLayout.LayoutParams(totalPx + padPx * 2, WRAP_CONTENT, Gravity.CENTER) }
        data class SysTile(val iconRes: Int, val label: String, val action: () -> Unit)
        val tiles = listOf(
            SysTile(R.drawable.ic_wifi, getString(R.string.panel_wifi)) { hideSystemPanel(); openWifiPanel() },
            SysTile(R.drawable.ic_cellular, getString(R.string.panel_data)) { hideSystemPanel(); openCellularSettings() },
            SysTile(R.drawable.ic_bluetooth, getString(R.string.panel_bt)) { hideSystemPanel(); openBluetoothPanel() },
            SysTile(R.drawable.ic_airplane, getString(R.string.panel_airplane)) { hideSystemPanel(); openAirplaneSettings() },
            SysTile(R.drawable.ic_silent, getString(R.string.panel_silent)) { hideSystemPanel(); setSilentMode() },
            SysTile(R.drawable.ic_vibrate, getString(R.string.panel_vibrate)) { hideSystemPanel(); setVibrateMode() },
            SysTile(R.drawable.ic_flashlight, getString(R.string.panel_flash)) { toggleFlashlight() },
            SysTile(R.drawable.ic_volume_up, getString(R.string.panel_vol_up)) { hideSystemPanel(); adjustVolume(AudioManager.ADJUST_RAISE) },
            SysTile(R.drawable.ic_volume_down, getString(R.string.panel_vol_down)) { hideSystemPanel(); adjustVolume(AudioManager.ADJUST_LOWER) }
        )
        val grid = android.widget.RelativeLayout(this).apply { layoutParams = LinearLayout.LayoutParams(totalPx, cellPx * 3 + gapPx * 2) }
        tiles.forEachIndexed { idx, tile ->
            val row = idx / cols; val col = idx % cols
            val iconContBg: android.graphics.drawable.Drawable = when (theme.style) {
                MenuStyle.CLASSIC -> roundedRect(dpToPx(12).toFloat(), theme.tileContBg)
                MenuStyle.MODERN -> GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(theme.tileContBg) }
                MenuStyle.CYBER -> ChamferDrawable(dpToPx(5).toFloat(), theme.tileContBg, theme.accent, dpToPx(1).toFloat())
            }
            val tileBg: android.graphics.drawable.Drawable = when (theme.style) {
                MenuStyle.CLASSIC -> rippleOver(roundedRect(dpToPx(18).toFloat(), theme.tileBg), roundedRect(dpToPx(18).toFloat(), Color.WHITE), theme.accent)
                MenuStyle.MODERN -> rippleOver(roundedRect(dpToPx(22).toFloat(), theme.tileBg), roundedRect(dpToPx(22).toFloat(), Color.WHITE), theme.accent)
                MenuStyle.CYBER -> rippleOver(ChamferDrawable(dpToPx(8).toFloat(), theme.tileBg, theme.accent, dpToPx(1).toFloat()), ChamferDrawable(dpToPx(8).toFloat(), Color.WHITE), theme.accent)
            }
            val iconSize = (cellPx * 0.46f).toInt(); val iconPad = (cellPx * 0.13f).toInt()
            val tileView = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = tileBg
                addView(ImageView(this@FloatingButtonService).apply { setImageResource(tile.iconRes); setColorFilter(theme.accent); scaleType = ImageView.ScaleType.CENTER_INSIDE; background = iconContBg; setPadding(iconPad, iconPad, iconPad, iconPad); layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).also { it.gravity = Gravity.CENTER_HORIZONTAL } })
                addView(TextView(this@FloatingButtonService).apply { text = tile.label; textSize = 10f; setTextColor(theme.textColor); if (theme.style == MenuStyle.CYBER) setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD) else setTypeface(typeface, android.graphics.Typeface.BOLD); gravity = Gravity.CENTER; maxLines = 1; layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).also { it.gravity = Gravity.CENTER_HORIZONTAL; it.topMargin = dpToPx(5) } })
                setOnClickListener { animate().scaleX(0.88f).scaleY(0.88f).setDuration(70).withEndAction { animate().scaleX(1f).scaleY(1f).setDuration(100).start() }.start(); tile.action() }
            }
            tileView.layoutParams = android.widget.RelativeLayout.LayoutParams(cellPx - dpToPx(4), cellPx - dpToPx(4)).apply { leftMargin = col * (cellPx + gapPx) + dpToPx(2); topMargin = row * (cellPx + gapPx) + dpToPx(2) }
            grid.addView(tileView)
        }
        panel.addView(grid); overlay.addView(dim); overlay.addView(panel)
        return overlay
    }

    // ── Notification ──────────────────────────────────────────────────────────

    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingButtonService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val visibilityAction = if (isButtonHidden) ACTION_SHOW_BUTTON else ACTION_HIDE_BUTTON
        val visibilityLabel = if (isButtonHidden) R.string.notification_show_button else R.string.notification_hide_button
        val visibilityIntent = PendingIntent.getService(
            this, 2,
            Intent(this, FloatingButtonService::class.java).apply { action = visibilityAction },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(R.drawable.ic_floating_button)
            .setContentIntent(openIntent)
            .addAction(0, getString(visibilityLabel), visibilityIntent)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .setOngoing(true).build()
    }

    companion object {
        var isRunning = false
            private set

        const val ACTION_STOP = "arfoxcode.joaohouto.assistivemenutool.STOP"
        const val ACTION_HIDE_BUTTON = "arfoxcode.joaohouto.assistivemenutool.HIDE_BUTTON"
        const val ACTION_SHOW_BUTTON = "arfoxcode.joaohouto.assistivemenutool.SHOW_BUTTON"
        const val ACTION_RESTART = "arfoxcode.joaohouto.assistivemenutool.RESTART"

        fun notifyAccessibilityDisconnected() {}

        private const val NOTIFICATION_ID       = 1001
        private const val CHANNEL_ID            = "assistive_menu_tool"
        const val MENU_ITEM_SIZE_DP             = 86
        const val GAP_DP                        = 8
        private const val DRAG_THRESHOLD        = 8
        private const val SNAP_DURATION_MS      = 260L
        private const val MENU_SHOW_MS          = 200L
        private const val MENU_HIDE_MS          = 150L
        private const val SCREENSHOT_HIDE_MS    = 150L
        private const val SCREENSHOT_CAPTURE_MS = 100L
        private const val SCREENSHOT_RESTORE_MS = 600L
        private const val LONG_PRESS_MS         = 500L
        private const val DOUBLE_TAP_MS         = 280L
        private val SINGLE_TAP_TOKEN            = Any()
        private const val RESTART_DELAY_MS      = 1_000L
        private const val RESTART_REQUEST_CODE  = 9001
    }
}
