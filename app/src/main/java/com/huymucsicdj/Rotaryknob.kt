package com.huymusicdj

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

class RotaryKnob @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
    }

    var value: Float = 0.5f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    var label: String = "KNOB"
        set(v) { field = v; invalidate() }

    var displayValue: String = ""
        set(v) { field = v; invalidate() }

    var onValueChanged: ((Float) -> Unit)? = null

    private var lastAngle = 0f

    init {
        paint.style = Paint.Style.FILL
        isClickable = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f - 15f
        val r = minOf(width, height - 30) * 0.32f

        paint.color = Color.parseColor("#333333")
        paint.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, r, paint)

        paint.color = Color.parseColor("#FF3D00")
        val sweep = 270f * value
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        canvas.drawArc(rect, 135f, sweep, true, paint)

        paint.color = Color.parseColor("#1A1A1A")
        canvas.drawCircle(cx, cy, r * 0.72f, paint)

        val angleDeg = 135f + sweep
        val rad = Math.toRadians(angleDeg.toDouble())
        val x2 = cx + (r * 0.6 * Math.cos(rad)).toFloat()
        val y2 = cy + (r * 0.6 * Math.sin(rad)).toFloat()
        paint.color = Color.WHITE
        paint.strokeWidth = 6f
        paint.style = Paint.Style.STROKE
        canvas.drawLine(cx, cy, x2, y2, paint)

        textPaint.color = Color.parseColor("#AAAAAA")
        textPaint.textSize = 26f
        canvas.drawText(label, cx, cy + r + 40f, textPaint)

        textPaint.color = Color.WHITE
        textPaint.textSize = 24f
        canvas.drawText(displayValue, cx, cy + 8f, textPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                lastAngle = angleOf(event.x, event.y)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val cur = angleOf(event.x, event.y)
                var diff = cur - lastAngle
                if (diff > Math.PI) diff -= (2 * Math.PI).toFloat()
                if (diff < -Math.PI) diff += (2 * Math.PI).toFloat()
                value = (value + diff / (Math.PI.toFloat() * 1.5f)).coerceIn(0f, 1f)
                onValueChanged?.invoke(value)
                lastAngle = cur
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun angleOf(x: Float, y: Float): Float {
        val cy = height / 2f - 15f
        return Math.atan2(
            (y - cy).toDouble(),
            (x - width / 2f).toDouble()
        ).toFloat()
    }
}
