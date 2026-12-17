package com.github.kr328.clash.design.dialog

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.github.kr328.clash.design.util.resolveThemedColor
import androidx.appcompat.app.AlertDialog
import com.github.kr328.clash.design.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.shape.MaterialShapeDrawable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

interface SectionHost {
    val panel: SheetPanel?

    fun openSection(label: CharSequence, page: View) {
        panel?.openSection(label, page)
    }
}

internal fun Context.prompt(title: CharSequence) = MaterialAlertDialogBuilder(this).apply {
    val host = this@prompt
    val dp = host.resources.displayMetrics.density
    setTitle(title)
    setCustomTitle(TextView(host).apply {
        text = title
        textSize = 17f
        setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        setTextColor(host.resolveThemedColor(androidx.appcompat.R.attr.colorControlNormal))
        setPaddingRelative((24 * dp).toInt(), (22 * dp).toInt(), (24 * dp).toInt(), (8 * dp).toInt())
        ViewCompat.setAccessibilityHeading(this, true)
    })
    (background as? MaterialShapeDrawable)?.apply {
        setCornerSize(24 * dp)
        fillColor = ColorStateList.valueOf(host.resolveThemedColor(com.google.android.material.R.attr.colorSurface))
    }
}

internal fun Context.selectDialog(
    title: CharSequence, labels: List<CharSequence>, selected: Int, choose: (Int) -> Unit
): AlertDialog {
    // The explicit window width already allows for margins on either side.
    val builder = prompt(title)
        .setBackgroundInsetStart(0)
        .setBackgroundInsetEnd(0)
        .setSingleChoiceItems(ArrayAdapter(this, R.layout.cmod_choice, labels), selected) { dialog, index ->
            dialog.dismiss()
            if (index != selected) choose(index)
        }
        .setNegativeButton(R.string.cancel, null)
    val dialog = builder.create()
    // Retain the window shadow without tinting the dark surface a second time.
    (builder.background as? MaterialShapeDrawable)?.elevation = 0f
    dialog.setOnShowListener {
        val screenWidth = resources.displayMetrics.widthPixels
        val maxWidth = (420 * resources.displayMetrics.density).toInt()
        dialog.window?.setLayout(minOf((screenWidth * 0.86f).toInt(), maxWidth), ViewGroup.LayoutParams.WRAP_CONTENT)
        // Material adds extra space above the first choice below a custom title.
        dialog.listView.apply {
            setPaddingRelative(paddingStart, 0, paddingEnd, paddingBottom)
        }
    }
    return dialog
}

suspend fun Context.confirmDialog(title: CharSequence, message: CharSequence, positive: CharSequence, destructive: Boolean = false): Boolean =
    suspendCancellableCoroutine { continuation ->
        val dialog = prompt(title)
            .setMessage(message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(positive) { _, _ -> if (continuation.isActive) continuation.resume(true) }
            .setOnDismissListener { if (continuation.isActive) continuation.resume(false) }
            .show()
        if (destructive) dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            .setTextColor(resolveThemedColor(com.google.android.material.R.attr.colorError))
        continuation.invokeOnCancellation { dialog.dismiss() }
    }
