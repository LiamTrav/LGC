package com.liam.lgremote

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View

/** A button that draws a simple glyph (power, play, pause...) so it looks the same on every phone. */
class IconButton(ctx: Context, private val kind: Int, bg: Int) : View(ctx) {

    companion object {
        const val POWER = 0
        const val PLAY = 1
        const val PAUSE = 2
        const val STOP = 3
        const val REW = 4
        const val FF = 5
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()
    private val oval = RectF()

    init {
        val shape = GradientDrawable().apply {
            setColor(bg)
            cornerRadius = 10f * resources.displayMetrics.density
        }
        background = RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), shape, null)
        isClickable = true
    }

    private fun tri(c: Canvas, x: Float, cy: Float, s: Float, right: Boolean) {
        path.reset()
        path.moveTo(x, cy - s)
        path.lineTo(x, cy + s)
        path.lineTo(if (right) x + s * 1.5f else x - s * 1.5f, cy)
        path.close()
        c.drawPath(path, fill)
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val s = minOf(width, height) * 0.22f
        when (kind) {
            PLAY -> tri(canvas, cx - s * 0.6f, cy, s, true)
            PAUSE -> {
                canvas.drawRect(cx - s * 0.9f, cy - s, cx - s * 0.25f, cy + s, fill)
                canvas.drawRect(cx + s * 0.25f, cy - s, cx + s * 0.9f, cy + s, fill)
            }
            STOP -> canvas.drawRect(cx - s, cy - s, cx + s, cy + s, fill)
            REW -> {
                tri(canvas, cx, cy, s, false)
                tri(canvas, cx + s * 1.5f, cy, s, false)
            }
            FF -> {
                tri(canvas, cx - s * 1.5f, cy, s, true)
                tri(canvas, cx, cy, s, true)
            }
            POWER -> {
                stroke.strokeWidth = s * 0.35f
                oval.set(cx - s * 1.1f, cy - s * 1.1f, cx + s * 1.1f, cy + s * 1.1f)
                canvas.drawArc(oval, -60f, 300f, false, stroke)
                canvas.drawLine(cx, cy - s * 1.3f, cx, cy, stroke)
            }
        }
    }
}
