package com.github.kr328.clash.design

import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

internal fun Design<*>.showLegalDocuments() {
    val documents = listOf(
        R.string.privacy_policy to "PRIVACY_POLICY.md",
        R.string.upstream_notes to "UPSTREAM.md",
        R.string.third_party_notices to "NOTICE",
        R.string.project_license to "LICENSE",
    )
    val titles = documents.map { context.getString(it.first) }.toTypedArray()
    AlertDialog.Builder(context)
        .setTitle(R.string.legal_documents)
        .setItems(titles) { _, index ->
            launch(Dispatchers.Main) {
                val file = documents[index].second
                val text = withContext(Dispatchers.IO) {
                    try {
                        context.assets.open("legal/$file").bufferedReader().use { it.readText() }
                    } catch (_: IOException) {
                        context.getString(R.string.document_unavailable)
                    }
                }
                AlertDialog.Builder(context)
                    .setTitle(titles[index])
                    .setMessage(text)
                    .setPositiveButton(R.string.close, null)
                    .show()
            }
        }
        .setNegativeButton(R.string.close, null)
        .show()
}
