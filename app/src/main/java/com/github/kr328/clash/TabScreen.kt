package com.github.kr328.clash

import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import com.github.kr328.clash.BaseActivity.Event
import com.github.kr328.clash.design.Design
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.remote.Remote
import com.github.kr328.clash.util.startClashService
import com.github.kr328.clash.util.withProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import java.util.UUID

/** A retained page controller. The activity owns the window and the pager. */
internal abstract class TabScreen<D : Design<*>>(
    protected val host: TabActivity,
    val tab: MainTab,
) : ContextWrapper(host), CoroutineScope by MainScope() {
    protected val uiStore by lazy { UiStore(host) }
    val events = Channel<Event>(Channel.UNLIMITED)
    var design: D? = null
        private set
    protected val activityStarted get() = host.isPageStarted(tab)
    protected val clashRunning get() = Remote.broadcasts.clashRunning
    protected val isFinishing get() = host.isFinishing

    abstract suspend fun main()
    open fun onCreate() {}
    open fun onStop() {}
    open fun onDestroy() {
        design?.cancel()
        cancel()
        events.close()
    }
    open fun onWindowFocusChanged(hasFocus: Boolean) {}
    open fun onBackPressed() { navigate(MainTab.Home) }
    open fun onProfileUpdateCompleted(uuid: UUID?) {}
    open fun onProfileUpdateFailed(uuid: UUID?, reason: String?) {}
    protected fun hasWindowFocus() = host.hasWindowFocus()
    protected fun navigate(tab: MainTab) = host.navigate(tab)
    protected fun recreate() = host.reloadPage(tab)
    protected fun maybeTestSitesAfterNodeChange(changed: Boolean) = host.onScreenNodeChange(changed)

    protected suspend fun setContentDesign(value: D) {
        design = value
        host.attachPage(tab, value)
    }

    protected suspend fun <I, O> startActivityForResult(contract: ActivityResultContract<I, O>, input: I): O =
        host.startActivityForResult(contract, input)

    protected enum class StartResult { REQUESTED, PROFILE_REQUIRED, AUTHORIZATION_CANCELLED, FAILED }

    protected suspend fun startFromTab(
        onAuthorization: (Boolean) -> Unit = {},
        beforeStart: suspend () -> Unit = {},
    ): StartResult {
        if (clashRunning) return StartResult.REQUESTED
        val active = withProfile { queryActive() }
        if (active == null || !active.imported) {
            navigate(MainTab.Profiles)
            return StartResult.PROFILE_REQUIRED
        }
        try {
            beforeStart()
            val request = startClashService()
            if (request != null) {
                onAuthorization(true)
                val result = startActivityForResult(ActivityResultContracts.StartActivityForResult(), request)
                onAuthorization(false)
                if (result.resultCode != android.app.Activity.RESULT_OK) return StartResult.AUTHORIZATION_CANCELLED
                if (startClashService() != null) {
                    design?.showToast(com.github.kr328.clash.design.R.string.unable_to_start_vpn, ToastDuration.Long)
                    return StartResult.FAILED
                }
            }
            return StartResult.REQUESTED
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            design?.showToast(com.github.kr328.clash.design.R.string.unable_to_start_vpn, ToastDuration.Long)
            onAuthorization(false)
            return StartResult.FAILED
        }
    }

    protected companion object {
        const val RESULT_CANCELED = android.app.Activity.RESULT_CANCELED
    }
}
