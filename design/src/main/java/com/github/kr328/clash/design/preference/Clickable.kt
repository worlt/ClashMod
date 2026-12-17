package com.github.kr328.clash.design.preference

import android.graphics.drawable.Drawable
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.github.kr328.clash.common.compat.getDrawableCompat
import com.github.kr328.clash.design.databinding.PreferenceClickableBinding
import com.github.kr328.clash.design.util.layoutInflater

interface ClickablePreference : Preference {
    var title: CharSequence

    var icon: Drawable?
    var summary: CharSequence?

    fun clicked(clicked: () -> Unit)
}

fun PreferenceScreen.clickable(
    @StringRes title: Int,
    @DrawableRes icon: Int? = null,
    @StringRes summary: Int? = null,
    choices: Array<Int>? = null,
    configure: ClickablePreference.() -> Unit = {}
): ClickablePreference {
    val binding = PreferenceClickableBinding
        .inflate(context.layoutInflater, root, false)

    val detail = if (choices == null) binding.summaryView else binding.choiceView.apply {
        binding.summaryView.visibility = View.GONE
        binding.nextView.visibility = View.GONE
        binding.titleView.textSize = 14f
        val dp = resources.displayMetrics.density
        binding.root.minimumHeight = (60 * dp).toInt()
        val longest = kotlin.math.ceil(choices.maxOf { paint.measureText(context.getString(it)) }).toInt()
        // Relative padding and the end drawable are resolved when the label is laid out.
        addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val preferred = longest + compoundPaddingLeft + compoundPaddingRight
            val target = preferred.coerceAtMost((binding.root.width * .54f).toInt())
            if (target > 0 && layoutParams.width != target) {
                post { layoutParams = layoutParams.apply { width = target } }
            }
        }
    }

    val impl = object : ClickablePreference {
        override var icon: Drawable?
            get() = binding.iconView.background
            set(value) {
                binding.iconView.background = value
                binding.iconView.visibility = if (value == null) View.GONE else View.VISIBLE
            }
        override var title: CharSequence
            get() = binding.titleView.text
            set(value) {
                binding.titleView.text = value
            }
        override var summary: CharSequence?
            get() = detail.text
            set(value) {
                detail.text = value
                detail.visibility = if (value == null) View.GONE else View.VISIBLE
            }
        override val view: View
            get() = binding.root

        override fun clicked(clicked: () -> Unit) {
            binding.root.setOnClickListener {
                clicked()
            }
        }
    }

    impl.title = context.getText(title)

    impl.icon = icon?.let { context.getDrawableCompat(it) }

    if (summary != null) {
        impl.summary = context.getText(summary)
    } else {
        impl.summary = null
    }

    impl.configure()

    addElement(impl)

    return impl
}
