package com.github.kr328.clash.design

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.View
import android.widget.TextView
import com.github.kr328.clash.design.dialog.confirmDialog
import com.github.kr328.clash.design.dialog.logNote
import com.github.kr328.clash.design.model.LogFile
import androidx.core.content.getSystemService
import androidx.recyclerview.widget.LinearLayoutManager
import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.design.adapter.LogMessageAdapter
import com.github.kr328.clash.design.databinding.DesignLogcatBinding
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.design.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LogcatDesign(
    context: Context,
    private val file: LogFile? = null,
) : Design<LogcatDesign.Request>(context) {
    private val streaming = file == null

    enum class Request {
        Stop, Delete, Export
    }

    private val binding = DesignLogcatBinding
        .inflate(context.layoutInflater, context.root, false)
    private val adapter = LogMessageAdapter(context) {
        launch {
            val data = ClipData.newPlainText("log_message", it.message)
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                data.description.extras = android.os.PersistableBundle().apply {
                    putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }

            context.getSystemService<ClipboardManager>()?.setPrimaryClip(data)

            showToast(R.string.copied, ToastDuration.Short)
        }
    }

    fun confirmDelete() {
        if (file == null) return
        launch(Dispatchers.Main) {
            if (context.confirmDialog(context.getText(R.string.cmod_log_delete),
                    context.getText(R.string.cmod_log_delete_note), context.getText(R.string.delete),
                    destructive = true)) requests.trySend(Request.Delete)
        }
    }

    fun showExport() {
        if (file == null) return
        context.logNote(R.string.cmod_log_export, context.getString(R.string.cmod_log_export_file, file.fileName),
            context.getText(R.string.cmod_log_export_note), R.string.cmod_log_save) {
            requests.trySend(Request.Export)
        }
    }

    suspend fun patchMessages(messages: List<LogMessage>, total: Long, appended: Int) {
        withContext(Dispatchers.Main) {
            val follow = streaming && binding.recyclerList.isTop
            val retained = messages.size - appended
            val removed = adapter.itemCount - retained
            adapter.messages = messages
            if (removed > 0) adapter.notifyItemRangeRemoved(0, removed)
            if (appended > 0) adapter.notifyItemRangeInserted(retained, appended)
            binding.count.text = context.getString(
                if (streaming) R.string.cmod_live_count else R.string.cmod_history_count, total
            )
            binding.empty.visibility = if (messages.isEmpty()) View.VISIBLE else View.GONE
            if (follow && messages.isNotEmpty()) {
                binding.recyclerList.scrollToPosition(messages.size - 1)
            }
        }
    }

    override val root: View
        get() = binding.root

    init {
        binding.self = this
        binding.streaming = streaming

        binding.activityBarLayout.applyFrom(context)
        binding.activityBarLayout.findViewById<TextView>(R.id.activity_bar_title_view)
            .setText(if (streaming) R.string.cmod_live else R.string.cmod_history)

        if (file == null) {
            binding.status.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.cmod_live_dot, 0, 0, 0)
            binding.count.text = context.getString(R.string.cmod_live_count, 0)
        } else {
            binding.status.text = file.displayTime(context)
        }
        (binding.recyclerList.parent as View).clipToOutline = true

        binding.recyclerList.layoutManager = LinearLayoutManager(context).apply {
            if (streaming) {
                reverseLayout = true
                stackFromEnd = true
            }
        }
        binding.recyclerList.adapter = adapter
    }
}
