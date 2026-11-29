package com.liam.lgremote

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max

/**
 * One finger: move the pointer. Tap: select. Two-finger tap: Back. Two-finger drag: scroll.
 */
class TouchpadView(ctx: Context) : View(ctx) {

    var sensitivity = 1.6f

    private var lastX = 0f
    private var lastY = 0f
    private var downTime = 0L
    private var maxPointers = 1
    private var moved = 0f
    private var remX = 0f
    private var remY = 0f
    private var scrollAcc = 0f
    private var sign = 1
    private var unit = 5
    private val scrollStep = 28f

    private val paint = Paint().apply {
        color = Color.parseColor("#7A7A7A")
        textSize = 15f * resources.displayMetrics.density
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }

    init {
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#1E1E1E"))
            cornerRadius = 10f * resources.displayMetrics.density
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val lines = listOf("drag = move pointer", "tap = select", "2 finger tap = back", "2 finger drag = scroll")
        val lh = paint.textSize * 1.6f
        val top = height / 2f - lh * (lines.size - 1) / 2f
        lines.forEachIndexed { i, line ->
            canvas.drawText(line, width / 2f, top + i * lh + paint.textSize / 3f, paint)
        }
    }

    private fun cx(e: MotionEvent, skip: Int = -1): Float {
        var sum = 0f
        var n = 0
        for (i in 0 until e.pointerCount) if (i != skip) {
            sum += e.getX(i)
            n++
        }
        return if (n > 0) sum / n else 0f
    }

    private fun cy(e: MotionEvent, skip: Int = -1): Float {
        var sum = 0f
        var n = 0
        for (i in 0 until e.pointerCount) if (i != skip) {
            sum += e.getY(i)
            n++
        }
        return if (n > 0) sum / n else 0f
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = e.x
                lastY = e.y
                downTime = e.eventTime
                maxPointers = 1
                moved = 0f
                remX = 0f
                remY = 0f
                scrollAcc = 0f
                sign = if (Prefs.bool(context, "invScroll", false)) -1 else 1
                unit = Prefs.int(context, "scrollUnit", 5)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                maxPointers = max(maxPointers, e.pointerCount)
                lastX = cx(e)
                lastY = cy(e)
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val skip = e.actionIndex
                lastX = cx(e, skip)
                lastY = cy(e, skip)
            }
            MotionEvent.ACTION_MOVE -> {
                val x = cx(e)
                val y = cy(e)
                val dx = x - lastX
                val dy = y - lastY
                lastX = x
                lastY = y
                moved += abs(dx) + abs(dy)
                if (e.pointerCount >= 2) {
                    scrollAcc += dy
                    val steps = (scrollAcc / scrollStep).toInt()
                    if (steps != 0) {
                        TvClient.scroll(0, steps * unit * sign)
                        scrollAcc -= steps * scrollStep
                    }
                } else {
                    val fx = dx * sensitivity + remX
                    val fy = dy * sensitivity + remY
                    val ix = fx.toInt()
                    val iy = fy.toInt()
                    remX = fx - ix
                    remY = fy - iy
                    if (ix != 0 || iy != 0) TvClient.move(ix, iy)
                }
            }
            MotionEvent.ACTION_UP -> {
                if (e.eventTime - downTime < 250 && moved < 20f) {
                    if (maxPointers >= 2) TvClient.button("BACK") else TvClient.click()
                }
            }
        }
        return true
    }
}

/** A thin strip on the right of the touchpad: drag up and down to scroll. */
class ScrollStrip(ctx: Context) : View(ctx) {

    private var lastY = 0f
    private var acc = 0f
    private var sign = 1
    private var unit = 5
    private val step = 22f

    private val paint = Paint().apply {
        color = Color.parseColor("#7A7A7A")
        textSize = 12f * resources.displayMetrics.density
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }

    init {
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#1E1E1E"))
            cornerRadius = 10f * resources.displayMetrics.density
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.rotate(90f, width / 2f, height / 2f)
        canvas.drawText("scroll", width / 2f, height / 2f + paint.textSize / 3f, paint)
        canvas.restore()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastY = e.y
                acc = 0f
                sign = if (Prefs.bool(context, "invScroll", false)) -1 else 1
                unit = Prefs.int(context, "scrollUnit", 5)
            }
            MotionEvent.ACTION_MOVE -> {
                acc += e.y - lastY
                lastY = e.y
                val steps = (acc / step).toInt()
                if (steps != 0) {
                    TvClient.scroll(0, steps * unit * sign)
                    acc -= steps * step
                }
            }
        }
        return true
    }
}
