package com.github.kr328.clash.design.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import com.github.kr328.clash.design.util.resolveThemedColor
import com.google.android.material.R

class TrafficChart(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val up = FloatArray(60)
    private val down = FloatArray(60)
    private var size = 0
    private val line = Path()
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 1.8f * resources.displayMetrics.density
        strokeJoin = Paint.Join.ROUND
        style = Paint.Style.STROKE
    }
    private val accent = context.resolveThemedColor(R.attr.colorPrimary)
    val downloadColor = if (androidx.core.graphics.ColorUtils.calculateLuminance(
        context.resolveThemedColor(R.attr.colorSurface)) > 0.5) 0xff00816a.toInt() else 0xff62dac1.toInt()

    private val area = Paint(Paint.ANTI_ALIAS_FLAG)
    private var upFill: Shader? = null
    private var downFill: Shader? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (h == 0) return
        fun gradient(color: Int) = LinearGradient(0f, 0f, 0f, h.toFloat(),
            ColorUtils.setAlphaComponent(color, 51), ColorUtils.setAlphaComponent(color, 3), Shader.TileMode.CLAMP)
        upFill = gradient(accent)
        downFill = gradient(downloadColor)
    }

    fun clear() {
        size = 0
        invalidate()
    }

    fun add(upload: Long, download: Long) {
        if (size == up.size) {
            up.copyInto(up, 0, 1)
            down.copyInto(down, 0, 1)
            size--
        }
        up[size] = upload.toFloat()
        down[size++] = download.toFloat()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (size < 2) return
        var peak = 1f
        for (i in 0 until size) peak = maxOf(peak, up[i], down[i])
        fun plot(values: FloatArray, color: Int) {
            line.reset()
            for (i in 0 until size) {
                val x = width * i.toFloat() / (size - 1)
                val y = (height - 2 * brush.strokeWidth) * (1 - values[i] / peak) + brush.strokeWidth
                if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
            }
            brush.color = color
            canvas.drawPath(line, brush)
            line.lineTo(width.toFloat(), height.toFloat())
            line.lineTo(0f, height.toFloat())
            line.close()
            area.shader = if (values === up) upFill else downFill
            canvas.drawPath(line, area)
        }
        plot(down, downloadColor)
        plot(up, accent)
    }
}
