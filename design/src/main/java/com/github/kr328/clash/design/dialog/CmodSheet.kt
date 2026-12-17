package com.github.kr328.clash.design.dialog

import android.app.Dialog
import androidx.activity.OnBackPressedCallback
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.databinding.CmodSheetBinding
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.resolveThemedColor
import com.github.kr328.clash.design.util.resolveThemedResourceId
import com.google.android.material.bottomsheet.BottomSheetBehavior

/** Same panel for short dialogs and activities that own a file picker or editor. */
class SheetPanel(context: Context, private val title: CharSequence, private val content: View, close: () -> Unit) {
    val views = CmodSheetBinding.inflate(context.layoutInflater)
    val root get() = views.root
    private val sections = mutableListOf(title to content)

    val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (sections.size <= 1) return
            views.body.removeView(sections.removeAt(sections.lastIndex).second)
            val (label, page) = sections.last()
            page.visibility = View.VISIBLE
            views.heading.text = label
            views.back.visibility = if (sections.size > 1) View.VISIBLE else View.GONE
            isEnabled = sections.size > 1
            ViewCompat.setAccessibilityPaneTitle(root, label)
        }
    }

    fun openSection(label: CharSequence, page: View) {
        sections.last().second.visibility = View.GONE
        sections += label to page
        // BottomSheetBehavior looks for the first scrolling child, even on a hidden page.
        views.body.addView(page, 0, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        views.heading.text = label
        views.back.visibility = View.VISIBLE
        back.isEnabled = true
        ViewCompat.setAccessibilityPaneTitle(root, label)
    }
    init {
        views.back.setOnClickListener { back.handleOnBackPressed() }
        val dp = context.resources.displayMetrics.density
        views.heading.text = title
        ViewCompat.setAccessibilityHeading(views.heading, true)
        views.handle.setOnClickListener { close() }
        views.scrim.setOnClickListener { close() }
        views.body.addView(content, MATCH_PARENT, WRAP_CONTENT)
        val panel = views.panel
        val behavior = BottomSheetBehavior.from(panel)
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        behavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
            override fun onStateChanged(sheet: View, state: Int) {
                if (state == BottomSheetBehavior.STATE_HIDDEN) {
                    // The editor may veto dismissal if it has unsaved changes.
                    behavior.state = BottomSheetBehavior.STATE_EXPANDED
                    close()
                }
            }
            override fun onSlide(sheet: View, offset: Float) {
                views.scrim.alpha = (1 + offset).coerceIn(0f, 1f)
            }
        })
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            val params = views.host.layoutParams as FrameLayout.LayoutParams
            params.setMargins(bars.left, bars.top + (10 * dp).toInt(), bars.right, keyboard)
            views.host.layoutParams = params
            views.safeBottom.layoutParams = views.safeBottom.layoutParams.apply {
                height = (22 * dp).toInt() + (bars.bottom - keyboard).coerceAtLeast(0)
            }
            val maxWidth = (560 * dp).toInt()
            panel.layoutParams = panel.layoutParams.apply {
                width = if (view.resources.configuration.screenWidthDp > 560) maxWidth else MATCH_PARENT
            }
            insets
        }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { v.requestApplyInsets() }
            override fun onViewDetachedFromWindow(v: View) = Unit
        })
        panel.translationY = 96 * dp
        panel.alpha = 0f
        views.scrim.alpha = 0f
        views.scrim.animate().alpha(1f).setDuration(180).start()
        panel.animate().alpha(1f).translationY(0f).setDuration(180).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
    }
}

class CmodSheet(host: Context, title: CharSequence, content: View) : Dialog(host, R.style.CmodDialog) {
    val panel = SheetPanel(host, title, content, ::cancel)
    val primary get() = panel.views.primary
    val secondary get() = panel.views.secondary

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window!!.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND or WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
            statusBarColor = Color.TRANSPARENT
            navigationBarColor = Color.TRANSPARENT
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(this, false)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            setLayout(MATCH_PARENT, MATCH_PARENT)
        }
        setContentView(panel.root)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (panel.back.isEnabled) panel.back.handleOnBackPressed() else super.onBackPressed()
    }

    fun action(label: CharSequence, run: () -> Unit) {
        primary.text = label
        primary.visibility = View.VISIBLE
        primary.setOnClickListener {
            run()
            dismiss()
        }
    }
}

internal fun Context.sheetList() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
internal fun View.scrollable() = NestedScrollView(context).also { it.addView(this, MATCH_PARENT, WRAP_CONTENT) }

internal fun LinearLayout.option(label: CharSequence, selected: Boolean = false, click: () -> Unit) {
    val dp = resources.displayMetrics.density
    val row = TextView(context).apply {
        text = label
        textSize = 15f
        minHeight = (54 * dp).toInt()
        gravity = Gravity.CENTER_VERTICAL
        setPaddingRelative((6 * dp).toInt(), (8 * dp).toInt(), (6 * dp).toInt(), (8 * dp).toInt())
        setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, if (selected) R.drawable.cmod_check else R.drawable.cmod_next, 0)
        isSelected = selected
        if (selected) {
            val accent = context.resolveThemedColor(com.google.android.material.R.attr.colorPrimary)
            setTextColor(accent)
            compoundDrawablesRelative[2]?.mutate()?.setTint(accent)
        }
        isFocusable = true
        setOnClickListener { click() }
        setBackgroundResource(context.resolveThemedResourceId(android.R.attr.selectableItemBackground))
    }
    if (childCount > 0) addView(View(context).apply { setBackgroundResource(R.drawable.cmod_line) }, MATCH_PARENT, 1)
    addView(row, MATCH_PARENT, WRAP_CONTENT)
}

fun Context.choiceSheet(title: CharSequence, labels: List<CharSequence>, selected: Int = -1, choose: (Int) -> Unit): CmodSheet {
    val rows = sheetList()
    val sheet = CmodSheet(this, title, rows.scrollable())
    labels.forEachIndexed { index, label ->
        rows.option(label, index == selected) {
            sheet.dismiss()
            choose(index)
        }
    }
    return sheet
}

fun Context.messageSheet(title: CharSequence, message: CharSequence): CmodSheet {
    val body = TextView(this).apply {
        text = message
        textSize = 15f
        setLineSpacing(0f, 1.35f)
        val padding = (10 * resources.displayMetrics.density).toInt()
        setPadding(0, padding, 0, padding)
    }
    return CmodSheet(this, title, body.scrollable())
}
