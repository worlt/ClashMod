package com.github.kr328.clash.design

import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.github.kr328.clash.design.databinding.DesignMainBinding
import com.github.kr328.clash.design.util.resolveThemedColor
import kotlin.math.roundToInt

internal class HomeScene(private val views: DesignMainBinding) {
    private val resources = views.root.resources
    private val density = resources.displayMetrics.density
    private val dark = ColorUtils.calculateLuminance(views.root.context.resolveThemedColor(
        com.google.android.material.R.attr.colorSurface)) < 0.5
    private fun px(dp: Float) = (density * dp).roundToInt()
    private var connected: Boolean? = null

    private var measuredHeight = 0
    private var measuredWidth = 0

    init {
        views.root.addOnLayoutChangeListener { root, _, _, _, _, _, _, _, _ ->
            val system = ViewCompat.getRootWindowInsets(root)?.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val height = root.rootView.height - (system?.top ?: 0) - (system?.bottom ?: 0)
            val usable = (height / density).roundToInt()
            val width = resources.configuration.screenWidthDp
            if (usable > 0 && (measuredHeight != usable || measuredWidth != width)) {
                measuredHeight = usable
                measuredWidth = width
                resize(usable, width)
            }
        }
        resize(resources.configuration.screenHeightDp, resources.configuration.screenWidthDp)
        val ink = if (dark) Color.WHITE else 0xff211e50.toInt()
        listOf(views.status, views.uptime, views.connectHint).forEach { it.setTextColor(ink) }
        views.uptime.setOnChronometerTickListener { clock ->
            val seconds = (android.os.SystemClock.elapsedRealtime() - clock.base).coerceAtLeast(0) / 1000
            clock.text = String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        }
    }

    private fun resize(heightDp: Int, widthDp: Int) {
        val dashboardParams = views.dashboard.layoutParams as LinearLayout.LayoutParams
        dashboardParams.width = if (widthDp >= 600) px(minOf(widthDp - 40, 760).toFloat()) else ViewGroup.LayoutParams.MATCH_PARENT
        dashboardParams.gravity = Gravity.CENTER_HORIZONTAL
        views.dashboard.layoutParams = dashboardParams
        val narrow = widthDp <= 370
        val shortLandscape = widthDp > heightDp && heightDp <= 500
        val small = heightDp <= 755
        val compact = heightDp <= 805
        val card = when {
            shortLandscape -> 162f
            small -> 177f
            compact -> 183f
            else -> (heightDp * 0.24f).coerceIn(188f, 218f)
        }
        val power = when {
            shortLandscape -> 50f
            small -> 56f
            compact -> 60f
            else -> (heightDp * 0.088f).coerceIn(66f, 82f)
        }
        val horizontal = px(if (narrow) 11f else 18f)
        val top = px(when { shortLandscape || small -> 4f; compact -> 6f; else -> 11f })
        views.heroContent.apply {
            minimumHeight = px(card)
            setPadding(horizontal, top, horizontal, px(if (compact) 7f else 10f))
        }
        views.power.apply {
            val size = px(power + 12f)
            layoutParams = layoutParams.apply { width = size; height = size }
            val pad = px(6f + power * 0.27f)
            setPadding(pad, pad, pad, pad)
        }
        views.trafficChart.layoutParams = views.trafficChart.layoutParams.apply {
            height = px(if (compact) 45f else (heightDp * 0.07f).coerceIn(44f, 70f))
        }
        val speedTextSize = if (narrow) 19f else 21f
        views.speedUp.textSize = speedTextSize
        views.speedDown.textSize = speedTextSize
        for (view in listOf(views.hero, views.trafficCard, views.summaryCard, views.sites.root)) {
            (view.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin = px(when {
                small -> 8f; compact -> 10f; else -> 12f
            })
        }
        for (row in listOf(views.profileSummary, views.proxySummary)) {
            row.getChildAt(0).minimumHeight = px(if (compact) 52f else 57f)
        }
        val bottom = when { small -> 9f; compact -> 11f; else -> 15f }
        views.summaryCard.setPadding(0, px(2f), 0, px(bottom))
        views.dashboard.requestLayout()
    }

    fun setConnected(running: Boolean) {
        if (connected == running) return
        connected = running
        views.power.isActivated = running
        val dot = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setSize(px(7f), px(7f))
            setColor(if (running) 0xff0d9c77.toInt() else 0xff84859c.toInt())
        }
        views.status.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null)
        val base = when {
            !dark && running -> 0xffe6e3ff.toInt()
            !dark -> 0xffeeeef4.toInt()
            running -> 0xff393569.toInt()
            else -> 0xff343448.toInt()
        }
        (views.hero.background.mutate() as GradientDrawable).setColor(base)
        views.hills.alpha = when { dark -> 0.66f; running -> 1f; else -> 0.75f }
        val matrix = ColorMatrix().apply {
            if (!running) setSaturation(if (dark) 0.20f else 0.14f)
            if (dark) {
                val factor = if (running) 0.75f else 0.63f
                postConcat(ColorMatrix().apply { setScale(factor, factor, factor, 1f) })
            }
        }
        views.hills.colorFilter = ColorMatrixColorFilter(matrix)
    }
}
