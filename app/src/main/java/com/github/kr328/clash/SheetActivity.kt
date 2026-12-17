package com.github.kr328.clash

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import androidx.annotation.StringRes
import com.github.kr328.clash.design.Design
import com.github.kr328.clash.design.dialog.SheetPanel
import com.github.kr328.clash.design.dialog.SectionHost

abstract class SheetActivity<D : Design<*>>(@StringRes private val titleId: Int) : BaseActivity<D>(), SectionHost {
    final override var panel: SheetPanel? = null
        private set

    override fun contentViewFor(design: D): View {
        theme.applyStyle(com.github.kr328.clash.R.style.CmodSheetOverlay, true)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.decorView.setBackgroundColor(Color.TRANSPARENT)
        findViewById<View>(android.R.id.content).setBackgroundColor(Color.TRANSPARENT)
        window.statusBarColor = Color.TRANSPARENT
        return SheetPanel(this, getText(titleId), design.root) { onBackPressed() }.also {
            panel = it
            onBackPressedDispatcher.addCallback(this, it.back)
        }.root
    }

    // Do not stack the picker behind the editor or the restore panel.
    override fun onPause() {
        super.onPause()
        panel?.root?.visibility = View.INVISIBLE
    }

    override fun onResume() {
        super.onResume()
        panel?.root?.visibility = View.VISIBLE
    }
}
