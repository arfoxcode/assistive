package arfoxcode.joaohouto.assistivemenutool

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/** Panel kecerahan dan batas waktu layar, mengikuti gaya menu utama. */
class DisplayPanels(
    private val context: Context,
    private val windowManager: WindowManager,
    private val control: DisplayControl,
    private val theme: () -> FloatingButtonService.MenuTheme
) {
    private var current: View? = null

    fun showBrightness() = show(R.string.action_brightness) { t ->
        val value = text(t, "${control.brightnessPercent()}%", 32f).apply { gravity = Gravity.CENTER }
        addView(value, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(SeekBar(context).apply {
            max = 100
            progress = control.brightnessPercent()
            progressTintList = ColorStateList.valueOf(t.accent)
            thumbTintList = ColorStateList.valueOf(t.accent)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, p: Int, fromUser: Boolean) {
                    value.text = "$p%"
                    if (fromUser) control.setBrightnessPercent(p)
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    fun showTimeout() = show(R.string.action_screen_timeout) { t ->
        val selected = control.timeoutMs()
        val grid = GridLayout(context).apply { columnCount = 3 }
        listOf(15, 30, 60, 120, 180, 300, 600, 900, 1800).forEach { seconds ->
            val label = if (seconds < 60) "$seconds dtk" else "${seconds / 60} mnt"
            val tile = text(t, label, 13f).apply {
                gravity = Gravity.CENTER
                background = tileBackground(t, seconds * 1000 == selected)
                isClickable = true
                setOnClickListener { control.setTimeoutMs(seconds * 1000); dismiss() }
            }
            grid.addView(tile, GridLayout.LayoutParams().apply {
                width = dp(80); height = dp(56)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            })
        }
        addView(grid)
    }

    fun dismiss() {
        current?.let { try { windowManager.removeView(it) } catch (_: Exception) {} }
        current = null
    }

    private fun show(titleRes: Int, content: LinearLayout.(FloatingButtonService.MenuTheme) -> Unit) {
        dismiss()
        if (!control.canWrite()) { control.requestPermission(); return }
        val t = theme()
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBackground(t)
            elevation = if (t.style == MenuStyle.CYBER) 0f else dp(12).toFloat()
            isClickable = true   // sentuhan di panel tidak menutup overlay
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addView(text(t, context.getString(titleRes), 16f).apply { setPadding(dp(4), 0, 0, dp(10)) })
            content(t)
        }
        val overlay = FrameLayout(context).apply {
            setBackgroundColor(Color.argb(110, 0, 0, 0))
            setOnClickListener { dismiss() }
            addView(panel, FrameLayout.LayoutParams(dp(292), WRAP_CONTENT, Gravity.CENTER))
        }
        windowManager.addView(overlay, WindowManager.LayoutParams(
            MATCH_PARENT, MATCH_PARENT, overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT))
        current = overlay
        panel.alpha = 0f; panel.scaleX = 0.85f; panel.scaleY = 0.85f
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).start()
    }

    private fun panelBackground(t: FloatingButtonService.MenuTheme): Drawable = when (t.style) {
        MenuStyle.CLASSIC -> roundedRect(dp(22).toFloat(), t.panelBg)
        MenuStyle.MODERN -> roundedRect(dp(28).toFloat(), t.panelBg)
        MenuStyle.CYBER -> ChamferDrawable(dp(14).toFloat(), t.panelBg, t.accent, dp(1) * 1.5f)
    }

    private fun tileBackground(t: FloatingButtonService.MenuTheme, selected: Boolean): Drawable {
        val fill = if (selected) t.tileContBg else t.tileBg
        fun shape(color: Int): Drawable = when (t.style) {
            MenuStyle.CLASSIC -> roundedRect(dp(18).toFloat(), color)
            MenuStyle.MODERN -> roundedRect(dp(22).toFloat(), color)
            MenuStyle.CYBER -> ChamferDrawable(dp(8).toFloat(), color, t.accent, dp(if (selected) 2 else 1).toFloat())
        }
        val base = shape(fill)
        if (selected && base is android.graphics.drawable.GradientDrawable) base.setStroke(dp(2), t.accent)
        return rippleOver(base, shape(Color.WHITE), t.accent)
    }

    private fun text(t: FloatingButtonService.MenuTheme, value: String, size: Float) = TextView(context).apply {
        text = value
        textSize = size
        setTextColor(t.textColor)
        setTypeface(if (t.style == MenuStyle.CYBER) Typeface.MONOSPACE else Typeface.DEFAULT, Typeface.BOLD)
    }

    private fun dp(v: Int): Int = (v * context.resources.displayMetrics.density).toInt()
}
