package com.github.kr328.clash.design.util

import android.view.View
import android.content.Context
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.databinding.CmodQuotaBinding
import com.github.kr328.clash.service.model.Profile

internal fun CmodQuotaBinding.showQuota(profile: Profile?) {
    val total = profile?.total ?: 0L
    val upload = (profile?.upload ?: 0L).coerceAtLeast(0L)
    val download = (profile?.download ?: 0L).coerceIn(0L, Long.MAX_VALUE - upload)
    val used = upload + download
    val context = root.context
    root.visibility = if (total > 0 || used > 0) View.VISIBLE else View.GONE
    usageBar.visibility = if (total > 0) View.VISIBLE else View.GONE
    if (total > 0) {
        usageBar.progress = (used.toDouble() / total).coerceIn(0.0, 1.0).times(usageBar.max).toInt()
    }
    val usedLabel = used.toBytesString()
    val totalLabel = total.toBytesString()
    usageText.text = if (total > 0) {
        val sameUnit = usedLabel.substringAfterLast(' ') == totalLabel.substringAfterLast(' ')
        "${if (sameUnit) usedLabel.substringBeforeLast(' ') else usedLabel} / $totalLabel"
    } else context.getString(R.string.cmod_used, usedLabel)
}

internal fun Profile.expiryLabel(context: Context): String? {
    if (expire <= 0) return null
    val remaining = expire - System.currentTimeMillis()
    if (remaining <= 0) return context.getString(R.string.cmod_past_due)
    val days = java.util.concurrent.TimeUnit.MILLISECONDS.toDays(remaining - 1) + 1
    return context.getString(R.string.cmod_days_left, days)
}
