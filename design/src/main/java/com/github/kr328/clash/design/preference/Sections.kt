package com.github.kr328.clash.design.preference

import android.view.ViewGroup
import android.widget.TextView
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.dialog.SectionHost
import com.github.kr328.clash.design.dialog.option
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.dialog.sheetList
import com.github.kr328.clash.design.util.resolveThemedColor

// Reuse the original bound controls so dependencies and pending edits survive reopening a section.
internal fun PreferenceScreen.section(title: Int) {
    section = groups.getOrPut(title) { context.sheetList() }
}

internal fun PreferenceScreen.note(label: Int) {
    val inset = (14 * context.resources.displayMetrics.density).toInt()
    root.addView(TextView(context).apply {
        setText(label)
        setTextColor(context.resolveThemedColor(R.attr.cmodMuted))
        setBackgroundResource(R.drawable.cmod_field)
        setPadding(inset, inset, inset, inset)
        setLineSpacing(0f, 1.3f)
    }, android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = inset / 2; bottomMargin = inset / 2 })
}

internal fun PreferenceScreen.sectionMenu(vararg titles: Int, reset: () -> Unit) {
    val menu = context.sheetList()
    titles.forEach { title ->
        val page = groups.getValue(title).scrollable()
        menu.option(context.getText(title)) {
            (context as SectionHost).openSection(context.getText(title), page)
        }
    }
    menu.option(context.getText(R.string.reset_override_settings), click = reset)
    root.addView(menu, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}
