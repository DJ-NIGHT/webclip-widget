package com.webclip.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * مستطيل الاختيار فوق الـWebView.
 * في وضع التمرير لا يلمس الأحداث (فتصل للصفحة). في وضع التعديل:
 * السحب من الداخل يحرّك المستطيل، والسحب من إحدى الزوايا يغيّر حجمه،
 * واللمس خارجه يمرّر للصفحة.
 */
class SelectionOverlay @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    val rect = RectF()

    var editing = false
        set(value) {
            field = value
            invalidate()
        }

    private val dimPaint = Paint().apply { color = 0x99000000.toInt() }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2196F3.toInt()
        style = Paint.Style.STROKE
        strokeWidth = context.dp(2).toFloat()
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2196F3.toInt() }

    private val handleR = context.dp(11).toFloat()
    private val hitR = context.dp(32).toFloat()
    private val minSize = context.dp(60).toFloat()

    private enum class Mode { NONE, MOVE, RESIZE }

    private var mode = Mode.NONE
    private var corner = -1
    private var lastX = 0f
    private var lastY = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (rect.isEmpty && w > 0 && h > 0) {
            rect.set(w * 0.1f, h * 0.3f, w * 0.9f, h * 0.6f)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, rect.top, dimPaint)
        canvas.drawRect(0f, rect.bottom, w, h, dimPaint)
        canvas.drawRect(0f, rect.top, rect.left, rect.bottom, dimPaint)
        canvas.drawRect(rect.right, rect.top, w, rect.bottom, dimPaint)
        canvas.drawRect(rect, borderPaint)
        if (editing) {
            for (i in 0..3) {
                val (cx, cy) = cornerPoint(i)
                canvas.drawCircle(cx, cy, handleR, handlePaint)
            }
        }
    }

    private fun cornerPoint(i: Int): Pair<Float, Float> = when (i) {
        0 -> Pair(rect.left, rect.top)
        1 -> Pair(rect.right, rect.top)
        2 -> Pair(rect.right, rect.bottom)
        else -> Pair(rect.left, rect.bottom)
    }

    private fun hitCorner(x: Float, y: Float): Int {
        var best = -1
        var bestD = hitR
        for (i in 0..3) {
            val (cx, cy) = cornerPoint(i)
            val d = Math.hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
            if (d <= bestD) {
                bestD = d
                best = i
            }
        }
        return best
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!editing) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                corner = hitCorner(e.x, e.y)
                mode = when {
                    corner >= 0 -> Mode.RESIZE
                    rect.contains(e.x, e.y) -> Mode.MOVE
                    else -> Mode.NONE
                }
                lastX = e.x
                lastY = e.y
                return mode != Mode.NONE
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.x - lastX
                val dy = e.y - lastY
                lastX = e.x
                lastY = e.y
                val w = width.toFloat()
                val h = height.toFloat()
                when (mode) {
                    Mode.MOVE -> {
                        val nl = (rect.left + dx).coerceIn(0f, w - rect.width())
                        val nt = (rect.top + dy).coerceIn(0f, h - rect.height())
                        rect.offsetTo(nl, nt)
                    }
                    Mode.RESIZE -> {
                        if (corner == 0 || corner == 3) {
                            rect.left = (rect.left + dx).coerceIn(0f, rect.right - minSize)
                        } else {
                            rect.right = (rect.right + dx).coerceIn(rect.left + minSize, w)
                        }
                        if (corner == 0 || corner == 1) {
                            rect.top = (rect.top + dy).coerceIn(0f, rect.bottom - minSize)
                        } else {
                            rect.bottom = (rect.bottom + dy).coerceIn(rect.top + minSize, h)
                        }
                    }
                    Mode.NONE -> {}
                }
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> mode = Mode.NONE
        }
        return true
    }
}
