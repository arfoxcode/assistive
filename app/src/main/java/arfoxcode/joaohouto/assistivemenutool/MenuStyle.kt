package arfoxcode.joaohouto.assistivemenutool

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable

/** Gaya menu popup. Namanya sama dengan tema System Monitor. */
enum class MenuStyle(val id: String) {
    CLASSIC("classic"),
    CYBER("cyber"),
    MODERN("modern");

    companion object {
        fun fromId(id: String?): MenuStyle = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

/** Warna aksen bawaan tiap gaya (ARGB). Dipakai jika pengguna belum memilih aksen. */
fun defaultMenuAccent(style: MenuStyle, isDark: Boolean): Int = when (style) {
    MenuStyle.CLASSIC -> if (isDark) 0xFFEFEFEF.toInt() else 0xFF222222.toInt()
    MenuStyle.CYBER -> 0xFF00F5C8.toInt()
    MenuStyle.MODERN -> if (isDark) 0xFF8CC8FF.toInt() else 0xFF2F6FDE.toInt()
}

/**
 * Persegi dengan dua sudut dipotong miring (kiri-atas dan kanan-bawah).
 * Dibuat dari satu [Path] yang dihitung ulang hanya saat ukuran berubah.
 */
class ChamferDrawable(
    private val cutPx: Float,
    private val fillColor: Int,
    private val strokeColor: Int = 0,
    private val strokePx: Float = 0f
) : Drawable() {

    private val path = Path()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = fillColor
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = strokeColor
        strokeWidth = strokePx
        strokeJoin = Paint.Join.MITER
    }

    override fun onBoundsChange(bounds: Rect) {
        val inset = strokePx / 2f
        val rect = RectF(bounds).apply { inset(inset, inset) }
        val cut = cutPx.coerceAtMost(minOf(rect.width(), rect.height()) / 2f)
        path.reset()
        path.moveTo(rect.left + cut, rect.top)
        path.lineTo(rect.right, rect.top)
        path.lineTo(rect.right, rect.bottom - cut)
        path.lineTo(rect.right - cut, rect.bottom)
        path.lineTo(rect.left, rect.bottom)
        path.lineTo(rect.left, rect.top + cut)
        path.close()
    }

    override fun draw(canvas: Canvas) {
        canvas.drawPath(path, fillPaint)
        if (strokePx > 0f && strokeColor != 0) canvas.drawPath(path, strokePaint)
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        strokePaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        strokePaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** Efek tekan: riak berwarna [rippleColor] yang dipotong mengikuti [mask]. */
fun rippleOver(content: Drawable?, mask: Drawable, rippleColor: Int): Drawable =
    RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)

fun roundedRect(radiusPx: Float, color: Int): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    cornerRadius = radiusPx
    setColor(color)
}
