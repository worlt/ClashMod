package com.github.kr328.clash.design

import android.content.Context
import android.net.Uri
import android.view.View
import com.github.kr328.clash.design.databinding.DesignSettingsCommonBinding
import com.github.kr328.clash.design.preference.PreferenceScreen
import com.github.kr328.clash.design.preference.category
import com.github.kr328.clash.design.preference.clickable
import com.github.kr328.clash.design.preference.preferenceScreen
import com.github.kr328.clash.design.preference.tips
import com.github.kr328.clash.design.util.applyFrom
import com.github.kr328.clash.design.util.bindAppBarElevation
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.root

class HelpDesign(
    context: Context,
    openLink: (Uri) -> Unit,
) : Design<Unit>(context) {
    private val binding = DesignSettingsCommonBinding
        .inflate(context.layoutInflater, context.root, false)

    override val root: View
        get() = binding.root

    init {
        binding.surface = surface

        binding.activityBarLayout.applyFrom(context)

        binding.scrollRoot.bindAppBarElevation(binding.activityBarLayout)

        val screen = preferenceScreen(context) {
            tips(R.string.tips_help)

            category(R.string.document)

            clickable(title = R.string.legal_documents) {
                clicked { this@HelpDesign.showLegalDocuments() }
            }

            link(R.string.clash_meta_wiki, R.string.clash_meta_wiki_url, openLink)
            link(R.string.cmfa_releases, R.string.cmfa_releases_url, openLink)

            category(R.string.sources)
            link(R.string.cmfa_source, R.string.meta_github_url, openLink)
            link(R.string.clash_meta_core, R.string.clash_meta_core_url, openLink)
            link(R.string.cvr_source, R.string.cvr_url, openLink)
        }

        binding.content.addView(screen.root)
    }

    private fun PreferenceScreen.link(title: Int, url: Int, openLink: (Uri) -> Unit) {
        clickable(title = title, summary = url) {
            clicked { openLink(Uri.parse(context.getString(url))) }
        }
    }
}
