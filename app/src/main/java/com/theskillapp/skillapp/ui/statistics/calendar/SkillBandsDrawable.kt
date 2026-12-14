package com.theskillapp.skillapp.ui.statistics.calendar

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

internal class SkillBandsDrawable(
    private val colors: List<Int>,
    private val inset: Float,
    private val height: Float?,
    private val radius: Float,
    private val gap: Float,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    private val band = RectF()
    private var drawableAlpha = 255

    override fun draw(canvas: Canvas) {
        if (colors.isEmpty()) return
        val left = bounds.left + inset
        val right = bounds.right - inset
        val bottom = bounds.bottom - inset
        val top = if (height == null) bounds.top + inset else (bottom - height).coerceAtLeast(bounds.top + inset)
        if (right <= left || top >= bottom) return

        band.set(left, top, right, bottom)
        clip.rewind()
        clip.addRoundRect(band, radius, radius, Path.Direction.CW)
        val checkpoint = canvas.save()
        canvas.clipPath(clip)
        val width = (right - left) / colors.size
        val separator = gap.coerceAtMost(width / 4)
        colors.forEachIndexed { index, color ->
            val start = left + index * width
            val end = start + width
            paint.color = color
            paint.alpha = paint.alpha * drawableAlpha / 255
            canvas.drawRect(start, top, if (index == colors.lastIndex) right else end - separator, bottom, paint)
        }
        canvas.restoreToCount(checkpoint)
    }

    override fun setAlpha(alpha: Int) {
        drawableAlpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }
    @Deprecated("Drawable opacity")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
