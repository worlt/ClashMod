package com.github.kr328.clash.design

import android.content.Context
import android.graphics.Rect
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.doOnNextLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.github.kr328.clash.core.model.FetchStatus
import com.github.kr328.clash.design.databinding.DesignPropertiesBinding
import com.github.kr328.clash.design.dialog.ModelProgressBarConfigure
import com.github.kr328.clash.design.dialog.requestModelTextInput
import com.github.kr328.clash.design.dialog.withModelProgressBar
import com.github.kr328.clash.design.util.*
import com.github.kr328.clash.design.model.updateDuration
import com.github.kr328.clash.design.model.validSubscription
import com.github.kr328.clash.design.model.normalizeSubscription
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.design.dialog.confirmDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class PropertiesDesign(context: Context) : Design<PropertiesDesign.Request>(context) {
    sealed class Request {
        object Commit : Request()
        object BrowseFiles : Request()
        object MainFile : Request()
    }

    private val binding = DesignPropertiesBinding
        .inflate(context.layoutInflater, context.root, false)

    override val root: View
        get() = binding.root

    private var profile: Profile
        get() = binding.profile!!
        set(value) {
            binding.profile = value
        }

    val progressing: Boolean
        get() = binding.processing

    suspend fun withProcessing(executeTask: suspend (suspend (FetchStatus) -> Unit) -> Unit) {
        try {
            binding.processing = true

            context.withModelProgressBar {
                configure {
                    isIndeterminate = true
                    text = context.getString(R.string.initializing)
                }

                executeTask {
                    configure {
                        applyFrom(it)
                    }
                }
            }
        } finally {
            binding.processing = false
        }
    }

    suspend fun requestExitWithoutSaving(): Boolean = withContext(Dispatchers.Main) {
        context.confirmDialog(context.getText(R.string.exit_without_save),
            context.getText(R.string.cmod_discard_profile), context.getText(R.string.cmod_discard_action), destructive = true)
    }

    init {
        binding.self = this
        binding.profileName.doAfterTextChanged { binding.nameError.isVisible = false }
        binding.source.doAfterTextChanged { binding.sourceError.isVisible = false }
        binding.minutes.doAfterTextChanged { binding.intervalError.isVisible = false }
    }

    private var initialMinutes = ""

    fun bind(original: Profile) = with(binding) {
        this@PropertiesDesign.profile = original
        val local = original.type == Profile.Type.File
        profileName.setText(original.name)
        remote.isVisible = !local
        localSection.isVisible = local
        configFile.isVisible = local
        copyInfo.isVisible = local && original.source.isNotEmpty()
        if (local) {
            profileName.imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        } else {
            source.isEnabled = original.type == Profile.Type.Url
            source.setText(original.source)
            initialMinutes = if (original.interval == 0L) "" else TimeUnit.MILLISECONDS.toMinutes(original.interval).toString()
            minutes.setText(initialMinutes)
        }
    }

    fun localFileStatus(present: Boolean) = with(binding) {
        configFile.subtext = context.getText(if (present) R.string.cmod_local_config else R.string.cmod_choose_file)
        fileError.isVisible = false
    }

    fun missingFile() = with(binding) { showError(configFile, fileError, R.string.cmod_missing_config) }

    fun changed(original: Profile) = profile != original || binding.profileName.text.toString() != original.name ||
        (original.type == Profile.Type.Url && binding.source.text.toString() != original.source) ||
        binding.minutes.text.toString() != initialMinutes

    private fun showError(field: View, error: TextView, message: Int): Profile? {
        if (field is EditText) field.requestFocus()
        error.setText(message)
        error.isVisible = true
        error.doOnNextLayout { it.requestRectangleOnScreen(Rect(0, -field.height, it.width, it.height)) }
        error.requestLayout()
        return null
    }

    fun validated(): Profile? {
        val name = binding.profileName.text.toString().trim()
        if (name.isEmpty()) return showError(binding.profileName, binding.nameError, R.string.cmod_name_required)
        if (profile.type == Profile.Type.File) return profile.copy(name = name)
        val enteredUrl = binding.source.text.toString().trim()
        val url = if (profile.type == Profile.Type.Url) normalizeSubscription(enteredUrl) else profile.source
        if (profile.type == Profile.Type.Url && url != enteredUrl) binding.source.setText(url)
        if (url.isBlank() || (profile.type == Profile.Type.Url && !validSubscription(url))) {
            return showError(binding.source, binding.sourceError, R.string.cmod_link_required)
        }
        val minutes = binding.minutes.text.toString()
        val duration = if (minutes == initialMinutes) profile.interval else updateDuration(minutes)
            ?: return showError(binding.minutes, binding.intervalError, R.string.cmod_bad_interval)
        return profile.copy(name = name, source = url, interval = duration)
    }

    fun inputAgeSecretKey() {
        launch {
            val ageSecretKey = context.requestModelTextInput(
                initial = profile.ageSecretKey ?: "",
                title = context.getText(R.string.age_secret_key),
                hint = context.getText(R.string.age_secret_key_hint),
                error = context.getText(R.string.age_secret_key_error),
                validator = ValidatorAgeSecretKey
            )

            val newKey = ageSecretKey.ifBlank { null }
            if (newKey != profile.ageSecretKey) {
                profile = profile.copy(ageSecretKey = newKey)
            }
        }
    }

    fun requestMainFile() {
        requests.trySend(Request.MainFile)
    }

    fun bindKeyboardSave(action: TextView) {
        action.setText(R.string.save)
        action.setOnClickListener { requestCommit() }
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val typing = insets.isVisible(WindowInsetsCompat.Type.ime())
            action.isVisible = typing
            binding.saveButton.isVisible = !typing
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    fun requestCommit() {
        if (!progressing) requests.trySend(Request.Commit)
    }

    fun requestBrowseFiles() {
        requests.trySend(Request.BrowseFiles)
    }

    private fun ModelProgressBarConfigure.applyFrom(status: FetchStatus) {
        when (status.action) {
            FetchStatus.Action.FetchConfiguration -> {
                text = context.getString(R.string.format_fetching_configuration, status.args[0])
                isIndeterminate = true
            }
            FetchStatus.Action.FetchProviders -> {
                text = context.getString(R.string.format_fetching_provider, status.args[0])
                isIndeterminate = false
                max = status.max
                progress = status.progress
            }
            FetchStatus.Action.SubscriptionInfo -> Unit
            FetchStatus.Action.Verifying -> {
                text = context.getString(R.string.verifying)
                isIndeterminate = false
                max = status.max
                progress = status.progress
            }
        }
    }
}
