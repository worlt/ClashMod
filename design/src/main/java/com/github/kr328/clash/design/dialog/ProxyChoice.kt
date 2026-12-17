package com.github.kr328.clash.design.dialog

import android.content.Context
import android.view.View
import android.graphics.Canvas
import android.graphics.Paint
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.kr328.clash.core.model.ProxyGroup
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.resolveThemedColor

fun Context.proxyChoice(group: ProxyGroup, choose: (String) -> Unit): CmodSheet {
    val list = RecyclerView(this)
    val sheet = CmodSheet(this, getText(R.string.cmod_choose_proxy), list)
    list.layoutManager = LinearLayoutManager(this)
    val divider = Paint().apply { color = resolveThemedColor(R.attr.cmodLine) }
    list.addItemDecoration(object : RecyclerView.ItemDecoration() {
        override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
            for (index in 0 until parent.childCount) {
                val y = parent.getChildAt(index).top.toFloat()
                if (y > 0) canvas.drawLine(0f, y, parent.width.toFloat(), y, divider)
            }
        }
    })
    list.adapter = object : RecyclerView.Adapter<NodeRow>() {
        override fun getItemCount() = group.proxies.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            NodeRow(layoutInflater.inflate(R.layout.cmod_proxy_choice, parent, false))

        override fun onBindViewHolder(holder: NodeRow, position: Int) {
            val proxy = group.proxies[position]
            val selected = group.now == proxy.name
            holder.itemView.isSelected = selected
            holder.name.text = proxy.name
            holder.check.visibility = if (selected) View.VISIBLE else View.GONE
            holder.delay.text = if (proxy.delay in 1..Short.MAX_VALUE) getString(R.string.cmod_delay, proxy.delay) else ""
            holder.delay.setTextColor(resolveThemedColor(if (proxy.delay > 180) R.attr.cmodWarn else R.attr.cmodGood))
            holder.itemView.setOnClickListener {
                sheet.dismiss()
                choose(proxy.name)
            }
        }
    }
    return sheet
}

private class NodeRow(view: View) : RecyclerView.ViewHolder(view) {
    val name: TextView = view.findViewById(R.id.node_name)
    val delay: TextView = view.findViewById(R.id.node_delay)
    val check: View = view.findViewById(R.id.node_check)
}
