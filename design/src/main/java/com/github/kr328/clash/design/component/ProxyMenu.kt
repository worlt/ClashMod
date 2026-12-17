package com.github.kr328.clash.design.component

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.children
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.design.ProxyDesign.Request
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.dialog.CmodSheet
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.dialog.sheetList
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.design.util.resolveThemedColor
import kotlinx.coroutines.channels.Channel

internal class ProxyMenu(
    private val context: Context,
    private val mode: TunnelState.Mode?,
    private val store: UiStore,
    private val requests: Channel<Request>,
    private val updateLayout: () -> Unit,
) {
    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).toInt()

    fun show() {
        val body = context.sheetList()
        val sheet = CmodSheet(context, context.getText(R.string.cmod_proxy_layout), body.scrollable())
        body.segment(R.string.layout, listOf(R.string.single, R.string.doubles, R.string.cmod_three_columns),
            store.proxyLine - 1) {
            store.proxyLine = it + 1
            updateLayout()
        }
        body.segment(R.string.sort, listOf(R.string.default_, R.string.name, R.string.delay), store.proxySort.ordinal) {
            store.proxySort = ProxySort.entries[it]
            requests.trySend(Request.ReloadAll)
        }
        val modes = listOf(null, TunnelState.Mode.Rule, TunnelState.Mode.Global, TunnelState.Mode.Direct)
        body.segment(R.string.cmod_proxy_mode, listOf(R.string.dont_modify, R.string.cmod_rule,
            R.string.cmod_global, R.string.cmod_direct), modes.indexOf(mode)) {
            sheet.dismiss()
            requests.trySend(Request.PatchMode(modes[it]))
        }
        body.addView(SwitchCompat(context).apply {
            setText(R.string.cmod_proxy_hide)
            minHeight = dp(56)
            switchPadding = dp(8)
            isChecked = store.proxyExcludeNotSelectable
            setOnCheckedChangeListener { _, checked ->
                store.proxyExcludeNotSelectable = checked
                sheet.dismiss()
                requests.trySend(Request.ReLaunch)
            }
        })
        body.addView(TextView(context).apply {
            setText(R.string.cmod_proxy_note)
            setTextColor(context.resolveThemedColor(R.attr.cmodMuted))
            setBackgroundResource(R.drawable.cmod_field)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setLineSpacing(dp(4).toFloat(), 1f)
        })
        sheet.show()
    }

    private fun LinearLayout.segment(title: Int, labels: List<Int>, selected: Int, choose: (Int) -> Unit) {
        addView(TextView(context).apply {
            setText(title)
            setTextColor(context.resolveThemedColor(R.attr.cmodMuted))
            gravity = Gravity.CENTER_VERTICAL
            minHeight = dp(if (resources.configuration.screenHeightDp < 600) 32 else 40)
        })
        val strip = LinearLayout(context).apply {
            setBackgroundResource(R.drawable.cmod_track)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            isBaselineAligned = false
        }
        fun mark(index: Int) {
            strip.children.forEachIndexed { i, child ->
                val label = child as TextView
                label.isSelected = i == index
                label.paint.isFakeBoldText = label.isSelected
                label.setBackgroundResource(if (label.isSelected) R.drawable.cmod_segment else 0)
                label.setTextColor(context.resolveThemedColor(if (label.isSelected)
                    com.google.android.material.R.attr.colorPrimary else R.attr.cmodMuted))
            }
        }
        labels.forEachIndexed { index, id ->
            strip.addView(TextView(context).apply {
                setText(id)
                gravity = Gravity.CENTER
                minHeight = dp(48)
                isFocusable = true
                setOnClickListener {
                    if (!isSelected) {
                        mark(index)
                        choose(index)
                    }
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        }
        mark(selected)
        addView(strip)
    }
}
