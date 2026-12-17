package com.github.kr328.clash

import android.content.Intent
import com.github.kr328.clash.design.HelpDesign
import kotlinx.coroutines.isActive

class HelpActivity : SheetActivity<HelpDesign>(com.github.kr328.clash.design.R.string.cmod_help) {
    override suspend fun main() {
        val design = HelpDesign(this) {
            startActivity(Intent(Intent.ACTION_VIEW).setData(it))
        }

        setContentDesign(design)

        while (isActive) {
            events.receive()
        }
    }
}
