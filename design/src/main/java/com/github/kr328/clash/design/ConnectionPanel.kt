package com.github.kr328.clash.design

import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.TextView
import com.github.kr328.clash.core.model.ConnectionList
import com.github.kr328.clash.design.dialog.CmodSheet
import com.github.kr328.clash.design.dialog.option
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.dialog.sheetList
import com.github.kr328.clash.design.util.resolveThemedColor

internal class ConnectionPanel(private val button: TextView, openLogs: () -> Unit) {
    private val context = button.context
    private val list = context.sheetList()
    private val summary = TextView(context).apply {
        textSize = 14f
        setTextColor(context.resolveThemedColor(R.attr.cmodMuted))
    }
    private var sheet: CmodSheet? = null
    val showing get() = sheet?.isShowing == true

    init {
        button.setOnClickListener {
            if (sheet != null) return@setOnClickListener
            summary.setText(R.string.loading)
            val body = context.sheetList()
            body.addView(summary, MATCH_PARENT, WRAP_CONTENT)
            body.addView(list, MATCH_PARENT, WRAP_CONTENT)
            val dialog = CmodSheet(context, context.getText(R.string.cmod_connections), body.scrollable())
            body.option(context.getText(R.string.cmod_logs)) {
                dialog.dismiss()
                openLogs()
            }
            dialog.setOnDismissListener {
                list.removeAllViews()
                body.removeAllViews()
                sheet = null
            }
            sheet = dialog
            dialog.show()
        }
    }

    fun clear() {
        list.removeAllViews()
        sheet?.dismiss()
        button.setText(R.string.cmod_connections)
    }

    fun render(data: ConnectionList?, requestedDetails: Boolean) {
        val title = if (data == null) context.getText(R.string.cmod_connections)
            else context.getString(R.string.cmod_connection_count, data.count)
        if (button.text != title) button.text = title
        if (!showing || !requestedDetails) return
        val rows = data?.rows.orEmpty()
        val message = when {
            data == null -> context.getText(R.string.cmod_connections_unavailable)
            data.count == 0 -> context.getText(R.string.cmod_no_connections)
            data.count > rows.size -> context.getString(R.string.cmod_connections_subset, data.count, rows.size)
            else -> button.text
        }
        if (summary.text != message) summary.text = message
        while (list.childCount > rows.size) list.removeViewAt(list.childCount - 1)
        rows.forEachIndexed { index, row ->
            val label = list.getChildAt(index) as? TextView ?: TextView(context).apply {
                val inset = (10 * resources.displayMetrics.density).toInt()
                setPaddingRelative(0, inset, 0, inset)
                textSize = 15f
                setTextColor(context.resolveThemedColor(androidx.appcompat.R.attr.colorControlNormal))
                list.addView(this, MATCH_PARENT, WRAP_CONTENT)
            }
            val app = row.app.ifBlank { context.getString(R.string.cmod_unknown_app) }
            val host = row.host.ifBlank { context.getString(R.string.cmod_no_domain) }
            val route = if (row.route == "DIRECT") context.getString(R.string.cmod_direct) else row.route.ifBlank { "—" }
            val line = "$app · $host\n$route"
            if (label.text != line) label.text = line
        }
    }
}
