package com.github.kr328.clash.design.preference

import android.content.Context
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.LinearLayout.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
import kotlinx.coroutines.CoroutineScope

interface PreferenceScreen : CoroutineScope {
    val context: Context
    val root: ViewGroup
    val groups: MutableMap<Int, LinearLayout>
    var section: LinearLayout?
}

fun CoroutineScope.preferenceScreen(
    context: Context,
    configure: PreferenceScreen.() -> Unit
): PreferenceScreen {
    val root = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }

    val impl = object : PreferenceScreen, CoroutineScope by this {
        override val groups = linkedMapOf<Int, LinearLayout>()
        override var section: LinearLayout? = null
        override val context: Context
            get() = context
        override val root: ViewGroup
            get() = root
    }

    impl.configure()

    return impl
}

fun PreferenceScreen.addElement(preference: Preference) {
    val container = section ?: root
    if (container.childCount > 0 && (section != null || preference is SwitchPreference)) {
        container.addView(android.view.View(context).apply {
            setBackgroundResource(com.github.kr328.clash.design.R.drawable.cmod_line)
        }, MATCH_PARENT, 1)
    }
    container.addView(preference.view, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
}
