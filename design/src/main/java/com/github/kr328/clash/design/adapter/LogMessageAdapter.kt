package com.github.kr328.clash.design.adapter

import android.content.Context
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.github.kr328.clash.common.compat.preferredLocale
import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.databinding.AdapterLogMessageBinding
import com.github.kr328.clash.design.dialog.logNote
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.resolveThemedColor
import java.text.SimpleDateFormat

class LogMessageAdapter(
    private val context: Context,
    private val copy: (LogMessage) -> Unit,
) :
    RecyclerView.Adapter<LogMessageAdapter.Holder>() {
    class Holder(val binding: AdapterLogMessageBinding) : RecyclerView.ViewHolder(binding.root)

    private val clock = SimpleDateFormat("HH:mm:ss", context.resources.configuration.preferredLocale)
    var messages: List<LogMessage> = emptyList()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        return Holder(
            AdapterLogMessageBinding
                .inflate(context.layoutInflater, parent, false)
        )
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val current = messages[position]

        holder.binding.message = current
        val time = clock.format(current.time)
        holder.binding.time.text = time
        holder.binding.level.setTextColor(context.resolveThemedColor(when (current.level) {
            LogMessage.Level.Info -> com.google.android.material.R.attr.colorPrimary
            LogMessage.Level.Warning -> R.attr.cmodWarn
            LogMessage.Level.Error -> com.google.android.material.R.attr.colorError
            else -> R.attr.cmodMuted
        }))
        holder.binding.root.setOnClickListener {
            context.logNote(R.string.cmod_log_detail, "$time · ${current.level}", current.message,
                R.string.cmod_copy_message) { copy(current) }
        }
        holder.binding.root.contentDescription = context.getString(
            R.string.cmod_log_message_accessibility, time, current.level.name, current.message
        )
        holder.binding.root.setOnLongClickListener {
            copy(current)

            true
        }
    }

    override fun getItemCount(): Int {
        return messages.size
    }
}
