package com.liam.lgremote

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

/** Round D-pad with OK in the middle. Arrow keys repeat while held. */
class DpadView(ctx: Context) : View(ctx) {

    var onKey: ((String) -> Unit)? = null

    private val ui = Handler(Looper.getMainLooper())
    private val names = arrayOf("UP", "DOWN", "LEFT", "RIGHT", "ENTER")
    private var pressed = -1
    private var repeating: String? = null
    private var cx = 0f
    private var cy = 0f
    private var r = 0f

    private val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3A3A3A") }
    private val okP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#5A5A5A") }
    private val whiteP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val hiP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FFFFFF }
    private val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val path = Path()

    private val again = object : Runnable {
        override fun run() {
            repeating?.let { onKey?.invoke(it) }
            ui.postDelayed(this, 110)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        cx = w / 2f
        cy = h / 2f
        r = minOf(w, h) / 2f - 2f
    }

    override fun onDetachedFromWindow() {
        ui.removeCallbacks(again)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawCircle(cx, cy, r, bodyP)
        val okR = r * 0.36f
        val d = r * 0.68f
        val s = r * 0.12f
        val centres = arrayOf(
            floatArrayOf(cx, cy - d), floatArrayOf(cx, cy + d),
            floatArrayOf(cx - d, cy), floatArrayOf(cx + d, cy)
        )
        if (pressed in 0..3) canvas.drawCircle(centres[pressed][0], centres[pressed][1], okR * 0.85f, hiP)
        for (i in 0..3) arrow(canvas, centres[i][0], centres[i][1], s, i)
        canvas.drawCircle(cx, cy, okR, okP)
        if (pressed == 4) canvas.drawCircle(cx, cy, okR, hiP)
        textP.textSize = okR * 0.75f
        canvas.drawText("OK", cx, cy - (textP.descent() + textP.ascent()) / 2f, textP)
    }

    private fun arrow(c: Canvas, x: Float, y: Float, s: Float, dir: Int) {
        path.reset()
        when (dir) {
            0 -> {
                path.moveTo(x, y - s)
                path.lineTo(x - s * 1.2f, y + s * 0.8f)
                path.lineTo(x + s * 1.2f, y + s * 0.8f)
            }
            1 -> {
                path.moveTo(x, y + s)
                path.lineTo(x - s * 1.2f, y - s * 0.8f)
                path.lineTo(x + s * 1.2f, y - s * 0.8f)
            }
            2 -> {
                path.moveTo(x - s, y)
                path.lineTo(x + s * 0.8f, y - s * 1.2f)
                path.lineTo(x + s * 0.8f, y + s * 1.2f)
            }
            else -> {
                path.moveTo(x + s, y)
                path.lineTo(x - s * 0.8f, y - s * 1.2f)
                path.lineTo(x - s * 0.8f, y + s * 1.2f)
            }
        }
        path.close()
        c.drawPath(path, whiteP)
    }

    private fun hit(x: Float, y: Float): Int {
        val dx = x - cx
        val dy = y - cy
        val dist = hypot(dx, dy)
        if (dist > r) return -1
        if (dist < r * 0.36f * 1.15f) return 4
        return if (abs(dx) > abs(dy)) (if (dx > 0) 3 else 2) else (if (dy > 0) 1 else 0)
    }

    private fun release() {
        ui.removeCallbacks(again)
        repeating = null
        pressed = -1
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val k = hit(e.x, e.y)
                if (k >= 0) {
                    pressed = k
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onKey?.invoke(names[k])
                    if (k < 4) {
                        repeating = names[k]
                        ui.postDelayed(again, 400)
                    }
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> release()
        }
        return true
    }
}
