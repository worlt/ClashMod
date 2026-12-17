package com.github.kr328.clash.design.adapter

import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.github.kr328.clash.core.model.Proxy
import com.github.kr328.clash.design.component.ProxyPageFactory
import com.github.kr328.clash.design.component.ProxyViewConfig
import com.github.kr328.clash.design.component.ProxyViewState
import com.github.kr328.clash.design.model.ProxyPageState
import com.github.kr328.clash.design.model.ProxyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ProxyPageAdapter(
    private val config: ProxyViewConfig,
    val adapters: List<ProxyAdapter>,
) : RecyclerView.Adapter<ProxyPageFactory.Holder>() {
    private val factory = ProxyPageFactory(config)
    private var parent: RecyclerView? = null

    val states = List(adapters.size) { ProxyPageState() }

    suspend fun updateAdapter(
        position: Int,
        proxies: List<Proxy>,
        selectable: Boolean,
        parent: ProxyState,
        links: Map<String, ProxyState>
    ) {
        val states = withContext(Dispatchers.Default) {
            proxies.map {
                val link = if (it.isGroup) links[it.name] else null

                ProxyViewState(config, it, parent, link)
            }
        }

        withContext(Dispatchers.Main) {
            adapters[position].apply {
                this.selectable = selectable
                source = states
                filter()
            }

            requestRedrawVisible()
        }
    }

    fun locate(position: Int) {
        val index = adapters[position].selectedIndex()
        if (index < 0) return
        val page = parent?.findViewHolderForAdapterPosition(position) as? ProxyPageFactory.Holder ?: return
        page.recyclerView.scrollToPosition(index)
    }

    fun requestRedrawVisible() {
        val pages = parent ?: return
        for (page in 0 until pages.childCount) {
            val list = factory.fromRoot(pages.getChildAt(page)).recyclerView
            for (index in 0 until list.childCount) {
                val holder = list.getChildViewHolder(list.getChildAt(index)) as? ProxyAdapter.Holder
                holder?.view?.invalidate()
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProxyPageFactory.Holder {
        return factory.newInstance()
    }

    override fun onBindViewHolder(holder: ProxyPageFactory.Holder, position: Int) {
        holder.recyclerView.swapAdapter(adapters[position], false)
    }

    override fun getItemCount(): Int {
        return adapters.size
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        this.parent = recyclerView

        recyclerView.isFocusable = false
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        this.parent = null
    }
}
