package com.github.kr328.clash.design

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.View
import android.widget.TextView
import androidx.core.view.doOnDetach
import com.github.kr328.clash.design.dialog.CmodSheet
import com.github.kr328.clash.design.dialog.SectionHost
import com.github.kr328.clash.design.dialog.SheetPanel
import com.github.kr328.clash.design.dialog.messageSheet
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.preference.clickable
import com.github.kr328.clash.design.preference.note
import com.github.kr328.clash.design.preference.preferenceScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

internal fun Design<*>.showLegalDocuments(parent: SheetPanel? = (context as? SectionHost)?.panel) {
    val documents = listOf(
        R.string.privacy_policy to "PRIVACY_POLICY.md",
        R.string.upstream_notes to "UPSTREAM.md",
        R.string.third_party_notices to "NOTICE",
        R.string.project_license to "LICENSE",
    )
    lateinit var panel: SheetPanel
    val menu = preferenceScreen(context) {
        note(R.string.upstream_attribution)
        for ((label, file) in documents) {
            clickable(label, R.drawable.cmod_file) {
                clicked { showDocument(panel, title, file) }
            }
        }
        note(R.string.cmod_documents_note)
    }
    val title = context.getText(R.string.legal_documents)
    val page = menu.root.scrollable()
    panel = if (parent == null) {
        CmodSheet(context, title, page).apply { show() }.panel
    } else {
        parent.openSection(title, page)
        parent
    }
}

private fun Design<*>.showDocument(panel: SheetPanel, title: CharSequence, file: String) {
    val body = TextView(context).apply {
        val padding = (22 * resources.displayMetrics.density).toInt()
        setPadding(0, padding / 2, 0, padding)
        setLineSpacing(0f, 1.25f)
        textSize = 15f
        movementMethod = LinkMovementMethod.getInstance()
        setText(R.string.loading)
    }
    val page = body.scrollable()
    panel.openSection(title, page)
    val action = panel.views.secondary
    val load = launch(Dispatchers.Main) {
        val text = try {
            withContext(Dispatchers.IO) {
                context.assets.open("legal/$file").bufferedReader().use { it.readText() }
            }
        } catch (_: IOException) {
            body.setText(R.string.document_unavailable)
            return@launch
        }
        val reading = withContext(Dispatchers.Default) {
            formatDocument(text, file.endsWith(".md")) { address ->
                context.messageSheet(context.getText(R.string.cmod_doc), address).show()
            }
        }
        body.text = reading
        var raw = false
        action.visibility = View.VISIBLE
        action.setText(R.string.cmod_original)
        action.setOnClickListener {
            raw = !raw
            body.typeface = if (raw) Typeface.MONOSPACE else Typeface.DEFAULT
            body.textSize = if (raw) 13f else 15f
            body.text = if (raw) text else reading
            action.setText(if (raw) R.string.cmod_formatted else R.string.cmod_original)
            page.scrollTo(0, 0)
        }
    }
    page.doOnDetach {
        load.cancel()
        action.visibility = View.GONE
        action.setOnClickListener(null)
    }
}

// Handle only the markup used in the bundled documents. References display their
// destination locally, including repository paths, without launching a browser.
private fun formatDocument(text: String, markdown: Boolean, showAddress: (String) -> Unit): CharSequence {
    val result = SpannableStringBuilder()
    val inline = Regex("""\[([^]]+)]\(([^)]+)\)|\*\*(.+?)\*\*|`([^`]+)`""")
    val section = Regex("""^(\d+\. |GNU GENERAL PUBLIC LICENSE|Preamble$|TERMS AND CONDITIONS|END OF TERMS|How to Apply|Apache License|Third-party software licenses)""")
    fun style(span: Any, start: Int) {
        if (result.length > start) result.setSpan(span, start, result.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    fun appendInline(line: String) {
        var offset = 0
        for (match in inline.findAll(line)) {
            result.append(line.substring(offset, match.range.first))
            val start = result.length
            val (_, label, address, bold, code) = match.groupValues
            when {
                label.isNotEmpty() -> {
                    result.append(label.trim('`'))
                    style(object : ClickableSpan() {
                        override fun onClick(widget: View) = showAddress(address)
                    }, start)
                }
                bold.isNotEmpty() -> {
                    result.append(bold)
                    style(StyleSpan(Typeface.BOLD), start)
                }
                else -> {
                    result.append(code)
                    style(TypefaceSpan("monospace"), start)
                }
            }
            offset = match.range.last + 1
        }
        result.append(line.substring(offset))
    }
    val paragraphs = if (markdown) text.lineSequence() else text.splitToSequence(Regex("""\r?\n\s*\r?\n"""))
    for (part in paragraphs) {
        val line = part.trim()
        if (line.isEmpty() || (markdown && line.startsWith("| ---"))) continue
        val start = result.length
        val heading = if (markdown) line.startsWith('#') else line.length < 180 && section.containsMatchIn(line)
        when {
            !markdown -> result.append(line.replace(Regex("""\r?\n\s*(?!\s|https?:|\* |Copyright |[=-]{4})"""), " "))
            line.startsWith('|') -> {
                val cells = line.trim('|').split('|').map { it.trim() }
                appendInline(cells.first())
                style(StyleSpan(Typeface.BOLD), start)
                for (cell in cells.drop(1)) {
                    result.append('\n')
                    appendInline(cell)
                }
            }
            else -> appendInline(line.trimStart('#', ' ').replaceFirst(Regex("^- "), "• "))
        }
        if (heading) {
            style(StyleSpan(Typeface.BOLD), start)
            style(RelativeSizeSpan(1.18f), start)
        }
        result.append("\n\n")
    }
    return result
}
