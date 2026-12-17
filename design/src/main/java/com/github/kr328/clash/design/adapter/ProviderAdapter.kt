package com.github.kr328.clash.design.adapter

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.github.kr328.clash.core.model.Provider
import com.github.kr328.clash.design.databinding.AdapterProviderBinding
import com.github.kr328.clash.design.model.ProviderState
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.util.elapsedIntervalString
import com.github.kr328.clash.design.util.type
import com.github.kr328.clash.design.util.layoutInflater

class ProviderAdapter(
    private val context: Context,
    providers: List<Provider>,
    private val requestUpdate: (Int, Provider) -> Unit,
) : RecyclerView.Adapter<ProviderAdapter.Holder>() {
    class Holder(val binding: AdapterProviderBinding) : RecyclerView.ViewHolder(binding.root)

    private val states = providers.map(::ProviderState)
    val canUpdate get() = states.any { it.canUpdate }

    fun updateElapsed() = notifyItemRangeChanged(0, itemCount)

    fun updateAll() = states.indices.forEach(::update)

    private fun update(index: Int) {
        val state = states[index]
        if (!state.canUpdate) return
        state.updating = true
        state.failed = false
        notifyItemChanged(index)
        requestUpdate(index, state.provider)
    }

    fun complete(index: Int, success: Boolean) {
        val state = states[index]
        state.updating = false
        state.failed = !success
        if (success) state.updatedAt = System.currentTimeMillis()
        notifyItemChanged(index)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(AdapterProviderBinding.inflate(context.layoutInflater, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val state = states[position]
        val elapsed = System.currentTimeMillis() - state.updatedAt
        with(holder.binding) {
            name.text = state.provider.name
            kind.text = state.provider.type(context)
            refresh.visibility = if (state.inline) View.GONE else View.VISIBLE
            errorNote.visibility = if (state.failed) View.VISIBLE else View.GONE
            elapsedView.text = when {
                state.inline -> context.getText(R.string.cmod_inline_provider)
                state.updating -> context.getText(R.string.cmod_provider_busy)
                state.updatedAt <= 0 -> context.getText(R.string.update)
                elapsed < 60_000 -> context.getText(R.string.cmod_provider_just)
                else -> elapsed.elapsedIntervalString(context)
            }
            root.setOnClickListener { update(position) }
            root.isEnabled = state.canUpdate
            root.isClickable = state.canUpdate
            root.isFocusable = state.canUpdate
        }
    }

    override fun getItemCount(): Int = states.size
}
