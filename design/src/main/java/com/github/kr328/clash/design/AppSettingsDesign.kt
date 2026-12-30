package com.github.kr328.clash.design

import android.content.Context
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.dialog.SectionHost
import com.github.kr328.clash.design.dialog.sheetList
import android.view.View
import com.github.kr328.clash.design.model.Behavior
import com.github.kr328.clash.design.preference.*
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.service.ProfileReceiver

class AppSettingsDesign(
    context: Context,
    uiStore: UiStore,
    srvStore: ServiceStore,
    behavior: Behavior,
    running: Boolean,
    onHideIconChange: (hide: Boolean) -> Unit,
) : Design<AppSettingsDesign.Request>(context) {
    enum class Request {
        ReCreateAllActivities,
        CheckAppUpdate,
    }

    private val body = context.sheetList()
    override val root = body.scrollable()

    init {
        val screen = preferenceScreen(context) {

            switch(
                value = uiStore::appUpdateReminders,
                title = R.string.app_update_reminders,
            )

            clickable(R.string.app_update_check, R.drawable.ic_outline_update) {
                clicked { requests.trySend(Request.CheckAppUpdate) }
            }

            switch(
                value = behavior::autoRestart,
                title = R.string.auto_restart,
            )

            switch(
                value = uiStore::cmfaReminders,
                title = R.string.cmfa_reminders,
            )

            switch(
                value = srvStore::autoUpdateProfiles,
                title = R.string.auto_update_profiles,
                summary = R.string.auto_update_profiles_summary,
            ) {
                listener = OnChangedListener {
                    ProfileReceiver.requestReschedule(context)
                }
            }


            note(R.string.app_update_reminders_summary)
            note(R.string.cmfa_reminders_summary)
            clickable(R.string.cmod_appearance, R.drawable.cmod_moon) {
                clicked {
                    val host = context as SectionHost
                    host.openSection(
                        context.getText(R.string.cmod_appearance),
                        context.appearancePage(uiStore, { requests.trySend(Request.ReCreateAllActivities) }) { label, page ->
                            host.openSection(label, page)
                        },
                    )
                }
            }

            switch(
                value = uiStore::hideAppIcon,
                title = R.string.hide_app_icon_title,
            ) {
                listener = OnChangedListener {
                    onHideIconChange(uiStore::hideAppIcon.get())
                }
            }

            if (uiStore.hideAppIcon) note(R.string.hide_app_icon_desc)

            switch(
                value = uiStore::hideFromRecents,
                title = R.string.hide_from_recents_title,
            ) {
                listener = OnChangedListener {
                    requests.trySend(Request.ReCreateAllActivities)
                }
            }

            if (running) note(R.string.cmod_traffic_note)

            switch(
                value = srvStore::dynamicNotification,
                title = R.string.cmod_notification_traffic,
            ) {
                enabled = !running
            }
        }

        body.addView(screen.root, -1, -2)
    }
}
