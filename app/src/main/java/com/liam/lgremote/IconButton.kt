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
import kotlin.math.cos
import kotlin.math.sin

/** A button that draws a simple glyph (power, play, volume...) so it looks the same on every phone. */
class IconButton(ctx: Context, private val kind: Int, bg: Int) : View(ctx) {

    companion object {
        const val POWER = 0
        const val PLAY = 1
        const val PAUSE = 2
        const val STOP = 3
        const val REW = 4
        const val FF = 5
        const val VOL_UP = 6
        const val VOL_DOWN = 7
        const val MUTE = 8
        const val SETTINGS = 9
        const val ANTENNA = 10
        const val HEADPHONES = 11
        const val KEYBOARD = 12
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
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

    /** Speaker shape; the symbol (+, - or x) is drawn to its right. */
    private fun speaker(c: Canvas, cx: Float, cy: Float, s: Float, symbol: Int) {
        val x = cx - s * 0.1f
        path.reset()
        path.moveTo(x - 1.4f * s, cy - 0.5f * s)
        path.lineTo(x - 0.6f * s, cy - 0.5f * s)
        path.lineTo(x + 0.3f * s, cy - 1.1f * s)
        path.lineTo(x + 0.3f * s, cy + 1.1f * s)
        path.lineTo(x - 0.6f * s, cy + 0.5f * s)
        path.lineTo(x - 1.4f * s, cy + 0.5f * s)
        path.close()
        c.drawPath(path, fill)
        stroke.strokeWidth = s * 0.28f
        val sx = x + 1.25f * s
        val a = s * 0.45f
        if (symbol != 2) c.drawLine(sx - a, cy, sx + a, cy, stroke)
        if (symbol == 0) c.drawLine(sx, cy - a, sx, cy + a, stroke)
        if (symbol == 2) {
            c.drawLine(sx - a, cy - a, sx + a, cy + a, stroke)
            c.drawLine(sx - a, cy + a, sx + a, cy - a, stroke)
        }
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
            VOL_UP -> speaker(canvas, cx, cy, s, 0)
            VOL_DOWN -> speaker(canvas, cx, cy, s, 1)
            MUTE -> speaker(canvas, cx, cy, s, 2)
            SETTINGS -> {
                stroke.strokeWidth = s * 0.34f
                canvas.drawCircle(cx, cy, s * 0.7f, stroke)
                stroke.strokeWidth = s * 0.42f
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0)
                    val c0 = cos(ang).toFloat()
                    val s0 = sin(ang).toFloat()
                    canvas.drawLine(cx + c0 * s * 1.0f, cy + s0 * s * 1.0f, cx + c0 * s * 1.35f, cy + s0 * s * 1.35f, stroke)
                }
            }
            HEADPHONES -> {
                stroke.strokeWidth = s * 0.3f
                oval.set(cx - s * 1.2f, cy - s * 1.3f, cx + s * 1.2f, cy + s * 1.1f)
                canvas.drawArc(oval, 180f, 180f, false, stroke)
                canvas.drawRoundRect(cx - s * 1.5f, cy - s * 0.1f, cx - s * 0.85f, cy + s * 0.95f, s * 0.2f, s * 0.2f, fill)
                canvas.drawRoundRect(cx + s * 0.85f, cy - s * 0.1f, cx + s * 1.5f, cy + s * 0.95f, s * 0.2f, s * 0.2f, fill)
            }
            KEYBOARD -> {
                stroke.strokeWidth = s * 0.24f
                oval.set(cx - s * 1.5f, cy - s * 0.95f, cx + s * 1.5f, cy + s * 0.95f)
                canvas.drawRoundRect(oval, s * 0.25f, s * 0.25f, stroke)
                for (i in -1..1) for (j in -1..0) {
                    canvas.drawCircle(cx + i * s * 0.75f, cy + j * s * 0.5f, s * 0.12f, fill)
                }
                canvas.drawLine(cx - s * 0.7f, cy + s * 0.5f, cx + s * 0.7f, cy + s * 0.5f, stroke)
            }
            ANTENNA -> {
                stroke.strokeWidth = s * 0.24f
                oval.set(cx - s * 1.4f, cy - s * 0.35f, cx + s * 1.4f, cy + s * 1.2f)
                canvas.drawRoundRect(oval, s * 0.25f, s * 0.25f, stroke)
                canvas.drawLine(cx, cy - s * 0.35f, cx - s * 0.9f, cy - s * 1.35f, stroke)
                canvas.drawLine(cx, cy - s * 0.35f, cx + s * 0.9f, cy - s * 1.35f, stroke)
            }
        }
    }
}
