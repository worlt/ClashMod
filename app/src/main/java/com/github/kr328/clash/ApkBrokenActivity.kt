package com.github.kr328.clash

import com.github.kr328.clash.design.ApkBrokenDesign
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.util.verifyApk
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive

class ApkBrokenActivity : BaseActivity<ApkBrokenDesign>() {
    override suspend fun main() {
        val design = ApkBrokenDesign(this)

        setContentDesign(design)

        design.onRetryCheck = {
            launch {
                if (verifyApk()) {
                    finish()
                } else {
                    design.showToast(com.github.kr328.clash.design.R.string.apk_check_still_failed, ToastDuration.Short)
                }
            }
        }

        while (isActive) {
            events.receive()
        }
    }
}
