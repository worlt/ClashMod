package com.github.kr328.clash.design.view

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.github.kr328.clash.design.util.resolveThemedColor
import androidx.annotation.AttrRes
import androidx.annotation.StyleRes
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.databinding.ComponentActionLabelBinding
import com.github.kr328.clash.design.util.layoutInflater

class ActionLabel @JvmOverloads constructor(
    context: Context,
    attributeSet: AttributeSet? = null,
    @AttrRes defStyleAttr: Int = 0,
    @StyleRes defStyleRes: Int = 0
) : FrameLayout(context, attributeSet, defStyleAttr, defStyleRes) {
    private val binding = ComponentActionLabelBinding
        .inflate(context.layoutInflater, this, true)

    var icon: Drawable?
        get() = binding.iconView.background
        set(value) {
            binding.iconView.background = value
        }

    var text: CharSequence?
        get() = binding.textView.text
        set(value) {
            binding.textView.text = value
        }

    var subtext: CharSequence?
        get() = binding.subtextView.text
        set(value) {
            binding.subtextView.text = value
            binding.subtextView.visibility = if (value == null) View.GONE else View.VISIBLE
        }

    override fun setOnClickListener(l: OnClickListener?) {
        binding.root.setOnClickListener(l)
    }

    var tail: CharSequence?
        get() = binding.tailView.text
        set(value) {
            binding.tailView.text = value
            binding.tailView.visibility = if (value.isNullOrEmpty()) View.GONE else View.VISIBLE
        }

    fun setTailColor(color: Int) = binding.tailView.setTextColor(color)

    private fun styleRow(type: Int) = with(binding) {
        fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
        val brand = type == 2
        val summary = type == 3
        val option = type == 4
        val chip = summary || option
        root.minimumHeight = dp(when (type) { 2 -> 66; 3 -> if (resources.configuration.screenHeightDp <= 805) 52 else 57; 4 -> 75; 5 -> 54; else -> 48 })
        root.setPaddingRelative(0, dp(if (summary) 3 else 6), 0, dp(if (summary) 3 else 6))
        nextView.visibility = View.VISIBLE
        subtextView.textSize = if (summary) 15f else 13f
        textView.textSize = when (type) { 2 -> 18f; 3 -> 12f; 4 -> 16f; else -> 15f }
        val muted = context.resolveThemedColor(R.attr.cmodMuted)
        val ink = context.resolveThemedColor(androidx.appcompat.R.attr.colorControlNormal)
        textView.setTextColor(if (summary) muted else ink)
        subtextView.setTextColor(if (summary) ink else muted)
        if (brand || option) textView.setTypeface(null, android.graphics.Typeface.BOLD)
        if (summary || brand) {
            (subtextView.layoutParams as LinearLayout.LayoutParams).topMargin = dp(1)
            subtextView.maxLines = if (brand) 3 else 1
            if (brand) textView.maxLines = 2
            subtextView.ellipsize = android.text.TextUtils.TruncateAt.END
            tailView.textSize = if (brand) 13f else 12f
        }
        if (summary) {
            subtextView.setTypeface(null, android.graphics.Typeface.BOLD)
            tailView.maxWidth = dp(98)
        }
        (iconView.layoutParams as LinearLayout.LayoutParams).apply {
            width = dp(when (type) { 2 -> 48; 3 -> 35; 4 -> 42; else -> 20 })
            height = width
            marginStart = if (summary) resources.getDimensionPixelSize(R.dimen.cmod_summary_inset) else dp(if (option || type == 5) 0 else 15)
            marginEnd = dp(if (!summary) 12 else if (resources.configuration.screenWidthDp <= 370) 6 else 10)
        }
        val symbol = icon?.mutate() ?: return@with
        if (!brand) symbol.setTint(context.resolveThemedColor(com.google.android.material.R.attr.colorPrimary))
        if (brand || chip) {
            val base = if (brand) R.drawable.cmod_logo else R.drawable.cmod_chip
            iconView.background = android.graphics.drawable.LayerDrawable(arrayOf(
                requireNotNull(context.getDrawable(base)), symbol
            )).apply {
                val inset = dp(if (brand) 0 else if (summary) 7 else 10)
                setLayerInset(1, inset, inset, inset, inset)
            }
        }
    }

    init {
        context.theme.obtainStyledAttributes(
            attributeSet,
            R.styleable.ActionLabel,
            defStyleAttr,
            defStyleRes
        ).apply {
            try {
                icon = getDrawable(R.styleable.ActionLabel_icon)
                text = getString(R.styleable.ActionLabel_text)
                subtext = getString(R.styleable.ActionLabel_subtext)
                val type = getInt(R.styleable.ActionLabel_cmodRowType, 0)
                if (type != 0) styleRow(type)
            } finally {
                recycle()
            }
        }
    }
}
