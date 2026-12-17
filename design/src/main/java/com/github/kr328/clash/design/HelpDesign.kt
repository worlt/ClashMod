package com.github.kr328.clash.design

import android.content.Context
import android.net.Uri
import com.github.kr328.clash.design.dialog.SectionHost
import com.github.kr328.clash.design.dialog.prompt
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.dialog.sheetList
import com.github.kr328.clash.design.preference.*

class HelpDesign(
    context: Context,
    openLink: (Uri) -> Unit,
) : Design<Unit>(context) {
    private val body = context.sheetList()
    override val root = body.scrollable()

    init {
        val screen = preferenceScreen(context) {
            note(R.string.tips_help)
            category(R.string.cmod_offline_documents)
            clickable(R.string.legal_documents, R.drawable.cmod_shield) {
                clicked { this@HelpDesign.showLegalDocuments() }
            }
            note(R.string.cmod_documents_note)

            category(R.string.cmod_shortcut_help)
            clickable(R.string.cmod_shortcuts, R.drawable.cmod_bolt) {
                clicked {
                    val shortcuts = preferenceScreen(context) {
                        note(R.string.cmod_tile_hint)
                        note(R.string.cmod_launcher_hint)
                    }
                    (context as SectionHost).openSection(title, shortcuts.root.scrollable())
                }
            }
            category(R.string.cmod_sources)
            link(R.string.clash_meta_wiki, R.string.clash_meta_wiki_url, openLink)
            link(R.string.cmfa_releases, R.string.cmfa_releases_url, openLink)
            link(R.string.cmfa_source, R.string.meta_github_url, openLink)
            link(R.string.clash_meta_core, R.string.clash_meta_core_url, openLink)
            link(R.string.cvr_source, R.string.cvr_url, openLink)
            note(R.string.cmod_links_note)
        }
        body.addView(screen.root, -1, -2)
    }

    private fun PreferenceScreen.link(title: Int, url: Int, openLink: (Uri) -> Unit) {
        clickable(title = title) {
            clicked {
                context.prompt(context.getText(title))
                    .setMessage(context.getText(url))
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.cmod_open_browser) { _, _ -> openLink(Uri.parse(context.getString(url))) }
                    .show()
            }
        }
    }
}
