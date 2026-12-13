package com.github.kr328.clash.design

import android.content.Context
import android.view.View
import com.github.kr328.clash.design.databinding.DesignBackupRestoreBinding
import com.github.kr328.clash.design.util.applyFrom
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.root

class BackupRestoreDesign(context: Context) : Design<BackupRestoreDesign.Request>(context) {
    enum class Request { Export, Import }

    private val binding = DesignBackupRestoreBinding
        .inflate(context.layoutInflater, context.root, false)

    override val root: View
        get() = binding.root

    init {
        binding.self = this
        binding.activityBarLayout.applyFrom(context)
    }

    fun request(request: Request) {
        requests.trySend(request)
    }
}
