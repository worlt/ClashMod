package com.github.kr328.clash.design

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import android.view.Gravity
import android.widget.TextView
import androidx.core.view.isVisible
import com.github.kr328.clash.design.adapter.RuleAdapter
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import com.github.kr328.clash.design.adapter.ProfileAdapter
import com.github.kr328.clash.design.databinding.DesignProfilesBinding
import com.github.kr328.clash.design.databinding.DialogProfilesMenuBinding
import com.github.kr328.clash.design.databinding.DialogProfileQrCodeBinding
import com.github.kr328.clash.design.dialog.CmodSheet
import com.github.kr328.clash.design.dialog.prompt
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.design.util.*
import com.github.kr328.clash.service.model.Profile
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class ProfilesDesign(context: Context) : Design<ProfilesDesign.Request>(context) {
    sealed class Request {
        object UpdateAll : Request()
        object Create : Request()
        object RestoreBackup : Request()
        object Rules : Request()
        object Resources : Request()
        object Geo : Request()
        object Override : Request()
        object Providers : Request()
        data class Active(val profile: Profile) : Request()
        data class Update(val profile: Profile) : Request()
        data class Edit(val profile: Profile) : Request()
        data class Duplicate(val profile: Profile) : Request()
        data class ShareQrCode(val profile: Profile) : Request()
        data class Delete(val profile: Profile) : Request()
    }

    private val binding = DesignProfilesBinding
        .inflate(context.layoutInflater, context.root, false)
    private val adapter = ProfileAdapter(context, this::requestActive, this::showMenu)
    private val rulesHeader = TextView(context).apply {
        setTextColor(context.resolveThemedColor(R.attr.cmodMuted))
        textSize = 13f
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0, 0, (10 * resources.displayMetrics.density).toInt())
        isFocusable = false
    }
    private var hasUpdatableProfiles = false
    private var profilesLoaded = false

    private var allUpdating: Boolean
        get() = adapter.states.allUpdating;
        set(value) {
            adapter.states.allUpdating = value
        }
    private val rotateAnimation : Animation = AnimationUtils.loadAnimation(context, R.anim.rotate_infinite)

    override val root: View
        get() = binding.root

    suspend fun patchProfiles(profiles: List<Profile>) {
        adapter.apply {
            patchDataSet(this::profiles, profiles, id = { it.uuid })
        }

        val updatable = withContext(Dispatchers.Default) {
            profiles.any { it.imported && it.type != Profile.Type.File }
        }

        withContext(Dispatchers.Main) {
            profilesLoaded = true
            binding.loadingProfiles.isVisible = false
            binding.emptyAdd.isVisible = section == Section.Subscriptions && profiles.isEmpty()
            hasUpdatableProfiles = updatable
            updateUpdateButtonVisibility()
        }
    }

    suspend fun requestSave(profile: Profile) {
        showToast(R.string.active_unsaved_tips, ToastDuration.Long) {
            setAction(R.string.edit) {
                requests.trySend(Request.Edit(profile))
            }
        }
    }

    fun updateElapsed() {
        adapter.updateElapsed()
    }

    enum class Section { Subscriptions, Rules, Resources }
    var section = Section.Subscriptions
        private set

    init {
        binding.self = this

        binding.activityBarLayout.applyFrom(context)

        binding.subscriptions.setOnClickListener { select(Section.Subscriptions) }
        binding.rules.setOnClickListener { select(Section.Rules) }
        binding.overrideSettings.setOnClickListener { requests.trySend(Request.Override) }
        binding.resources.setOnClickListener { select(Section.Resources) }
        binding.collections.setOnClickListener { requests.trySend(Request.Providers) }
        binding.geo.setOnClickListener { requests.trySend(Request.Geo) }
        select(Section.Subscriptions)
        binding.mainList.also {
            it.bindAppBarElevation(binding.activityBarLayout)
            it.applyLinearAdapter(context, adapter)
        }
    }

    fun select(next: Section) = with(binding) {
        section = next
        updateUpdateButtonVisibility()
        listOf(subscriptions, rules, resources).forEachIndexed { index, tab ->
            val active = index == next.ordinal
            tab.isSelected = active
            tab.setTypeface(null, if (active) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            tab.setBackgroundResource(if (active) R.drawable.cmod_segment else 0)
            tab.setTextColor(context.resolveThemedColor(if (active) com.google.android.material.R.attr.colorPrimary else R.attr.cmodMuted))
        }
        mainList.isVisible = next == Section.Subscriptions
        loadingProfiles.isVisible = mainList.isVisible && !profilesLoaded
        emptyAdd.isVisible = mainList.isVisible && profilesLoaded && adapter.profiles.isEmpty()
        ruleList.isVisible = false
        ruleList.adapter = null
        detail.isVisible = !mainList.isVisible
        detail.scrollTo(0, 0)
        geo.isVisible = next == Section.Resources
        collections.isVisible = false
        message.isVisible = true
        message.setText(R.string.initializing)
        refreshSection()
    }

    private fun updateUpdateButtonVisibility() {
        binding.updateView.visibility = if (hasUpdatableProfiles && section == Section.Subscriptions) {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    fun refreshSection() {
        when (section) {
            Section.Rules -> requests.trySend(Request.Rules)
            Section.Resources -> requests.trySend(Request.Resources)
            Section.Subscriptions -> Unit
        }
    }

    fun showRules(entries: List<String>?, emptyMessage: Int) = with(binding) {
        if (section != Section.Rules) return@with
        ruleList.isVisible = !entries.isNullOrEmpty()
        detail.isVisible = !ruleList.isVisible
        if (entries.isNullOrEmpty()) message.setText(emptyMessage)
        else {
            if (ruleList.headerViewsCount == 0) ruleList.addHeaderView(rulesHeader, null, false)
            rulesHeader.text = context.getString(R.string.cmod_rules, entries.size)
            ruleList.adapter = RuleAdapter(context, entries)
        }
    }

    fun showResources(status: Int?) = with(binding) {
        if (section != Section.Resources) return@with
        message.isVisible = status != null
        if (status != null) message.setText(status)
        collections.isVisible = status == null
    }

    fun showMenu(profile: Profile) {
        val binding = DialogProfilesMenuBinding.inflate(context.layoutInflater)
        val dialog = CmodSheet(context, profile.name, binding.root.scrollable())
        binding.master = this
        binding.self = dialog
        binding.profile = profile

        dialog.show()
    }

    fun requestUpdateAll() {
        if (allUpdating) return
        allUpdating = true;
        changeUpdateAllButtonStatus()
        requests.trySend(Request.UpdateAll)
    }

    fun finishUpdateAll() {
        allUpdating = false;
        changeUpdateAllButtonStatus()
    }

    fun requestCreate() {
        requests.trySend(Request.Create)
    }

    fun requestRestoreBackup() {
        requests.trySend(Request.RestoreBackup)
    }

    private fun requestActive(profile: Profile) {
        requests.trySend(Request.Active(profile))
    }

    fun useProfile(dialog: Dialog, profile: Profile) {
        dialog.dismiss()
        requestActive(profile)
    }

    fun requestUpdate(dialog: Dialog, profile: Profile) {
        requests.trySend(Request.Update(profile))

        dialog.dismiss()
    }

    fun requestEdit(dialog: Dialog, profile: Profile) {
        requests.trySend(Request.Edit(profile))

        dialog.dismiss()
    }

    fun requestDuplicate(dialog: Dialog, profile: Profile) {
        requests.trySend(Request.Duplicate(profile))

        dialog.dismiss()
    }

    fun requestDelete(dialog: Dialog, profile: Profile) {
        context.prompt(context.getText(R.string.cmod_delete_title))
            .setMessage(context.getString(R.string.cmod_delete_message, profile.name))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                dialog.dismiss()
                requests.trySend(Request.Delete(profile))
            }
            .show().getButton(android.content.DialogInterface.BUTTON_POSITIVE)
            .setTextColor(context.resolveThemedColor(com.google.android.material.R.attr.colorError))
    }

    fun requestShareQrCode(dialog: Dialog, profile: Profile) {
        requests.trySend(Request.ShareQrCode(profile))

        dialog.dismiss()
    }

    suspend fun showProfileQrCode(profile: Profile) {
        if (profile.type != Profile.Type.Url || profile.source.isBlank()) return

        val bitmap = try {
            withContext(Dispatchers.Default) {
                val matrix = QRCodeWriter().encode(
                    profile.source, BarcodeFormat.QR_CODE, 768, 768,
                    mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
                )
                val pixels = IntArray(matrix.width * matrix.height) { index ->
                    if (matrix[index % matrix.width, index / matrix.width]) Color.BLACK else Color.WHITE
                }
                Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            }
        } catch (_: WriterException) {
            showToast(R.string.qr_code_generation_failed, ToastDuration.Long)
            return
        }

        withContext(Dispatchers.Main) {
            val binding = DialogProfileQrCodeBinding.inflate(context.layoutInflater)
            binding.qrCode.setImageBitmap(bitmap)

            suspendCancellableCoroutine<Unit> { continuation ->
                val dialog = context.prompt(context.getText(R.string.share_qr_code))
                    .setView(binding.root).setPositiveButton(R.string.close, null).create()
                dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                dialog.setOnDismissListener {
                    if (continuation.isActive) continuation.resume(Unit)
                }
                dialog.show()

                continuation.invokeOnCancellation { dialog.dismiss() }
            }
        }
    }

    private fun changeUpdateAllButtonStatus() {
        if (allUpdating) {
            binding.updateView.startAnimation(rotateAnimation)
        } else {
            binding.updateView.clearAnimation()
        }
    }
}
