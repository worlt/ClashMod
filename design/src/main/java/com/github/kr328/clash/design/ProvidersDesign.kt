package com.github.kr328.clash.design

import android.content.Context
import android.view.View
import com.github.kr328.clash.core.model.Provider
import com.github.kr328.clash.design.adapter.ProviderAdapter
import com.github.kr328.clash.design.databinding.DesignProvidersBinding
import com.github.kr328.clash.design.util.*
import com.github.kr328.clash.design.dialog.SheetPanel
import androidx.recyclerview.widget.LinearLayoutManager

class ProvidersDesign(
    context: Context,
    providers: List<Provider>,
) : Design<ProvidersDesign.Request>(context) {
    sealed class Request {
        data class Update(val index: Int, val provider: Provider) : Request()
    }

    private val binding = DesignProvidersBinding
        .inflate(context.layoutInflater, context.root, false)

    override val root: View
        get() = binding.root

    private lateinit var updateAll: android.widget.TextView
    private val adapter = ProviderAdapter(context, providers) { index, provider ->
        refreshAction()
        requests.trySend(Request.Update(index, provider))
    }

    init {
        binding.empty.visibility = if (providers.isEmpty()) View.VISIBLE else View.GONE
        binding.recyclerList.layoutManager = LinearLayoutManager(context)
        binding.recyclerList.adapter = adapter
    }

    fun bindActions(panel: SheetPanel) {
        updateAll = panel.views.primary
        updateAll.visibility = View.VISIBLE
        updateAll.setText(R.string.update_all)
        updateAll.setOnClickListener { adapter.updateAll() }
        refreshAction()
    }

    private fun refreshAction() {
        updateAll.isEnabled = adapter.canUpdate
        updateAll.alpha = if (updateAll.isEnabled) 1f else 0.45f
    }

    fun updateElapsed() = adapter.updateElapsed()

    fun complete(index: Int, success: Boolean) {
        adapter.complete(index, success)
        refreshAction()
    }
}
