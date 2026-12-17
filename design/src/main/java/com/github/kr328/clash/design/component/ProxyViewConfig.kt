package com.github.kr328.clash.design.component

import android.content.Context
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.util.getPixels
import com.github.kr328.clash.design.util.resolveThemedColor
import com.github.kr328.clash.design.util.resolveThemedResourceId

class ProxyViewConfig(val context: Context, var proxyLine: Int) {
    var sort = ProxySort.Default
    private val colorSurface = context.resolveThemedColor(com.google.android.material.R.attr.colorSurface)

    val clickableBackground =
        context.resolveThemedResourceId(android.R.attr.selectableItemBackground)

    val accent = context.resolveThemedColor(com.google.android.material.R.attr.colorPrimary)
    val selectedControl = context.resolveThemedColor(com.google.android.material.R.attr.colorOnSurface)
    val selectedBackground = context.resolveThemedColor(R.attr.cmodChip)
    val muted = context.resolveThemedColor(R.attr.cmodMuted)
    val good = context.resolveThemedColor(R.attr.cmodGood)
    val warn = context.resolveThemedColor(R.attr.cmodWarn)

    val unselectedControl = context.resolveThemedColor(com.google.android.material.R.attr.colorOnSurface)
    val unselectedBackground: Int
        get() = colorSurface

    val layoutPadding = context.getPixels(R.dimen.proxy_layout_padding).toFloat()
    val contentPadding
        get() = if (proxyLine != 3) context.getPixels(R.dimen.proxy_content_padding).toFloat() else context.getPixels(R.dimen.proxy_content_padding_grid3).toFloat()
    val textMargin
        get() = if (proxyLine != 3) context.getPixels(R.dimen.proxy_text_margin).toFloat() else context.getPixels(R.dimen.proxy_text_margin_grid3).toFloat()
    val textSize
        get() = if (proxyLine != 3) context.getPixels(R.dimen.proxy_text_size).toFloat() else context.getPixels(R.dimen.proxy_text_size_grid3).toFloat()

    val cardRadius = 17 * context.resources.displayMetrics.density
}
