package com.github.kr328.clash.design

import android.app.Dialog
import android.content.Context
import android.view.View
import com.github.kr328.clash.design.adapter.FileAdapter
import com.github.kr328.clash.design.databinding.DesignFilesBinding
import com.github.kr328.clash.design.databinding.DialogFilesMenuBinding
import com.github.kr328.clash.design.dialog.CmodSheet
import com.github.kr328.clash.design.dialog.prompt
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.dialog.requestModelTextInput
import com.github.kr328.clash.design.model.File
import com.github.kr328.clash.design.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FilesDesign(context: Context) : Design<FilesDesign.Request>(context) {
    sealed class Request {
        data class OpenFile(val file: File) : Request()
        data class OpenDirectory(val file: File) : Request()
        data class RenameFile(val file: File) : Request()
        data class DeleteFile(val file: File) : Request()
        data class ImportFile(val file: File?) : Request()
        data class ExportFile(val file: File) : Request()

        object PopStack : Request()
    }

    private val binding = DesignFilesBinding
        .inflate(context.layoutInflater, context.root, false)
    private val adapter: FileAdapter = FileAdapter(context, this::requestOpen, this::requestMore)

    override val root: View
        get() = binding.root

    var configurationEditable: Boolean
        get() = binding.configurationEditable
        set(value) {
            binding.configurationEditable = value
        }

    suspend fun swapFiles(files: List<File>, currentInBaseDir: Boolean) {
        withContext(Dispatchers.Main) {
            adapter.swapDataSet(adapter::files, files)
            binding.currentInBaseDir = currentInBaseDir
            binding.emptyDirectory = files.isEmpty()
        }
    }

    fun updateElapsed() {
        adapter.updateElapsed()
    }

    suspend fun requestFileName(name: String): String {
        return context.requestModelTextInput(
            initial = name,
            title = context.getText(R.string.file_name),
            hint = context.getText(R.string.file_name),
            error = context.getText(R.string.invalid_file_name),
            validator = ValidatorFileName,
        )
    }

    init {
        binding.self = this

        binding.mainList.applyLinearAdapter(context, adapter)
    }

    private fun requestOpen(file: File) {
        if (file.isDirectory) {
            requests.trySend(Request.OpenDirectory(file))
        } else {
            requestMore(file)
        }
    }

    fun requestExternal(dialog: Dialog, file: File) {
        context.prompt(context.getText(R.string.cmod_external_view))
            .setMessage(R.string.cmod_external_warning)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.cmod_external_view) { _, _ ->
                dialog.dismiss()
                requests.trySend(Request.OpenFile(file))
            }.show()
    }

    fun requestRename(dialog: Dialog, file: File) {
        requests.trySend(Request.RenameFile(file))

        dialog.dismiss()
    }

    fun requestImport(dialog: Dialog, file: File) {
        requests.trySend(Request.ImportFile(file))

        dialog.dismiss()
    }

    fun requestExport(dialog: Dialog, file: File) {
        requests.trySend(Request.ExportFile(file))

        dialog.dismiss()
    }

    fun requestDelete(dialog: Dialog, file: File) {
        context.prompt(context.getText(R.string.cmod_remove_file))
            .setMessage(context.getString(R.string.cmod_delete_message, file.name))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                dialog.dismiss()
                requests.trySend(Request.DeleteFile(file))
            }.show()
    }

    fun requestNew() {
        requests.trySend(Request.ImportFile(null))
    }

    fun showMainFile() {
        adapter.files.firstOrNull { it.id.endsWith("/config.yaml") }?.let { requestMore(it) }
    }

    private fun requestMore(file: File) {
        if (file.isDirectory && binding.currentInBaseDir) return requestOpen(file)
        val binding = DialogFilesMenuBinding.inflate(context.layoutInflater)
        val dialog = CmodSheet(context, file.name, binding.root.scrollable())

        binding.master = this
        binding.self = dialog
        binding.file = file
        binding.currentInBase = this.binding.currentInBaseDir
        binding.configurationEditable = this.binding.configurationEditable

        dialog.panel.views.back.apply {
            visibility = View.VISIBLE
            setOnClickListener { dialog.dismiss() }
        }
        dialog.show()
    }
}
