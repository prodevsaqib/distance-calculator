package com.saqib.distancetracker

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator

/** The circle around the distance. It turns while a trip is being tracked. */
class RingView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val stroke = 14 * resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        color = context.getColor(R.color.track)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    private var turn = 0f
    private val spin = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 4000
        interpolator = LinearInterpolator()
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            turn = it.animatedValue as Float
            invalidate()
        }
    }

    var active = false
        set(value) {
            if (field == value) return
            field = value
            update()
        }

    private fun update() {
        if (active && isAttachedToWindow) spin.start() else spin.cancel()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        update()
    }

    override fun onDetachedFromWindow() {
        spin.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        val start = context.getColor(R.color.accent_start)
        val end = context.getColor(R.color.accent_end)
        arc.shader = SweepGradient(w / 2f, h / 2f, intArrayOf(start, end, start), null)
    }

    override fun onDraw(canvas: Canvas) {
        val inset = stroke
        val right = width - inset
        val bottom = height - inset
        canvas.drawArc(inset, inset, right, bottom, 0f, 360f, false, track)
        canvas.save()
        canvas.rotate(turn - 90, width / 2f, height / 2f)
        canvas.drawArc(inset, inset, right, bottom, 0f, if (active) 270f else 360f, false, arc)
        canvas.restore()
    }
}
