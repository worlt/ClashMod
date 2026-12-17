package com.github.kr328.clash

import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.design.NetworkSettingsDesign
import com.github.kr328.clash.service.store.ServiceStore
import kotlinx.coroutines.isActive
import kotlinx.coroutines.selects.select

class NetworkSettingsActivity : SheetActivity<NetworkSettingsDesign>(com.github.kr328.clash.design.R.string.cmod_network_settings) {
    override fun onResume() {
        super.onResume()
        design?.refreshAccessControl()
    }

    override suspend fun main() {
        val running = clashRunning
        val design = NetworkSettingsDesign(
            this,
            uiStore,
            ServiceStore(this),
            running,
        )

        setContentDesign(design)

        while (isActive) {
            select<Unit> {
                events.onReceive {
                    when (it) {
                        // A stopped activity misses service broadcasts until it becomes visible again.
                        Event.ActivityStart -> if (running != clashRunning) recreate()
                        Event.ClashStart, Event.ClashStop, Event.ServiceRecreated ->
                            recreate()
                        else -> Unit
                    }
                }
                design.requests.onReceive {
                    when (it) {
                        NetworkSettingsDesign.Request.StartAccessControlList ->
                            startActivity(AccessControlActivity::class.intent)
                    }
                }
            }
        }
    }

}
