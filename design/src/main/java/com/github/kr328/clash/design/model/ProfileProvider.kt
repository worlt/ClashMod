package com.github.kr328.clash.design.model

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import com.github.kr328.clash.common.compat.getDrawableCompat
import com.github.kr328.clash.design.R

sealed class ProfileProvider {
    class File(private val context: Context) : ProfileProvider() {
        override val name: String
            get() = context.getString(R.string.cmod_import_file)
        override val summary: String
            get() = context.getString(R.string.cmod_add_file_note)
        override val icon: Drawable?
            get() = context.getDrawableCompat(R.drawable.cmod_file)


    }

    class Url(private val context: Context) : ProfileProvider() {
        override val name: String
            get() = context.getString(R.string.cmod_import_link)
        override val summary: String
            get() = context.getString(R.string.cmod_add_url_note)
        override val icon: Drawable?
            get() = context.getDrawableCompat(R.drawable.cmod_link)
    }

    class QR(private val context: Context) : ProfileProvider() {
        override val name: String
            get() = context.getString(R.string.cmod_qr)
        override val summary: String
            get() = context.getString(R.string.cmod_add_qr_note)
        override val icon: Drawable?
            get() = context.getDrawableCompat(R.drawable.cmod_scan)
    }
    class Backup(private val context: Context) : ProfileProvider() {
        override val name get() = context.getString(R.string.cmod_restore)
        override val summary get() = context.getString(R.string.cmod_restore_note)
        override val icon get() = context.getDrawableCompat(R.drawable.cmod_box)
    }

    class External(
        override val name: String,
        override val summary: String,
        override val icon: Drawable?,
        val intent: Intent,
    ) : ProfileProvider()

    abstract val name: String
    abstract val summary: String
    abstract val icon: Drawable?
}
