package com.github.kr328.clash.design

import android.content.Context
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import com.github.kr328.clash.design.dialog.CmodSheet
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.model.DarkMode
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.design.util.resolveThemedColor

internal val themes = listOf(R.string.cmod_auto, R.string.cmod_light, R.string.cmod_dark)

internal fun Context.appearanceSheet(store: UiStore, changed: () -> Unit) {
    lateinit var sheet: CmodSheet
    val page = appearancePage(store, {
        // The sheet owns views inflated with the old theme. Close it before the
        // host replaces page designs and applies the new theme.
        sheet.dismiss()
        changed()
    }) { label, section -> sheet.panel.openSection(label, section) }
    sheet = CmodSheet(this, getText(R.string.cmod_appearance), page)
    sheet.show()
}
internal fun Context.appearancePage(
    store: UiStore,
    changed: () -> Unit,
    openSection: (CharSequence, android.view.View) -> Unit,
): android.view.View {
    val dp = resources.displayMetrics.density
    val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val choices = LinearLayout(this).apply {
        setBackgroundResource(R.drawable.cmod_track)
        val inset = (4 * dp).toInt()
        setPadding(inset, inset, inset, inset)
    }
    DarkMode.entries.forEach { value ->
        choices.addView(TextView(this).apply {
            isFocusable = true
            gravity = android.view.Gravity.CENTER
            minHeight = (36 * dp).toInt()
            setText(themes[value.ordinal])
            isSelected = value == store.darkMode
            paint.isFakeBoldText = isSelected
            setBackgroundResource(if (isSelected) R.drawable.cmod_segment else 0)
            setTextColor(context.resolveThemedColor(if (isSelected)
                com.google.android.material.R.attr.colorPrimary else R.attr.cmodMuted))
            setOnClickListener {
                if (store.darkMode != value) {
                    store.darkMode = value
                    changed()
                }
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
    }
    content.addView(choices)
    content.addView(TextView(this).apply {
        setText(R.string.cmod_layout)
        textSize = 15f
        minHeight = (54 * dp).toInt()
        gravity = android.view.Gravity.CENTER_VERTICAL
        setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.cmod_home, 0, R.drawable.cmod_next, 0)
        compoundDrawablesRelative[0]?.mutate()?.setTint(context.resolveThemedColor(com.google.android.material.R.attr.colorPrimary))
        compoundDrawablePadding = (12 * dp).toInt()
        setOnClickListener { openSection(getText(R.string.cmod_layout), customizeHome(store)) }
    }, -1, -2)
    content.addView(TextView(this).apply {
        setText(R.string.cmod_layout_hint)
        textSize = 14f
        setTextColor(context.resolveThemedColor(R.attr.cmodMuted))
        setBackgroundResource(R.drawable.cmod_field)
        val inset = (14 * dp).toInt()
        setPadding(inset, inset, inset, inset)
        setLineSpacing(0f, 1.7f)
    }, LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = (10 * dp).toInt()
        bottomMargin = (12 * dp).toInt()
    })
    return content.scrollable()
}

private fun Context.customizeHome(store: UiStore): android.view.View {
    val dp = resources.displayMetrics.density
    val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    content.addView(TextView(this).apply {
        setText(R.string.cmod_layout_hint)
        setTextColor(context.resolveThemedColor(R.attr.cmodMuted))
        setBackgroundResource(R.drawable.cmod_field)
        val inset = (14 * dp).toInt()
        setPadding(inset, inset, inset, inset)
        setLineSpacing(0f, 1.55f)
    }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (12 * dp).toInt() })
    val rows = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.cmod_card)
        val inset = (8 * dp).toInt()
        setPadding(inset, inset / 2, inset, inset / 2)
    }
    content.addView(rows, -1, -2)
    content.addView(TextView(this).apply {
        setText(R.string.cmod_layout_note)
        setTextColor(context.resolveThemedColor(R.attr.cmodMuted))
        setPadding((4 * dp).toInt(), (12 * dp).toInt(), (4 * dp).toInt(), (8 * dp).toInt())
        setLineSpacing(0f, 1.45f)
    })
    val order = store.cards().toMutableList()
    fun render() {
        rows.removeAllViews()
        order.forEachIndexed { index, key ->
            val row = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
            val label = if (key == "summary") TextView(this).apply { setText(R.string.cmod_active) }
            else SwitchCompat(this).apply {
                minHeight = (54 * dp).toInt()
                val traffic = key == "traffic"
                setText(if (traffic) R.string.cmod_stats else R.string.cmod_sites)
                isChecked = if (traffic) store.showHomeTraffic else store.showHomeSites
                setOnCheckedChangeListener { _, checked ->
                    if (traffic) store.showHomeTraffic = checked else store.showHomeSites = checked
                }
            }
            label.textSize = 15f
            row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
            if (index > 0) row.addView(android.widget.ImageButton(this@customizeHome).apply {
                setImageResource(R.drawable.cmod_up)
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                scaleType = android.widget.ImageView.ScaleType.CENTER
                contentDescription = "${context.getString(R.string.cmod_raise)} ${label.text}"
                setOnClickListener {
                    java.util.Collections.swap(order, index, index - 1)
                    store.homeOrder = order.joinToString(",")
                    render()
                }
            }, (48 * dp).toInt(), (48 * dp).toInt())
            rows.addView(row, -1, -2)
            if (index < order.lastIndex) rows.addView(android.view.View(this).apply {
                setBackgroundColor(context.resolveThemedColor(R.attr.cmodLine))
            }, LinearLayout.LayoutParams(-1, maxOf(1, (resources.displayMetrics.density).toInt())))
        }
    }
    render()
    return content.scrollable()
}
