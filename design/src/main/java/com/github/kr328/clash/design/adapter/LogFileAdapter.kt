package com.github.kr328.clash.design.adapter

import android.content.Context
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.github.kr328.clash.design.model.LogFile
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.view.ActionLabel

class LogFileAdapter(
    private val context: Context,
    private val open: (LogFile) -> Unit,
) : RecyclerView.Adapter<LogFileAdapter.Holder>() {
    class Holder(val label: ActionLabel) : RecyclerView.ViewHolder(label)

    var logs: List<LogFile> = emptyList()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val label = context.layoutInflater.inflate(R.layout.cmod_log_file, parent, false) as ActionLabel
        label.findViewById<android.widget.TextView>(R.id.subtext_view).textSize = 12f
        return Holder(label)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val current = logs[position]

        holder.label.text = current.displayTime(context)
        holder.label.subtext = current.fileName
        holder.label.findViewById<android.widget.TextView>(R.id.text_view).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        holder.label.findViewById<android.widget.TextView>(R.id.subtext_view).apply {
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
        }
        holder.label.contentDescription = context.getString(
            R.string.cmod_log_file_accessibility, current.displayTime(context), current.fileName
        )
        holder.label.setOnClickListener {
            open(current)
        }
    }

    override fun getItemCount(): Int {
        return logs.size
    }
}
