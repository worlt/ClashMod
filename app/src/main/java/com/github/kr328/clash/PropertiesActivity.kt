package com.github.kr328.clash

import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.common.util.setUUID
import com.github.kr328.clash.common.util.uuid
import com.github.kr328.clash.design.PropertiesDesign
import androidx.activity.result.contract.ActivityResultContracts
import com.github.kr328.clash.remote.FilesClient
import com.github.kr328.clash.design.util.showExceptionToast
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.util.withProfile
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import com.github.kr328.clash.design.R

class PropertiesActivity : SheetActivity<PropertiesDesign>(com.github.kr328.clash.design.R.string.cmod_edit) {
    companion object {
        const val EXTRA_EDITOR_TITLE = "editor_title"
    }

    private var filesChanged = false
    private var confirming = false
    private lateinit var original: Profile

    override suspend fun main() {
        setResult(RESULT_CANCELED)

        val uuid = intent.uuid ?: return finish()
        val design = PropertiesDesign(this)

        original = withProfile { queryByUUID(uuid) } ?: return finish()

        design.bind(original)
        val client = FilesClient(this)
        suspend fun hasConfig() = client.list(uuid.toString()).any { it.id.endsWith("/config.yaml") && it.size > 0 }
        if (original.type == Profile.Type.File) design.localFileStatus(hasConfig())

        setContentDesign(design)

        panel?.views?.apply {
            design.bindKeyboardSave(secondary)
            heading.setText(intent.getIntExtra(EXTRA_EDITOR_TITLE, R.string.cmod_edit))
            back.visibility = android.view.View.VISIBLE
            back.setOnClickListener { onBackPressed() }
        }

        defer {
            withProfile { release(uuid) }
        }

        while (isActive) {
            select<Unit> {
                events.onReceive {
                    when (it) {
                        Event.ServiceRecreated -> {
                            finish()
                        }
                        else -> Unit
                    }
                }
                design.requests.onReceive {
                    when (it) {
                        PropertiesDesign.Request.BrowseFiles, PropertiesDesign.Request.MainFile -> {
                            val result = startActivityForResult(ActivityResultContracts.StartActivityForResult(),
                                FilesActivity::class.intent.setUUID(uuid)
                                    .putExtra(FilesActivity.EXTRA_MAIN_FILE, it == PropertiesDesign.Request.MainFile))
                            if (result.resultCode == RESULT_OK) filesChanged = true
                            if (original.type == Profile.Type.File) design.localFileStatus(hasConfig())
                        }
                        PropertiesDesign.Request.Commit -> {
                            val candidate = design.validated() ?: return@onReceive
                            if (candidate.type == Profile.Type.File && !hasConfig()) design.missingFile()
                            else design.commitProfile(candidate)
                        }
                    }
                }
            }
        }
    }

    override fun onBackPressed() {
        val page = design ?: return super.onBackPressed()
        if (page.progressing || confirming) return
        confirming = true
        launch {
            try {
                val dirty = original.pending || filesChanged || page.changed(original)
                if (!dirty || page.requestExitWithoutSaving()) finish()
            } finally {
                confirming = false
            }
        }
    }

    private suspend fun PropertiesDesign.commitProfile(profile: Profile) {
        try {
            withProcessing { updateStatus ->
                withProfile {
                    patch(profile.uuid, profile.name, profile.source, profile.interval, profile.ageSecretKey)

                    coroutineScope {
                        commit(profile.uuid) {
                            launch {
                                updateStatus(it)
                            }
                        }
                    }
                }
            }

            setResult(RESULT_OK)

            finish()
        } catch (e: Exception) {
            showExceptionToast(e)
        }
    }
}
