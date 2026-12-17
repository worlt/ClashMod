package com.github.kr328.clash.design.dialog

import android.content.Context
import androidx.core.widget.doOnTextChanged
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.databinding.DialogTextFieldBinding
import com.github.kr328.clash.design.util.*
import android.view.View
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

suspend fun Context.requestModelTextInput(
    initial: String,
    title: CharSequence,
    hint: CharSequence? = null,
    error: CharSequence? = null,
    validator: Validator = ValidatorAcceptAll,
): String {
    return this.requestModelTextInput(initial, title, null, hint, error, validator)!!
}

suspend fun Context.requestModelTextInput(
    initial: String?,
    title: CharSequence,
    reset: CharSequence?,
    hint: CharSequence? = null,
    error: CharSequence? = null,
    validator: Validator = ValidatorAcceptAll,
): String? {
    return suspendCancellableCoroutine {
        val binding = DialogTextFieldBinding
            .inflate(layoutInflater, this.root, false)

        val inset = (24 * resources.displayMetrics.density).toInt()
        binding.root.setPaddingRelative(inset, binding.root.paddingTop, inset, 0)
        val dialog = prompt(title)
            .setView(binding.root.scrollable())
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.ok) { _, _ ->
                val value = binding.textField.text?.toString().orEmpty()
                if (it.isActive) it.resume(if (validator(value)) value else initial)
            }
            .apply {
                if (reset != null) setNeutralButton(reset) { _, _ -> if (it.isActive) it.resume(null) }
            }.create()
        dialog.setOnDismissListener { _ -> if (it.isActive) it.resume(initial) }

        it.invokeOnCancellation {
            dialog.dismiss()
        }

        dialog.setOnShowListener {
            if (hint != null)
                binding.textLayout.hint = hint

            binding.textField.apply {
                binding.textLayout.isErrorEnabled = error != null

                fun validate(value: String, showError: Boolean) {
                    val valid = validator(value)
                    binding.textLayout.error = if (showError && !valid) error else null
                    dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).isEnabled = valid
                }

                if (android.os.Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
                isSaveEnabled = false
                if (validator === ValidatorAgeSecretKey) {
                    inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
                setText(initial)
                validate(initial.orEmpty(), false)
                doOnTextChanged { text, _, _, _ -> validate(text?.toString().orEmpty(), true) }

                setSelection(0, initial?.length ?: 0)

                requestTextInput()
            }
        }

        dialog.show()
    }
}
