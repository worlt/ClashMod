package com.github.kr328.clash

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.github.kr328.clash.common.constants.Intents
import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.common.util.setUUID
import com.github.kr328.clash.remote.StatusClient
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.util.startClashService
import com.github.kr328.clash.util.stopClashService
import com.github.kr328.clash.util.withProfile
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import java.util.Locale
import com.github.kr328.clash.design.R

class ExternalControlActivity : ComponentActivity(), CoroutineScope {
    private val activityScope = MainScope()
    override val coroutineContext get() = activityScope.coroutineContext
    private var awaitingVpnPermission = false

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        awaitingVpnPermission = false
        launch { completeVpnAuthorization(result.resultCode) }
    }
    private var awaitingProfileEditor = false
    private var pendingProfileUuid: String? = null

    private val profileEditorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        awaitingProfileEditor = false
        val uuid = pendingProfileUuid?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        pendingProfileUuid = null
        launch {
            if (result.resultCode != RESULT_OK && uuid != null) {
                runCatching {
                    withContext(NonCancellable) {
                        withProfile { release(uuid) }
                    }
                }
            }
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)

        awaitingVpnPermission = savedInstanceState?.getBoolean(STATE_AWAITING_VPN_PERMISSION) == true
        awaitingProfileEditor = savedInstanceState?.getBoolean(STATE_AWAITING_PROFILE_EDITOR) == true
        pendingProfileUuid = savedInstanceState?.getString(STATE_PENDING_PROFILE_UUID)
        if (awaitingVpnPermission || awaitingProfileEditor) return

        when(intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return finish()
                if (uri.scheme?.lowercase(Locale.ROOT) !in SUPPORTED_SCHEMES ||
                    uri.host?.equals(INSTALL_CONFIG_HOST, ignoreCase = true) != true
                ) {
                    showMessage(R.string.invalid_url)
                    finish()
                    return
                }
                val url = uri.getQueryParameter("url")?.takeIf(String::isNotBlank)
                if (url == null) {
                    showMessage(R.string.invalid_url)
                    finish()
                    return
                }

                launch {
                    try {
                        val uuid = withProfile {
                            val type = when (uri.getQueryParameter("type")?.lowercase(Locale.ROOT)) {
                                "file" -> Profile.Type.File
                                else -> Profile.Type.Url
                            }
                            val name = uri.getQueryParameter("name")
                                ?.trim()
                                ?.takeIf(String::isNotEmpty)
                                ?.take(40)
                                ?: getString(R.string.new_profile)
                            val parsedInterval = uri.getQueryParameter("update-interval")?.toLongOrNull() ?: 0L
                            val updateInterval = if (parsedInterval > 0) parsedInterval.coerceAtLeast(15L) else 0L
                            val intervalMs = java.util.concurrent.TimeUnit.MINUTES.toMillis(updateInterval)

                            create(type, name).also { uuid ->
                                try {
                                    patch(uuid, name, url, intervalMs, null)
                                } catch (cancelled: CancellationException) {
                                    withContext(NonCancellable) { release(uuid) }
                                    throw cancelled
                                } catch (error: Exception) {
                                    withContext(NonCancellable) { release(uuid) }
                                    throw error
                                }
                            }
                        }
                        pendingProfileUuid = uuid.toString()
                        awaitingProfileEditor = true
                        profileEditorLauncher.launch(PropertiesActivity::class.intent.setUUID(uuid))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        val draft = pendingProfileUuid?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                        pendingProfileUuid = null
                        awaitingProfileEditor = false
                        if (draft != null) {
                            runCatching {
                                withContext(NonCancellable) { withProfile { release(draft) } }
                            }
                        }
                        Toast.makeText(this@ExternalControlActivity, R.string.external_config_import_failed, Toast.LENGTH_LONG).show()
                        finish()
                    }
                }
                return
            }

            Intents.ACTION_TOGGLE_CLASH -> {
                launch {
                    if (isClashRunning()) stopClash() else startClash()
                }
                return
            }
            
            Intents.ACTION_START_CLASH -> {
                launch {
                    if (isClashRunning()) {
                        showMessage(R.string.external_control_started)
                        finish()
                    } else {
                        startClash()
                    }
                }
                return
            }
            
            Intents.ACTION_STOP_CLASH -> {
                launch { stopClash() }
                return
            }
        }
        return finish()
    }

    private suspend fun isClashRunning(): Boolean = withContext(Dispatchers.IO) {
        StatusClient(this@ExternalControlActivity).currentProfile() != null
    }

    private suspend fun startClash() {
        try {
            val active = withProfile { queryActive() }
            if (active == null || !active.imported) {
                Toast.makeText(this, R.string.no_profile_selected, Toast.LENGTH_LONG).show()
                finish()
                return
            }
            val vpnRequest = startClashService()
            if (vpnRequest != null) {
                awaitingVpnPermission = true
                vpnPermissionLauncher.launch(vpnRequest)
                return
            }
            showMessage(if (waitForClashState(true)) R.string.external_control_started else R.string.cmod_start_timeout)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            awaitingVpnPermission = false
            showMessage(R.string.unable_to_start_vpn)
        }
        finish()
    }

    private suspend fun completeVpnAuthorization(resultCode: Int) {
        if (isFinishing || isDestroyed) return
        if (resultCode == RESULT_OK) {
            try {
                val additionalPermission = startClashService()
                if (additionalPermission != null) {
                    showMessage(R.string.unable_to_start_vpn)
                } else {
                    showMessage(if (waitForClashState(true)) R.string.external_control_started else R.string.cmod_start_timeout)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                showMessage(R.string.unable_to_start_vpn)
            }
        } else {
            showMessage(R.string.cmod_vpn_authorization_cancelled)
        }
        finish()
    }

    private suspend fun stopClash() {
        try {
            stopClashService()
            showMessage(if (waitForClashState(false)) R.string.external_control_stopped else R.string.cmod_stop_timeout)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            showMessage(R.string.unable_to_start_vpn)
        }
        finish()
    }

    private suspend fun waitForClashState(running: Boolean): Boolean = withTimeoutOrNull(10_000L) {
        while (isClashRunning() != running) delay(150)
        true
    } ?: false

    private fun showMessage(message: Int) {
        if (!isFinishing && !isDestroyed) Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_AWAITING_VPN_PERMISSION, awaitingVpnPermission)
        outState.putBoolean(STATE_AWAITING_PROFILE_EDITOR, awaitingProfileEditor)
        outState.putString(STATE_PENDING_PROFILE_UUID, pendingProfileUuid)
        super.onSaveInstanceState(outState)
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    override fun onDestroy() {
        activityScope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val STATE_AWAITING_VPN_PERMISSION = "awaiting_vpn_permission"
        const val STATE_AWAITING_PROFILE_EDITOR = "awaiting_profile_editor"
        const val STATE_PENDING_PROFILE_UUID = "pending_profile_uuid"
        const val INSTALL_CONFIG_HOST = "install-config"
        val SUPPORTED_SCHEMES = setOf("clash", "clashmeta")
    }
}
