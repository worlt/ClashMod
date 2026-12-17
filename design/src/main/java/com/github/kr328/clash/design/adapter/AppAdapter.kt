package com.github.kr328.clash.design.adapter

import android.content.Context
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.databinding.AdapterAppBinding
import com.github.kr328.clash.design.model.AppInfo
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.root

class AppAdapter(
    private val context: Context,
    private val selected: MutableSet<String>,
    private val onSelectionChanged: () -> Unit = {},
) : RecyclerView.Adapter<AppAdapter.Holder>() {
    class Holder(val binding: AdapterAppBinding) : RecyclerView.ViewHolder(binding.root)

    var apps: List<AppInfo> = emptyList()

    fun rebindAll() {
        notifyItemRangeChanged(0, itemCount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        return Holder(
            AdapterAppBinding
                .inflate(context.layoutInflater, context.root, false)
        )
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val current = apps[position]

        holder.binding.app = current
        holder.binding.selected = current.packageName in selected
        holder.binding.root.apply {
            isSelected = holder.binding.selected
            contentDescription = context.getString(
                if (holder.binding.selected) R.string.cmod_app_selected_state else R.string.cmod_app_unselected_state,
                current.label,
                current.packageName,
            )
            setOnClickListener {
                if (holder.binding.selected) {
                    selected.remove(current.packageName)
                    holder.binding.selected = false
                } else {
                    selected.add(current.packageName)
                    holder.binding.selected = true
                }
                isSelected = holder.binding.selected
                contentDescription = context.getString(
                    if (holder.binding.selected) R.string.cmod_app_selected_state else R.string.cmod_app_unselected_state,
                    current.label,
                    current.packageName,
                )
                onSelectionChanged()
            }
        }
    }

    override fun getItemCount(): Int {
        return apps.size
    }
}
