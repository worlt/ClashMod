package com.github.kr328.clash

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import com.github.kr328.clash.common.compat.startForegroundServiceCompat
import com.github.kr328.clash.common.util.fileName
import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.common.util.ticker
import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.design.LogcatDesign
import com.github.kr328.clash.design.dialog.withModelProgressBar
import com.github.kr328.clash.design.model.LogFile
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.design.util.showExceptionToast
import com.github.kr328.clash.log.LogcatFilter
import com.github.kr328.clash.log.LogcatReader
import com.github.kr328.clash.util.logsDir
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.github.kr328.clash.design.R

class LogcatActivity : BaseActivity<LogcatDesign>() {
    private var conn: ServiceConnection? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                returnToPreviousPage()
            }
        })
    }

    private fun returnToPreviousPage() {
        if (intent?.fileName == null && isTaskRoot) {
            startActivity(LogsActivity::class.intent)
        }

        finish()
    }

    override suspend fun main() {
        val fileName = intent?.fileName

        if (fileName != null) {
            val file = LogFile.parseFromFileName(fileName) ?: return showInvalid()

            return mainLocalFile(file)
        }

        return mainStreaming()
    }

    private suspend fun mainLocalFile(file: LogFile) {
        val messages = try {
            withContext(Dispatchers.IO) {
                LogcatReader(this@LogcatActivity, file).use { it.readAll() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Parser errors can contain the original log text.
            return showInvalid()
        }

        val design = LogcatDesign(this, file)

        setContentDesign(design)

        design.patchMessages(messages, messages.size.toLong(), messages.size)

        while (isActive) {
            when (design.requests.receive()) {
                LogcatDesign.Request.Delete -> {
                    withContext(Dispatchers.IO) {
                        logsDir.resolve(file.fileName).delete()
                    }

                    finish()
                }
                LogcatDesign.Request.Export -> {
                    val output = startActivityForResult(
                        ActivityResultContracts.CreateDocument("text/plain"),
                        file.fileName
                    )

                    if (output != null) {
                        try {
                            withContext(Dispatchers.IO) {
                                writeLogTo(messages, file, output)
                            }

                            design.showToast(R.string.file_exported, ToastDuration.Long)
                        } catch (e: Exception) {
                            design.showExceptionToast(e)
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    private suspend fun mainStreaming() {
        val design = LogcatDesign(this)

        setContentDesign(design)

        val logcat = try {
            startForegroundServiceCompat(LogcatService::class.intent)
            bindLogcatService()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            stopService(LogcatService::class.intent)
            design.showToast(R.string.cmod_logcat_unavailable, ToastDuration.Long)
            returnToPreviousPage()
            return
        }
        val ticker = ticker(500)

        var cursor: Long? = null

        while (isActive) {
            select<Unit> {
                events.onReceive {

                }
                design.requests.onReceive {
                    when (it) {
                        LogcatDesign.Request.Stop -> {
                            stopService(LogcatService::class.intent)
                            returnToPreviousPage()
                        }
                        else -> Unit
                    }
                }
                if (activityStarted) {
                    ticker.onReceive {
                        val snapshot = logcat.snapshot(cursor) ?: return@onReceive

                        design.patchMessages(snapshot.messages, snapshot.total, snapshot.appended)

                        cursor = snapshot.total
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        conn?.let { connection ->
            conn = null
            runCatching { unbindService(connection) }
        }

        super.onDestroy()
    }

    private suspend fun bindLogcatService(): LogcatService {
        return suspendCancellableCoroutine { continuation ->
            val unbound = AtomicBoolean(false)
            var bound = false
            lateinit var connection: ServiceConnection
            fun unbindOnce() {
                if (bound && unbound.compareAndSet(false, true)) {
                    if (conn === connection) conn = null
                    runCatching { unbindService(connection) }
                }
            }
            connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                    val local = service?.queryLocalInterface("") as? LogcatService
                    if (local == null) {
                        unbindOnce()
                        if (continuation.isActive) {
                            continuation.resumeWithException(IllegalStateException("Log service binder unavailable"))
                        }
                    } else if (continuation.isActive) {
                        continuation.resume(local)
                    } else {
                        unbindOnce()
                    }
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    // Keep the connection so onDestroy can release the outstanding bind.
                }
            }
            conn = connection
            bound = bindService(LogcatService::class.intent, connection, Context.BIND_AUTO_CREATE)
            if (!bound) {
                if (conn === connection) conn = null
                continuation.resumeWithException(IllegalStateException("Unable to bind log service"))
                return@suspendCancellableCoroutine
            }
            continuation.invokeOnCancellation { unbindOnce() }
        }
    }

    @Suppress("BlockingMethodInNonBlockingContext")
    private suspend fun writeLogTo(messages: List<LogMessage>, file: LogFile, uri: Uri) {
        LogcatFilter(OutputStreamWriter(contentResolver.openOutputStream(uri)), this).use {
            withContext(Dispatchers.Main) {
                withModelProgressBar {
                    configure {
                        isIndeterminate = true
                        max = messages.size
                    }

                    withContext(Dispatchers.IO) {
                        it.writeHeader(file.date)

                        messages.forEachIndexed { idx, msg ->
                            configure {
                                isIndeterminate = false
                                progress = idx
                            }

                            it.writeMessage(msg)
                        }
                    }
                }
            }
        }
    }

    private fun showInvalid() {
        Toast.makeText(this, R.string.invalid_log_file, Toast.LENGTH_LONG).show()
        finish()
    }
}
