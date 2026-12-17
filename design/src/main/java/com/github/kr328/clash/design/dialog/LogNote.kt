package com.github.kr328.clash.design.dialog

import android.content.Context
import android.widget.TextView
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.util.layoutInflater

internal fun Context.logNote(title: Int, metadata: String, note: CharSequence, button: Int, run: () -> Unit) {
    val content = layoutInflater.inflate(R.layout.cmod_log_note, null)
    content.findViewById<TextView>(R.id.metadata).text = metadata
    content.findViewById<TextView>(R.id.note).text = note
    CmodSheet(this, getText(title), content.scrollable()).apply {
        action(getText(button), run)
        show()
    }
}
