package com.github.kr328.clash.design.component

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import com.github.kr328.clash.common.compat.getDrawableCompat
import android.text.TextPaint
import android.text.TextUtils

class ProxyView(
    context: Context,
    config: ProxyViewConfig,
) : View(context) {

    init {
        background = context.getDrawableCompat(config.clickableBackground)
    }

    var state: ProxyViewState? = null
    constructor(context: Context) : this(context, ProxyViewConfig(context, 2))
    private val stacked: Boolean
        get() = state?.config?.proxyLine == 3 && (resources.configuration.screenWidthDp <= 370 ||
            resources.configuration.fontScale > 1.1f)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val state = state ?: return super.onMeasure(widthMeasureSpec, heightMeasureSpec)

        val width = when (MeasureSpec.getMode(widthMeasureSpec)) {
            MeasureSpec.UNSPECIFIED ->
                resources.displayMetrics.widthPixels
            MeasureSpec.AT_MOST, MeasureSpec.EXACTLY ->
                MeasureSpec.getSize(widthMeasureSpec)
            else ->
                throw IllegalArgumentException("invalid measure spec")
        }

        val textHeight = state.config.textSize * 1.3f
        val exceptHeight = (state.config.layoutPadding * 2 + state.config.contentPadding * 2 +
            textHeight * (if (stacked) 3 else 2) + state.config.textMargin).toInt()

        val height = when (MeasureSpec.getMode(heightMeasureSpec)) {
            MeasureSpec.UNSPECIFIED ->
                exceptHeight
            MeasureSpec.AT_MOST, MeasureSpec.EXACTLY ->
                exceptHeight.coerceAtMost(MeasureSpec.getSize(heightMeasureSpec))
            else ->
                throw IllegalArgumentException("invalid measure spec")
        }

        setMeasuredDimension(width, height)
    }

    override fun draw(canvas: Canvas) {
        val state = state ?: return super.draw(canvas)

        if (state.update(false))
            postInvalidate()

        val width = width.toFloat()
        val height = height.toFloat()

        val paint = state.paint

        paint.reset()

        paint.color = state.background
        paint.style = Paint.Style.FILL

        val gap = state.config.layoutPadding
        val radius = state.config.cardRadius
        paint.isAntiAlias = true
        canvas.drawRoundRect(gap, gap, width - gap, height - gap, radius, radius, paint)
        if (state.isCurrent) {
            paint.color = state.config.accent
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f * resources.displayMetrics.density
            canvas.drawRoundRect(gap, gap, width - gap, height - gap, radius, radius, paint)
        }
        super.draw(canvas)
    }

    private val check = context.getDrawableCompat(com.github.kr328.clash.design.R.drawable.cmod_check)?.mutate()
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val state = state ?: return
        val config = state.config
        val dp = resources.displayMetrics.density
        val left = config.layoutPadding + (if (config.proxyLine == 3) 6 else 12) * dp
        val right = width - left
        val paint = textPaint
        paint.textSize = config.textSize + (if (config.proxyLine == 2 && resources.configuration.screenWidthDp > 370) 2 else 1) * dp
        paint.isFakeBoldText = true
        paint.color = state.controls
        // Keep the full favorite-button footprint clear of long node names.
        val titleWidth = width - left - (if (config.proxyLine == 3) 42 else 49) * dp
        val title = TextUtils.ellipsize(state.title, paint, titleWidth.coerceAtLeast(0f), TextUtils.TruncateAt.MIDDLE)
        canvas.drawText(title.toString(), left, height * (if (stacked) 0.25f else 0.33f) - (paint.descent() + paint.ascent()) / 2, paint)
        paint.textSize = config.textSize
        paint.isFakeBoldText = false
        val middle = height * (if (stacked) 0.54f else 0.72f)
        val y = middle - (paint.descent() + paint.ascent()) / 2
        val available = (right - left).coerceAtLeast(0f)
        val delay = TextUtils.ellipsize(state.delayText, paint, available, TextUtils.TruncateAt.END).toString()
        val delayWidth = paint.measureText(delay)
        val reserved = if (stacked) 0f else delayWidth
        val showCheck = state.isCurrent && available - reserved > paint.measureText(state.subtitle) + 22 * dp
        val inset = if (showCheck) 19 * dp else 0f
        if (showCheck) {
            val top = (middle - 8.5f * dp).toInt()
            check?.apply {
                setTint(config.accent)
                setBounds(left.toInt(), top, (left + 17 * dp).toInt(), top + (17 * dp).toInt())
                draw(canvas)
            }
        }
        val subtitle = TextUtils.ellipsize(state.subtitle, paint, (available - inset - reserved - 3 * dp).coerceAtLeast(0f), TextUtils.TruncateAt.END)
        paint.color = config.muted
        canvas.drawText(subtitle.toString(), left + inset, y, paint)
        paint.color = if (state.proxy.delay > 180) config.warn else config.good
        canvas.drawText(delay, right - delayWidth, if (stacked) y + height * 0.24f else y, paint)
    }
}
