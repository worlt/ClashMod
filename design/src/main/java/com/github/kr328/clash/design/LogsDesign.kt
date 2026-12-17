package com.github.kr328.clash.design

import android.content.Context
import android.view.View
import com.github.kr328.clash.design.adapter.LogFileAdapter
import com.github.kr328.clash.design.databinding.DesignLogsBinding
import com.github.kr328.clash.design.model.LogFile
import com.github.kr328.clash.design.util.*
import com.github.kr328.clash.design.dialog.confirmDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LogsDesign(context: Context) : Design<LogsDesign.Request>(context) {
    sealed class Request {
        object StartLogcat : Request()
        object DeleteAll : Request()

        data class OpenFile(val file: LogFile) : Request()
    }

    private val binding = DesignLogsBinding
        .inflate(context.layoutInflater, context.root, false)
    private val adapter = LogFileAdapter(context) {
        requests.trySend(Request.OpenFile(it))
    }

    override val root: View
        get() = binding.root

    suspend fun patchLogs(logs: List<LogFile>) {
        adapter.patchDataSet(adapter::logs, logs.sortedByDescending { it.date }, false, LogFile::fileName)
        withContext(Dispatchers.Main) {
            binding.historyTitle.text = context.getString(R.string.cmod_history_files, logs.size)
            binding.emptyHistory.visibility = if (logs.isEmpty()) View.VISIBLE else View.GONE
            binding.deleteView.visibility = if (logs.isEmpty()) View.GONE else View.VISIBLE
            binding.recyclerList.visibility = binding.deleteView.visibility
        }
    }

    suspend fun requestDeleteAll(): Boolean = withContext(Dispatchers.Main) {
        context.confirmDialog(context.getText(R.string.delete_all_logs),
            context.getText(R.string.delete_all_logs_warn), context.getText(R.string.delete), destructive = true)
    }

    init {
        binding.self = this

        binding.activityBarLayout.applyFrom(context)
        binding.activityBarLayout.findViewById<android.widget.TextView>(R.id.activity_bar_title_view)
            .setText(R.string.cmod_logs)

        binding.recyclerList.applyLinearAdapter(context, adapter)
    }
}
