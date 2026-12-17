package com.github.kr328.clash.design.adapter

import android.annotation.SuppressLint
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.component.ProxyView
import com.github.kr328.clash.design.component.ProxyViewConfig
import com.github.kr328.clash.design.component.ProxyViewState
import com.github.kr328.clash.design.store.ProxyBookmarks

class ProxyAdapter(
    private val config: ProxyViewConfig,
    private val bookmarks: ProxyBookmarks,
    private val toggle: (String) -> Unit,
    private val clicked: (String) -> Unit,
) : RecyclerView.Adapter<ProxyAdapter.Holder>() {
    class Holder(root: FrameLayout, val view: ProxyView, val star: TextView) : RecyclerView.ViewHolder(root)

    var selectable = false
    var source: List<ProxyViewState>? = null
    private var states = emptyList<ProxyViewState>()
    private var search = ""
    private var scope = 0

    @SuppressLint("NotifyDataSetChanged")
    fun filter(query: String = search, tab: Int = scope) {
        search = query
        scope = tab
        val matches = source.orEmpty().filter { state ->
            val p = state.proxy
            (query.isEmpty() || p.name.contains(query, true) || p.type.contains(query, true) ||
                p.title.contains(query, true) || p.subtitle.contains(query, true)) &&
                when (tab) {
                    1 -> bookmarks.starred(p.name)
                    2 -> bookmarks.rank(p.name) >= 0
                    else -> true
                }
        }
        states = if (tab == 2 && config.sort == ProxySort.Default) {
            matches.sortedBy { bookmarks.rank(it.proxy.name) }
        } else matches
        notifyDataSetChanged()
    }

    fun selectedIndex() = states.indexOfFirst { it.isCurrent }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val context = parent.context
        val root = FrameLayout(context)
        val view = ProxyView(context, config)
        val star = TextView(context).apply {
            gravity = Gravity.CENTER
            textSize = 20f
            isFocusable = true
            setBackgroundResource(config.clickableBackground)
        }
        val size = (44 * context.resources.displayMetrics.density).toInt()
        root.addView(view, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        root.addView(star, FrameLayout.LayoutParams(size, size, Gravity.TOP or Gravity.END).apply {
            topMargin = (8 * context.resources.displayMetrics.density).toInt()
            rightMargin = (5 * context.resources.displayMetrics.density).toInt()
        })
        return Holder(root, view, star)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val current = states[position]
        val name = current.proxy.name
        current.update(true)
        holder.view.apply {
            state = current
            contentDescription = listOf(name, current.subtitle, current.delayText).joinToString(", ")
            setOnClickListener { clicked(name) }
            isFocusable = selectable
            isClickable = selectable
            isSelected = current.isCurrent
            requestLayout()
            invalidate()
        }
        holder.star.apply {
            val dense = config.proxyLine == 3
            val dp = resources.displayMetrics.density
            textSize = if (dense) 16f else 20f
            layoutParams = (layoutParams as FrameLayout.LayoutParams).apply {
                width = ((if (dense) 36 else 44) * dp).toInt()
                height = width
                topMargin = (6 * dp).toInt()
            }
            val favorite = bookmarks.starred(name)
            text = if (favorite) "★" else "☆"
            setTextColor(if (favorite) config.accent else config.muted)
            val label = if (favorite) R.string.cmod_unfavorite else R.string.cmod_favorite
            contentDescription = "${context.getString(label)} $name"
            setOnClickListener { toggle(name) }
        }
    }

    override fun getItemCount() = states.size
}
